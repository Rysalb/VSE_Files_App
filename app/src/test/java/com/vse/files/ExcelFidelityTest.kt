package com.vse.files

import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.SpreadsheetViewportMath
import com.vse.files.domain.XlsxColorRules
import com.vse.files.parser.CellBorderKind
import com.vse.files.parser.DocumentMeta
import com.vse.files.parser.OoxmlParsers
import com.vse.files.parser.ParsedDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExcelFidelityTest {

    @Test
    fun xlsxColorRulesResolveRgbThemeIndexedTintAndDarkAdaptation() {
        assertEquals("FFD966", XlsxColorRules.resolveColor(rgb = "FFFFD966"))
        assertNull(XlsxColorRules.resolveColor(rgb = "00000000"))
        assertEquals("000000", XlsxColorRules.resolveColor(rgb = "FF000000"))
        assertEquals("1F497D", XlsxColorRules.resolveColor(themeIndex = 3, themeColors = mapOf("dk2" to "1F497D")))
        assertEquals("FFFF00", XlsxColorRules.resolveColor(indexed = 5))

        val lighter = XlsxColorRules.applyTint("000000", 0.5f)
        assertTrue(XlsxColorRules.luminance(lighter) > 0.45f)

        // Dark mode adapts white/neutral cells while keeping yellow schedule highlight intact
        assertEquals("FFD966", XlsxColorRules.adaptFillForDarkSheet("FFD966"))
        assertEquals("1B1F25", XlsxColorRules.adaptFillForDarkSheet("FFFFFF"))
        assertEquals("0A0C0F", XlsxColorRules.adaptFillForDarkSheet("000000"))
        assertEquals("000000", XlsxColorRules.resolveColor(indexed = 64))
        assertEquals("FFFFFF", XlsxColorRules.resolveColor(indexed = 65))
        // Pastel blue darkens while keeping hue instead of collapsing to neutral #1B1F25
        val darkPastel = XlsxColorRules.adaptFillForDarkSheet("D9E1F2")
        assertTrue(darkPastel != "1B1F25" && XlsxColorRules.luminance(darkPastel) < 0.35f)
        assertEquals("141518", XlsxColorRules.ensureReadableInk("FFFFFF", "FFD966", fallbackDarkBg = true))
        assertEquals("F1F5F9", XlsxColorRules.ensureReadableInk("000000", "0A0C0F", fallbackDarkBg = true))
    }

    @Test
    fun spreadsheetViewportMathBinarySearchFocalZoomAndMerges() {
        val offsets = SpreadsheetViewportMath.buildCumulativeOffsets(floatArrayOf(100f, 50f, 150f))
        assertEquals(0, SpreadsheetViewportMath.findIndexAtOffset(offsets, -5f))
        assertEquals(0, SpreadsheetViewportMath.findIndexAtOffset(offsets, 99f))
        assertEquals(1, SpreadsheetViewportMath.findIndexAtOffset(offsets, 100f))
        assertEquals(2, SpreadsheetViewportMath.findIndexAtOffset(offsets, 160f))
        assertEquals(2, SpreadsheetViewportMath.findIndexAtOffset(offsets, 999f))

        // Leading hidden zero-width entries skip forward to first visible index
        val hiddenLeading = SpreadsheetViewportMath.buildCumulativeOffsets(floatArrayOf(0f, 0f, 80f, 60f))
        assertEquals(2, SpreadsheetViewportMath.findIndexAtOffset(hiddenLeading, 0f))
        assertEquals(2, SpreadsheetViewportMath.findIndexAtOffset(hiddenLeading, -10f))

        assertEquals(0.25f, SpreadsheetViewportMath.fitZoomForWidth(2000f, 500f), 0.001f)
        assertEquals(0.20f, SpreadsheetViewportMath.fitZoomForWidth(9000f, 500f), 0.001f)

        // Focal-point zoom keeps world coordinate anchored under the pinch centroid
        val before = Triple(1.0f, 200f, 100f)
        val focalX = 180f; val focalY = 240f
        val res = SpreadsheetViewportMath.zoomAtFocalPoint(
            curZoom = before.first, zoomFactor = 2.0f,
            curPanX = before.second, curPanY = before.third,
            focalX = focalX, focalY = focalY,
            panDeltaX = 0f, panDeltaY = 0f,
            contentW = 2000f, contentH = 2000f, viewW = 600f, viewH = 800f
        )
        assertEquals(2.0f, res.zoom, 0.001f)
        assertEquals((before.second + focalX) / before.first, (res.panX + focalX) / res.zoom, 0.5f)
        assertEquals((before.third + focalY) / before.first, (res.panY + focalY) / res.zoom, 0.5f)

        val m = SpreadsheetViewportMath.normalizeMergeRange(2, 5, 0, 1, maxRows = 10, maxCols = 8)
        assertNotNull(m)
        assertEquals(0, m!!.startRow); assertEquals(1, m.startCol)
        assertEquals(2, m.endRow); assertEquals(5, m.endCol)
        assertNull(SpreadsheetViewportMath.normalizeMergeRange(3, 3, 3, 3, 10, 10))
        assertNull(SpreadsheetViewportMath.normalizeMergeRange(20, 0, 22, 2, 10, 10))
    }

    @Test
    fun parseXlsxPreservesStylesMergesWidthsHeightsLinksAndEmptyColoredCells() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { z ->
            fun put(name: String, body: String) {
                z.putNextEntry(ZipEntry(name))
                z.write(body.toByteArray(Charsets.UTF_8))
                z.closeEntry()
            }
            put(
                "xl/workbook.xml",
                """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="UTS Genap" sheetId="1" r:id="rId1"/></sheets></workbook>"""
            )
            put(
                "xl/_rels/workbook.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>"""
            )
            put(
                "xl/styles.xml",
                """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                    <fonts count="2">
                        <font><sz val="10"/><color rgb="FF000000"/></font>
                        <font><b/><sz val="14"/><color rgb="FF111827"/></font>
                    </fonts>
                    <fills count="4">
                        <fill><patternFill patternType="none"/></fill>
                        <fill><patternFill patternType="gray125"/></fill>
                        <fill><patternFill patternType="solid"><fgColor rgb="FFFFD966"/></patternFill></fill>
                        <fill><patternFill patternType="solid"><fgColor rgb="FF000000"/></patternFill></fill>
                    </fills>
                    <borders count="2">
                        <border/>
                        <border><left style="thin"><color rgb="FF000000"/></left><right style="medium"><color rgb="FF000000"/></right><top style="thin"/><bottom style="thin"/></border>
                    </borders>
                    <cellXfs count="4">
                        <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
                        <xf numFmtId="0" fontId="1" fillId="0" borderId="0"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
                        <xf numFmtId="0" fontId="0" fillId="2" borderId="1"><alignment horizontal="center"/></xf>
                        <xf numFmtId="0" fontId="0" fillId="3" borderId="0"/>
                    </cellXfs>
                </styleSheet>"""
            )
            put(
                "xl/worksheets/_rels/sheet1.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rIdLink" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink" Target="https://example.id/cal" TargetMode="External"/></Relationships>"""
            )
            put(
                "xl/worksheets/sheet1.xml",
                """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                    <cols><col min="1" max="1" width="28" customWidth="1"/><col min="2" max="4" width="12" customWidth="1"/></cols>
                    <sheetData>
                        <row r="1" ht="34" customHeight="1"><c r="A1" s="1" t="inlineStr"><is><t>Jadwal UTS</t></is></c></row>
                        <row r="2" ht="20"><c r="A2" t="inlineStr"><is><t>Calendar</t></is></c><c r="B2" s="2" t="inlineStr"><is><t>ABC</t></is></c><c r="C2" s="2"/><c r="D2" s="3"/></row>
                    </sheetData>
                    <mergeCells count="1"><mergeCell ref="A1:D1"/></mergeCells>
                    <hyperlinks><hyperlink ref="A2" r:id="rIdLink"/></hyperlinks>
                </worksheet>"""
            )
        }
        val bytes = baos.toByteArray()
        val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).getOrThrow()
        val doc = OoxmlParsers.parseXlsx(DocumentMeta("Book1.xlsx", DetectedFormat.XLSX, bytes.size.toLong()), zip) as ParsedDocument.SpreadsheetDoc
        val sheet = doc.sheets.single()
        assertEquals(2, sheet.maxRow)
        assertEquals(4, sheet.maxCol)
        assertEquals(1, sheet.mergedCells.size)
        assertEquals(0, sheet.mergedCells[0].startRow)
        assertEquals(3, sheet.mergedCells[0].endCol)
        assertTrue(sheet.columnWidths[0] > sheet.columnWidths[1])
        assertTrue(sheet.rowHeights[0] > sheet.rowHeights[1])

        // Title banner bold centered wrap
        val stTitle = sheet.styles[sheet.rows[0][0].styleIndex]
        assertTrue(stTitle.bold)
        assertEquals(14f, stTitle.fontSizePt, 0.01f)
        assertEquals("center", stTitle.hAlign)
        assertTrue(stTitle.wrapText)

        // Yellow cell with thin/medium borders
        val stYellow = sheet.styles[sheet.rows[1][1].styleIndex]
        assertEquals("FFD966", stYellow.fillHex)
        assertEquals(CellBorderKind.THIN, stYellow.borders!!.left.kind)
        assertEquals(CellBorderKind.MEDIUM, stYellow.borders!!.right.kind)

        // Empty self-closing styled cells (C2 yellow, D2 black divider!) MUST survive parsing!
        assertEquals("FFD966", sheet.styles[sheet.rows[1][2].styleIndex].fillHex)
        assertEquals("000000", sheet.styles[sheet.rows[1][3].styleIndex].fillHex)

        // Explicit hyperlink resolved via _rels
        assertEquals("https://example.id/cal", sheet.rows[1][0].hyperlink)
    }

    @Test
    fun parseXlsxRegressionSelfClosingTagsApplyFlagsHyperlinksAndSparseSheet() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { z ->
            fun put(name: String, body: String) {
                z.putNextEntry(ZipEntry(name))
                z.write(body.toByteArray(Charsets.UTF_8))
                z.closeEntry()
            }
            put(
                "xl/workbook.xml",
                """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Dense" sheetId="1" r:id="rId1"/><sheet name="Sparse" sheetId="2" r:id="rId2"/></sheets></workbook>"""
            )
            put(
                "xl/_rels/workbook.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/></Relationships>"""
            )
            put(
                "xl/styles.xml",
                """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                    <numFmts count="1"><numFmt numFmtId="164" formatCode="0&quot;%&quot;"/></numFmts>
                    <fonts count="2"><font/><font><b/><sz val="12"/></font></fonts>
                    <fills count="3"><fill/><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FFFFD966"/></patternFill></fill></fills>
                    <borders count="1"><border/></borders>
                    <cellXfs count="3">
                        <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
                        <xf numFmtId="0" fontId="1" fillId="2" borderId="0" applyFill="0"/>
                        <xf numFmtId="164" fontId="0" fillId="2" borderId="0"/>
                    </cellXfs>
                </styleSheet>"""
            )
            put(
                "xl/worksheets/_rels/sheet1.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rIdH" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink" Target="https://real.example.id/target" TargetMode="External"/></Relationships>"""
            )
            put(
                "xl/worksheets/sheet1.xml",
                """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                    <cols><col min="1" max="1" width="0"/></cols>
                    <sheetData>
                        <row r="1" ht="0"><c r="A1" s="1" t="inlineStr"><is><t>https://short.url</t></is></c><c r="B1" s="2"><v>42</v></c><c r="C1" t="inlineStr"><is><t>https://example.com trailing prose</t></is></c></row>
                        <row r="2"><c r="A2" t="inlineStr"><is><t>ok</t></is></c></row>
                    </sheetData>
                    <hyperlinks><hyperlink ref="A1:B1" r:id="rIdH"/><hyperlink ref="D2" r:id="rIdH"/></hyperlinks>
                </worksheet>"""
            )
            // Sparse sheet with >25,000 dense footprint (3000 x 15 = 45,000)
            put(
                "xl/worksheets/sheet2.xml",
                """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                    <sheetData>
                        <row r="1"><c r="A1" t="inlineStr"><is><t>Top</t></is></c></row>
                        <row r="3000"><c r="O3000" t="inlineStr"><is><t>Bottom</t></is></c></row>
                    </sheetData>
                </worksheet>"""
            )
        }
        val bytes = baos.toByteArray()
        val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).getOrThrow()
        val doc = OoxmlParsers.parseXlsx(DocumentMeta("Reg.xlsx", DetectedFormat.XLSX, bytes.size.toLong()), zip) as ParsedDocument.SpreadsheetDoc
        val dense = doc.sheets[0]
        // F5: self-closing <font/> and <fill/> must not shift style index 1 bold or 2 yellow
        assertTrue(dense.styles[1].bold)
        assertEquals("FFD966", dense.styles[2].fillHex)
        // F6: applyFill="0" suppresses fillHex on xf 1
        assertNull(dense.styles[1].fillHex)
        // F11: explicit <hyperlink> overrides autoLink, expands range A1:B1, and creates empty D2
        assertEquals("https://real.example.id/target", dense.cellAt(0, 0)?.hyperlink)
        assertEquals("https://real.example.id/target", dense.cellAt(0, 1)?.hyperlink)
        assertEquals("https://real.example.id/target", dense.cellAt(1, 3)?.hyperlink)
        // F11: autoLink must not attach when prose follows the URL
        assertNull(dense.cellAt(0, 2)?.hyperlink)
        // F16: custom format 0"%" must not multiply by 100
        assertEquals("42", dense.cellAt(0, 1)?.displayValue?.substringBefore('%'))
        // F17: zero width and ht are treated as hidden 0f
        assertEquals(0f, dense.columnWidths[0], 0.001f)
        assertEquals(0f, dense.rowHeights[0], 0.001f)

        // F1: sparse >25,000 cell sheet stores cells sparsely with empty rows list
        val sparse = doc.sheets[1]
        assertTrue(sparse.rows.isEmpty())
        assertEquals(3000, sparse.maxRow)
        assertEquals(15, sparse.maxCol)
        assertEquals("Top", sparse.cellAt(0, 0)?.displayValue)
        assertEquals("Bottom", sparse.cellAt(2999, 14)?.displayValue)
        assertNull(sparse.cellAt(500, 5))
    }
}
