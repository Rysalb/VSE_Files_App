package com.vse.files

import com.vse.files.domain.DetectedFormat
import com.vse.files.parser.ChangeType
import com.vse.files.parser.DocumentMeta
import com.vse.files.parser.DocumentSerializer
import com.vse.files.parser.ImageWrapMode
import com.vse.files.parser.OoxmlParsers
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.TextRun
import com.vse.files.parser.WordBlock
import com.vse.files.parser.WordExtraMeta
import com.vse.files.parser.WordFootnote
import com.vse.files.parser.WordMailMergeEngine
import com.vse.files.ui.screens.applyRichSpanFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class DesktopParityEngineTest {

    private val dummyPng = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x02, 0x00, 0x00, 0x00, 0x02,
        0x08, 0x02, 0x00, 0x00, 0x00, 0xFD.toByte(), 0xD4.toByte(), 0x9A.toByte(), 0x73
    )

    @Test
    fun wordHeaderFooterPageNumbersAndFootnotesRoundTrip() {
        val blocks = listOf(
            WordBlock.Heading(1, listOf(TextRun("Annual Report", bold = true))),
            WordBlock.Paragraph(listOf(TextRun("Body text with note reference.")))
        )
        val extra = WordExtraMeta(
            headerText = "Internal Confidential",
            footerText = "VSE Files Ops",
            showPageNumberInFooter = true,
            footnotes = listOf(
                WordFootnote(1, "Source: FY2026 Audit"),
                WordFootnote(2, "Preliminary numbers")
            )
        )
        val bytes = DocumentSerializer.writeDocx(blocks, extra)
        val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).getOrThrow()
        val parsed = OoxmlParsers.parseDocx(
            DocumentMeta("report.docx", DetectedFormat.DOCX, bytes.size.toLong()),
            zip
        ) as ParsedDocument.WordDoc

        assertEquals("Internal Confidential", parsed.headerText)
        assertEquals("VSE Files Ops", parsed.footerText)
        assertTrue(parsed.showPageNumberInFooter)
        assertEquals(2, parsed.footnotes.size)
        assertEquals("Source: FY2026 Audit", parsed.footnotes[0].text)
        assertEquals("Preliminary numbers", parsed.footnotes[1].text)
    }

    @Test
    fun wordTrackChangesRoundTripPreservesInsertAndDelete() {
        val blocks = listOf(
            WordBlock.Paragraph(
                runs = listOf(
                    TextRun("Hello "),
                    TextRun("old ", changeType = ChangeType.DELETE, changeAuthor = "Alice"),
                    TextRun("new ", changeType = ChangeType.INSERT, changeAuthor = "Bob"),
                    TextRun("world.")
                )
            )
        )
        val bytes = DocumentSerializer.writeDocx(blocks)
        val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).getOrThrow()
        val parsed = OoxmlParsers.parseDocx(
            DocumentMeta("tracked.docx", DetectedFormat.DOCX, bytes.size.toLong()),
            zip
        ) as ParsedDocument.WordDoc

        val para = parsed.blocks.first() as WordBlock.Paragraph
        assertEquals(4, para.runs.size)
        assertEquals(ChangeType.DELETE, para.runs[1].changeType)
        assertEquals("Alice", para.runs[1].changeAuthor)
        assertEquals(ChangeType.INSERT, para.runs[2].changeType)
        assertEquals("Bob", para.runs[2].changeAuthor)
    }

    @Test
    fun wordFloatingImageWrapSquareAndAlignRoundTrip() {
        val blocks = listOf(
            WordBlock.EmbeddedImage(
                name = "chart.png",
                bytes = dummyPng,
                wrapMode = ImageWrapMode.SQUARE,
                align = "right",
                widthPercent = 60f
            )
        )
        val bytes = DocumentSerializer.writeDocx(blocks)
        val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).getOrThrow()
        val xml = zip.entries["word/document.xml"]!!.decodeToString()
        assertTrue(xml.contains("wp:anchor"))
        assertTrue(xml.contains("wp:wrapSquare"))
        assertTrue(xml.contains("<wp:align>right</wp:align>"))

        val parsed = OoxmlParsers.parseDocx(
            DocumentMeta("wrap.docx", DetectedFormat.DOCX, bytes.size.toLong()),
            zip
        ) as ParsedDocument.WordDoc
        val img = parsed.blocks.filterIsInstance<WordBlock.EmbeddedImage>().single()
        assertEquals(ImageWrapMode.SQUARE, img.wrapMode)
        assertEquals("right", img.align)
    }

    @Test
    fun wordRichSpanFormatSplitsOnlySelectedSubstring() {
        val initial = listOf(TextRun("Hello bright world"))
        val updated = applyRichSpanFormat(initial, 6, 12) {
            it.copy(bold = true, colorHex = "B93122")
        }
        assertEquals(3, updated.size)
        assertEquals("Hello ", updated[0].text)
        assertEquals(false, updated[0].bold)
        assertEquals("bright", updated[1].text)
        assertEquals(true, updated[1].bold)
        assertEquals("B93122", updated[1].colorHex)
        assertEquals(" world", updated[2].text)
        assertEquals(false, updated[2].bold)
    }

    @Test
    fun mailMergeParsesQuotedCsvAndGeneratesBatchZipAndSingleDocx() {
        val template = listOf(
            WordBlock.Heading(1, listOf(TextRun("Invoice for {{Name}}"))),
            WordBlock.Paragraph(listOf(TextRun("City: {{City}} — Amount: {{Amount}}")))
        )
        val extra = WordExtraMeta(headerText = "To {{Name}}", footerText = "Thank you")
        val placeholders = WordMailMergeEngine.extractPlaceholders(template, extra.headerText, extra.footerText)
        assertEquals(listOf("Name", "City", "Amount"), placeholders)

        val csv = """
            Name,City,Amount
            "Budi, Santoso",Jakarta,150000
            Siti Aminah,Bandung,225000
        """.trimIndent()
        val ds = WordMailMergeEngine.parseDataSet("clients.csv", csv.toByteArray()).getOrThrow()
        assertEquals(2, ds.rows.size)
        assertEquals("Budi, Santoso", ds.rows[0]["Name"])

        val singleBytes = WordMailMergeEngine.mergeToSingleDocx(template, extra, ds)
        val singleZip = OoxmlParsers.readSafeZip(ByteArrayInputStream(singleBytes)).getOrThrow()
        val singleDoc = OoxmlParsers.parseDocx(
            DocumentMeta("merged.docx", DetectedFormat.DOCX, singleBytes.size.toLong()),
            singleZip
        ) as ParsedDocument.WordDoc
        val joined = singleDoc.blocks.filterIsInstance<WordBlock.Heading>().joinToString(" | ") { h -> h.runs.joinToString("") { it.text } }
        assertTrue(joined.contains("Budi, Santoso"))
        assertTrue(joined.contains("Siti Aminah"))

        val batchZipBytes = WordMailMergeEngine.mergeToBatchDocxZip("invoice.docx", template, extra, ds)
        val entries = ArrayList<String>()
        ZipInputStream(ByteArrayInputStream(batchZipBytes)).use { zis ->
            while (true) {
                val e = zis.nextEntry ?: break
                entries.add(e.name)
                zis.closeEntry()
            }
        }
        assertEquals(2, entries.size)
        assertTrue(entries[0].endsWith(".docx"))
        assertTrue(entries[1].endsWith(".docx"))
    }

    @Test
    fun pdfTargetsIncludeXlsxAndTrashRetentionCalculatesRemainingDays() {
        val targets = com.vse.files.domain.PdfToolsMath.supportedConversionTargets(DetectedFormat.PDF)
        assertTrue(targets.contains(DetectedFormat.XLSX))
        assertTrue(targets.contains(DetectedFormat.DOCX))
        val entry = com.vse.files.data.LibraryEntry(
            id = "t1",
            title = "demo.pdf",
            uriString = "file:///demo.pdf",
            format = DetectedFormat.PDF,
            sizeBytes = 1024L
        )
        val fiveDaysAgo = System.currentTimeMillis() - (5L * 24L * 60L * 60L * 1000L)
        val trash = com.vse.files.data.TrashEntry(entry, fiveDaysAgo)
        assertTrue(trash.daysRemaining() in 24..26)
    }

    @Test
    fun ocrSanitizerAndFontEstimatorAndToolFilterWorkCleanly() {
        val raw = "Café “ﬁle” — Rp\u00A050.000… • ok"
        val clean = com.vse.files.converter.OcrEngine.sanitizeForPdfTextLayer(raw)
        assertTrue(clean.contains("Cafe"))
        assertTrue(clean.contains("\"file\""))
        assertTrue(clean.contains("- Rp 50.000."))
        assertTrue(clean.all { it.code in 32..126 })

        assertEquals(5f, com.vse.files.converter.OcrEngine.estimateFontSizePt(2f), 0.01f)
        assertEquals(48f, com.vse.files.converter.OcrEngine.estimateFontSizePt(100f), 0.01f)
        assertTrue(com.vse.files.converter.OcrEngine.estimateFontSizePt(20f) in 15f..18f)

        assertTrue(com.vse.files.ui.screens.matchesToolFilter("Searchable PDF", "PDF Cari (OCR)", "ocr scan", "OCR"))
        assertTrue(com.vse.files.ui.screens.matchesToolFilter("ID Card Scan", "Scan KTP / ID", "ktp card", "ktp"))
        assertEquals(false, com.vse.files.ui.screens.matchesToolFilter("Merge PDF", "Gabung PDF", "join", "qr"))
    }
}
