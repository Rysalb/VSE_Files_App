package com.vse.files

import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.FileTypeClassifier
import com.vse.files.domain.PdfToolsMath
import com.vse.files.parser.DocumentMeta
import com.vse.files.parser.DocumentSerializer
import com.vse.files.parser.JpegPdfPage
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.PdfComposeSelection
import com.vse.files.parser.PdfObjectCodec
import com.vse.files.parser.PdfTextExtractor
import com.vse.files.parser.PresentationSlide
import com.vse.files.parser.SheetCell
import com.vse.files.parser.SheetData
import com.vse.files.parser.SlideElement
import com.vse.files.parser.SlideParagraph
import com.vse.files.parser.SpreadsheetEngine
import com.vse.files.parser.TextRun
import com.vse.files.parser.UniversalParsers
import com.vse.files.parser.WordBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.Deflater

class DocumentToolsTest {

    @Test
    fun docxRoundTripPreservesHeadingsListsTablesAndImages() {
        val png = FixtureFactory.buildValidPng(16, 16)
        val blocks = listOf(
            WordBlock.Heading(1, listOf(TextRun("Quarterly Review & Plan", bold = true))),
            WordBlock.Paragraph(listOf(TextRun("First bullet item")), isBullet = true),
            WordBlock.Paragraph(listOf(TextRun("Numbered step one")), listIndex = 1),
            WordBlock.Table(listOf(listOf("Item", "Amount"), listOf("Paper", "45"))),
            WordBlock.EmbeddedImage("stamp.png", png)
        )
        val bytes = DocumentSerializer.writeDocx(blocks)
        val parsed = UniversalParsers.parseBytes(
            DocumentMeta("edited.docx", DetectedFormat.DOCX, bytes.size.toLong()),
            bytes
        ) as ParsedDocument.WordDoc

        val h = parsed.blocks.filterIsInstance<WordBlock.Heading>().single()
        assertEquals("Quarterly Review & Plan", h.runs.joinToString("") { it.text })
        val paras = parsed.blocks.filterIsInstance<WordBlock.Paragraph>()
        assertTrue(paras[0].isBullet)
        assertEquals(1, paras[1].listIndex)
        val table = parsed.blocks.filterIsInstance<WordBlock.Table>().single()
        assertEquals("Paper", table.rows[1][0])
        assertEquals("45", table.rows[1][1])
        assertTrue(parsed.blocks.any { it is WordBlock.EmbeddedImage && it.bytes.size == png.size })
    }

    @Test
    fun xlsxRoundTripRecalculatesFormulasAndPreservesValues() {
        val rawSheet = SheetData(
            name = "Budget",
            maxRow = 4,
            maxCol = 2,
            rows = listOf(
                listOf(SheetCell(0, 0, "Item"), SheetCell(0, 1, "Cost")),
                listOf(SheetCell(1, 0, "Ink"), SheetCell(1, 1, "120", isNumeric = true)),
                listOf(SheetCell(2, 0, "Paper"), SheetCell(2, 1, "80.5", isNumeric = true)),
                listOf(SheetCell(3, 0, "Total"), SheetCell(3, 1, "0", formula = "SUM(B2:B3)", isNumeric = true))
            )
        )
        val bytes = DocumentSerializer.writeXlsx(listOf(rawSheet))
        val parsed = UniversalParsers.parseBytes(
            DocumentMeta("edited.xlsx", DetectedFormat.XLSX, bytes.size.toLong()),
            bytes
        ) as ParsedDocument.SpreadsheetDoc

        assertEquals(1, parsed.sheets.size)
        val totalCell = parsed.sheets[0].rows[3][1]
        assertEquals("200.5", totalCell.displayValue)
        assertEquals("SUM(B2:B3)", totalCell.formula)
        assertTrue(totalCell.isNumeric)

        val csv = DocumentSerializer.writeDelimited(parsed.sheets[0], ',')
        val csvDoc = SpreadsheetEngine.parseDelimited(
            DocumentMeta("out.csv", DetectedFormat.CSV, csv.length.toLong()),
            csv
        )
        assertEquals("200.5", csvDoc.sheets[0].rows[3][1].displayValue)
    }

