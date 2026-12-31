package com.vse.files

import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.DeviceDocFilterRules
import com.vse.files.domain.MergedDocKey
import com.vse.files.domain.NormTextRect
import com.vse.files.domain.TextSnapRules
import com.vse.files.parser.DocumentMeta
import com.vse.files.parser.OoxmlParsers
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.SlideElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class V140RegressionTest {

    @Test
    fun textSnapRulesSnapClampNudgeResizeAndCenter() {
        val centered = TextSnapRules.applySnap(NormTextRect(0.305f, 0.46f, 0.40f, 0.08f))
        assertTrue(centered.snappedCenterX)
        assertTrue(centered.snappedCenterY)
        assertEquals(0.30f, centered.rect.x, 0.001f)
        assertEquals(0.46f, centered.rect.y, 0.001f)

        val marginLeft = TextSnapRules.applySnap(NormTextRect(0.068f, 0.10f, 0.25f, 0.08f))
        assertTrue(marginLeft.snappedLeftMargin)
        assertEquals(TextSnapRules.MARGIN_LEFT, marginLeft.rect.x, 0.001f)

        val noSnap = TextSnapRules.applySnap(NormTextRect(0.305f, 0.46f, 0.40f, 0.08f), snapEnabled = false)
        assertFalse(noSnap.snappedCenterX)
        assertEquals(0.305f, noSnap.rect.x, 0.001f)

        val nudged = TextSnapRules.nudge(NormTextRect(0.91f, 0.96f, 0.10f, 0.05f), 0.1f, 0.1f)
        assertEquals(0.90f, nudged.x, 0.001f)
        assertEquals(0.95f, nudged.y, 0.001f)

        val resized = TextSnapRules.resize(NormTextRect(0.80f, 0.85f, 0.15f, 0.10f), 0.50f, 0.50f)
        assertEquals(0.20f, resized.w, 0.001f)
        assertEquals(0.15f, resized.h, 0.001f)

        val hCentered = TextSnapRules.centerHorizontally(NormTextRect(0.10f, 0.20f, 0.30f, 0.08f))
        assertEquals(0.35f, hCentered.x, 0.001f)
    }

    @Test
    fun deviceDocFilterRulesAcceptsDocsRejectsJunkAndDeduplicates() {
        assertTrue(DeviceDocFilterRules.isSupportedDocumentName("Laporan.PDF"))
        assertTrue(DeviceDocFilterRules.isSupportedDocumentName("data.xlsx"))
        assertTrue(DeviceDocFilterRules.isSupportedDocumentName("deck.pptx"))
        assertTrue(DeviceDocFilterRules.isSupportedDocumentName("notes.md"))
        assertFalse(DeviceDocFilterRules.isSupportedDocumentName(".hidden.pdf"))
        assertFalse(DeviceDocFilterRules.isSupportedDocumentName("photo.jpg"))
        assertFalse(DeviceDocFilterRules.isSupportedDocumentName("README"))
        assertFalse(DeviceDocFilterRules.isSupportedDocumentName("archive.zip"))

        val vault = listOf(
            MergedDocKey("v1", "Proposal.pdf", "file:///vault/p1.pdf", 2048L, 100L),
            MergedDocKey("v2", "Sheet.xlsx", "content://media/2", 512L, 300L)
        )
        val device = listOf(
            MergedDocKey("d1", "proposal.pdf", "content://media/99", 2048L, 500L), // dup by title+size
            MergedDocKey("d2", "Sheet.xlsx", "content://media/2", 999L, 600L),    // dup by URI
            MergedDocKey("d3", "Deck.pptx", "content://media/3", 4096L, 400L),    // keep
            MergedDocKey("d4", "pic.png", "content://media/4", 1024L, 900L)       // unsupported
        )
        assertEquals(listOf("d3", "v2", "v1"), DeviceDocFilterRules.mergeAndDedupeIds(vault, device))
    }

    @Test
    fun pptxTableParsesGridColWidthsAndCellFillsIgnoringBorderColors() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { z ->
            fun put(name: String, body: String) {
                z.putNextEntry(ZipEntry(name))
                z.write(body.toByteArray(Charsets.UTF_8))
                z.closeEntry()
            }
            put(
                "ppt/presentation.xml",
                """<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><p:sldSz cx="9144000" cy="5143500"/><p:sldIdLst><p:sldId id="256" r:id="rId1"/></p:sldIdLst></p:presentation>"""
            )
            put(
                "ppt/_rels/presentation.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide1.xml"/></Relationships>"""
            )
            put(
                "ppt/slides/slide1.xml",
                """<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><p:cSld><p:spTree><p:graphicFrame><p:xfrm><a:off x="500000" y="1000000"/><a:ext cx="8000000" cy="2000000"/></p:xfrm><a:graphic><a:graphicData><a:tbl><a:tblGrid><a:gridCol w="2000000"/><a:gridCol w="6000000"/></a:tblGrid><a:tr><a:tc><a:txBody><a:p><a:r><a:t>K</a:t></a:r></a:p></a:txBody><a:tcPr><a:lnL><a:solidFill><a:srgbClr val="FF0000"/></a:solidFill></a:lnL><a:solidFill><a:srgbClr val="1E293B"/></a:solidFill></a:tcPr></a:tc><a:tc><a:txBody><a:p><a:r><a:t>Val</a:t></a:r></a:p></a:txBody><a:tcPr><a:solidFill><a:srgbClr val="0F766E"/></a:solidFill></a:tcPr></a:tc></a:tr></a:tbl></a:graphicData></a:graphic></p:graphicFrame></p:spTree></p:cSld></p:sld>"""
            )
        }
        val bytes = baos.toByteArray()
        val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).getOrThrow()
        val doc = OoxmlParsers.parsePptx(DocumentMeta("tbl.pptx", DetectedFormat.PPTX, bytes.size.toLong()), zip) as ParsedDocument.PresentationDoc
        val tbl = doc.slides[0].elements.filterIsInstance<SlideElement.Table>().single()
        assertEquals(0.25f, tbl.colWidths[0], 0.01f)
        assertEquals(0.75f, tbl.colWidths[1], 0.01f)
        assertEquals("1E293B", tbl.cellFills[0][0])
        assertEquals("0F766E", tbl.cellFills[0][1])
    }

    @Test
    fun pptxTableRow0TextColorDoesNotLeakIntoHeaderFill() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { z ->
            fun put(name: String, body: String) {
                z.putNextEntry(ZipEntry(name))
                z.write(body.toByteArray(Charsets.UTF_8))
                z.closeEntry()
            }
            put(
                "ppt/presentation.xml",
                """<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><p:sldSz cx="9144000" cy="5143500"/><p:sldIdLst><p:sldId id="256" r:id="rId1"/></p:sldIdLst></p:presentation>"""
            )
            put(
                "ppt/_rels/presentation.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide1.xml"/></Relationships>"""
            )
            put(
                "ppt/slides/slide1.xml",
                """<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><p:cSld><p:spTree><p:graphicFrame><p:xfrm><a:off x="500000" y="1000000"/><a:ext cx="8000000" cy="2000000"/></p:xfrm><a:graphic><a:graphicData><a:tbl><a:tblGrid><a:gridCol w="0"/><a:gridCol w="4000000"/></a:tblGrid><a:tr><a:tc><a:txBody><a:p><a:r><a:rPr><a:solidFill><a:srgbClr val="FF0000"/></a:solidFill></a:rPr><a:t>Hdr</a:t></a:r></a:p></a:txBody><a:tcPr><a:lnTlToBr><a:solidFill><a:srgbClr val="00FF00"/></a:solidFill></a:lnTlToBr></a:tcPr></a:tc><a:tc><a:txBody><a:p><a:r><a:t>Col2</a:t></a:r></a:p></a:txBody></a:tc></a:tr></a:tbl></a:graphicData></a:graphic></p:graphicFrame></p:spTree></p:cSld></p:sld>"""
            )
        }
        val bytes = baos.toByteArray()
        val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).getOrThrow()
        val doc = OoxmlParsers.parsePptx(DocumentMeta("tbl2.pptx", DetectedFormat.PPTX, bytes.size.toLong()), zip) as ParsedDocument.PresentationDoc
        val tbl = doc.slides[0].elements.filterIsInstance<SlideElement.Table>().single()
        assertEquals(2, tbl.colWidths.size)
        assertEquals(null, tbl.headerFillHex)
        assertEquals(null, tbl.cellFills[0][0])
    }
}
