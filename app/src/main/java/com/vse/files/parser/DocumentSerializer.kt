package com.vse.files.parser

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.roundToLong

/**
 * Pure-JVM Kotlin serializer for generating valid Word (.docx), RTF, Excel (.xlsx),
 * CSV/TSV, PowerPoint (.pptx), Markdown, and HTML files offline with zero external libraries.
 */
object DocumentSerializer {

    fun escapeXml(text: String): String {
        val sb = StringBuilder(text.length + 16)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\t', '\n', '\r' -> sb.append(ch)
                else -> if (ch.code >= 0x20) sb.append(ch)
            }
        }
        return sb.toString()
    }

    // -----------------------------
    // WORD (.docx & .rtf)
    // -----------------------------
    fun writeDocx(blocks: List<WordBlock>, extraMeta: WordExtraMeta = WordExtraMeta()): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            val mediaEntries = ArrayList<Triple<String, String, ByteArray>>() // rId, zipPath, bytes
            var imgCounter = 0
            val revCounter = intArrayOf(0)

            val hasHeader = extraMeta.headerText.isNotBlank()
            val hasFooter = extraMeta.footerText.isNotBlank() || extraMeta.showPageNumberInFooter
            val hasFootnotes = extraMeta.footnotes.isNotEmpty()

            val bodyXml = StringBuilder()
            for (block in blocks) {
                when (block) {
                    is WordBlock.Heading -> {
                        val lvl = block.level.coerceIn(1, 4)
                        bodyXml.append("<w:p><w:pPr><w:pStyle w:val=\"Heading$lvl\"/></w:pPr>")
                        appendWordRuns(bodyXml, block.runs, revCounter)
                        bodyXml.append("</w:p>")
                    }
                    is WordBlock.Paragraph -> {
                        if (block.pageBreakBefore && block.runs.isEmpty()) {
                            bodyXml.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
                        } else {
                            bodyXml.append("<w:p>")
                            if (block.pageBreakBefore || block.isBullet || block.listIndex != null || block.indentLevel > 0) {
                                bodyXml.append("<w:pPr>")
                                if (block.pageBreakBefore) bodyXml.append("<w:pageBreakBefore/>")
                                when {
                                    block.isBullet -> bodyXml.append("<w:numPr><w:ilvl w:val=\"${block.indentLevel.coerceIn(0, 6)}\"/><w:numId w:val=\"1\"/></w:numPr>")
                                    block.listIndex != null -> bodyXml.append("<w:numPr><w:ilvl w:val=\"${block.indentLevel.coerceIn(0, 6)}\"/><w:numId w:val=\"2\"/></w:numPr>")
                                    block.indentLevel > 0 -> bodyXml.append("<w:ind w:left=\"${block.indentLevel.coerceIn(0, 6) * 360}\"/>")
                                }
                                bodyXml.append("</w:pPr>")
                            }
                            appendWordRuns(bodyXml, block.runs, revCounter)
                            bodyXml.append("</w:p>")
                        }
                    }
                    is WordBlock.Table -> {
                        bodyXml.append("<w:tbl>")
                        for (row in block.rows) {
                            bodyXml.append("<w:tr>")
                            for (cell in row) {
                                bodyXml.append("<w:tc><w:p><w:r><w:t xml:space=\"preserve\">")
                                bodyXml.append(escapeXml(cell))
                                bodyXml.append("</w:t></w:r></w:p></w:tc>")
                            }
                            bodyXml.append("</w:tr>")
                        }
                        bodyXml.append("</w:tbl>")
                    }
                    is WordBlock.EmbeddedImage -> {
                        if (block.bytes.isNotEmpty()) {
                            imgCounter++
                            val (ext, baseWEmu, baseHEmu) = inspectImageDimensions(block.name, block.bytes)
                            val scale = (block.widthPercent.coerceIn(20f, 100f) / 100f)
                            val wEmu = (baseWEmu * scale).roundToLong().coerceAtLeast(300_000L)
                            val hEmu = (baseHEmu * scale).roundToLong().coerceAtLeast(200_000L)
                            val rId = "rImg$imgCounter"
                            val mediaPath = "word/media/image$imgCounter.$ext"
                            mediaEntries.add(Triple(rId, mediaPath, block.bytes))
                            val graphicXml =
                                "<a:graphic><a:graphicData><pic:pic><pic:blipFill>" +
                                    "<a:blip r:embed=\"$rId\"/>" +
                                    "</pic:blipFill></pic:pic></a:graphicData></a:graphic>"
                            if (block.wrapMode == ImageWrapMode.INLINE) {
                                bodyXml.append("<w:p><w:r><w:drawing><wp:inline><wp:extent cx=\"$wEmu\" cy=\"$hEmu\"/>$graphicXml</wp:inline></w:drawing></w:r></w:p>")
                            } else {
                                val hAlign = when (block.align.lowercase(Locale.ROOT)) {
                                    "center" -> "center"
                                    "right" -> "right"
                                    else -> "left"
                                }
                                val wrapTag = if (block.wrapMode == ImageWrapMode.SQUARE) {
                                    "<wp:wrapSquare wrapText=\"bothSides\"/>"
                                } else {
                                    "<wp:wrapTopAndBottom/>"
                                }
                                bodyXml.append(
                                    "<w:p><w:r><w:drawing>" +
                                        "<wp:anchor distT=\"0\" distB=\"0\" distL=\"114300\" distR=\"114300\" simplePos=\"0\" relativeHeight=\"251658240\" behindDoc=\"0\" locked=\"0\" layoutInCell=\"1\" allowOverlap=\"1\">" +
                                        "<wp:simplePos x=\"0\" y=\"0\"/>" +
                                        "<wp:positionH relativeFrom=\"column\"><wp:align>$hAlign</wp:align></wp:positionH>" +
                                        "<wp:positionV relativeFrom=\"paragraph\"><wp:posOffset>0</wp:posOffset></wp:positionV>" +
                                        "<wp:extent cx=\"$wEmu\" cy=\"$hEmu\"/>" +
                                        "$wrapTag$graphicXml</wp:anchor></w:drawing></w:r></w:p>"
                                )
                            }
                        }
                    }
                }
            }

            if (hasFootnotes) {
                bodyXml.append("<w:p>")
                extraMeta.footnotes.forEachIndexed { idx, fn ->
                    if (idx > 0) bodyXml.append("<w:r><w:t xml:space=\"preserve\"> </w:t></w:r>")
                    bodyXml.append("<w:r><w:rPr><w:vertAlign w:val=\"superscript\"/></w:rPr><w:footnoteReference w:id=\"${fn.id}\"/></w:r>")
                }
                bodyXml.append("</w:p>")
            }

            if (hasHeader || hasFooter) {
                bodyXml.append("<w:sectPr>")
                if (hasHeader) bodyXml.append("<w:headerReference w:type=\"default\" r:id=\"rHdr1\"/>")
                if (hasFooter) bodyXml.append("<w:footerReference w:type=\"default\" r:id=\"rFtr1\"/>")
                bodyXml.append("</w:sectPr>")
            }

            fun writeEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }

            val extraOverrides = buildString {
                if (hasHeader) append("""  <Override PartName="/word/header1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>""" + "\n")
                if (hasFooter) append("""  <Override PartName="/word/footer1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/>""" + "\n")
                if (hasFootnotes) append("""  <Override PartName="/word/footnotes.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footnotes+xml"/>""" + "\n")
            }

            writeEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="png" ContentType="image/png"/>
  <Default Extension="jpg" ContentType="image/jpeg"/>
  <Default Extension="jpeg" ContentType="image/jpeg"/>
  <Default Extension="webp" ContentType="image/webp"/>
  <Default Extension="gif" ContentType="image/gif"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml"/>