    @Test
    fun pptxRoundTripPreservesSlidesListsNotesAndPicturePositions() {
        val png = FixtureFactory.buildValidPng(24, 24)
        val slides = listOf(
            PresentationSlide(
                index = 1,
                backgroundHex = "F7F5F0",
                elements = listOf(
                    SlideElement.TextShape(
                        0.08f, 0.08f, 0.84f, 0.16f, null,
                        listOf(SlideParagraph(listOf(TextRun("VSE Presentation", bold = true)))),
                        isTitle = true
                    ),
                    SlideElement.TextShape(
                        0.08f, 0.28f, 0.42f, 0.45f, null,
                        listOf(
                            SlideParagraph(listOf(TextRun("Point A")), listIndex = 1),
                            SlideParagraph(listOf(TextRun("Point B")), listIndex = 2)
                        )
                    ),
                    SlideElement.Picture(0.55f, 0.28f, 0.35f, 0.45f, "photo.png", png)
                ),
                notes = "Keep slide concise"
            )
        )
        val bytes = DocumentSerializer.writePptx(slides, 16f / 9f)
        val parsed = UniversalParsers.parseBytes(
            DocumentMeta("deck.pptx", DetectedFormat.PPTX, bytes.size.toLong()),
            bytes
        ) as ParsedDocument.PresentationDoc

        assertEquals(1, parsed.slides.size)
        val s1 = parsed.slides[0]
        assertEquals("Keep slide concise", s1.notes)
        val pic = s1.elements.filterIsInstance<SlideElement.Picture>().single()
        assertTrue(pic.normX in 0.50f..0.60f)
        val bodyShape = s1.elements.filterIsInstance<SlideElement.TextShape>().last()
        assertEquals(1, bodyShape.paragraphs[0].listIndex)
        assertEquals(2, bodyShape.paragraphs[1].listIndex)
    }

    @Test
    fun markdownHtmlConversionAndPdfTextExtractorWorkOffline() {
        val md = "# Field Log\n\n- **Scan** receipt\n\n> Offline verified"
        val html = DocumentSerializer.markdownToHtml(md, "Log")
        assertTrue(html.contains("<h1>Field Log</h1>"))
        assertTrue(html.contains("<b>Scan</b>"))
        val backMd = DocumentSerializer.htmlToMarkdown(html)
        assertTrue(backMd.contains("# Field Log"))
        assertTrue(backMd.contains("**Scan**"))

        // Compressed FlateDecode PDF content stream
        val contentOp = "BT\n(Quarterly Summary) Tj\nTd\n(Total Invoices 12) Tj\nET\n".toByteArray(StandardCharsets.ISO_8859_1)
        val compressed = ByteArrayOutputStream().apply {
            val def = Deflater()
            def.setInput(contentOp)
            def.finish()
            val buf = ByteArray(256)
            while (!def.finished()) {
                write(buf, 0, def.deflate(buf))
            }
            def.end()
        }.toByteArray()
        val fakePdf = "%PDF-1.4\n1 0 obj << /Filter /FlateDecode >> stream\n".toByteArray(StandardCharsets.ISO_8859_1) +
            compressed +
            "\nendstream\nendobj\n".toByteArray(StandardCharsets.ISO_8859_1)

        val paragraphs = PdfTextExtractor.extractParagraphs(fakePdf)
        assertTrue(paragraphs.any { it.contains("Quarterly Summary") })
        assertTrue(paragraphs.any { it.contains("Total Invoices 12") })
    }

    @Test
    fun pdfToolsMathValidatesPageSpecsBoundariesAndMergeQueues() {
        assertEquals(listOf(0, 1, 2, 4), PdfToolsMath.parsePageSpec("1-3, 5", 6).getOrThrow())
        assertEquals(listOf(0, 1, 2), PdfToolsMath.parsePageSpec("all", 3).getOrThrow())
        assertTrue(PdfToolsMath.parsePageSpec("0", 5).isFailure)
        assertTrue(PdfToolsMath.parsePageSpec("6", 5).isFailure)
        assertTrue(PdfToolsMath.parsePageSpec("abc", 5).isFailure)

        assertTrue(PdfToolsMath.validateMergeQueue(listOf(3)).isFailure)
        assertTrue(PdfToolsMath.validateMergeQueue(listOf(2, 0)).isFailure)
        assertTrue(PdfToolsMath.validateMergeQueue(List(PdfToolsMath.MAX_MERGE_FILES + 1) { 1 }).isFailure)
        assertEquals(7, PdfToolsMath.validateMergeQueue(listOf(3, 4)).getOrThrow())

        val pdfTargets = PdfToolsMath.supportedConversionTargets(DetectedFormat.PDF)
        assertTrue(DetectedFormat.DOCX in pdfTargets)
        val docxTargets = PdfToolsMath.supportedConversionTargets(DetectedFormat.DOCX)
        assertTrue(DetectedFormat.PDF in docxTargets)
        assertFalse(pdfTargets.isEmpty())
    }

