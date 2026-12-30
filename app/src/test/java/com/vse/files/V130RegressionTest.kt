package com.vse.files

import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.OcrTextRules
import com.vse.files.domain.PdfPageCoordMath
import com.vse.files.domain.TrashRetentionRules
import com.vse.files.parser.DocumentMeta
import com.vse.files.parser.OoxmlParsers
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.SlideElement
import com.vse.files.parser.TextRun
import com.vse.files.parser.WordBlock
import com.vse.files.parser.WordMailMergeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class V130RegressionTest {

    private fun zipOf(entries: Map<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (k, v) ->
                zos.putNextEntry(ZipEntry(k))
                zos.write(v.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    @Test
    fun pptxSelfClosingNoFillDoesNotDropTextRunColors() {
        val bytes = zipOf(
            mapOf(
                "ppt/presentation.xml" to """<?xml version="1.0" encoding="UTF-8"?>
                    <p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                        xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <p:sldSz cx="12192000" cy="6858000"/>
                      <p:sldIdLst><p:sldId id="256" r:id="rId1"/></p:sldIdLst>
                    </p:presentation>""",
                "ppt/_rels/presentation.xml.rels" to """<?xml version="1.0" encoding="UTF-8"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="slide" Target="slides/slide1.xml"/>
                    </Relationships>""",
                "ppt/slides/slide1.xml" to """<?xml version="1.0" encoding="UTF-8"?>
                    <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                        xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                      <p:cSld><p:spTree><p:sp>
                        <p:spPr>
                          <a:xfrm><a:off x="914400" y="914400"/><a:ext cx="6000000" cy="1200000"/></a:xfrm>
                          <a:noFill/>
                          <a:ln><a:noFill/></a:ln>
                        </p:spPr>
                        <p:txBody><a:bodyPr/><a:lstStyle/><a:p>
                          <a:r><a:rPr sz="2400"><a:solidFill><a:srgbClr val="B83222"/></a:solidFill></a:rPr><a:t>Colored Title</a:t></a:r>
                        </a:p></p:txBody>
                      </p:sp></p:spTree></p:cSld>
                    </p:sld>"""
            )
        )
        val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).getOrThrow()
        val doc = OoxmlParsers.parsePptx(DocumentMeta("t.pptx", DetectedFormat.PPTX, bytes.size.toLong()), zip)
            as ParsedDocument.PresentationDoc
        val shape = doc.slides.single().elements.single() as SlideElement.TextShape
        assertEquals("B83222", shape.paragraphs.single().runs.single().colorHex)
    }

    @Test
    fun pptxRespectsSldIdRidOrderOverFilenameOrder() {
        val bytes = zipOf(
            mapOf(
                "ppt/presentation.xml" to """<?xml version="1.0" encoding="UTF-8"?>
                    <p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                        xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <p:sldSz cx="12192000" cy="6858000"/>
                      <p:sldIdLst>
                        <p:sldId id="256" r:id="rId2"/>
                        <p:sldId id="257" r:id="rId1"/>
                      </p:sldIdLst>
                    </p:presentation>""",
                "ppt/_rels/presentation.xml.rels" to """<?xml version="1.0" encoding="UTF-8"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="slide" Target="slides/slide1.xml"/>
                      <Relationship Id="rId2" Type="slide" Target="slides/slide2.xml"/>
                    </Relationships>""",
                "ppt/slides/slide1.xml" to """<p:sld xmlns:p="p" xmlns:a="a"><p:cSld><p:spTree><p:sp><p:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="1000000" cy="500000"/></a:xfrm></p:spPr><p:txBody><a:p><a:r><a:t>SECOND</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld></p:sld>""",
                "ppt/slides/slide2.xml" to """<p:sld xmlns:p="p" xmlns:a="a"><p:cSld><p:spTree><p:sp><p:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="1000000" cy="500000"/></a:xfrm></p:spPr><p:txBody><a:p><a:r><a:t>FIRST</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld></p:sld>"""
            )
        )
        val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).getOrThrow()
        val doc = OoxmlParsers.parsePptx(DocumentMeta("order.pptx", DetectedFormat.PPTX, bytes.size.toLong()), zip)
            as ParsedDocument.PresentationDoc
        val firstText = (doc.slides[0].elements.single() as SlideElement.TextShape).paragraphs.single().runs.single().text
        val secondText = (doc.slides[1].elements.single() as SlideElement.TextShape).paragraphs.single().runs.single().text
        assertEquals("FIRST", firstText)
        assertEquals("SECOND", secondText)
    }

    @Test
    fun ocrPlanPreservesPagesBeyondLimitAndSanitizesSymbols() {
        val plan = OcrTextRules.computeOcrPlan(60)
        assertEquals(40, plan.ocrPages)
        assertEquals(20, plan.passthroughPages)
        assertEquals("Total EUR 100 (c) 25 deg", OcrTextRules.sanitizeForPdfTextLayer("Total € 100 © 25°"))
        assertEquals(5f, OcrTextRules.estimateFontSizePt(1f), 0.01f)
    }

    @Test
    fun trashRetentionRoundsUpAndResolvesRestoreCollisions() {
        val t0 = 1_700_000_000_000L
        assertEquals(30, TrashRetentionRules.daysRemaining(t0, t0 + 1000L))
        assertEquals(0, TrashRetentionRules.daysRemaining(t0, t0 + TrashRetentionRules.RETENTION_MS))
        assertFalse(TrashRetentionRules.isExpired(t0, t0 + TrashRetentionRules.RETENTION_MS))
        assertTrue(TrashRetentionRules.isExpired(t0, t0 + TrashRetentionRules.RETENTION_MS + 1L))
        val unique = TrashRetentionRules.resolveRestoreFileName("id1", "id1_scan.pdf", setOf("scan.pdf"))
        assertEquals("scan_restored_2.pdf", unique)
    }

    @Test
    fun pdfPageCoordMathMapsRotatedPagesAccurately() {
        val p90 = PdfPageCoordMath.mapVisualPointToUnrotated(0f, 0f, 90)
        assertEquals(0f, p90.first, 0.001f)
        assertEquals(0f, p90.second, 0.001f)
        val p180 = PdfPageCoordMath.mapVisualPointToUnrotated(0f, 0f, 180)
        assertEquals(1f, p180.first, 0.001f)
        assertEquals(0f, p180.second, 0.001f)
        val crop90 = PdfPageCoordMath.mapVisualCropFractionsToPage(0.1f, 0.2f, 0.05f, 0.15f, 90)
        assertEquals(0.2f, crop90.left, 0.001f)
        assertEquals(0.1f, crop90.bottom, 0.001f)
        assertEquals(0.15f, crop90.right, 0.001f)
        assertEquals(0.05f, crop90.top, 0.001f)
    }

    @Test
    fun mailMergeReplacesSplitRunsAndSemicolonCsvAndDuplicateHeaders() {
        val runs = listOf(
            TextRun("Dear ", bold = false),
            TextRun("{{", bold = true),
            TextRun("Name", bold = true),
            TextRun("}}", bold = true),
            TextRun("!", bold = false)
        )
        val merged = WordMailMergeEngine.replaceAcrossRuns(runs, mapOf("name" to "Budi"))
        assertEquals("Dear Budi!", merged.joinToString("") { it.text })

        val csv = "Name;Name;City\nSiti;Extra;Malang\n".toByteArray(Charsets.UTF_8)
        val ds = WordMailMergeEngine.parseDataSet("list.csv", csv).getOrThrow()
        assertEquals(listOf("Name", "Name_2", "City"), ds.headers)
        assertEquals("Malang", ds.rows.single()["City"])

        val blocks = listOf(WordBlock.Paragraph(runs))
        val out = WordMailMergeEngine.applyRowToBlocks(blocks, mapOf("name" to "Budi"))
        assertEquals("Dear Budi!", (out.single() as WordBlock.Paragraph).runs.joinToString("") { it.text })
    }
}