$extraOverrides</Types>"""
            )
            writeEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
            )
            writeEntry(
                "word/numbering.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:abstractNum w:abstractNumId="0"><w:lvl w:ilvl="0"><w:numFmt w:val="bullet"/><w:lvlText w:val="•"/></w:lvl></w:abstractNum>
  <w:abstractNum w:abstractNumId="1"><w:lvl w:ilvl="0"><w:numFmt w:val="decimal"/><w:lvlText w:val="%1."/></w:lvl></w:abstractNum>
  <w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num>
  <w:num w:numId="2"><w:abstractNumId w:val="1"/></w:num>
</w:numbering>"""
            )

            if (hasHeader) {
                writeEntry(
                    "word/header1.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:hdr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:p><w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:t xml:space="preserve">${escapeXml(extraMeta.headerText)}</w:t></w:r></w:p>
</w:hdr>"""
                )
            }
            if (hasFooter) {
                val ftrRuns = buildString {
                    if (extraMeta.footerText.isNotBlank()) {
                        append("""<w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:t xml:space="preserve">${escapeXml(extraMeta.footerText)}</w:t></w:r>""")
                    }
                    if (extraMeta.showPageNumberInFooter) {
                        val sep = if (extraMeta.footerText.isNotBlank()) " · " else ""
                        append("""<w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:t xml:space="preserve">${sep}Page </w:t></w:r>""")
                        append("""<w:fldSimple w:instr=" PAGE "><w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:t>1</w:t></w:r></w:fldSimple>""")
                    }
                }
                writeEntry(
                    "word/footer1.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:ftr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:p>$ftrRuns</w:p>
</w:ftr>"""
                )
            }
            if (hasFootnotes) {
                val fnBody = buildString {
                    extraMeta.footnotes.forEach { fn ->
                        append(
                            """<w:footnote w:id="${fn.id}"><w:p><w:r><w:rPr><w:vertAlign w:val="superscript"/></w:rPr><w:footnoteRef/></w:r><w:r><w:rPr><w:sz w:val="18"/></w:rPr><w:t xml:space="preserve"> ${escapeXml(fn.text)}</w:t></w:r></w:p></w:footnote>"""
                        )
                    }
                }
                writeEntry(
                    "word/footnotes.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:footnotes xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">$fnBody</w:footnotes>"""
                )
            }

            val docRels = StringBuilder()
            docRels.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            docRels.append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            if (hasHeader) {
                docRels.append("""<Relationship Id="rHdr1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>""")
            }
            if (hasFooter) {
                docRels.append("""<Relationship Id="rFtr1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>""")
            }
            if (hasFootnotes) {
                docRels.append("""<Relationship Id="rFn1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footnotes" Target="footnotes.xml"/>""")
            }
            for ((rId, mediaPath, _) in mediaEntries) {
                val relTarget = mediaPath.removePrefix("word/")
                docRels.append("""<Relationship Id="$rId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="$relTarget"/>""")
            }
            docRels.append("</Relationships>")
            writeEntry("word/_rels/document.xml.rels", docRels.toString())

            writeEntry(
                "word/document.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
  <w:body>
    $bodyXml
  </w:body>
</w:document>"""
            )

            for ((_, mediaPath, imgBytes) in mediaEntries) {
                zos.putNextEntry(ZipEntry(mediaPath))
                zos.write(imgBytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun appendWordRuns(sb: StringBuilder, runs: List<TextRun>, revCounter: IntArray) {
        val safeRuns = if (runs.isEmpty()) listOf(TextRun("")) else runs
        for (run in safeRuns) {
            val rPr = buildString {
                if (run.bold || run.italic || run.underline || run.fontSizeSp != null || !run.colorHex.isNullOrBlank()) {
                    append("<w:rPr>")
                    if (run.bold) append("<w:b/>")
                    if (run.italic) append("<w:i/>")
                    if (run.underline) append("<w:u w:val=\"single\"/>")
                    run.fontSizeSp?.let { sz -> append("<w:sz w:val=\"${(sz * 2f).toInt().coerceIn(14, 96)}\"/>") }
                    run.colorHex?.takeIf { it.isNotBlank() }?.let { hex ->
                        append("<w:color w:val=\"${escapeXml(hex.removePrefix("#"))}\"/>")
                    }
                    append("</w:rPr>")
                }
            }
            val authorAttr = escapeXml(run.changeAuthor.ifBlank { "VSE User" })
            when (run.changeType) {
                ChangeType.INSERT -> {
                    val revId = ++revCounter[0]
                    sb.append("<w:ins w:id=\"$revId\" w:author=\"$authorAttr\"><w:r>$rPr<w:t xml:space=\"preserve\">${escapeXml(run.text)}</w:t></w:r></w:ins>")
                }
                ChangeType.DELETE -> {
                    val revId = ++revCounter[0]
                    sb.append("<w:del w:id=\"$revId\" w:author=\"$authorAttr\"><w:r>$rPr<w:delText xml:space=\"preserve\">${escapeXml(run.text)}</w:delText></w:r></w:del>")
                }
                ChangeType.NONE -> {
                    sb.append("<w:r>$rPr<w:t xml:space=\"preserve\">${escapeXml(run.text)}</w:t></w:r>")
                }
            }
        }
    }

    fun writeRtf(blocks: List<WordBlock>): ByteArray {
        val sb = StringBuilder()
        sb.append("{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 SansSerif;}}\n")
        for (block in blocks) {
            when (block) {
                is WordBlock.Heading -> {
                    val txt = block.runs.joinToString("") { it.text }
                    sb.append("{\\b\\fs${when (block.level) { 1 -> 34; 2 -> 28; else -> 24 }} ")
                    appendRtfEscaped(sb, txt)
                    sb.append("}\\par\n")
                }
                is WordBlock.Paragraph -> {
                    val prefix = when {
                        block.isBullet -> "\\u8226?  "
                        block.listIndex != null -> "${block.listIndex}.  "
                        else -> ""
                    }
                    sb.append(prefix)
                    appendRtfEscaped(sb, block.runs.joinToString("") { it.text })
                    sb.append("\\par\n")
                }
                is WordBlock.Table -> {
                    for (row in block.rows) {
                        appendRtfEscaped(sb, row.joinToString(" | "))
                        sb.append("\\par\n")
                    }
                }
                is WordBlock.EmbeddedImage -> {
                    appendRtfEscaped(sb, "[Image: ${block.name}]")
                    sb.append("\\par\n")
                }
            }
        }
        sb.append("}")
        return sb.toString().toByteArray(StandardCharsets.US_ASCII)
    }

    private fun appendRtfEscaped(sb: StringBuilder, text: String) {
        for (ch in text) {
            when {
                ch == '\\' || ch == '{' || ch == '}' -> sb.append('\\').append(ch)
                ch == '\n' -> sb.append("\\line ")
                ch.code in 32..126 -> sb.append(ch)
                else -> sb.append("\\u").append(ch.code).append('?')
            }
        }
    }

    // -----------------------------
    // EXCEL (.xlsx) & CSV / TSV + FORMULA EVALUATION
    // -----------------------------
    fun recalculateSheets(sheets: List<SheetData>): List<SheetData> {
        return sheets.map { sheet ->
            val updatedRows = sheet.rows.map { row ->
                row.map { cell ->
                    val f = cell.formula
                    if (f.isNullOrBlank()) cell
                    else {
                        val evaluated = evaluateFormula(
                            f,
                            sheet,
                            allSheets = sheets,
                            visited = setOf("${sheet.name}!${cell.row},${cell.col}")
                        )
                        val isNum = evaluated.toDoubleOrNull() != null
                        cell.copy(displayValue = evaluated, isNumeric = isNum)
                    }
                }
            }
            sheet.copy(rows = updatedRows)
        }
    }

    fun evaluateFormula(
        formulaRaw: String,
        sheet: SheetData,
        depth: Int = 0,
        allSheets: List<SheetData> = listOf(sheet),
        visited: Set<String> = emptySet()
    ): String {
        if (depth > 16) return "#REF!"
        val expr = formulaRaw.trim().removePrefix("=").trim()
        if (expr.isEmpty()) return ""

        // Evaluate single outer IF(...) or single outer FUNC(...) only when parentheses close at the very end
        if (expr.startsWith("IF(", ignoreCase = true) && matchingClosingParenIndex(expr, 2) == expr.lastIndex) {
            val inner = expr.substring(3, expr.length - 1)
            val args = splitTopLevelArgs(inner)
            if (args.size >= 2) {
                val condHolds = evaluateCondition(args[0], sheet, depth + 1, allSheets, visited)
                    ?: return "#VALUE!"
                val branchRaw = if (condHolds) args[1].trim() else args.getOrNull(2)?.trim().orEmpty()
                if (branchRaw.startsWith("\"") && branchRaw.endsWith("\"") && branchRaw.length >= 2) {
                    return branchRaw.substring(1, branchRaw.length - 1)
                }
                if (branchRaw.isEmpty()) return "0"
                return evaluateFormula("=$branchRaw", sheet, depth + 1, allSheets, visited)
            }
        }

        val fnOpen = expr.indexOf('(')
        if (fnOpen > 0 && matchingClosingParenIndex(expr, fnOpen) == expr.lastIndex) {
            val fn = expr.substring(0, fnOpen).trim().uppercase(Locale.ROOT)
            if (fn in functionNames && fn != "IF") {
                val argStr = expr.substring(fnOpen + 1, expr.length - 1)
                val collected = collectNumericArgs(argStr, sheet, depth + 1, allSheets, visited)
                    ?: return "#REF!"
                val res = when (fn) {
                    "SUM" -> collected.sum()
                    "AVERAGE", "AVG" -> if (collected.isEmpty()) 0.0 else collected.sum() / collected.size
                    "COUNT" -> collected.size.toDouble()
                    "MIN" -> collected.minOrNull() ?: 0.0
                    "MAX" -> collected.maxOrNull() ?: 0.0
                    else -> return formulaRaw
                }
                return formatPlainNumber(res)
            }
        }

        // Single A1 or Sheet1!A1 or 'Sheet 1'!A1 cell reference
        resolveSheetRef(expr, sheet, allSheets)?.let { (targetSheet, r, c) ->
            return resolveCellNumericOrText(targetSheet, r, c, depth + 1, allSheets, visited)
        }

        val (arith, errorCode) = tryEvaluateArithmetic(expr, sheet, depth + 1, allSheets, visited)
        if (errorCode != null) return errorCode
        if (arith != null) return formatPlainNumber(arith)

        return expr
    }

    private fun matchingClosingParenIndex(s: String, openIdx: Int): Int {
        if (openIdx !in s.indices || s[openIdx] != '(') return -1
        var depth = 0
        var inQ = false
        for (i in openIdx until s.length) {
            val c = s[i]
            if (c == '"') inQ = !inQ
            else if (!inQ) {
                if (c == '(') depth++
                else if (c == ')') {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return -1
    }

    private fun resolveSheetRef(
        rawRef: String,
        currentSheet: SheetData,
        allSheets: List<SheetData>
    ): Triple<SheetData, Int, Int>? {
        val clean = rawRef.trim().replace("$", "")
        val bang = clean.indexOf('!')
        if (bang >= 0) {
            val sheetNameRaw = clean.substring(0, bang).trim().removeSurrounding("'")
            val cellPart = clean.substring(bang + 1).trim()
            val targetSheet = allSheets.firstOrNull { it.name.equals(sheetNameRaw, ignoreCase = true) }
                ?: return null
            val coords = SpreadsheetEngine.parseCellRef(cellPart) ?: return null
            return Triple(targetSheet, coords.first, coords.second)
        }
        val coords = SpreadsheetEngine.parseCellRef(clean) ?: return null
        return Triple(currentSheet, coords.first, coords.second)
    }

    private fun resolveCellNumericOrText(
        sheet: SheetData,
        r: Int,
        c: Int,
        depth: Int,
        allSheets: List<SheetData>,
        visited: Set<String>
    ): String {
        val visitKey = "${sheet.name}!$r,$c"
        if (visitKey in visited) return "#REF!"
        val cell = sheet.rows.getOrNull(r)?.getOrNull(c) ?: return "0"
        val f = cell.formula
        return if (!f.isNullOrBlank()) {
            evaluateFormula(f, sheet, depth + 1, allSheets, visited + visitKey)
        } else {
            cell.displayValue
        }
    }

    private fun splitTopLevelArgs(s: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var paren = 0
        var inQuotes = false
        for (ch in s) {
            when {
                ch == '"' -> { inQuotes = !inQuotes; cur.append(ch) }
                !inQuotes && ch == '(' -> { paren++; cur.append(ch) }
                !inQuotes && ch == ')' -> { paren--; cur.append(ch) }
                !inQuotes && paren == 0 && (ch == ',' || ch == ';') -> {
                    out.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        if (cur.isNotEmpty() || out.isNotEmpty()) out.add(cur.toString())
        return out
    }

    private fun evaluateCondition(
        condRaw: String,
        sheet: SheetData,
        depth: Int,
        allSheets: List<SheetData>,
        visited: Set<String>
    ): Boolean? {
        val ops = listOf("<=", ">=", "<>", "!=", "=", "<", ">")
        var foundOp: String? = null
        var splitAt = -1
        var paren = 0
        var inQuotes = false
        var i = 0
        while (i < condRaw.length) {
            val ch = condRaw[i]
            if (ch == '"') inQuotes = !inQuotes
            else if (!inQuotes) {
                if (ch == '(') paren++
                else if (ch == ')') paren--
                else if (paren == 0) {
                    val matched = ops.firstOrNull { condRaw.startsWith(it, i) }
                    if (matched != null) {
                        foundOp = matched
                        splitAt = i
                        break
                    }
                }
            }
            i++
        }
        if (foundOp == null) {
            val v = evaluateFormula("=${condRaw.trim()}", sheet, depth + 1, allSheets, visited)
            if (v.equals("TRUE", ignoreCase = true)) return true
            if (v.equals("FALSE", ignoreCase = true)) return false
            val num = v.toDoubleOrNull() ?: return null
            return num != 0.0
        }
        val leftRaw = condRaw.substring(0, splitAt).trim()
        val rightRaw = condRaw.substring(splitAt + foundOp.length).trim()
        val lStr = if (leftRaw.startsWith("\"") && leftRaw.endsWith("\"") && leftRaw.length >= 2) {
            leftRaw.substring(1, leftRaw.length - 1)
        } else {
            evaluateFormula("=$leftRaw", sheet, depth + 1, allSheets, visited)
        }
        val rStr = if (rightRaw.startsWith("\"") && rightRaw.endsWith("\"") && rightRaw.length >= 2) {
            rightRaw.substring(1, rightRaw.length - 1)
        } else {
            evaluateFormula("=$rightRaw", sheet, depth + 1, allSheets, visited)
        }
        val lNum = lStr.toDoubleOrNull()
        val rNum = rStr.toDoubleOrNull()
        return if (lNum != null && rNum != null) {
            when (foundOp) {
                "=" -> lNum == rNum
                "<>", "!=" -> lNum != rNum
                "<" -> lNum < rNum
                "<=" -> lNum <= rNum
                ">" -> lNum > rNum
                ">=" -> lNum >= rNum
                else -> false
            }
        } else {
            when (foundOp) {
                "=" -> lStr.equals(rStr, ignoreCase = true)
                "<>", "!=" -> !lStr.equals(rStr, ignoreCase = true)
                "<" -> lStr < rStr
                "<=" -> lStr <= rStr
                ">" -> lStr > rStr
                ">=" -> lStr >= rStr
                else -> false
            }
        }
    }

    private fun collectNumericArgs(
        argStr: String,
        sheet: SheetData,
        depth: Int,
        allSheets: List<SheetData>,
        visited: Set<String>
    ): List<Double>? {
        val out = ArrayList<Double>()
        for (partRaw in splitTopLevelArgs(argStr)) {
            val part = partRaw.trim()
            if (part.isEmpty()) continue
            if (part.contains(':')) {
                val bounds = part.split(':')
                if (bounds.size == 2) {
                    val leftRaw = bounds[0].trim()
                    val rightRaw = bounds[1].trim()
                    val bang = leftRaw.indexOf('!')
                    val (targetSheet, startCellStr) = if (bang >= 0) {
                        val sName = leftRaw.substring(0, bang).trim().removeSurrounding("'")
                        val sFound = allSheets.firstOrNull { it.name.equals(sName, ignoreCase = true) }
                            ?: return null
                        sFound to leftRaw.substring(bang + 1).trim()
                    } else {
                        sheet to leftRaw
                    }
                    val endCellClean = rightRaw.substringAfter('!').replace("$", "")
                    val start = SpreadsheetEngine.parseCellRef(startCellStr.replace("$", ""))
                    val end = SpreadsheetEngine.parseCellRef(endCellClean)
                    if (start != null && end != null) {
                        val r0 = minOf(start.first, end.first)
                        val r1 = maxOf(start.first, end.first)
                        val c0 = minOf(start.second, end.second)
                        val c1 = maxOf(start.second, end.second)
                        for (r in r0..r1) {
                            for (c in c0..c1) {
                                resolveCellNumericOrText(targetSheet, r, c, depth, allSheets, visited).toDoubleOrNull()?.let {
                                    if (it.isFinite()) out.add(it)
                                }
                            }
                        }
                    }
                }
            } else {
                val ref = resolveSheetRef(part, sheet, allSheets)
                if (ref != null) {
                    resolveCellNumericOrText(ref.first, ref.second, ref.third, depth, allSheets, visited).toDoubleOrNull()?.let {
                        if (it.isFinite()) out.add(it)
                    }
                } else {
                    if (part.contains('!')) return null
                    val evaluated = evaluateFormula("=$part", sheet, depth + 1, allSheets, visited)
                    evaluated.toDoubleOrNull()?.let { if (it.isFinite()) out.add(it) }
                }
            }
        }
        return out
    }

    private val functionNames = setOf("SUM", "AVERAGE", "AVG", "COUNT", "MIN", "MAX", "IF")

    private fun tokenizeFormulaExpr(exprRaw: String): List<String>? {
        val trimmed = exprRaw.trim()
        if (trimmed.isEmpty()) return null
        val s = buildString(trimmed.length) {
            var inSingle = false
            var inDouble = false
            for (c in trimmed) {
                if (c == '\'' && !inDouble) {
                    inSingle = !inSingle
                    append(c)
                } else if (c == '"' && !inSingle) {
                    inDouble = !inDouble
                    append(c)
                } else if (!inSingle && !inDouble && c.isWhitespace()) {
                    // strip whitespace only outside quoted sheet/string literals
                } else {
                    append(c)
                }
            }
        }
        if (s.isEmpty()) return null
        val tokens = ArrayList<String>()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            val expectOperand = tokens.isEmpty() || tokens.last() in setOf("+", "-", "*", "/", "(")
            when {
                ch in charArrayOf('+', '*', '/', '(', ')') -> {
                    if (expectOperand && ch == '+') {
                        i++
                    } else {
                        tokens.add(ch.toString())
                        i++
                    }
                }
                ch == '-' -> {
                    if (expectOperand) {
                        val start = i
                        i++
                        if (i < s.length && (s[i].isDigit() || s[i] == '.')) {
                            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                            tokens.add(s.substring(start, i))
                        } else {
                            tokens.add("0")
                            tokens.add("-")
                        }
                    } else {
                        tokens.add("-")
                        i++
                    }
                }
                ch.isDigit() || ch == '.' -> {
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                    tokens.add(s.substring(start, i))
                }
                ch.isLetter() || ch == '$' || ch == '\'' -> {
                    val start = i
                    var inSingleQuote = false
                    while (i < s.length) {
                        val c = s[i]
                        if (c == '\'') {
                            inSingleQuote = !inSingleQuote
                            i++
                            continue
                        }
                        if (!inSingleQuote && c in charArrayOf('+', '-', '*', '/', '(', ')')) break
                        i++
                    }
                    val ident = s.substring(start, i)
                    if (i < s.length && s[i] == '(' && ident.uppercase(Locale.ROOT) in functionNames) {
                        // Capture balanced function call FN(...) cleanly as a single factor token
                        var parenDepth = 0
                        var inQ = false
                        var callEnd = i
                        while (callEnd < s.length) {
                            val c = s[callEnd]
                            if (c == '"') inQ = !inQ
                            else if (!inQ) {
                                if (c == '(') parenDepth++
                                else if (c == ')') {
                                    parenDepth--
                                    if (parenDepth == 0) {
                                        callEnd++
                                        break
                                    }
                                }
                            }
                            callEnd++
                        }
                        if (parenDepth != 0) return null
                        tokens.add(s.substring(start, callEnd))
                        i = callEnd
                    } else {
                        tokens.add(ident)
                    }
                }
                else -> return null
            }
        }
        return tokens
    }

    private fun tryEvaluateArithmetic(
        expr: String,
        sheet: SheetData,
        depth: Int,
        allSheets: List<SheetData>,
        visited: Set<String>
    ): Pair<Double?, String?> {
        val tokens = tokenizeFormulaExpr(expr) ?: return null to null
        var pos = 0
        var errorCode: String? = null
        lateinit var parseExpr: () -> Double?

        fun parseFactor(): Double? {
            if (pos >= tokens.size) return null
            val tok = tokens[pos]
            if (tok == "(") {
                pos++
                val inner = parseExpr() ?: return null
                if (pos < tokens.size && tokens[pos] == ")") pos++
                return inner
            }
            pos++
            tok.toDoubleOrNull()?.let { return it }
            val openParen = tok.indexOf('(')
            if (openParen > 0 && tok.endsWith(")") && tok.substring(0, openParen).uppercase(Locale.ROOT) in functionNames) {
                val resStr = evaluateFormula("=$tok", sheet, depth + 1, allSheets, visited)
                if (resStr.startsWith("#")) {
                    errorCode = resStr
                    return null
                }
                return resStr.toDoubleOrNull() ?: run {
                    errorCode = "#VALUE!"
                    null
                }
            }
            val ref = resolveSheetRef(tok, sheet, allSheets)
            if (ref != null) {
                return resolveCellNumericOrText(ref.first, ref.second, ref.third, depth, allSheets, visited)
                    .toDoubleOrNull() ?: 0.0
            }
            if (tok.contains('!')) errorCode = "#REF!"
            return null
        }

        fun parseTerm(): Double? {
            var left = parseFactor() ?: return null
            while (pos < tokens.size && (tokens[pos] == "*" || tokens[pos] == "/")) {
                val op = tokens[pos++]
                val right = parseFactor() ?: return null
                if (op == "*") {
                    left *= right
                } else {
                    if (right == 0.0) {
                        errorCode = "#DIV/0!"
                        return null
                    }
                    left /= right
                }
            }
            return left
        }

        parseExpr = {
            var acc = parseTerm()
            if (acc != null) {
                var cur: Double = acc
                while (pos < tokens.size && (tokens[pos] == "+" || tokens[pos] == "-")) {
                    val op = tokens[pos++]
                    val right = parseTerm()
                    if (right == null) {
                        acc = null
                        break
                    }
                    cur = if (op == "+") cur + right else cur - right
                    acc = cur
                }
            }
            acc
        }

        val value = parseExpr()
        if (errorCode != null) return null to errorCode
        if (value == null || pos != tokens.size || !value.isFinite()) return null to null
        return value to null
    }

    private fun formatPlainNumber(value: Double): String {
        val asLong = value.toLong()
        return if (value == asLong.toDouble() && kotlin.math.abs(value) < 1e13) {
            asLong.toString()
        } else {
            val s = String.format(Locale.ROOT, "%.4f", value).trimEnd('0').trimEnd('.')
            if (s == "-0") "0" else s
        }
    }

    fun writeXlsx(sheets: List<SheetData>): ByteArray {
        val evaluatedSheets = recalculateSheets(sheets.ifEmpty {
            listOf(SheetData("Sheet1", 1, 1, listOf(listOf(SheetCell(0, 0, "")))))
        })
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            val sharedStrings = ArrayList<String>()
            val sharedMap = HashMap<String, Int>()
            fun internString(text: String): Int {
                return sharedMap.getOrPut(text) {
                    val idx = sharedStrings.size
                    sharedStrings.add(text)
                    idx
                }
            }

            fun writeEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }

            val sheetXmls = evaluatedSheets.mapIndexed { _, sheet ->
                val sb = StringBuilder()
                sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                for (rIdx in sheet.rows.indices) {
                    val row = sheet.rows[rIdx]
                    sb.append("<row r=\"${rIdx + 1}\">")
                    for (cIdx in row.indices) {
                        val cell = row[cIdx]
                        val coord = "${SpreadsheetEngine.columnLabel(cIdx)}${rIdx + 1}"
                        val f = cell.formula
                        if (!f.isNullOrBlank()) {
                            val cleanFormula = f.removePrefix("=")
                            val numVal = cell.displayValue.toDoubleOrNull()
                            if (numVal != null) {
                                sb.append("<c r=\"$coord\"><f>${escapeXml(cleanFormula)}</f><v>${escapeXml(cell.displayValue)}</v></c>")
                            } else {
                                sb.append("<c r=\"$coord\" t=\"str\"><f>${escapeXml(cleanFormula)}</f><v>${escapeXml(cell.displayValue)}</v></c>")
                            }
                        } else if (cell.displayValue.isNotEmpty()) {
                            val numVal = if (cell.isNumeric) cell.displayValue.toDoubleOrNull() else null
                            if (numVal != null) {
                                sb.append("<c r=\"$coord\"><v>${escapeXml(cell.displayValue)}</v></c>")
                            } else {
                                val sIdx = internString(cell.displayValue)
                                sb.append("<c r=\"$coord\" t=\"s\"><v>$sIdx</v></c>")
                            }
                        }
                    }
                    sb.append("</row>")
                }
                sb.append("</sheetData></worksheet>")
                sb.toString()
            }

            val ct = StringBuilder()
            ct.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            ct.append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            ct.append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            ct.append("""<Default Extension="xml" ContentType="application/xml"/>""")
            ct.append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
            ct.append("""<Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>""")
            ct.append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
            evaluatedSheets.indices.forEach { i ->
                ct.append("""<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            }
            ct.append("</Types>")
            writeEntry("[Content_Types].xml", ct.toString())

            writeEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            val wb = StringBuilder()
            wb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            wb.append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
            evaluatedSheets.forEachIndexed { i, sheet ->
                wb.append("""<sheet name="${escapeXml(sheet.name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""")
            }
            wb.append("</sheets></workbook>")
            writeEntry("xl/workbook.xml", wb.toString())

            val wbRels = StringBuilder()
            wbRels.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            wbRels.append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            evaluatedSheets.indices.forEach { i ->
                wbRels.append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>""")
            }
            wbRels.append("""<Relationship Id="rIdSst" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>""")
            wbRels.append("""<Relationship Id="rIdSty" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
            wbRels.append("</Relationships>")
            writeEntry("xl/_rels/workbook.xml.rels", wbRels.toString())

            val sst = StringBuilder()
            sst.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sst.append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${sharedStrings.size}" uniqueCount="${sharedStrings.size}">""")
            for (str in sharedStrings) {
                sst.append("<si><t xml:space=\"preserve\">${escapeXml(str)}</t></si>")
            }
            sst.append("</sst>")
            writeEntry("xl/sharedStrings.xml", sst.toString())

            writeEntry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><cellXfs count="1"><xf numFmtId="0"/></cellXfs></styleSheet>"""
            )

            sheetXmls.forEachIndexed { i, xml ->
                writeEntry("xl/worksheets/sheet${i + 1}.xml", xml)
            }
        }
        return baos.toByteArray()
    }

    fun writeDelimited(sheet: SheetData, delimiter: Char = ','): String {
        val sb = StringBuilder()
        for (row in sheet.rows) {
            for (cIdx in 0 until sheet.maxCol) {
                if (cIdx > 0) sb.append(delimiter)
                val v = row.getOrNull(cIdx)?.displayValue.orEmpty()
                val needsQuotes = v.contains(delimiter) || v.contains('"') || v.contains('\n') || v.contains('\r')
                if (needsQuotes) {
                    sb.append('"').append(v.replace("\"", "\"\"")).append('"')
                } else {
                    sb.append(v)
                }
            }
            sb.append('\n')
        }
        return sb.toString()
    }

    // -----------------------------
    // POWERPOINT (.pptx)
    // -----------------------------
    fun writePptx(slides: List<PresentationSlide>, aspectRatio: Float = 16f / 9f): ByteArray {
        val safeSlides = slides.ifEmpty {
            listOf(PresentationSlide(1, "FFFFFF", emptyList(), ""))
        }
        val slideW = 12192000L
        val slideH = (slideW / aspectRatio.coerceIn(1.1f, 2.2f)).roundToLong()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun writeEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }

            var imgCounter = 0
            val writtenMedia = HashSet<String>()
            val contentOverrides = StringBuilder()
            val presRels = StringBuilder()
            val sldIdLst = StringBuilder()

            safeSlides.forEachIndexed { idx, slide ->
                val num = idx + 1
                val slideRels = StringBuilder()
                val spTree = StringBuilder()

                slide.elements.forEach { elem ->
                    val x = (elem.normX.coerceIn(0f, 0.95f) * slideW).roundToLong()
                    val y = (elem.normY.coerceIn(0f, 0.95f) * slideH).roundToLong()
                    val cx = (elem.normW.coerceIn(0.05f, 1f) * slideW).roundToLong()
                    val cy = (elem.normH.coerceIn(0.05f, 1f) * slideH).roundToLong()

                    when (elem) {
                        is SlideElement.TextShape -> {
                            spTree.append("<p:sp>")
                            if (elem.isTitle) {
                                spTree.append("<p:nvSpPr><p:nvPr><p:ph type=\"title\"/></p:nvPr></p:nvSpPr>")
                            }
                            spTree.append("<p:spPr><a:xfrm><a:off x=\"$x\" y=\"$y\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm>")
                            elem.fillColorHex?.takeIf { it.isNotBlank() }?.let { hex ->
                                spTree.append("<a:solidFill><a:srgbClr val=\"${escapeXml(hex.removePrefix("#"))}\"/></a:solidFill>")
                            }
                            spTree.append("</p:spPr><p:txBody>")
                            val paras = elem.paragraphs.ifEmpty { listOf(SlideParagraph(listOf(TextRun("")))) }
                            paras.forEach { para ->
                                spTree.append("<a:p><a:pPr")
                                if (para.alignCenter) spTree.append(" algn=\"ctr\"")
                                if (para.level > 0) spTree.append(" lvl=\"${para.level}\"")
                                spTree.append(">")
                                when {
                                    para.listIndex != null -> spTree.append("<a:buAutoNum type=\"arabicPeriod\"/>")
                                    para.isBullet -> spTree.append("<a:buChar/>")
                                }
                                spTree.append("</a:pPr>")
                                val runs = para.runs.ifEmpty { listOf(TextRun("")) }
                                runs.forEach { run ->
                                    spTree.append("<a:r><a:rPr")
                                    if (run.bold) spTree.append(" b=\"1\"")
                                    if (run.italic) spTree.append(" i=\"1\"")
                                    run.fontSizeSp?.let { sz -> spTree.append(" sz=\"${(sz * 100f).toInt().coerceIn(800, 7200)}\"") }
                                    spTree.append(">")
                                    run.colorHex?.takeIf { it.isNotBlank() }?.let { hex ->
                                        spTree.append("<a:solidFill><a:srgbClr val=\"${escapeXml(hex.removePrefix("#"))}\"/></a:solidFill>")
                                    }
                                    spTree.append("</a:rPr><a:t>${escapeXml(run.text)}</a:t></a:r>")
                                }
                                spTree.append("</a:p>")
                            }
                            spTree.append("</p:txBody></p:sp>")
                        }
                        is SlideElement.Table -> {
                            val rows = elem.rows
                            val colCount = rows.maxOfOrNull { it.size } ?: 0
                            if (rows.isNotEmpty() && colCount > 0) {
                                spTree.append(
                                    "<p:graphicFrame><p:xfrm><a:off x=\"$x\" y=\"$y\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></p:xfrm>" +
                                        "<a:graphic><a:graphicData><a:tbl><a:tblGrid>"
                                )
                                val colW = (cx / colCount).coerceAtLeast(100000L)
                                repeat(colCount) { spTree.append("<a:gridCol w=\"$colW\"/>") }
                                spTree.append("</a:tblGrid>")
                                val rowH = (cy / rows.size).coerceAtLeast(180000L)
                                rows.forEach { r ->
                                    spTree.append("<a:tr h=\"$rowH\">")
                                    for (cIdx in 0 until colCount) {
                                        val txt = escapeXml(r.getOrElse(cIdx) { "" })
                                        spTree.append("<a:tc><a:txBody><a:p><a:r><a:rPr sz=\"${(elem.fontSizePt * 100f).toInt()}\"/><a:t>$txt</a:t></a:r></a:p></a:txBody></a:tc>")
                                    }
                                    spTree.append("</a:tr>")
                                }
                                spTree.append("</a:tbl></a:graphicData></a:graphic></p:graphicFrame>")
                            }
                        }
                        is SlideElement.Picture -> {
                            if (elem.bytes.isNotEmpty()) {
                                imgCounter++
                                val ext = inspectImageDimensions(elem.name, elem.bytes).first
                                val rId = "rImg$imgCounter"
                                val mediaPath = "ppt/media/img$imgCounter.$ext"
                                if (writtenMedia.add(mediaPath)) {
                                    zos.putNextEntry(ZipEntry(mediaPath))
                                    zos.write(elem.bytes)
                                    zos.closeEntry()
                                }
                                slideRels.append("""<Relationship Id="$rId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/img$imgCounter.$ext"/>""")
                                spTree.append(
                                    "<p:pic><p:blipFill><a:blip r:embed=\"$rId\"/></p:blipFill>" +
                                        "<p:spPr><a:xfrm><a:off x=\"$x\" y=\"$y\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm></p:spPr></p:pic>"
                                )
                            }
                        }
                    }
                }

                if (slide.notes.isNotBlank()) {
                    slideRels.append("""<Relationship Id="rNotes$num" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/notesSlide" Target="../notesSlides/notesSlide$num.xml"/>""")
                    writeEntry(
                        "ppt/notesSlides/notesSlide$num.xml",
                        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:notes xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
  <p:cSld><p:spTree><p:sp><p:txBody><a:p><a:r><a:t>${escapeXml(slide.notes)}</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld>
</p:notes>"""
                    )
                    contentOverrides.append("""<Override PartName="/ppt/notesSlides/notesSlide$num.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.notesSlide+xml"/>""")
                }

                val bgBlock = slide.backgroundHex?.takeIf { it.isNotBlank() }?.let { hex ->
                    """<p:bg><p:bgPr><a:solidFill><a:srgbClr val="${escapeXml(hex.removePrefix("#"))}"/></a:solidFill></p:bgPr></p:bg>"""
                } ?: ""

                writeEntry(
                    "ppt/slides/slide$num.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <p:cSld>$bgBlock<p:spTree>$spTree</p:spTree></p:cSld>
</p:sld>"""
                )
                if (slideRels.isNotEmpty()) {
                    writeEntry(
                        "ppt/slides/_rels/slide$num.xml.rels",
                        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$slideRels</Relationships>"""
                    )
                }

                contentOverrides.append("""<Override PartName="/ppt/slides/slide$num.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
                presRels.append("""<Relationship Id="rId$num" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$num.xml"/>""")
                sldIdLst.append("""<p:sldId id="${255 + num}" r:id="rId$num"/>""")
            }

            writeEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="png" ContentType="image/png"/>
  <Default Extension="jpg" ContentType="image/jpeg"/>
  <Default Extension="jpeg" ContentType="image/jpeg"/>
  <Default Extension="webp" ContentType="image/webp"/>
  <Default Extension="gif" ContentType="image/gif"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  $contentOverrides