    @Test
    fun formulaEngineHandlesArithmeticCrossSheetIfAndErrors() {
        val rawS1 = SheetData(
            name = "Base",
            maxRow = 2,
            maxCol = 2,
            rows = listOf(
                listOf(SheetCell(0, 0, "10", isNumeric = true), SheetCell(0, 1, "5", isNumeric = true)),
                listOf(SheetCell(1, 0, "0", formula = "10-5", isNumeric = true), SheetCell(1, 1, "0", formula = "A1-B1", isNumeric = true))
            )
        )
        val rawS2 = SheetData(
            name = "Summary",
            maxRow = 3,
            maxCol = 2,
            rows = listOf(
                listOf(SheetCell(0, 0, "0", formula = "Base!\$A\$1+5", isNumeric = true), SheetCell(0, 1, "0", formula = "IF(Base!A1>5,100,0)", isNumeric = true)),
                listOf(SheetCell(1, 0, "0", formula = "SUM(Base!A1:B1)", isNumeric = true), SheetCell(1, 1, "0", formula = "10/0", isNumeric = true)),
                listOf(SheetCell(2, 0, "0", formula = "B3", isNumeric = true), SheetCell(2, 1, "0", formula = "A3", isNumeric = true))
            )
        )
        val eval = DocumentSerializer.recalculateSheets(listOf(rawS1, rawS2))
        assertEquals("5", eval[0].rows[1][0].displayValue)
        assertEquals("5", eval[0].rows[1][1].displayValue)
        assertEquals("15", eval[1].rows[0][0].displayValue)
        assertEquals("100", eval[1].rows[0][1].displayValue)
        assertEquals("15", eval[1].rows[1][0].displayValue)
        assertEquals("#DIV/0!", eval[1].rows[1][1].displayValue)
        assertEquals("#REF!", eval[1].rows[2][0].displayValue)
    }

