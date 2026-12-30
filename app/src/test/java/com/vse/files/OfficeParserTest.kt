package com.vse.files

import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.FileTypeClassifier
import com.vse.files.domain.MiniXmlPull
import com.vse.files.domain.XmlToken
import com.vse.files.parser.DocumentMeta
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.UniversalParsers
import com.vse.files.parser.WordBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OfficeParserTest {

    @Test
    fun miniXmlPullParsesEntitiesAndRejectsDoctype() {
        val xml = """<?xml version="1.0"?>
            <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
            <w:p w:rsidR="001"><w:t>A &amp; B &lt;tag&gt; &#65;</w:t></w:p>"""
        val tokens = MiniXmlPull.parse(xml)
        val text = tokens.filterIsInstance<XmlToken.Text>().joinToString("") { it.content }.trim()
        assertEquals("A & B <tag> A", text)
    }

    @Test
    fun classifiesRenamedOoxmlAndMagicBytes() {
        val docxBytes = FixtureFactory.buildValidDocx()
        val spoofedFormat = FileTypeClassifier.classify(
            fileName = "renamed_file.unknown",
            headerBytes = docxBytes.copyOf(16),
            zipEntryNames = setOf("[Content_Types].xml", "word/document.xml")
        )
        assertEquals(DetectedFormat.DOCX, spoofedFormat)

        val pdfHeader = "%PDF-1.7\n...".toByteArray()
        assertEquals(DetectedFormat.PDF, FileTypeClassifier.classify("masked.dat", pdfHeader))
    }

    @Test
    fun parsesDocxHeadingsListsTablesAndEmbeddedImage() {
        val bytes = FixtureFactory.buildValidDocx()
        val meta = DocumentMeta("sample-proposal.docx", DetectedFormat.DOCX, bytes.size.toLong())
        val doc = UniversalParsers.parseBytes(meta, bytes) as ParsedDocument.WordDoc

        assertTrue(doc.blocks.any { it is WordBlock.Heading && it.level == 1 })
        assertTrue(doc.blocks.any { it is WordBlock.Paragraph && it.isBullet })
        val table = doc.blocks.filterIsInstance<WordBlock.Table>().single()
        assertEquals(2, table.rows.size)
        assertEquals("MiniXmlPull", table.rows[1][1])
        assertTrue(doc.blocks.any { it is WordBlock.EmbeddedImage && it.bytes.isNotEmpty() })
    }

    @Test
    fun parsesXlsxMultiSheetDatesAndFormulas() {
        val bytes = FixtureFactory.buildValidXlsx()
        val meta = DocumentMeta("sample-budget.xlsx", DetectedFormat.XLSX, bytes.size.toLong())
        val doc = UniversalParsers.parseBytes(meta, bytes) as ParsedDocument.SpreadsheetDoc

        assertEquals(2, doc.sheets.size)
        val q4 = doc.sheets[0]
        assertEquals("Q4 Budget", q4.name)
        assertEquals("Hardware", q4.rows[1][0].displayValue)
        assertEquals("2025-01-01", q4.rows[1][1].displayValue)
        assertFalse(q4.rows[1][1].isNumeric)
        assertEquals("1250.5", q4.rows[2][2].displayValue)
        assertTrue(q4.rows[2][2].isNumeric)
        assertEquals("SUM(C2:C2)", q4.rows[2][2].formula)
        assertEquals("TRUE", doc.sheets[1].rows[0][1].displayValue)
    }

    @Test
    fun parsesPptxSlidesAspectRatioImagesAndNotes() {
        val bytes = FixtureFactory.buildValidPptx()
        val meta = DocumentMeta("sample-deck.pptx", DetectedFormat.PPTX, bytes.size.toLong())
        val doc = UniversalParsers.parseBytes(meta, bytes) as ParsedDocument.PresentationDoc

        assertEquals(2, doc.slides.size)
        assertTrue(doc.aspectRatio > 1.7f)
        assertTrue(doc.slides[0].notes.contains("offline scanner performance"))
        val pic = doc.slides[1].elements.filterIsInstance<com.vse.files.parser.SlideElement.Picture>().single()
        assertTrue("Expected Slide 2 picture x=${pic.normX} > 0.35", pic.normX > 0.35f)
        assertTrue("Expected Slide 2 picture y=${pic.normY} > 0.22", pic.normY > 0.22f)
    }

    @Test
    fun parsesQuotedCsvAndRtfCleanly() {
        val csv = "Name,Note,Total\n\"Alpha, Inc.\",\"Quoted \"\"ok\"\"\",120.50\n"
        val csvMeta = DocumentMeta("test.csv", DetectedFormat.CSV, csv.length.toLong())
        val sheetDoc = UniversalParsers.parseBytes(csvMeta, csv.toByteArray()) as ParsedDocument.SpreadsheetDoc
        assertEquals("Alpha, Inc.", sheetDoc.sheets[0].rows[1][0].displayValue)
        assertEquals("Quoted \"ok\"", sheetDoc.sheets[0].rows[1][1].displayValue)

        val rtf = "{\\rtf1\\ansi{\\fonttbl{\\f0 Arial;}}Hello \\par World \\u233?}"
        val rtfMeta = DocumentMeta("memo.rtf", DetectedFormat.RTF, rtf.length.toLong())
        val wordDoc = UniversalParsers.parseBytes(rtfMeta, rtf.toByteArray()) as ParsedDocument.WordDoc
        assertEquals(2, wordDoc.blocks.size)
    }

    @Test
    fun corruptDocxAndEmptyFileReturnControlledErrorDocAndHexFallback() {
        val corrupt = "NOT_A_ZIP".toByteArray()
        val corruptMeta = DocumentMeta("bad.docx", DetectedFormat.DOCX, corrupt.size.toLong())
        val res = UniversalParsers.parseBytes(corruptMeta, corrupt)
        assertTrue(res is ParsedDocument.ErrorDoc)
        assertTrue((res as ParsedDocument.ErrorDoc).fallbackHex != null)

        val emptyMeta = DocumentMeta("empty.xlsx", DetectedFormat.XLSX, 0L)
        val emptyRes = UniversalParsers.parseBytes(emptyMeta, ByteArray(0))
        assertTrue(emptyRes is ParsedDocument.ErrorDoc)
    }

    @Test
    fun zipTraversalEntryIsRejectedCleanly() {
        val badZip = FixtureFactory.buildZipWithTraversal()
        val meta = DocumentMeta("attack.zip", DetectedFormat.ZIP_ARCHIVE, badZip.size.toLong())
        val doc = UniversalParsers.parseBytes(meta, badZip) as ParsedDocument.ArchiveDoc
        assertFalse(doc.entries.any { it.path.contains("..") })
        assertTrue(doc.warning?.contains("Unsafe") == true)
    }

    @Test
    fun binaryFallbackIdentifiesMagicAndHexRows() {
        val blob = FixtureFactory.buildBinaryBlob()
        val meta = DocumentMeta("dump.bin", DetectedFormat.BINARY_UNKNOWN, blob.size.toLong())
        val doc = UniversalParsers.parseBytes(meta, blob) as ParsedDocument.BinaryFallbackDoc
        assertTrue(doc.magicDescription.contains("SQLite 3"))
        assertTrue(doc.readableStrings.any { it.contains("VSE_FILES_BINARY_MARKER") })
        assertTrue(doc.hexRows.isNotEmpty())
    }

    @Test
    fun parsesLegacyOle2DocXlsAndPptStreams() {
        val docBytes = FixtureFactory.buildLegacyDoc()
        val docRes = UniversalParsers.parseBytes(
            DocumentMeta("legacy.doc", DetectedFormat.DOC_LEGACY, docBytes.size.toLong()),
            docBytes
        ) as ParsedDocument.WordDoc
        assertTrue(docRes.blocks.isNotEmpty())

        val xlsBytes = FixtureFactory.buildLegacyXls()
        val xlsRes = UniversalParsers.parseBytes(
            DocumentMeta("legacy.xls", DetectedFormat.XLS_LEGACY, xlsBytes.size.toLong()),
            xlsBytes
        ) as ParsedDocument.SpreadsheetDoc
        assertEquals("Sales", xlsRes.sheets.first().name)
        assertEquals("Item", xlsRes.sheets.first().rows[0][0].displayValue)
        assertEquals("42.5", xlsRes.sheets.first().rows[1][0].displayValue)

        val pptBytes = FixtureFactory.buildLegacyPpt()
        val pptRes = UniversalParsers.parseBytes(
            DocumentMeta("legacy.ppt", DetectedFormat.PPT_LEGACY, pptBytes.size.toLong()),
            pptBytes
        ) as ParsedDocument.PresentationDoc
        assertEquals(1, pptRes.slides.size)
        assertTrue(pptRes.slides[0].elements.isNotEmpty())
    }

    @Test
    fun formatsPercentWithoutDoubleSuffixAndDistinguishesOrderedDocxLists() {
        assertEquals("25.5%", com.vse.files.parser.SpreadsheetEngine.formatNumericCell("0.255", 0, "0.0%"))
        assertEquals("50%", com.vse.files.parser.SpreadsheetEngine.formatNumericCell("0.5", 0, "0%"))

        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            fun add(name: String, xml: String) {
                zos.putNextEntry(java.util.zip.ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            add("[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>")
            add(
                "word/numbering.xml",
                """<w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                    <w:abstractNum w:abstractNumId="0"><w:lvl w:ilvl="0"><w:numFmt w:val="bullet"/></w:lvl></w:abstractNum>
                    <w:abstractNum w:abstractNumId="1"><w:lvl w:ilvl="0"><w:numFmt w:val="decimal"/></w:lvl></w:abstractNum>
                    <w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num>
                    <w:num w:numId="2"><w:abstractNumId w:val="1"/></w:num>
                </w:numbering>"""
            )
            add(
                "word/document.xml",
                """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                    <w:body>
                        <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr><w:r><w:t>Bullet item</w:t></w:r></w:p>
                        <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="2"/></w:numPr></w:pPr><w:r><w:t>Step one</w:t></w:r></w:p>
                        <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="2"/></w:numPr></w:pPr><w:r><w:t>Step two</w:t></w:r></w:p>
                    </w:body>
                </w:document>"""
            )
        }
        val bytes = baos.toByteArray()
        val doc = UniversalParsers.parseBytes(
            DocumentMeta("lists.docx", DetectedFormat.DOCX, bytes.size.toLong()),
            bytes
        ) as ParsedDocument.WordDoc
        val paragraphs = doc.blocks.filterIsInstance<WordBlock.Paragraph>()
        assertEquals(3, paragraphs.size)
        assertTrue(paragraphs[0].isBullet)
        assertEquals(null, paragraphs[0].listIndex)
        assertFalse(paragraphs[1].isBullet)
        assertEquals(1, paragraphs[1].listIndex)
        assertFalse(paragraphs[2].isBullet)
        assertEquals(2, paragraphs[2].listIndex)
    }

    @Test
    fun parsesPptxAutoNumberedListsSequentially() {
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            fun add(name: String, xml: String) {
                zos.putNextEntry(java.util.zip.ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            add("[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>")
            add(
                "ppt/presentation.xml",
                """<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                    <p:sldIdLst><p:sldId id="256" r:id="rId1"/></p:sldIdLst>
                </p:presentation>"""
            )
            add(
                "ppt/_rels/presentation.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide1.xml"/>
                </Relationships>"""
            )
            add(
                "ppt/slides/slide1.xml",
                """<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                    <p:cSld><p:spTree><p:sp><p:txBody>
                        <a:p><a:pPr><a:buAutoNum type="arabicPeriod"/></a:pPr><a:r><a:t>Capture page</a:t></a:r></a:p>
                        <a:p><a:pPr><a:buAutoNum type="arabicPeriod"/></a:pPr><a:r><a:t>Export PDF</a:t></a:r></a:p>
                    </p:txBody></p:sp></p:spTree></p:cSld>
                </p:sld>"""
            )
        }
        val bytes = baos.toByteArray()
        val doc = UniversalParsers.parseBytes(
            DocumentMeta("numbered.pptx", DetectedFormat.PPTX, bytes.size.toLong()),
            bytes
        ) as ParsedDocument.PresentationDoc
        val shape = doc.slides.single().elements.single() as com.vse.files.parser.SlideElement.TextShape
        assertEquals(2, shape.paragraphs.size)
        assertFalse(shape.paragraphs[0].isBullet)
        assertEquals(1, shape.paragraphs[0].listIndex)
        assertFalse(shape.paragraphs[1].isBullet)
        assertEquals(2, shape.paragraphs[1].listIndex)
    }

    @Test
    fun extractsReadableStringsWithoutRandomByteGarbage() {
        val blob = FixtureFactory.buildBinaryBlob()
        val parsed = UniversalParsers.parseBytes(
            DocumentMeta("data.bin", DetectedFormat.BINARY_UNKNOWN, blob.size.toLong()),
            blob
        ) as ParsedDocument.BinaryFallbackDoc
        assertTrue(parsed.readableStrings.any { it.contains("SQLite format 3") })
        assertTrue(parsed.readableStrings.any { it.contains("VSE_FILES_BINARY_MARKER") })
        assertFalse(parsed.readableStrings.any { it.any { ch -> ch == '?' || ch == '@' || ch == '^' } })
    }

    @Test
    fun parsesLargeStreamingXlsxAndDesktopWordDrawingDialects() {
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            fun add(n: String, s: String) {
                zos.putNextEntry(java.util.zip.ZipEntry(n))
                zos.write(s.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            add("[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>")
            add("xl/workbook.xml", "<workbook><sheets><sheet name=\"BigLedger\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>")
            add("xl/_rels/workbook.xml.rels", "<Relationships><Relationship Id=\"rId1\" Target=\"worksheets/sheet1.xml\"/></Relationships>")
            add("xl/sharedStrings.xml", "<sst><si><r><t>Rich Header</t></r></si></sst>")
            val rowsXml = buildString {
                append("<worksheet><sheetData>")
                append("<row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c><c r=\"B1\" t=\"inlineStr\"><is><t>Subtotal</t></is></c></row>")
                for (r in 2..160) {
                    append("<row r=\"$r\"><c r=\"A$r\"><v>$r</v></c><c r=\"B$r\"><f>A$r*2</f><v>${r * 2}</v></c></row>")
                }
                append("</sheetData></worksheet>")
            }
            add("xl/worksheets/sheet1.xml", rowsXml)
        }
        val bytes = baos.toByteArray()
        val parsed = UniversalParsers.parseBytes(
            DocumentMeta("desktop-stream.xlsx", DetectedFormat.XLSX, bytes.size.toLong()),
            bytes
        ) as ParsedDocument.SpreadsheetDoc
        assertEquals(160, parsed.sheets[0].rows.size)
        assertEquals("Rich Header", parsed.sheets[0].rows[0][0].displayValue)
        assertEquals("Subtotal", parsed.sheets[0].rows[0][1].displayValue)
        assertEquals("320", parsed.sheets[0].rows[159][1].displayValue)
        assertEquals("A160*2", parsed.sheets[0].rows[159][1].formula)
    }

    @Test
    fun generatesAllDocumentFixturesWithValidHeaders() {
        val outDirProp = System.getProperty("vse.exportFixturesDir")
        val targetDir = if (!outDirProp.isNullOrBlank()) {
            File(outDirProp)
        } else {
            java.nio.file.Files.createTempDirectory("vse-fixtures-test").toFile()
        }
        try {
            FixtureFactory.writeAllFixturesTo(targetDir)
            val generated = targetDir.listFiles()?.associateBy { it.name }.orEmpty()
            assertTrue(generated.containsKey("sample-report.pdf"))
            assertTrue(generated.containsKey("sample-proposal.docx"))
            assertTrue(generated.containsKey("sample-budget.xlsx"))
            assertTrue(generated.containsKey("sample-deck.pptx"))
            assertTrue(generated.containsKey("sample-bundle.zip"))
            assertTrue(generated["sample-report.pdf"]!!.readBytes().decodeToString(0, 4).startsWith("%PDF"))
            assertEquals(0, generated["planted-empty.pdf"]!!.length())
        } finally {
            if (outDirProp.isNullOrBlank()) {
                targetDir.deleteRecursively()
            }
        }
    }

    @Test
    fun parsesPptxLayoutInheritanceGroupTransformsTablesAndCleansNotesToken() {
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            fun add(n: String, s: String) {
                zos.putNextEntry(java.util.zip.ZipEntry(n))
                zos.write(s.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            add("[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>")
            add(
                "ppt/presentation.xml",
                """<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                    <p:sldSz cx="12192000" cy="6858000"/>
                    <p:sldIdLst><p:sldId id="256" r:id="rId1"/></p:sldIdLst>
                </p:presentation>"""
            )
            add(
                "ppt/_rels/presentation.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    <Relationship Id="rId1" Target="slides/slide1.xml"/>
                </Relationships>"""
            )
            add(
                "ppt/theme/theme1.xml",
                """<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><a:themeElements><a:clrScheme name="VSE">
                    <a:dk1><a:srgbClr val="112233"/></a:dk1><a:lt1><a:srgbClr val="FFFFFF"/></a:lt1>
                    <a:accent1><a:srgbClr val="B93122"/></a:accent1>
                </a:clrScheme></a:themeElements></a:theme>"""
            )
            add(
                "ppt/slideMasters/slideMaster1.xml",
                """<p:sldMaster xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                    <p:cSld>
                        <p:bg><p:bgPr><a:solidFill><a:srgbClr val="1E293B"/></a:solidFill></p:bgPr></p:bg>
                        <p:spTree><p:sp><p:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="12192000" cy="300000"/></a:xfrm><a:solidFill><a:schemeClr val="accent1"/></a:solidFill></p:spPr></p:sp></p:spTree>
                    </p:cSld>
                </p:sldMaster>"""
            )
            add(
                "ppt/slideLayouts/_rels/slideLayout1.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    <Relationship Id="rMaster" Target="../slideMasters/slideMaster1.xml"/>
                </Relationships>"""
            )
            add(
                "ppt/slideLayouts/slideLayout1.xml",
                """<p:sldLayout xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                    <p:cSld><p:spTree>
                        <p:sp>
                            <p:nvSpPr><p:nvPr><p:ph type="ctrTitle"/></p:nvPr></p:nvSpPr>
                            <p:spPr><a:xfrm><a:off x="1219200" y="2057400"/><a:ext cx="9753600" cy="1371600"/></a:xfrm></p:spPr>
                        </p:sp>
                    </p:spTree></p:cSld>
                </p:sldLayout>"""
            )
            add(
                "ppt/slides/_rels/slide1.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    <Relationship Id="rLayout" Target="../slideLayouts/slideLayout1.xml"/>
                    <Relationship Id="rNotes" Target="../notesSlides/notesSlide1.xml"/>
                </Relationships>"""
            )
            add(
                "ppt/notesSlides/notesSlide1.xml",
                """<p:notes xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                    <p:cSld><p:spTree><p:sp><p:txBody>
                        <a:p><a:r><a:t>Catatan penting pembicara</a:t></a:r></a:p>
                        <a:p><a:r><a:t>&lt;#&gt;</a:t></a:r></a:p>
                    </p:txBody></p:sp></p:spTree></p:cSld>
                </p:notes>"""
            )
            add(
                "ppt/slides/slide1.xml",
                """<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                    <p:cSld><p:spTree>
                        <p:sp>
                            <p:nvSpPr><p:nvPr><p:ph type="ctrTitle"/></p:nvPr></p:nvSpPr>
                            <p:txBody><a:p><a:r><a:rPr sz="3200"/><a:t>MODUL 4</a:t></a:r></a:p></p:txBody>
                        </p:sp>
                        <p:grpSp>
                            <p:grpSpPr><a:xfrm><a:off x="6096000" y="3429000"/><a:ext cx="4000000" cy="2000000"/><a:chOff x="0" y="0"/><a:chExt cx="2000" cy="1000"/></a:xfrm></p:grpSpPr>
                            <p:sp>
                                <p:spPr><a:xfrm><a:off x="1000" y="500"/><a:ext cx="800" cy="400"/></a:xfrm><a:solidFill><a:srgbClr val="B93122"/></a:solidFill><a:effectLst><a:outerShdw><a:srgbClr val="000000"/></a:outerShdw></a:effectLst></p:spPr>
                                <p:txBody><a:p><a:r><a:rPr sz="1400"/><a:t>Badge</a:t></a:r></a:p></p:txBody>
                            </p:sp>
                        </p:grpSp>
                        <p:graphicFrame>
                            <p:xfrm><a:off x="1219200" y="4000000"/><a:ext cx="4000000" cy="1500000"/></p:xfrm>
                            <a:graphic><a:graphicData><a:tbl>
                                <a:tr><a:tc><a:txBody><a:p><a:r><a:t>Tahap</a:t></a:r></a:p></a:txBody></a:tc><a:tc><a:txBody><a:p><a:r><a:t>Status</a:t></a:r></a:p></a:txBody></a:tc></a:tr>
                                <a:tr><a:tc><a:txBody><a:p><a:r><a:t>Riset</a:t></a:r></a:p></a:txBody></a:tc><a:tc><a:txBody><a:p><a:r><a:t>Selesai</a:t></a:r></a:p></a:txBody></a:tc></a:tr>
                            </a:tbl></a:graphicData></a:graphic>
                        </p:graphicFrame>
                    </p:spTree></p:cSld>
                </p:sld>"""
            )
        }
        val bytes = baos.toByteArray()
        val doc = UniversalParsers.parseBytes(
            DocumentMeta("modul4.pptx", DetectedFormat.PPTX, bytes.size.toLong()),
            bytes
        ) as ParsedDocument.PresentationDoc

        assertEquals(960f, doc.slideWidthPt, 1f)
        assertEquals(540f, doc.slideHeightPt, 1f)
        val slide = doc.slides.single()
        // Inherited background from slideMaster
        assertEquals("1E293B", slide.backgroundHex)
        // Notes cleaned of literal <#> token
        assertTrue(slide.notes.contains("Catatan penting pembicara"))
        assertFalse(slide.notes.contains("<#>"))
        // Inherited decorative accent bar from master
        assertTrue(slide.elements.any { it is com.vse.files.parser.SlideElement.TextShape && it.fillColorHex == "B93122" && it.normY < 0.01f })
        // Placeholder bounds inherited from slideLayout (x=0.10, y=0.30 instead of collapsed 0.08/0.12)
        val titleShape = slide.elements.filterIsInstance<com.vse.files.parser.SlideElement.TextShape>().first { it.isTitle }
        assertEquals(0.10f, titleShape.normX, 0.01f)
        assertEquals(0.30f, titleShape.normY, 0.01f)
        // Grouped badge mapped through grpSp transform AND fill NOT overwritten by outerShdw black
        val badge = slide.elements.filterIsInstance<com.vse.files.parser.SlideElement.TextShape>().first {
            it.paragraphs.any { p -> p.runs.any { r -> r.text == "Badge" } }
        }
        assertEquals("B93122", badge.fillColorHex)
        assertTrue("Expected badge x=${badge.normX} > 0.60", badge.normX > 0.60f)
        assertTrue("Expected badge y=${badge.normY} > 0.60", badge.normY > 0.60f)
        // Embedded table parsed cleanly
        val tbl = slide.elements.filterIsInstance<com.vse.files.parser.SlideElement.Table>().single()
        assertEquals(2, tbl.rows.size)
        assertEquals("Selesai", tbl.rows[1][1])
    }

    @Test
    fun extractsPerPageTextFromMultiPagePdfForSearch() {
        val pdfStr = buildString {
            append("%PDF-1.4\n")
            append("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
            append("2 0 obj\n<< /Type /Pages /Kids [3 0 R 5 0 R] /Count 2 >>\nendobj\n")
            append("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >>\nendobj\n")
            val c1 = "BT /F1 12 Tf 50 750 Td (Halaman Pertama Kopi Suka Maju) Tj ET\n"
            append("4 0 obj\n<< /Length ${c1.length} >>\nstream\n${c1}endstream\nendobj\n")
            append("5 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 6 0 R >>\nendobj\n")
            val c2 = "BT /F1 12 Tf 50 750 Td (Halaman Kedua Glosarium KDKMP) Tj ET\n"
            append("6 0 obj\n<< /Length ${c2.length} >>\nstream\n${c2}endstream\nendobj\n")
            append("trailer\n<< /Root 1 0 R >>\n%%EOF\n")
        }
        val pages = com.vse.files.parser.PdfTextExtractor.extractPagesText(pdfStr.toByteArray(Charsets.ISO_8859_1))
        assertEquals(2, pages.size)
        assertTrue(pages[0].contains("Kopi Suka Maju"))
        assertFalse(pages[0].contains("Glosarium"))
        assertTrue(pages[1].contains("Glosarium KDKMP"))
    }
}