</Types>"""
            )
            writeEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""
            )
            writeEntry(
                "ppt/_rels/presentation.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$presRels</Relationships>"""
            )
            writeEntry(
                "ppt/presentation.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <p:sldSz cx="$slideW" cy="$slideH"/>
  <p:sldIdLst>$sldIdLst</p:sldIdLst>
</p:presentation>"""
            )
        }
        return baos.toByteArray()
    }

    // -----------------------------
    // MARKDOWN <-> HTML
    // -----------------------------
    fun markdownToHtml(md: String, title: String): String {
        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>")
        sb.append(escapeXml(title))
        sb.append("</title></head><body>\n")
        for (line in md.lines()) {
            val t = line.trimEnd()
            when {
                t.startsWith("### ") -> sb.append("<h3>").append(inlineMdToHtml(t.removePrefix("### "))).append("</h3>\n")
                t.startsWith("## ") -> sb.append("<h2>").append(inlineMdToHtml(t.removePrefix("## "))).append("</h2>\n")
                t.startsWith("# ") -> sb.append("<h1>").append(inlineMdToHtml(t.removePrefix("# "))).append("</h1>\n")
                t.startsWith("- ") || t.startsWith("* ") -> sb.append("<p>• ").append(inlineMdToHtml(t.drop(2))).append("</p>\n")
                t.startsWith("> ") -> sb.append("<blockquote>").append(inlineMdToHtml(t.drop(2))).append("</blockquote>\n")
                t.isNotBlank() -> sb.append("<p>").append(inlineMdToHtml(t)).append("</p>\n")
            }
        }
        sb.append("</body></html>")
        return sb.toString()
    }

    private fun inlineMdToHtml(raw: String): String {
        var s = escapeXml(raw)
        s = s.replace(Regex("\\*\\*(.+?)\\*\\*")) { "<b>${it.groupValues[1]}</b>" }
        s = s.replace(Regex("`(.+?)`")) { "<code>${it.groupValues[1]}</code>" }
        return s
    }

    fun htmlToMarkdown(html: String): String {
        val stripped = html.replace(Regex("(?is)<(script|style)(?:\\s[^>]*)?>.*?</\\1>"), "")
        return stripped
            .replace(Regex("(?is)<h1(?:\\s[^>]*)?>(.*?)</h1>")) { "\n# ${stripTags(it.groupValues[1])}\n" }
            .replace(Regex("(?is)<h2(?:\\s[^>]*)?>(.*?)</h2>")) { "\n## ${stripTags(it.groupValues[1])}\n" }
            .replace(Regex("(?is)<h3(?:\\s[^>]*)?>(.*?)</h3>")) { "\n### ${stripTags(it.groupValues[1])}\n" }
            .replace(Regex("(?is)<li(?:\\s[^>]*)?>(.*?)</li>")) { "\n- ${stripTags(it.groupValues[1])}" }
            .replace(Regex("(?is)<blockquote(?:\\s[^>]*)?>(.*?)</blockquote>")) { "\n> ${stripTags(it.groupValues[1])}\n" }
            .replace(Regex("(?is)<(?:b|strong)(?:\\s[^>]*)?>(.*?)</(?:b|strong)>")) { "**${stripTags(it.groupValues[1])}**" }
            .replace(Regex("(?is)<code(?:\\s[^>]*)?>(.*?)</code>")) { "`${stripTags(it.groupValues[1])}`" }
            .replace(Regex("(?is)<(?:p|br|div|tr)(?:\\s[^>]*)?>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .let { decodeHtmlEntitiesOnce(it) }
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .trim()
    }

    private fun decodeHtmlEntitiesOnce(raw: String): String {
        return Regex("&(#\\d+|#x[0-9A-Fa-f]+|[A-Za-z]+);").replace(raw) { m ->
            val entity = m.groupValues[1]
            when {
                entity.startsWith("#x", ignoreCase = true) -> {
                    entity.substring(2).toIntOrNull(16)?.takeIf { it in 32..0x10FFFF }
                        ?.let { String(Character.toChars(it)) } ?: m.value
                }
                entity.startsWith("#") -> {
                    entity.substring(1).toIntOrNull()?.takeIf { it in 32..0x10FFFF }
                        ?.let { String(Character.toChars(it)) } ?: m.value
                }
                else -> when (entity.lowercase(Locale.ROOT)) {
                    "amp" -> "&"
                    "lt" -> "<"
                    "gt" -> ">"
                    "quot" -> "\""
                    "nbsp" -> " "
                    "apos" -> "'"
                    "ndash" -> "-"
                    "mdash" -> "—"
                    "bull" -> "•"
                    else -> m.value
                }
            }
        }
    }

    private fun stripTags(s: String): String = s.replace(Regex("<[^>]+>"), "").trim()

    private fun inspectImageDimensions(name: String, bytes: ByteArray): Triple<String, Long, Long> {
        val defaultW = 5486400L
        var w = 0
        var h = 0
        val ext = when {
            bytes.size >= 24 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() -> {
                w = ((bytes[16].toInt() and 0xFF) shl 24) or ((bytes[17].toInt() and 0xFF) shl 16) or
                    ((bytes[18].toInt() and 0xFF) shl 8) or (bytes[19].toInt() and 0xFF)
                h = ((bytes[20].toInt() and 0xFF) shl 24) or ((bytes[21].toInt() and 0xFF) shl 16) or
                    ((bytes[22].toInt() and 0xFF) shl 8) or (bytes[23].toInt() and 0xFF)
                "png"
            }
            bytes.size >= 30 && bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() -> {
                when {
                    bytes[12] == 'V'.code.toByte() && bytes[15] == 'X'.code.toByte() && bytes.size >= 30 -> {
                        w = 1 + ((bytes[24].toInt() and 0xFF) or ((bytes[25].toInt() and 0xFF) shl 8) or ((bytes[26].toInt() and 0xFF) shl 16))
                        h = 1 + ((bytes[27].toInt() and 0xFF) or ((bytes[28].toInt() and 0xFF) shl 8) or ((bytes[29].toInt() and 0xFF) shl 16))
                    }
                    bytes[12] == 'V'.code.toByte() && bytes[15] == ' '.code.toByte() && bytes.size >= 30 &&
                        bytes[23] == 0x9D.toByte() && bytes[24] == 0x01.toByte() && bytes[25] == 0x2A.toByte() -> {
                        w = ((bytes[26].toInt() and 0xFF) or ((bytes[27].toInt() and 0xFF) shl 8)) and 0x3FFF
                        h = ((bytes[28].toInt() and 0xFF) or ((bytes[29].toInt() and 0xFF) shl 8)) and 0x3FFF
                    }
                    bytes[12] == 'V'.code.toByte() && bytes[15] == 'L'.code.toByte() && bytes.size >= 25 &&
                        bytes[20] == 0x2F.toByte() -> {
                        val b0 = bytes[21].toInt() and 0xFF
                        val b1 = bytes[22].toInt() and 0xFF
                        val b2 = bytes[23].toInt() and 0xFF
                        val b3 = bytes[24].toInt() and 0xFF
                        w = 1 + (b0 or ((b1 and 0x3F) shl 8))
                        h = 1 + (((b1 shr 6) and 0x03) or (b2 shl 2) or ((b3 and 0x0F) shl 10))
                    }
                }
                "webp"
            }
            bytes.size >= 10 && bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte() -> {
                w = (bytes[6].toInt() and 0xFF) or ((bytes[7].toInt() and 0xFF) shl 8)
                h = (bytes[8].toInt() and 0xFF) or ((bytes[9].toInt() and 0xFF) shl 8)
                "gif"
            }
            else -> {
                var i = 2
                while (i + 9 < bytes.size) {
                    if (bytes[i] != 0xFF.toByte()) break
                    val marker = bytes[i + 1].toInt() and 0xFF
                    if (marker == 0xC0 || marker == 0xC2) {
                        h = ((bytes[i + 5].toInt() and 0xFF) shl 8) or (bytes[i + 6].toInt() and 0xFF)
                        w = ((bytes[i + 7].toInt() and 0xFF) shl 8) or (bytes[i + 8].toInt() and 0xFF)
                        break
                    }
                    val segLen = ((bytes[i + 2].toInt() and 0xFF) shl 8) or (bytes[i + 3].toInt() and 0xFF)
                    if (segLen < 2) break
                    i += 2 + segLen
                }
                val fromName = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (fromName == "jpeg") "jpeg" else "jpg"
            }
        }
        val hEmu = if (w > 0 && h > 0) {
            ((defaultW.toDouble() * h.toDouble()) / w.toDouble()).roundToLong().coerceIn(914400L, 7772400L)
        } else {
            4114800L
        }
        return Triple(ext, defaultW, hEmu)
    }
}