    @Test
    fun parsersAndPdfCodecHandleEdgeCasesCleanly() {
        // 1) Nested Word table does not lose OUTER_A / INNER / OUTER_B
        val baos = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            fun add(n: String, s: String) {
                zos.putNextEntry(java.util.zip.ZipEntry(n))
                zos.write(s.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
            add("[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>")
            add(
                "word/document.xml",
                """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                    <w:body><w:tbl><w:tr><w:tc>
                        <w:p><w:r><w:t>OUTER_A</w:t></w:r></w:p>
                        <w:tbl><w:tr><w:tc><w:p><w:r><w:t>INNER</w:t></w:r></w:p></w:tc></w:tr></w:tbl>
                        <w:p><w:r><w:t>OUTER_B</w:t></w:r></w:p>
                    </w:tc></w:tr></w:tbl></w:body>
                </w:document>"""
            )
        }
        val nestedDoc = UniversalParsers.parseBytes(DocumentMeta("nested.docx", DetectedFormat.DOCX, baos.size().toLong()), baos.toByteArray()) as ParsedDocument.WordDoc
        val tbl = nestedDoc.blocks.filterIsInstance<WordBlock.Table>().single()
        val cell = tbl.rows[0][0]
        assertTrue(cell.contains("OUTER_A"))
        assertTrue(cell.contains("INNER"))
        assertTrue(cell.contains("OUTER_B"))

        // 2) Corrupt non-ZIP DOCX fails explicitly rather than blank Error/WordDoc
        val badDocx = UniversalParsers.parseBytes(DocumentMeta("bad.docx", DetectedFormat.DOCX, 5L), "NOTPK".toByteArray())
        assertTrue(badDocx is ParsedDocument.ErrorDoc)

        // 3) PdfTextExtractor respects BT..ET, WinAnsi, /Substream, and 1-char strings
        val pdfBytes = ("%PDF-1.4\n1 0 obj << /Title (IgnoredMeta) /Substream true >>\n" +
            "stream\n(OutsideIgnored) Tj BT (A) Tj (Caf\u00e9) Tj ET\nendstream\nendobj\n").toByteArray(StandardCharsets.ISO_8859_1)
        val extracted = PdfTextExtractor.extractParagraphs(pdfBytes).joinToString(" ")
        assertFalse(extracted.contains("IgnoredMeta"))
        assertFalse(extracted.contains("OutsideIgnored"))
        assertTrue(extracted.contains("A"))
        assertTrue(extracted.contains("Café"))

        // 4) Html entity decoding + binary email/URL extraction
        val cleanMd = DocumentSerializer.htmlToMarkdown("<p>Team&nbsp;&#39;VSE&#39;</p>")
        assertTrue(cleanMd.contains("Team 'VSE'"))
        val bin = "\u0000\u0000user@example.com\u0000https://example.com?a=1&b=2\u0000".toByteArray(StandardCharsets.US_ASCII)
        val binDoc = UniversalParsers.parseBytes(DocumentMeta("payload.bin", DetectedFormat.BINARY_UNKNOWN, bin.size.toLong()), bin) as ParsedDocument.BinaryFallbackDoc
        assertTrue(binDoc.readableStrings.any { it == "user@example.com" })
        assertTrue(binDoc.readableStrings.any { it == "https://example.com?a=1&b=2" })

        // 5) PdfObjectCodec vector-preserving merge, JPEG PDF, and /Encrypt refusal
        val p1 = FixtureFactory.buildValidPdf(2)
        val p2 = FixtureFactory.buildValidPdf(1)
        val merged = PdfObjectCodec.composePages(
            listOf(p1, p2),
            listOf(PdfComposeSelection(0, 0, extraRotateDeg = 90, stampText = "PAID"), PdfComposeSelection(1, 0))
        )!!
        assertEquals(2, PdfObjectCodec.countStructuralPages(merged))
        val mergedText = PdfTextExtractor.extractParagraphs(merged).joinToString(" ")
        assertTrue(mergedText.contains("VSE Files Report - Page 1 of 2"))
        val jpgPdf = PdfObjectCodec.writeJpegImagePdf(listOf(JpegPdfPage(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()), 100, 140)))
        assertEquals(1, PdfObjectCodec.countStructuralPages(jpgPdf))
        assertTrue(jpgPdf.decodeToString().contains("/DCTDecode"))
        val encryptedPdf = "%PDF-1.4\n1 0 obj << /Encrypt 9 0 R >> endobj\n".toByteArray(StandardCharsets.ISO_8859_1)
        assertEquals(null, PdfObjectCodec.composePages(listOf(encryptedPdf), listOf(PdfComposeSelection(0, 0))))
    }

    @Test
    fun enforcesPdfPrivacySecurityTextSpacingAndCompoundFormulas() {
        // 1) Cross-page /Dest annotation must never leak page 2 objects when extracting only page 1
        val twoPageWithDest = (
            "%PDF-1.4\n" +
                "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n" +
                "2 0 obj << /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >> endobj\n" +
                "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 5 0 R /Annots [7 0 R] >> endobj\n" +
                "4 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 6 0 R >> endobj\n" +
                "5 0 obj << /Length 25 >> stream\nBT (PageOnePublic) Tj ET\nendstream endobj\n" +
                "6 0 obj << /Length 30 >> stream\nBT (PageTwoSecretBigData) Tj ET\nendstream endobj\n" +
                "7 0 obj << /Type /Annot /Subtype /Link /Dest [4 0 R /Fit] /Extra 99 0 R >> endobj\n" +
                "xref\n0 8\ntrailer << /Size 8 /Root 1 0 R >>\n%%EOF\n"
            ).toByteArray(StandardCharsets.ISO_8859_1)
        val splitPage1 = PdfObjectCodec.composePages(listOf(twoPageWithDest), listOf(PdfComposeSelection(0, 0, stampText = "Diterima — © 2026 é")))!!
        val splitLatin = String(splitPage1, StandardCharsets.ISO_8859_1)
        assertEquals(1, PdfObjectCodec.countStructuralPages(splitPage1))
        assertFalse(splitLatin.contains("PageTwoSecretBigData"))
        assertFalse(splitLatin.contains("99 0 R"))
        assertTrue(splitLatin.contains("/WinAnsiEncoding"))
        assertTrue(splitLatin.contains("\\351"))

        // 2) /Encrypt separated by newline must be refused
        val newlineEncrypted = "%PDF-1.4\n1 0 obj << /Encrypt\n5 0 R /Filter /Standard >> endobj\ntrailer << /Root 1 0 R /Encrypt\n5 0 R >>\n%%EOF\n"
            .toByteArray(StandardCharsets.ISO_8859_1)
        assertEquals(null, PdfObjectCodec.composePages(listOf(newlineEncrypted), listOf(PdfComposeSelection(0, 0))))

        // 3) PdfTextExtractor preserves word spacing across Tj, TJ kerning (-300), and ' operators
        val spacedPdf = "%PDF-1.4\n1 0 obj << /Length 92 >> stream\n(OUTSIDE) BT (Hello) Tj (World) Tj [(Foo) -300 (Bar)] TJ (Caf\\351) ' (A) Tj ET\nendstream endobj\n"
            .toByteArray(StandardCharsets.ISO_8859_1)
        val lines = PdfTextExtractor.extractParagraphs(spacedPdf)
        assertEquals(listOf("Hello World Foo Bar", "Café A"), lines)

        // 4) Empty bytes must not classify as plain text
        assertFalse(FileTypeClassifier.looksLikePlainText(ByteArray(0)))

        // 5) Compound formulas, quoted sheet names, single-pass HTML entities, and lossy WEBP aspect
        val s1 = SheetData(
            name = "Q4 Budget",
            maxRow = 2,
            maxCol = 2,
            rows = listOf(
                listOf(SheetCell(0, 0, "10", isNumeric = true), SheetCell(0, 1, "5", isNumeric = true)),
                listOf(SheetCell(1, 0, "0", formula = "IF(A1>5,1,0)+IF(B1>2,2,0)", isNumeric = true), SheetCell(1, 1, "0", formula = "SUM(A1:B1)+10", isNumeric = true))
            )
        )
        val s2 = SheetData(
            name = "Summary",
            maxRow = 1,
            maxCol = 2,
            rows = listOf(
                listOf(
                    SheetCell(0, 0, "0", formula = "'Q4 Budget'!A1+5", isNumeric = true),
                    SheetCell(0, 1, "0", formula = "SUM('Q4 Budget'!A1:B1)+SUM('Q4 Budget'!A1:B1)", isNumeric = true)
                )
            )
        )
        val eval = DocumentSerializer.recalculateSheets(listOf(s1, s2))
        assertEquals("3", eval[0].rows[1][0].displayValue)
        assertEquals("25", eval[0].rows[1][1].displayValue)
        assertEquals("15", eval[1].rows[0][0].displayValue)
        assertEquals("30", eval[1].rows[0][1].displayValue)

        val unescaped = DocumentSerializer.htmlToMarkdown("<p>&amp;lt;tag&amp;gt; &#x20AC;</p>")
        assertEquals("&lt;tag&gt; €", unescaped)

        // Lossy WEBP VP8 header (320 x 640 portrait aspect) preserves 1:2 height > width in DOCX
        val fakeVp8Webp = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(), 24, 0, 0, 0,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), ' '.code.toByte(),
            12, 0, 0, 0, 0, 0, 0, 0x9D.toByte(), 0x01, 0x2A,
            0x40, 0x01, // 320 LE
            0x80.toByte(), 0x02 // 640 LE
        )
        val webpDocx = DocumentSerializer.writeDocx(listOf(WordBlock.EmbeddedImage("scan.webp", fakeVp8Webp)))
        val zipDocx = com.vse.files.parser.OoxmlParsers.readSafeZip(java.io.ByteArrayInputStream(webpDocx)).getOrThrow()
        assertTrue(zipDocx.entries.containsKey("word/media/image1.webp"))
        val docXml = zipDocx.entries["word/document.xml"]!!.decodeToString()
        assertTrue(docXml.contains("cx=\"5486400\" cy=\"7772400\""))

        // 6) Supported conversion targets never offer redundant self-conversion
        listOf(
            DetectedFormat.PDF,
            DetectedFormat.DOCX,
            DetectedFormat.XLSX,
            DetectedFormat.CSV,
            DetectedFormat.PPTX,
            DetectedFormat.MARKDOWN,
            DetectedFormat.HTML
        ).forEach { fmt ->
            val targets = PdfToolsMath.supportedConversionTargets(fmt)
            assertFalse("Self-conversion listed for $fmt", fmt in targets)
        }
    }
}
