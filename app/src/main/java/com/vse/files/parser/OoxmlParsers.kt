package com.vse.files.parser

import com.vse.files.domain.ArchiveGuard
import com.vse.files.domain.ArchiveGuardState
import com.vse.files.domain.GuardDecision
import com.vse.files.domain.MiniXmlPull
import com.vse.files.domain.XmlToken
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlin.math.max

/**
 * Pure-Kotlin OOXML parsers for Word (.docx), Excel (.xlsx), and PowerPoint (.pptx)
 * built on ZipInputStream + ArchiveGuard + MiniXmlPull. Zero POI/native dependencies.
 */
object OoxmlParsers {

    data class SafeZipContents(
        val entries: LinkedHashMap<String, ByteArray>,
        val entryInfos: List<ArchiveEntryInfo>,
        val totalBytes: Long,
        val truncated: Boolean,
        val rejectionWarning: String?
    )

    fun readSafeZip(input: InputStream, captureBytes: Boolean = true): Result<SafeZipContents> {
        return runCatching {
            val map = LinkedHashMap<String, ByteArray>()
            val infos = ArrayList<ArchiveEntryInfo>()
            var state = ArchiveGuardState()
            var truncated = false
            var warning: String? = null
            val buffer = ByteArray(8192)

            ZipInputStream(input).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val rawName = entry.name
                    if (entry.isDirectory) {
                        val clean = ArchiveGuard.sanitizeEntryPath(rawName.trimEnd('/'))
                        if (clean != null) {
                            infos.add(ArchiveEntryInfo(clean, true, 0L, 0L))
                        }
                        zis.closeEntry()
                        continue
                    }

                    // Stream entry while strictly counting actual decompressed bytes
                    val baos = if (captureBytes) ByteArrayOutputStream() else null
                    var actualSize = 0L
                    var entryRejected = false
                    while (true) {
                        val read = zis.read(buffer)
                        if (read <= 0) break
                        actualSize += read
                        if (actualSize > ArchiveGuard.MAX_SINGLE_ENTRY_BYTES ||
                            state.totalUncompressedBytes + actualSize > ArchiveGuard.MAX_TOTAL_BYTES
                        ) {
                            warning = if (actualSize > ArchiveGuard.MAX_SINGLE_ENTRY_BYTES) {
                                "Archive size guard stopped extraction at 16 MB entry limit"
                            } else {
                                "Archive size guard stopped extraction at 32 MB limit"
                            }
                            truncated = true
                            entryRejected = true
                            break
                        }
                        baos?.write(buffer, 0, read)
                    }
                    zis.closeEntry()

                    if (entryRejected) break

                    when (val decision = ArchiveGuard.acceptEntry(state, rawName, actualSize)) {
                        is GuardDecision.Rejected -> {
                            warning = decision.reason
                            truncated = true
                            if (decision.reason.contains("entries limit")) break
                        }
                        is GuardDecision.Accepted -> {
                            state = decision.nextState
                            infos.add(
                                ArchiveEntryInfo(
                                    path = decision.sanitizedPath,
                                    isDirectory = false,
                                    uncompressedSize = actualSize,
                                    compressedSize = entry.compressedSize.coerceAtLeast(0L)
                                )
                            )
                            if (captureBytes && baos != null) {
                                map[decision.sanitizedPath] = baos.toByteArray()
                            }
                        }
                    }
                }
            }

            SafeZipContents(
                entries = map,
                entryInfos = infos,
                totalBytes = state.totalUncompressedBytes,
                truncated = truncated,
                rejectionWarning = warning
            )
        }
    }

    fun parseRels(xmlBytes: ByteArray?): Map<String, String> {
        if (xmlBytes == null) return emptyMap()
        val rels = LinkedHashMap<String, String>()
        MiniXmlPull.parseStreaming(xmlBytes.decodeToString()) { token ->
            if (token is XmlToken.StartTag && token.localName == "Relationship") {
                val id = token.attributes["Id"] ?: return@parseStreaming
                val target = token.attributes["Target"] ?: return@parseStreaming
                rels[id] = target
            }
        }
        return rels
    }

    private fun resolveRelativeTarget(baseDir: String, target: String): String {
        val clean = target.replace('\\', '/')
        if (clean.startsWith("/")) return clean.trimStart('/')
        val combined = if (baseDir.isEmpty()) clean else "$baseDir/$clean"
        val out = ArrayList<String>()
        for (seg in combined.split('/')) {
            when (seg) {
                "", "." -> Unit
                ".." -> if (out.isNotEmpty()) out.removeAt(out.lastIndex)
                else -> out.add(seg)
            }
        }
        return out.joinToString("/")
    }

    // -----------------------------
    // WORD (.docx)
    // -----------------------------
    fun parseDocx(meta: DocumentMeta, zip: SafeZipContents): ParsedDocument {
        val docBytes = zip.entries["word/document.xml"]
            ?: return ParsedDocument.ErrorDoc(
                meta = meta,
                message = "Missing word/document.xml inside DOCX package."
            )

        val rels = parseRels(zip.entries["word/_rels/document.xml.rels"])
        val numFormats = parseWordNumberingFormats(zip.entries["word/numbering.xml"])
        val blocks = ArrayList<WordBlock>()

        class TableFrame {
            val rows = ArrayList<List<String>>()
            var currentRow = ArrayList<String>()
            var inCell = false
            val cellText = StringBuilder()
        }
        val tableStack = ArrayDeque<TableFrame>()

        var inParagraph = false
        var pStyle = ""
        var isBullet = false
        var pageBreakBefore = false
        var numId = ""
        var ilvl = 0
        val currentRuns = ArrayList<TextRun>()

        var inRun = false
        var runBold = false
        var runItalic = false
        var runUnderline = false
        var runColorHex: String? = null
        var runFontSizeSp: Float? = null
        var inText = false
        var activeChangeType = ChangeType.NONE
        var activeChangeAuthor = ""
        var pendingWrapMode = ImageWrapMode.INLINE
        var pendingAlign = "left"
        val runText = StringBuilder()
        var listCounter = 0
        var lastNumId = ""

        fun flushRun() {
            if (runText.isNotEmpty()) {
                currentRuns.add(
                    TextRun(
                        text = runText.toString(),
                        bold = runBold,
                        italic = runItalic,
                        underline = runUnderline,
                        fontSizeSp = runFontSizeSp,
                        colorHex = runColorHex,
                        changeType = activeChangeType,
                        changeAuthor = activeChangeAuthor
                    )
                )
                runText.clear()
            }
        }

        fun flushParagraph() {
            flushRun()
            val mergedText = currentRuns.joinToString("") { it.text }
            val activeCellFrame = tableStack.lastOrNull()?.takeIf { it.inCell }
            if (activeCellFrame != null) {
                if (activeCellFrame.cellText.isNotEmpty() && mergedText.isNotBlank()) {
                    activeCellFrame.cellText.append('\n')
                }
                activeCellFrame.cellText.append(mergedText.trim())
            } else if (mergedText.isNotEmpty() || currentRuns.isNotEmpty() || pageBreakBefore) {
                val headingLevel = parseHeadingLevel(pStyle)
                if (headingLevel > 0) {
                    listCounter = 0
                    lastNumId = ""
                    blocks.add(WordBlock.Heading(headingLevel, currentRuns.toList()))
                } else {
                    val orderedIndex = if (!isBullet && numId.isNotEmpty() && numId != "0") {
                        if (numId != lastNumId) {
                            listCounter = 0
                            lastNumId = numId
                        }
                        ++listCounter
                    } else {
                        listCounter = 0
                        lastNumId = ""
                        null
                    }
                    blocks.add(
                        WordBlock.Paragraph(
                            runs = currentRuns.toList(),
                            isBullet = isBullet,
                            listIndex = orderedIndex,
                            indentLevel = ilvl,
                            pageBreakBefore = pageBreakBefore
                        )
                    )
                }
            }
            currentRuns.clear()
            inParagraph = false
            pStyle = ""
            isBullet = false
            pageBreakBefore = false
            numId = ""
            ilvl = 0
        }

        MiniXmlPull.parseStreaming(docBytes.decodeToString()) { tok ->
            when (tok) {
                is XmlToken.StartTag -> {
                    when (tok.localName) {
                        "tbl" -> if (!tok.isSelfClosing) {
                            tableStack.addLast(TableFrame())
                        }
                        "tr" -> if (!tok.isSelfClosing) {
                            tableStack.lastOrNull()?.let { it.currentRow = ArrayList() }
                        }
                        "tc" -> if (!tok.isSelfClosing) {
                            tableStack.lastOrNull()?.let { frame ->
                                frame.inCell = true
                                frame.cellText.clear()
                            }
                        }
                        "p" -> {
                            inParagraph = true
                            pStyle = ""
                            isBullet = false
                            pageBreakBefore = false
                            numId = ""
                            ilvl = 0
                            currentRuns.clear()
                        }
                        "pageBreakBefore" -> if (inParagraph) {
                            val v = tok.attributes["val"] ?: tok.attributes["w:val"]
                            if (v == null || (v != "0" && v != "false")) pageBreakBefore = true
                        }
                        "pStyle" -> if (inParagraph) {
                            pStyle = tok.attributes["val"] ?: ""
                        }
                        "numId" -> if (inParagraph) {
                            numId = tok.attributes["val"] ?: ""
                            if (numId.isNotEmpty() && numId != "0") {
                                val fmt = numFormats[numId]
                                isBullet = fmt == null || fmt == "bullet"
                            }
                        }
                        "ilvl" -> if (inParagraph) {
                            ilvl = tok.attributes["val"]?.toIntOrNull() ?: 0
                        }
                        "ins" -> {
                            activeChangeType = ChangeType.INSERT
                            activeChangeAuthor = tok.attributes["author"] ?: tok.attributes["w:author"] ?: ""
                        }
                        "del" -> {
                            activeChangeType = ChangeType.DELETE
                            activeChangeAuthor = tok.attributes["author"] ?: tok.attributes["w:author"] ?: ""
                        }
                        "anchor" -> {
                            pendingWrapMode = ImageWrapMode.TOP_BOTTOM
                            pendingAlign = "left"
                        }
                        "inline" -> {
                            pendingWrapMode = ImageWrapMode.INLINE
                            pendingAlign = "left"
                        }
                        "wrapSquare", "wrapTight", "wrapThrough" -> {
                            pendingWrapMode = ImageWrapMode.SQUARE
                        }
                        "wrapTopAndBottom" -> {
                            pendingWrapMode = ImageWrapMode.TOP_BOTTOM
                        }
                        "r" -> {
                            inRun = true
                            runBold = false
                            runItalic = false
                            runUnderline = false
                            runColorHex = null
                            runFontSizeSp = null
                            runText.clear()
                        }
                        "b" -> if (inRun) {
                            val v = tok.attributes["val"]
                            runBold = v == null || (v != "0" && v != "false")
                        }
                        "i" -> if (inRun) {
                            val v = tok.attributes["val"]
                            runItalic = v == null || (v != "0" && v != "false")
                        }
                        "u" -> if (inRun) {
                            val v = tok.attributes["val"]
                            runUnderline = v != "none"
                        }
                        "color" -> if (inRun) {
                            val v = tok.attributes["val"] ?: tok.attributes["w:val"]
                            if (!v.isNullOrBlank() && !v.equals("auto", true)) {
                                runColorHex = v.removePrefix("#")
                            }
                        }
                        "sz" -> if (inRun) {
                            val v = tok.attributes["val"] ?: tok.attributes["w:val"]
                            v?.toFloatOrNull()?.let { halfPts -> runFontSizeSp = (halfPts / 2f).coerceIn(7f, 48f) }
                        }
                        "t", "delText", "instrText" -> if (inRun && (tok.localName == "t" || tok.localName == "delText")) {
                            inText = true
                        }
                        "br" -> if (inRun) {
                            val brType = tok.attributes["type"] ?: tok.attributes["w:type"]
                            if (brType.equals("page", ignoreCase = true)) {
                                pageBreakBefore = true
                            } else {
                                runText.append('\n')
                            }
                        }
                        "tab" -> if (inRun) {
                            runText.append("    ")
                        }
                        "blip" -> {
                            val rId = tok.attributes["embed"] ?: tok.attributes["r:embed"]
                            if (rId != null) {
                                val relTarget = rels[rId]
                                if (relTarget != null) {
                                    val resolved = resolveRelativeTarget("word", relTarget)
                                    val imgBytes = zip.entries[resolved]
                                    if (imgBytes != null && imgBytes.isNotEmpty()) {
                                        blocks.add(
                                            WordBlock.EmbeddedImage(
                                                name = resolved.substringAfterLast('/'),
                                                bytes = imgBytes,
                                                wrapMode = pendingWrapMode,
                                                align = pendingAlign
                                            )
                                        )
                                        pendingWrapMode = ImageWrapMode.INLINE
                                        pendingAlign = "left"
                                    }
                                }
                            }
                        }
                    }
                    if (tok.isSelfClosing) {
                        if (tok.localName == "t" || tok.localName == "delText") inText = false
                        if (tok.localName == "p") flushParagraph()
                    }
                }
                is XmlToken.Text -> {
                    if (inRun && inText) {
                        runText.append(tok.content)
                    } else if (tok.content.trim() in setOf("left", "center", "right")) {
                        pendingAlign = tok.content.trim()
                    }
                }
                is XmlToken.EndTag -> {
                    when (tok.localName) {
                        "t", "delText" -> inText = false
                        "ins", "del" -> {
                            flushRun()
                            activeChangeType = ChangeType.NONE
                            activeChangeAuthor = ""
                        }
                        "r" -> {
                            flushRun()
                            inRun = false
                        }
                        "p" -> flushParagraph()
                        "tc" -> {
                            val frame = tableStack.lastOrNull()
                            if (frame != null && frame.inCell) {
                                frame.inCell = false
                                frame.currentRow.add(frame.cellText.toString().trim())
                                frame.cellText.clear()
                            }
                        }
                        "tr" -> {
                            val frame = tableStack.lastOrNull()
                            if (frame != null) {
                                if (frame.currentRow.isNotEmpty()) {
                                    frame.rows.add(frame.currentRow.toList())
                                }
                                frame.currentRow = ArrayList()
                            }
                        }
                        "tbl" -> {
                            val finished = tableStack.removeLastOrNull()
                            if (finished != null && finished.rows.isNotEmpty()) {
                                val parent = tableStack.lastOrNull()
                                if (parent != null && parent.inCell) {
                                    val nestedText = finished.rows.joinToString("\n") { row ->
                                        row.joinToString(" | ")
                                    }
                                    if (nestedText.isNotBlank()) {
                                        if (parent.cellText.isNotEmpty()) parent.cellText.append('\n')
                                        parent.cellText.append(nestedText)
                                    }
                                } else {
                                    blocks.add(WordBlock.Table(finished.rows.toList()))
                                }
                            }
                        }
                    }
                }
            }
        }

        val headerText = extractPlainXmlText(
            zip.entries.entries.firstOrNull { it.key.startsWith("word/header") && it.key.endsWith(".xml") }?.value
        )
        val footerEntry = zip.entries.entries.firstOrNull { it.key.startsWith("word/footer") && it.key.endsWith(".xml") }?.value
        val footerRawXml = footerEntry?.decodeToString().orEmpty()
        val showPageNum = footerRawXml.contains("PAGE", ignoreCase = true)
        val footerText = extractPlainXmlText(footerEntry)
            .replace(Regex("\\s*·?\\s*Page\\s*1?\\s*$", RegexOption.IGNORE_CASE), "")
            .trim()
        val footnotes = parseWordFootnotes(zip.entries["word/footnotes.xml"])

        return ParsedDocument.WordDoc(
            meta = meta,
            blocks = blocks,
            notice = zip.rejectionWarning,
            headerText = headerText,
            footerText = footerText,
            showPageNumberInFooter = showPageNum,
            footnotes = footnotes
        )
    }

    private fun extractPlainXmlText(bytes: ByteArray?): String {
        if (bytes == null) return ""
        val sb = StringBuilder()
        var inT = false
        MiniXmlPull.parseStreaming(bytes.decodeToString()) { tok ->
            when (tok) {
                is XmlToken.StartTag -> if (tok.localName == "t") inT = true
                is XmlToken.Text -> if (inT) sb.append(tok.content)
                is XmlToken.EndTag -> if (tok.localName == "t") inT = false
            }
        }
        return sb.toString().trim()
    }

    private fun parseWordFootnotes(bytes: ByteArray?): List<WordFootnote> {
        if (bytes == null) return emptyList()
        val out = ArrayList<WordFootnote>()
        var curId: Int? = null
        var inT = false
        val buf = StringBuilder()
        MiniXmlPull.parseStreaming(bytes.decodeToString()) { tok ->
            when (tok) {
                is XmlToken.StartTag -> {
                    when (tok.localName) {
                        "footnote" -> {
                            val id = (tok.attributes["id"] ?: tok.attributes["w:id"])?.toIntOrNull()
                            if (id != null && id > 0) {
                                curId = id
                                buf.clear()
                            }
                        }
                        "t" -> if (curId != null) inT = true
                    }
                }
                is XmlToken.Text -> if (curId != null && inT) buf.append(tok.content)
                is XmlToken.EndTag -> {
                    when (tok.localName) {
                        "t" -> inT = false
                        "footnote" -> {
                            val id = curId
                            val text = buf.toString().trim()
                            if (id != null && text.isNotEmpty()) {
                                out.add(WordFootnote(id, text))
                            }
                            curId = null
                        }
                    }
                }
            }
        }
        return out
    }

    private fun parseWordNumberingFormats(bytes: ByteArray?): Map<String, String> {
        if (bytes == null) return emptyMap()
        val abstractFmt = HashMap<String, String>()
        val numToAbstract = HashMap<String, String>()
        var currentAbsId: String? = null
        var currentNumId: String? = null

        MiniXmlPull.parseStreaming(bytes.decodeToString()) { tok ->
            when (tok) {
                is XmlToken.StartTag -> when (tok.localName) {
                    "abstractNum" -> currentAbsId = tok.attributes["abstractNumId"]
                    "numFmt" -> if (currentAbsId != null && !abstractFmt.containsKey(currentAbsId)) {
                        tok.attributes["val"]?.let { abstractFmt[currentAbsId!!] = it }
                    }
                    "num" -> currentNumId = tok.attributes["numId"]
                    "abstractNumId" -> if (currentNumId != null) {
                        tok.attributes["val"]?.let { numToAbstract[currentNumId!!] = it }
                    }
                }
                is XmlToken.EndTag -> when (tok.localName) {
                    "abstractNum" -> currentAbsId = null
                    "num" -> currentNumId = null
                }
                else -> Unit
            }
        }
        val result = HashMap<String, String>()
        for ((numId, absId) in numToAbstract) {
            abstractFmt[absId]?.let { result[numId] = it }
        }
        return result
    }

    private fun parseHeadingLevel(style: String): Int {
        val lower = style.lowercase()
        return when {
            lower == "title" -> 1
            lower == "subtitle" -> 2
            lower.startsWith("heading") -> lower.removePrefix("heading").trim().toIntOrNull()?.coerceIn(1, 6) ?: 1
            lower.startsWith("h") && lower.length == 2 -> lower[1].digitToIntOrNull()?.coerceIn(1, 6) ?: 0
            else -> 0
        }
    }

    // -----------------------------
    // EXCEL (.xlsx)
    // -----------------------------
    fun parseXlsx(meta: DocumentMeta, zip: SafeZipContents): ParsedDocument {
        val workbookBytes = zip.entries["xl/workbook.xml"]
            ?: return ParsedDocument.ErrorDoc(
                meta = meta,
                message = "Missing xl/workbook.xml inside XLSX package."
            )

        val sharedStrings = parseSharedStrings(zip.entries["xl/sharedStrings.xml"])
        val themeColors = parseThemeColors(zip.entries["xl/theme/theme1.xml"])
        val styles = parseXlsxStyles(zip.entries["xl/styles.xml"], themeColors)
        val wbRels = parseRels(zip.entries["xl/_rels/workbook.xml.rels"])

        val sheetDescriptors = ArrayList<Pair<String, String>>()
        MiniXmlPull.parseStreaming(workbookBytes.decodeToString()) { tok ->
            if (tok is XmlToken.StartTag && tok.localName == "sheet") {
                val name = tok.attributes["name"] ?: "Sheet"
                val rId = tok.attributes["id"] ?: tok.attributes["r:id"]
                val target = rId?.let { wbRels[it] }
                if (target != null) {
                    sheetDescriptors.add(name to resolveRelativeTarget("xl", target))
                }
            }
        }

        if (sheetDescriptors.isEmpty()) {
            zip.entries.keys
                .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
                .sorted()
                .forEachIndexed { idx, path -> sheetDescriptors.add("Sheet ${idx + 1}" to path) }
        }

        val sheets = sheetDescriptors.map { (name, path) ->
            val xml = zip.entries[path]?.decodeToString()
            if (xml == null) {
                SheetData(name = name, maxRow = 0, maxCol = 0, rows = emptyList())
            } else {
                val fileName = path.substringAfterLast('/')
                val dir = path.substringBeforeLast('/', "xl/worksheets")
                val sheetRels = parseRels(zip.entries["$dir/_rels/$fileName.rels"])
                parseXlsxSheet(name, xml, sharedStrings, styles, sheetRels)
            }
        }

        return ParsedDocument.SpreadsheetDoc(
            meta = meta,
            sheets = sheets,
            notice = zip.rejectionWarning
        )
    }

    private fun parseSharedStrings(bytes: ByteArray?): List<String> {
        if (bytes == null) return emptyList()
        val list = ArrayList<String>(128)
        var inSi = false
        var inT = false
        var skipPhonetic = false
        val sb = StringBuilder()

        MiniXmlPull.parseStreaming(bytes.decodeToString()) { tok ->
            when (tok) {
                is XmlToken.StartTag -> when (tok.localName) {
                    "si" -> {
                        inSi = true
                        sb.clear()
                    }
                    "rPh" -> skipPhonetic = true
                    "t" -> if (inSi && !skipPhonetic && !tok.isSelfClosing) inT = true
                }
                is XmlToken.Text -> if (inSi && inT && !skipPhonetic) sb.append(tok.content)
                is XmlToken.EndTag -> when (tok.localName) {
                    "t" -> inT = false
                    "rPh" -> skipPhonetic = false
                    "si" -> {
                        list.add(sb.toString())
                        inSi = false
                    }
                }
            }
        }
        return list
    }

    private data class XlsxFontSpec(
        val sizePt: Float = 10f,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val strike: Boolean = false,
        val colorHex: String? = null
    )

    private data class XlsxStyles(
        val customNumFmts: Map<Int, String>,
        val xfNumFmtIds: List<Int>,
        val resolvedStyles: List<SheetCellStyle>
    )

    private fun parseBorderKind(raw: String?): CellBorderKind = when (raw?.lowercase()) {
        "thin" -> CellBorderKind.THIN
        "medium", "mediumdashed", "mediumdashdot", "mediumdashdotdot", "slantdashdot" -> CellBorderKind.MEDIUM
        "thick" -> CellBorderKind.THICK
        "double" -> CellBorderKind.DOUBLE
        "dashed", "dashdot", "dashdotdot" -> CellBorderKind.DASHED
        "dotted" -> CellBorderKind.DOTTED
        "hair" -> CellBorderKind.HAIR
        else -> CellBorderKind.NONE
    }

    private fun attrBoolOn(attrs: Map<String, String>): Boolean {
        val v = attrs["val"]?.lowercase()
        return v == null || (v != "0" && v != "false" && v != "none")
    }

    private fun resolveXmlColor(attrs: Map<String, String>, themeColors: Map<String, String>): String? {
        if (attrs["auto"] == "1") return null
        return com.vse.files.domain.XlsxColorRules.resolveColor(
            rgb = attrs["rgb"],
            themeIndex = attrs["theme"]?.toIntOrNull(),
            indexed = attrs["indexed"]?.toIntOrNull(),
            tint = attrs["tint"]?.toFloatOrNull(),
            themeColors = themeColors
        )
    }

    private fun parseXlsxStyles(bytes: ByteArray?, themeColors: Map<String, String>): XlsxStyles {
        if (bytes == null) return XlsxStyles(emptyMap(), emptyList(), emptyList())
        val fmts = HashMap<Int, String>()
        val xfs = ArrayList<Int>()
        val resolvedStyles = ArrayList<SheetCellStyle>()
        val fonts = ArrayList<XlsxFontSpec>()
        val fills = ArrayList<String?>()
        val borders = ArrayList<SheetCellBorders?>()

        var inNumFmts = false
        var inFonts = false
        var inFont = false
        var fSize = 10f; var fBold = false; var fItalic = false; var fUnder = false; var fStrike = false; var fColor: String? = null

        var inFills = false
        var inFill = false
        var patternSolid = false
        var fillFgHex: String? = null

        var inBorders = false
        var inBorder = false
        var curEdgeName = ""
        var bLeft = SheetBorderEdge(); var bTop = SheetBorderEdge(); var bRight = SheetBorderEdge(); var bBottom = SheetBorderEdge()
        var curEdgeKind = CellBorderKind.NONE
        var curEdgeColor: String? = null

        var inCellXfs = false
        var inXf = false
        var xfNumFmt = 0; var xfFontId = 0; var xfFillId = 0; var xfBorderId = 0
        var xfApplyFont = true; var xfApplyFill = true; var xfApplyBorder = true; var xfApplyAlign = true
        var xfHAlign = ""; var xfVAlign = "bottom"; var xfWrap = false

        fun flagNotDisabled(attrs: Map<String, String>, key: String): Boolean {
            val v = attrs[key]?.lowercase() ?: return true
            return v != "0" && v != "false"
        }

        MiniXmlPull.parseStreaming(bytes.decodeToString()) { tok ->
            when (tok) {
                is XmlToken.StartTag -> when (tok.localName) {
                    "numFmts" -> if (!tok.isSelfClosing) inNumFmts = true
                    "numFmt" -> if (inNumFmts) {
                        val id = tok.attributes["numFmtId"]?.toIntOrNull()
                        val code = tok.attributes["formatCode"]
                        if (id != null && code != null) fmts[id] = code
                    }
                    "fonts" -> if (!tok.isSelfClosing) inFonts = true
                    "font" -> if (inFonts) {
                        if (tok.isSelfClosing) {
                            fonts.add(XlsxFontSpec())
                        } else {
                            inFont = true
                            fSize = 10f; fBold = false; fItalic = false; fUnder = false; fStrike = false; fColor = null
                        }
                    }
                    "sz" -> if (inFont) tok.attributes["val"]?.toFloatOrNull()?.takeIf { it in 5f..72f }?.let { fSize = it }
                    "b" -> if (inFont) fBold = attrBoolOn(tok.attributes)
                    "i" -> if (inFont) fItalic = attrBoolOn(tok.attributes)
                    "u" -> if (inFont) fUnder = attrBoolOn(tok.attributes)
                    "strike" -> if (inFont) fStrike = attrBoolOn(tok.attributes)
                    "color" -> {
                        val hex = resolveXmlColor(tok.attributes, themeColors)
                        when {
                            inFont -> fColor = hex
                            inBorder && curEdgeName.isNotEmpty() -> curEdgeColor = hex
                        }
                    }
                    "fills" -> if (!tok.isSelfClosing) inFills = true
                    "fill" -> if (inFills) {
                        if (tok.isSelfClosing) {
                            fills.add(null)
                        } else {
                            inFill = true; patternSolid = false; fillFgHex = null
                        }
                    }
                    "patternFill" -> if (inFill) {
                        patternSolid = tok.attributes["patternType"].equals("solid", ignoreCase = true)
                    }
                    "fgColor" -> if (inFill && patternSolid) {
                        fillFgHex = resolveXmlColor(tok.attributes, themeColors)
                    }
                    "borders" -> if (!tok.isSelfClosing) inBorders = true
                    "border" -> if (inBorders) {
                        bLeft = SheetBorderEdge(); bTop = SheetBorderEdge(); bRight = SheetBorderEdge(); bBottom = SheetBorderEdge()
                        curEdgeName = ""
                        if (tok.isSelfClosing) borders.add(null) else inBorder = true
                    }
                    "left", "right", "top", "bottom" -> if (inBorder) {
                        curEdgeKind = parseBorderKind(tok.attributes["style"])
                        curEdgeColor = null
                        if (tok.isSelfClosing) {
                            val e = SheetBorderEdge(curEdgeKind, null)
                            when (tok.localName) {
                                "left" -> bLeft = e
                                "right" -> bRight = e
                                "top" -> bTop = e
                                "bottom" -> bBottom = e
                            }
                            curEdgeName = ""
                        } else {
                            curEdgeName = tok.localName
                        }
                    }
                    "cellXfs" -> if (!tok.isSelfClosing) inCellXfs = true
                    "xf" -> if (inCellXfs) {
                        xfNumFmt = tok.attributes["numFmtId"]?.toIntOrNull() ?: 0
                        xfFontId = tok.attributes["fontId"]?.toIntOrNull() ?: 0
                        xfFillId = tok.attributes["fillId"]?.toIntOrNull() ?: 0
                        xfBorderId = tok.attributes["borderId"]?.toIntOrNull() ?: 0
                        xfApplyFont = flagNotDisabled(tok.attributes, "applyFont")
                        xfApplyFill = flagNotDisabled(tok.attributes, "applyFill")
                        xfApplyBorder = flagNotDisabled(tok.attributes, "applyBorder")
                        xfApplyAlign = flagNotDisabled(tok.attributes, "applyAlignment")
                        xfHAlign = ""; xfVAlign = "bottom"; xfWrap = false
                        if (tok.isSelfClosing) {
                            xfs.add(xfNumFmt)
                            val f = if (xfApplyFont) (fonts.getOrNull(xfFontId) ?: XlsxFontSpec()) else XlsxFontSpec()
                            resolvedStyles.add(
                                SheetCellStyle(
                                    fillHex = if (xfApplyFill) fills.getOrNull(xfFillId) else null,
                                    fontColorHex = f.colorHex,
                                    fontSizePt = f.sizePt,
                                    bold = f.bold,
                                    italic = f.italic,
                                    underline = f.underline,
                                    strike = f.strike,
                                    borders = if (xfApplyBorder) borders.getOrNull(xfBorderId) else null
                                )
                            )
                        } else {
                            inXf = true
                        }
                    }
                    "alignment" -> if (inXf && xfApplyAlign) {
                        xfHAlign = tok.attributes["horizontal"]?.lowercase().orEmpty()
                        xfVAlign = tok.attributes["vertical"]?.lowercase().orEmpty().ifBlank { "bottom" }
                        val w = tok.attributes["wrapText"]
                        xfWrap = w == "1" || w.equals("true", ignoreCase = true)
                    }
                }
                is XmlToken.EndTag -> when (tok.localName) {
                    "numFmts" -> inNumFmts = false
                    "font" -> if (inFont) {
                        fonts.add(XlsxFontSpec(fSize, fBold, fItalic, fUnder, fStrike, fColor))
                        inFont = false
                    }
                    "fonts" -> inFonts = false
                    "fill" -> if (inFill) {
                        fills.add(if (patternSolid) fillFgHex else null)
                        inFill = false
                    }
                    "fills" -> inFills = false
                    "left", "right", "top", "bottom" -> if (inBorder && curEdgeName == tok.localName) {
                        val e = SheetBorderEdge(curEdgeKind, curEdgeColor)
                        when (tok.localName) {
                            "left" -> bLeft = e
                            "right" -> bRight = e
                            "top" -> bTop = e
                            "bottom" -> bBottom = e
                        }
                        curEdgeName = ""
                    }
                    "border" -> if (inBorder) {
                        val hasAny = bLeft.kind != CellBorderKind.NONE || bTop.kind != CellBorderKind.NONE ||
                            bRight.kind != CellBorderKind.NONE || bBottom.kind != CellBorderKind.NONE
                        borders.add(if (hasAny) SheetCellBorders(bLeft, bTop, bRight, bBottom) else null)
                        inBorder = false
                    }
                    "borders" -> inBorders = false
                    "xf" -> if (inXf) {
                        xfs.add(xfNumFmt)
                        val f = if (xfApplyFont) (fonts.getOrNull(xfFontId) ?: XlsxFontSpec()) else XlsxFontSpec()
                        resolvedStyles.add(
                            SheetCellStyle(
                                fillHex = if (xfApplyFill) fills.getOrNull(xfFillId) else null,
                                fontColorHex = f.colorHex,
                                fontSizePt = f.sizePt,
                                bold = f.bold,
                                italic = f.italic,
                                underline = f.underline,
                                strike = f.strike,
                                hAlign = if (xfApplyAlign) xfHAlign else "",
                                vAlign = if (xfApplyAlign) xfVAlign else "bottom",
                                wrapText = if (xfApplyAlign) xfWrap else false,
                                borders = if (xfApplyBorder) borders.getOrNull(xfBorderId) else null
                            )
                        )
                        inXf = false
                    }
                    "cellXfs" -> inCellXfs = false
                }
                else -> Unit
            }
        }
        return XlsxStyles(fmts, xfs, resolvedStyles)
    }

    private fun hasVisibleCellStyle(style: SheetCellStyle?): Boolean {
        if (style == null) return false
        return style.fillHex != null || style.borders != null
    }

    private fun parseXlsxSheet(
        name: String,
        xml: String,
        sharedStrings: List<String>,
        styles: XlsxStyles,
        sheetRels: Map<String, String> = emptyMap(),
        maxRows: Int = 4000,
        maxCols: Int = 150
    ): SheetData {
        val sparseCells = HashMap<Long, SheetCell>()
        val colWidthsDp = HashMap<Int, Float>()
        val rowHeightsDp = HashMap<Int, Float>()
        val rawMerges = ArrayList<Pair<Pair<Int, Int>, Pair<Int, Int>>>()
        val hyperlinks = HashMap<Long, String>()

        var showGridlines = true
        var freezeRows = 0
        var freezeCols = 0
        var maxRowSeen = -1
        var maxColSeen = -1
        var autoRow = 0
        var autoCol = 0
        var truncated = false

        var inCell = false
        var cellRow = 0
        var cellCol = 0
        var cellType = ""
        var styleIdx = -1
        var inV = false
        var inF = false
        var inIsT = false
        val vBuf = StringBuilder()
        val fBuf = StringBuilder()
        val isBuf = StringBuilder()

        fun commitCell(rawV: String, formula: String?, isSelfClosedStyled: Boolean) {
            var isNum = false
            val display = if (isSelfClosedStyled) {
                ""
            } else {
                when (cellType) {
                    "s" -> {
                        val idx = rawV.trim().toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else rawV
                    }
                    "inlineStr" -> isBuf.toString()
                    "str", "e" -> rawV
                    "b" -> if (rawV.trim() == "1") "TRUE" else "FALSE"
                    else -> {
                        if (rawV.isNotEmpty()) {
                            val fmtId = styles.xfNumFmtIds.getOrNull(styleIdx) ?: 0
                            val fmtCode = styles.customNumFmts[fmtId]
                            val isDate = SpreadsheetEngine.isDateFormatId(fmtId, fmtCode)
                            isNum = !isDate && rawV.toDoubleOrNull() != null
                            SpreadsheetEngine.formatNumericCell(rawV, fmtId, fmtCode)
                        } else {
                            ""
                        }
                    }
                }
            }
            val cellStyle = if (styleIdx in styles.resolvedStyles.indices) styles.resolvedStyles[styleIdx] else null
            val keepEmptyStyled = display.isEmpty() && formula == null && hasVisibleCellStyle(cellStyle)
            if (display.isNotEmpty() || formula != null || keepEmptyStyled) {
                val key = (cellRow.toLong() shl 32) or (cellCol.toLong() and 0xFFFFFFFFL)
                val trimmedDisp = display.trim()
                val autoLink = if (
                    (trimmedDisp.startsWith("https://", true) || trimmedDisp.startsWith("http://", true)) &&
                    trimmedDisp.none { it.isWhitespace() }
                ) trimmedDisp else null
                sparseCells[key] = SheetCell(
                    row = cellRow,
                    col = cellCol,
                    displayValue = display,
                    formula = formula,
                    isHeader = cellRow == 0,
                    isNumeric = isNum,
                    styleIndex = if (styleIdx in styles.resolvedStyles.indices) styleIdx else -1,
                    hyperlink = autoLink
                )
                maxRowSeen = max(maxRowSeen, cellRow)
                maxColSeen = max(maxColSeen, cellCol)
            }
        }

        MiniXmlPull.parseStreaming(xml) { tok ->
            when (tok) {
                is XmlToken.StartTag -> when (tok.localName) {
                    "sheetView" -> {
                        val gl = tok.attributes["showGridLines"]
                        if (gl == "0" || gl.equals("false", true)) showGridlines = false
                    }
                    "pane" -> {
                        if (tok.attributes["state"].equals("frozen", true) || tok.attributes["state"].equals("frozenSplit", true)) {
                            freezeCols = (tok.attributes["xSplit"]?.toFloatOrNull()?.toInt() ?: 0).coerceIn(0, 10)
                            freezeRows = (tok.attributes["ySplit"]?.toFloatOrNull()?.toInt() ?: 0).coerceIn(0, 15)
                        }
                    }
                    "col" -> {
                        val minC = (tok.attributes["min"]?.toIntOrNull() ?: 1) - 1
                        val maxC = (tok.attributes["max"]?.toIntOrNull() ?: (minC + 1)) - 1
                        val hidden = tok.attributes["hidden"] == "1" || tok.attributes["hidden"].equals("true", true)
                        val wRaw = tok.attributes["width"]?.toFloatOrNull()
                        val wDp = when {
                            hidden || (wRaw != null && wRaw <= 0f) -> 0f
                            wRaw != null && wRaw > 0f -> (wRaw * 7.2f + 6f).coerceIn(22f, 520f)
                            else -> null
                        }
                        if (wDp != null && minC >= 0) {
                            val hi = maxC.coerceAtMost(maxCols - 1)
                            for (c in minC..hi) colWidthsDp[c] = wDp
                        }
                    }
                    "row" -> {
                        val r = tok.attributes["r"]?.toIntOrNull()
                        autoRow = if (r != null && r > 0) r - 1 else autoRow
                        autoCol = 0
                        val hidden = tok.attributes["hidden"] == "1" || tok.attributes["hidden"].equals("true", true)
                        val htRaw = tok.attributes["ht"]?.toFloatOrNull()
                        if (autoRow in 0 until maxRows) {
                            if (hidden || (htRaw != null && htRaw <= 0f)) rowHeightsDp[autoRow] = 0f
                            else if (htRaw != null && htRaw > 0f) rowHeightsDp[autoRow] = (htRaw * 1.33f).coerceIn(13f, 280f)
                        }
                    }
                    "c" -> {
                        val ref = tok.attributes["r"]
                        val coords = ref?.let { SpreadsheetEngine.parseCellRef(it) }
                        cellRow = coords?.first ?: autoRow
                        cellCol = coords?.second ?: autoCol
                        autoCol = cellCol + 1
                        if (cellRow >= maxRows || cellCol >= maxCols) {
                            val candStyle = tok.attributes["s"]?.toIntOrNull() ?: -1
                            if (!tok.isSelfClosing || hasVisibleCellStyle(styles.resolvedStyles.getOrNull(candStyle))) {
                                truncated = true
                            }
                            inCell = false
                        } else {
                            cellType = tok.attributes["t"] ?: ""
                            styleIdx = tok.attributes["s"]?.toIntOrNull() ?: -1
                            vBuf.clear(); fBuf.clear(); isBuf.clear()
                            if (tok.isSelfClosing) {
                                commitCell("", null, isSelfClosedStyled = true)
                                inCell = false
                            } else {
                                inCell = true
                            }
                        }
                    }
                    "v" -> if (inCell && !tok.isSelfClosing) inV = true
                    "f" -> if (inCell && !tok.isSelfClosing) inF = true
                    "t" -> if (inCell && cellType == "inlineStr" && !tok.isSelfClosing) inIsT = true
                    "mergeCell" -> {
                        val ref = tok.attributes["ref"].orEmpty()
                        val parts = ref.split(':')
                        if (parts.size == 2) {
                            val a = SpreadsheetEngine.parseCellRef(parts[0].trim())
                            val b = SpreadsheetEngine.parseCellRef(parts[1].trim())
                            if (a != null && b != null) rawMerges.add(a to b)
                        }
                    }
                    "hyperlink" -> {
                        val refRaw = tok.attributes["ref"].orEmpty().trim()
                        val rId = tok.attributes["id"] ?: tok.attributes["r:id"]
                        val url = rId?.let { sheetRels[it] }?.takeIf { it.startsWith("http", true) || it.startsWith("mailto:", true) }
                        if (url != null && refRaw.isNotEmpty()) {
                            val parts = refRaw.split(':')
                            val a = SpreadsheetEngine.parseCellRef(parts[0].trim())
                            val b = if (parts.size == 2) SpreadsheetEngine.parseCellRef(parts[1].trim()) else a
                            if (a != null && b != null) {
                                val sr = minOf(a.first, b.first).coerceIn(0, maxRows - 1)
                                val er = maxOf(a.first, b.first).coerceIn(0, maxRows - 1)
                                val sc = minOf(a.second, b.second).coerceIn(0, maxCols - 1)
                                val ec = maxOf(a.second, b.second).coerceIn(0, maxCols - 1)
                                var bound = 0
                                for (hr in sr..er) {
                                    for (hc in sc..ec) {
                                        if (bound >= 200) break
                                        hyperlinks[(hr.toLong() shl 32) or (hc.toLong() and 0xFFFFFFFFL)] = url
                                        bound++
                                    }
                                }
                            }
                        }
                    }
                }
                is XmlToken.Text -> if (inCell) {
                    when {
                        inV -> vBuf.append(tok.content)
                        inF -> fBuf.append(tok.content)
                        inIsT -> isBuf.append(tok.content)
                    }
                }
                is XmlToken.EndTag -> when (tok.localName) {
                    "v" -> inV = false
                    "f" -> inF = false
                    "t" -> inIsT = false
                    "c" -> if (inCell) {
                        commitCell(vBuf.toString(), fBuf.toString().ifBlank { null }, isSelfClosedStyled = false)
                        inCell = false
                    }
                    "row" -> autoRow++
                }
            }
        }

        // Apply explicit worksheet hyperlinks (always overrides autoLink and creates cell if empty)
        for ((k, url) in hyperlinks) {
            val prev = sparseCells[k]
            if (prev != null) {
                sparseCells[k] = prev.copy(hyperlink = url)
            } else {
                val hr = (k ushr 32).toInt()
                val hc = (k and 0xFFFFFFFFL).toInt()
                sparseCells[k] = SheetCell(row = hr, col = hc, displayValue = url, isHeader = hr == 0, hyperlink = url)
                maxRowSeen = max(maxRowSeen, hr)
                maxColSeen = max(maxColSeen, hc)
            }
        }

        // Include merged ranges in sheet extents so title banners never truncate
        for ((a, b) in rawMerges) {
            maxRowSeen = max(maxRowSeen, max(a.first, b.first).coerceAtMost(maxRows - 1))
            maxColSeen = max(maxColSeen, max(a.second, b.second).coerceAtMost(maxCols - 1))
        }

        if (maxRowSeen < 0 || maxColSeen < 0) {
            return SheetData(name = name, maxRow = 0, maxCol = 0, rows = emptyList(), truncated = truncated)
        }

        val rowCount = maxRowSeen + 1
        val colCount = maxColSeen + 1
        val mergedCells = rawMerges.mapNotNull { (a, b) ->
            com.vse.files.domain.SpreadsheetViewportMath.normalizeMergeRange(
                a.first, a.second, b.first, b.second, rowCount, colCount
            )?.let { MergedRange(it.startRow, it.startCol, it.endRow, it.endCol) }
        }

        val denseCap = 25_000L
        val useDense = rowCount.toLong() * colCount.toLong() <= denseCap
        val rows = if (useDense) {
            List(rowCount) { r ->
                List(colCount) { c ->
                    val key = (r.toLong() shl 32) or (c.toLong() and 0xFFFFFFFFL)
                    sparseCells[key] ?: SheetCell(row = r, col = c, displayValue = "", isHeader = r == 0)
                }
            }
        } else {
            emptyList()
        }
        val linkCount = sparseCells.values.count { !it.hyperlink.isNullOrBlank() }
        val finalColWidths = if (colWidthsDp.isNotEmpty()) {
            List(colCount) { c -> colWidthsDp[c] ?: -1f }
        } else emptyList()
        val finalRowHeights = if (rowHeightsDp.isNotEmpty()) {
            List(rowCount) { r -> rowHeightsDp[r] ?: -1f }
        } else emptyList()

        return SheetData(
            name = name,
            maxRow = rowCount,
            maxCol = colCount,
            rows = rows,
            columnWidths = finalColWidths,
            truncated = truncated,
            rowHeights = finalRowHeights,
            mergedCells = mergedCells,
            styles = styles.resolvedStyles,
            freezeRows = freezeRows.coerceAtMost((rowCount - 1).coerceAtLeast(0)),
            freezeCols = freezeCols.coerceAtMost((colCount - 1).coerceAtLeast(0)),
            showGridlines = showGridlines,
            sparseCells = sparseCells,
            hyperlinkCount = linkCount
        )
    }

    // -----------------------------
    // POWERPOINT (.pptx) — WYSIWYG layout/master/group-transform parser
    // -----------------------------
    private data class PptxBoxEmu(
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
        val rotDeg: Float = 0f
    )

    private data class GroupTransform(
        val offX: Float,
        val offY: Float,
        val extX: Float,
        val extY: Float,
        val chOffX: Float,
        val chOffY: Float,
        val chExtX: Float,
        val chExtY: Float
    ) {
        fun map(local: PptxBoxEmu): PptxBoxEmu {
            val sx = if (chExtX > 1f) extX / chExtX else 1f
            val sy = if (chExtY > 1f) extY / chExtY else 1f
            return PptxBoxEmu(
                x = offX + (local.x - chOffX) * sx,
                y = offY + (local.y - chOffY) * sy,
                w = (local.w * sx).coerceAtLeast(0f),
                h = (local.h * sy).coerceAtLeast(0f),
                rotDeg = local.rotDeg
            )
        }
    }

    private data class PptxPhInfo(
        val box: PptxBoxEmu? = null,
        val defaultFontPt: Float? = null,
        val defaultColorHex: String? = null,
        val fillColorHex: String? = null,
        val align: String? = null,
        val verticalAnchor: String? = null
    )

    private data class PptxLayerData(
        val backgroundHex: String? = null,
        val backgroundImageBytes: ByteArray? = null,
        val placeholders: Map<String, PptxPhInfo> = emptyMap(),
        val decorativeElements: List<SlideElement> = emptyList(),
        val colorMap: Map<String, String> = emptyMap(),
        val titleFontPt: Float? = null,
        val bodyFontPt: Float? = null,
        val showMasterSp: Boolean = true
    )

    fun parsePptx(meta: DocumentMeta, zip: SafeZipContents): ParsedDocument {
        val presBytes = zip.entries["ppt/presentation.xml"]
            ?: return ParsedDocument.ErrorDoc(
                meta = meta,
                message = "Missing ppt/presentation.xml inside PPTX package."
            )

        val presRels = parseRels(zip.entries["ppt/_rels/presentation.xml.rels"])
        val themeColors = parseThemeColors(zip.entries["ppt/theme/theme1.xml"])

        var slideWidthEmu = 12192000L // default 16:9 (9144000 x 6858000 for 4:3)
        var slideHeightEmu = 6858000L
        var defaultTextPt = 18f
        val orderedSlidePaths = ArrayList<String>()

        MiniXmlPull.parseStreaming(presBytes.decodeToString()) { tok ->
            if (tok is XmlToken.StartTag) {
                when (tok.localName) {
                    "sldSz" -> {
                        tok.attributes["cx"]?.toLongOrNull()?.takeIf { it > 0 }?.let { slideWidthEmu = it }
                        tok.attributes["cy"]?.toLongOrNull()?.takeIf { it > 0 }?.let { slideHeightEmu = it }
                    }
                    "sldId" -> {
                        val rId = tok.attributes["r:id"] ?: tok.attributes["id"]
                        val target = rId?.let { presRels[it] }
                        if (target != null) {
                            orderedSlidePaths.add(resolveRelativeTarget("ppt", target))
                        }
                    }
                    "defRPr" -> {
                        tok.attributes["sz"]?.toFloatOrNull()?.div(100f)?.takeIf { it in 6f..96f }?.let {
                            defaultTextPt = it
                        }
                    }
                }
            }
        }

        if (orderedSlidePaths.isEmpty()) {
            zip.entries.keys
                .filter { it.startsWith("ppt/slides/slide") && it.endsWith(".xml") }
                .sortedBy { path ->
                    path.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 999
                }
                .forEach { orderedSlidePaths.add(it) }
        }

        // Cache parsed slideMasters and slideLayouts so multi-slide decks stay super fast
        val masterCache = HashMap<String, PptxLayerData>()
        val layoutCache = HashMap<String, Triple<PptxLayerData, String?, Map<String, String>>>()

        fun loadMaster(masterPath: String): PptxLayerData {
            return masterCache.getOrPut(masterPath) {
                val xml = zip.entries[masterPath]?.decodeToString().orEmpty()
                if (xml.isBlank()) {
                    PptxLayerData()
                } else {
                    val masterFile = masterPath.substringAfterLast('/')
                    val masterDir = masterPath.substringBeforeLast('/', "ppt/slideMasters")
                    val masterRels = parseRels(zip.entries["$masterDir/_rels/$masterFile.rels"])
                    // Check if master references its own theme
                    val themeRel = masterRels.values.firstOrNull { it.contains("theme") }
                    val localTheme = if (themeRel != null) {
                        val tPath = resolveRelativeTarget(masterDir, themeRel)
                        parseThemeColors(zip.entries[tPath]).ifEmpty { themeColors }
                    } else {
                        themeColors
                    }
                    parseLayerXml(
                        xml = xml,
                        baseDir = masterDir,
                        rels = masterRels,
                        zip = zip,
                        slideW = slideWidthEmu.toFloat(),
                        slideH = slideHeightEmu.toFloat(),
                        themeColors = localTheme,
                        inheritedColorMap = emptyMap(),
                        inheritedPlaceholders = emptyMap(),
                        defaultTitlePt = 36f,
                        defaultBodyPt = defaultTextPt,
                        collectDecorative = true
                    )
                }
            }
        }

        fun loadLayout(layoutPath: String): Triple<PptxLayerData, String?, Map<String, String>> {
            return layoutCache.getOrPut(layoutPath) {
                val xml = zip.entries[layoutPath]?.decodeToString().orEmpty()
                val layoutFile = layoutPath.substringAfterLast('/')
                val layoutDir = layoutPath.substringBeforeLast('/', "ppt/slideLayouts")
                val layoutRels = parseRels(zip.entries["$layoutDir/_rels/$layoutFile.rels"])
                val masterRel = layoutRels.values.firstOrNull { it.contains("slideMaster") }
                val masterPath = masterRel?.let { resolveRelativeTarget(layoutDir, it) }
                val master = masterPath?.let { loadMaster(it) }
                val themeForLayout = if (masterPath != null) {
                    val mf = masterPath.substringAfterLast('/')
                    val md = masterPath.substringBeforeLast('/', "ppt/slideMasters")
                    val mr = parseRels(zip.entries["$md/_rels/$mf.rels"])
                    mr.values.firstOrNull { it.contains("theme") }?.let { tr ->
                        parseThemeColors(zip.entries[resolveRelativeTarget(md, tr)]).ifEmpty { themeColors }
                    } ?: themeColors
                } else {
                    themeColors
                }
                val data = if (xml.isBlank()) {
                    PptxLayerData()
                } else {
                    parseLayerXml(
                        xml = xml,
                        baseDir = layoutDir,
                        rels = layoutRels,
                        zip = zip,
                        slideW = slideWidthEmu.toFloat(),
                        slideH = slideHeightEmu.toFloat(),
                        themeColors = themeForLayout,
                        inheritedColorMap = master?.colorMap.orEmpty(),
                        inheritedPlaceholders = master?.placeholders.orEmpty(),
                        defaultTitlePt = master?.titleFontPt ?: 36f,
                        defaultBodyPt = master?.bodyFontPt ?: defaultTextPt,
                        collectDecorative = true
                    )
                }
                Triple(data, masterPath, themeForLayout)
            }
        }

        val slides = orderedSlidePaths.mapIndexed { idx, slidePath ->
            val slideFileName = slidePath.substringAfterLast('/')
            val slideDir = slidePath.substringBeforeLast('/', "ppt/slides")
            val relsPath = "$slideDir/_rels/$slideFileName.rels"
            val slideRels = parseRels(zip.entries[relsPath])

            val layoutTarget = slideRels.values.firstOrNull { it.contains("slideLayout") }
            val layoutTriple = layoutTarget?.let { loadLayout(resolveRelativeTarget(slideDir, it)) }
            val layoutData = layoutTriple?.first
            val masterData = layoutTriple?.second?.let { loadMaster(it) }
            val activeTheme = layoutTriple?.third ?: themeColors

            val mergedColorMap = HashMap<String, String>()
            masterData?.colorMap?.let { mergedColorMap.putAll(it) }
            layoutData?.colorMap?.let { mergedColorMap.putAll(it) }

            val mergedPh = HashMap<String, PptxPhInfo>()
            masterData?.placeholders?.let { mergedPh.putAll(it) }
            layoutData?.placeholders?.forEach { (k, v) ->
                // Merge layout placeholder over master placeholder keeping any inherited bounds/styles
                val prev = mergedPh[k]
                mergedPh[k] = if (prev == null) v else PptxPhInfo(
                    box = v.box ?: prev.box,
                    defaultFontPt = v.defaultFontPt ?: prev.defaultFontPt,
                    defaultColorHex = v.defaultColorHex ?: prev.defaultColorHex,
                    fillColorHex = v.fillColorHex ?: prev.fillColorHex,
                    align = v.align ?: prev.align,
                    verticalAnchor = v.verticalAnchor ?: prev.verticalAnchor
                )
            }

            val notesTarget = slideRels.values.firstOrNull { it.contains("notesSlide") }
            val notesText = if (notesTarget != null) {
                val resolvedNotes = resolveRelativeTarget(slideDir, notesTarget)
                extractAllShapeText(zip.entries[resolvedNotes], slideNumber = idx + 1)
            } else {
                ""
            }

            val slideXml = zip.entries[slidePath]?.decodeToString().orEmpty()
            val showMasterOnSlide = !slideXml.contains("""showMasterSp="0"""")
            val showMasterOnLayout = layoutData?.showMasterSp ?: true
            val bgElements = ArrayList<SlideElement>()
            if (showMasterOnSlide && showMasterOnLayout) {
                masterData?.decorativeElements?.let { bgElements.addAll(it) }
            }
            if (showMasterOnSlide) {
                layoutData?.decorativeElements?.let { bgElements.addAll(it) }
            }

            parseSingleSlide(
                index = idx + 1,
                xml = slideXml,
                slideDir = slideDir,
                slideRels = slideRels,
                zip = zip,
                slideW = slideWidthEmu.toFloat(),
                slideH = slideHeightEmu.toFloat(),
                themeColors = activeTheme,
                colorMap = mergedColorMap,
                inheritedPlaceholders = mergedPh,
                inheritedBgHex = layoutData?.backgroundHex ?: masterData?.backgroundHex,
                inheritedBgImage = layoutData?.backgroundImageBytes ?: masterData?.backgroundImageBytes,
                inheritedDecorative = bgElements,
                defaultTitlePt = layoutData?.titleFontPt ?: masterData?.titleFontPt ?: 36f,
                defaultBodyPt = layoutData?.bodyFontPt ?: masterData?.bodyFontPt ?: defaultTextPt,
                notes = notesText
            )
        }

        val ratio = (slideWidthEmu.toFloat() / slideHeightEmu.toFloat()).coerceIn(0.6f, 2.6f)
        return ParsedDocument.PresentationDoc(
            meta = meta,
            aspectRatio = ratio,
            slides = slides,
            notice = zip.rejectionWarning,
            slideWidthPt = (slideWidthEmu / 12700f).coerceIn(320f, 2400f),
            slideHeightPt = (slideHeightEmu / 12700f).coerceIn(240f, 1800f)
        )
    }

    private fun parseThemeColors(bytes: ByteArray?): Map<String, String> {
        if (bytes == null) return emptyMap()
        val colors = HashMap<String, String>()
        var currentSlot: String? = null
        val slots = setOf("dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6", "hlink", "folHlink")
        MiniXmlPull.parseStreaming(bytes.decodeToString()) { tok ->
            when (tok) {
                is XmlToken.StartTag -> {
                    if (tok.localName in slots) {
                        currentSlot = tok.localName
                    } else if (currentSlot != null && tok.localName == "srgbClr") {
                        tok.attributes["val"]?.let { colors[currentSlot!!] = it.uppercase() }
                    } else if (currentSlot != null && tok.localName == "sysClr") {
                        val clr = tok.attributes["lastClr"] ?: if (tok.attributes["val"] == "windowText") "000000" else if (tok.attributes["val"] == "window") "FFFFFF" else null
                        clr?.let { colors[currentSlot!!] = it.uppercase() }
                    }
                }
                is XmlToken.EndTag -> if (tok.localName == currentSlot) currentSlot = null
                else -> Unit
            }
        }
        return colors
    }

    private fun applyColorTransforms(hex: String, lumMod: Float?, lumOff: Float?, tint: Float?, shade: Float?): String {
        val clean = hex.trim().removePrefix("#").take(6)
        if (clean.length != 6) return hex
        val rgb = clean.toIntOrNull(16) ?: return hex
        var r = ((rgb shr 16) and 0xFF) / 255f
        var g = ((rgb shr 8) and 0xFF) / 255f
        var b = (rgb and 0xFF) / 255f
        if (tint != null) {
            r = r * tint + (1f - tint)
            g = g * tint + (1f - tint)
            b = b * tint + (1f - tint)
        }
        if (shade != null) {
            r *= shade
            g *= shade
            b *= shade
        }
        if (lumMod != null || lumOff != null) {
            // Simple linear HSL luminance modulation approximating DrawingML spec
            val maxC = maxOf(r, g, b)
            val minC = minOf(r, g, b)
            var l = (maxC + minC) * 0.5f
            val d = maxC - minC
            val s = if (d < 1e-5f) 0f else if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
            val h = if (d < 1e-5f) 0f else when (maxC) {
                r -> ((g - b) / d + (if (g < b) 6f else 0f)) / 6f
                g -> ((b - r) / d + 2f) / 6f
                else -> ((r - g) / d + 4f) / 6f
            }
            if (lumMod != null) l *= lumMod
            if (lumOff != null) l += lumOff
            l = l.coerceIn(0f, 1f)
            if (s < 1e-5f) {
                r = l; g = l; b = l
            } else {
                val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
                val p = 2f * l - q
                fun hueToRgb(tRaw: Float): Float {
                    var t = tRaw
                    if (t < 0f) t += 1f
                    if (t > 1f) t -= 1f
                    return when {
                        t < 1f / 6f -> p + (q - p) * 6f * t
                        t < 0.5f -> q
                        t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
                        else -> p
                    }
                }
                r = hueToRgb(h + 1f / 3f)
                g = hueToRgb(h)
                b = hueToRgb(h - 1f / 3f)
            }
        }
        val ri = (r * 255f).toInt().coerceIn(0, 255)
        val gi = (g * 255f).toInt().coerceIn(0, 255)
        val bi = (b * 255f).toInt().coerceIn(0, 255)
        return "%02X%02X%02X".format(ri, gi, bi)
    }

    private fun extractAllShapeText(bytes: ByteArray?, slideNumber: Int = 0): String {
        if (bytes == null) return ""
        val lines = ArrayList<String>()
        val cur = StringBuilder()
        var inT = false
        var inFld = false
        var fldType = ""
        MiniXmlPull.parseStreaming(bytes.decodeToString()) { tok ->
            when (tok) {
                is XmlToken.StartTag -> when (tok.localName) {
                    "p" -> cur.clear()
                    "fld" -> {
                        inFld = true
                        fldType = tok.attributes["type"].orEmpty()
                    }
                    "t" -> if (!tok.isSelfClosing) inT = true
                }
                is XmlToken.Text -> if (inT) {
                    if (inFld && fldType == "slidenum") {
                        // skip slide number field inside notes
                    } else {
                        cur.append(tok.content)
                    }
                }
                is XmlToken.EndTag -> when (tok.localName) {
                    "t" -> inT = false
                    "fld" -> {
                        inFld = false
                        fldType = ""
                    }
                    "p" -> {
                        val cleaned = cur.toString()
                            .replace("<#>", "")
                            .replace(Regex("\\s{2,}"), " ")
                            .trim()
                        if (cleaned.isNotEmpty() && cleaned.all { it.isDigit() }.not() && cleaned != slideNumber.toString()) {
                            lines.add(cleaned)
                        }
                    }
                }
            }
        }
        return lines.joinToString("\n")
    }

    private fun phKey(type: String?, idx: String?): List<String> {
        val t = type.orEmpty()
        val i = idx.orEmpty()
        return buildList {
            if (t.isNotEmpty() && i.isNotEmpty()) add("$t|$i")
            if (i.isNotEmpty()) add("|$i")
            if (t.isNotEmpty()) add("$t|")
        }
    }

    private fun resolveDrawingColor(
        tagName: String,
        valAttr: String?,
        themeColors: Map<String, String>,
        colorMap: Map<String, String>
    ): String? {
        if (valAttr.isNullOrBlank()) return null
        return when (tagName) {
            "srgbClr" -> valAttr.uppercase()
            "schemeClr" -> {
                val mapped = colorMap[valAttr] ?: valAttr
                when (mapped) {
                    "tx1" -> themeColors["dk1"] ?: "141518"
                    "bg1" -> themeColors["lt1"] ?: "FFFFFF"
                    "tx2" -> themeColors["dk2"] ?: "334155"
                    "bg2" -> themeColors["lt2"] ?: "F1F5F9"
                    "phClr" -> themeColors["accent1"] ?: "141518"
                    else -> themeColors[mapped] ?: themeColors[valAttr]
                }
            }
            "sysClr" -> valAttr.uppercase()
            else -> null
        }
    }

    private fun parseLayerXml(
        xml: String,
        baseDir: String,
        rels: Map<String, String>,
        zip: SafeZipContents,
        slideW: Float,
        slideH: Float,
        themeColors: Map<String, String>,
        inheritedColorMap: Map<String, String>,
        inheritedPlaceholders: Map<String, PptxPhInfo>,
        defaultTitlePt: Float,
        defaultBodyPt: Float,
        collectDecorative: Boolean
    ): PptxLayerData {
        val colorMap = HashMap<String, String>(inheritedColorMap)
        val placeholders = HashMap<String, PptxPhInfo>(inheritedPlaceholders)
        val parsed = parseSlideTree(
            xml = xml,
            baseDir = baseDir,
            rels = rels,
            zip = zip,
            slideW = slideW,
            slideH = slideH,
            themeColors = themeColors,
            colorMap = colorMap,
            inheritedPlaceholders = placeholders,
            defaultTitlePt = defaultTitlePt,
            defaultBodyPt = defaultBodyPt,
            isLayer = true,
            collectDecorative = collectDecorative,
            slideNumber = 0
        )
        return PptxLayerData(
            backgroundHex = parsed.bgHex,
            backgroundImageBytes = parsed.bgImageBytes,
            placeholders = parsed.collectedPlaceholders,
            decorativeElements = parsed.elements,
            colorMap = parsed.collectedColorMap,
            titleFontPt = parsed.titleFontPt,
            bodyFontPt = parsed.bodyFontPt,
            showMasterSp = parsed.showMasterSp
        )
    }

    private data class SlideTreeResult(
        val bgHex: String?,
        val bgImageBytes: ByteArray?,
        val elements: List<SlideElement>,
        val collectedPlaceholders: Map<String, PptxPhInfo>,
        val collectedColorMap: Map<String, String>,
        val titleFontPt: Float?,
        val bodyFontPt: Float?,
        val showMasterSp: Boolean
    )

    private fun parseSlideTree(
        xml: String,
        baseDir: String,
        rels: Map<String, String>,
        zip: SafeZipContents,
        slideW: Float,
        slideH: Float,
        themeColors: Map<String, String>,
        colorMap: Map<String, String>,
        inheritedPlaceholders: Map<String, PptxPhInfo>,
        defaultTitlePt: Float,
        defaultBodyPt: Float,
        isLayer: Boolean,
        collectDecorative: Boolean,
        slideNumber: Int
    ): SlideTreeResult {
        if (xml.isBlank()) {
            return SlideTreeResult(null, null, emptyList(), emptyMap(), colorMap, defaultTitlePt, defaultBodyPt, true)
        }

        val activeColorMap = HashMap<String, String>(colorMap)
        val collectedPh = HashMap<String, PptxPhInfo>()
        val elements = ArrayList<SlideElement>()
        var showMasterSp = true
        var titleFontPt: Float? = null
        var bodyFontPt: Float? = null
        var inTxStyles = false
        var txStyleKind = "" // "title" or "body"

        var bgHex: String? = null
        var bgImageBytes: ByteArray? = null
        var inBg = false
        var inBgPr = false

        // Group transform stack for <p:grpSp>
        val grpStack = ArrayDeque<GroupTransform>()
        var inGrpSpPr = false
        var gOffX = 0f; var gOffY = 0f; var gExtX = 0f; var gExtY = 0f
        var gChOffX = 0f; var gChOffY = 0f; var gChExtX = 0f; var gChExtY = 0f

        // Element state
        var inSp = false
        var inPic = false
        var inGraphicFrame = false
        var inTable = false
        var inSpPr = false
        var inXfrm = false
        var inLn = false
        var inEffectLst = false
        var inSolidFill = false
        var inGradFill = false
        var gradFillFirstStopCaptured = false
        var inNoFill = false

        // Current shape/picture properties
        var hasExplicitXfrm = false
        var rawX = 0f; var rawY = 0f; var rawW = 0f; var rawH = 0f; var rotDeg = 0f
        var phType: String? = null
        var phIdx: String? = null
        var isTitle = false
        var fillHex: String? = null
        var borderHex: String? = null
        var borderWidthPt = 0f
        var verticalAnchor = "t"
        var hasNoFill = false

        // Picture state
        var picBlipName: String? = null
        var picBlipBytes: ByteArray? = null

        // Color transform pending target
        var activeColorHex: String? = null
        var activeColorSlot = "" // "bg", "fill", "ln", "run", "defRun"
        var activeLumMod: Float? = null
        var activeLumOff: Float? = null
        var activeTint: Float? = null
        var activeShade: Float? = null

        // Shape paragraph / run state
        var inTxBody = false
        var inLstStyle = false
        var inDefRPr = false
        var shapeDefFontPt: Float? = null
        var shapeDefColorHex: String? = null
        var inParagraph = false
        var align = "l"
        var pLevel = 0
        var isBullet = false
        var isAutoNum = false
        var autoNumCounter = 0
        var lineSpacingMult = 1.15f
        var inLnSpc = false
        var pDefFontPt: Float? = null
        var pDefColorHex: String? = null
        val paragraphs = ArrayList<SlideParagraph>()
        val runs = ArrayList<TextRun>()
        var inRun = false
        var inFld = false
        var fldType = ""
        var runBold = false
        var runItalic = false
        var runUnderline = false
        var runSize: Float? = null
        var runColor: String? = null
        var inText = false
        val textBuf = StringBuilder()

        // Table state
        val tblRows = ArrayList<List<String>>()
        val tblCellFills = ArrayList<List<String?>>()
        val tblGridCols = ArrayList<Float>()
        var tblCurRow = ArrayList<String>()
        var tblCurRowFills = ArrayList<String?>()
        var curCellFill: String? = null
        var inTblRow = false
        var inTblCell = false
        var inTcPr = false
        var inTblBorder = false
        val tblCellBuf = StringBuilder()
        var tblFontPt = 11f
        var tblHeaderFill: String? = null

        fun commitPendingColor() {
            val base = activeColorHex ?: return
            val finalHex = applyColorTransforms(base, activeLumMod, activeLumOff, activeTint, activeShade)
            when (activeColorSlot) {
                "bg" -> if (bgHex == null) bgHex = finalHex
                "fill" -> if (!hasNoFill) fillHex = finalHex
                "ln" -> borderHex = finalHex
                "run" -> runColor = finalHex
                "pDefRun" -> pDefColorHex = finalHex
                "shapeDefRun" -> if (shapeDefColorHex == null) shapeDefColorHex = finalHex
                "tblCell" -> {
                    curCellFill = finalHex
                    if (tblRows.isEmpty() && tblHeaderFill == null) tblHeaderFill = finalHex
                }
                "tblHeader" -> if (tblHeaderFill == null) tblHeaderFill = finalHex
            }
            activeColorHex = null
            activeColorSlot = ""
            activeLumMod = null
            activeLumOff = null
            activeTint = null
            activeShade = null
        }

        fun mapBoxToNorm(local: PptxBoxEmu): PptxBoxEmu {
            var b = local
            for (g in grpStack.reversed()) {
                b = g.map(b)
            }
            return PptxBoxEmu(
                x = (b.x / slideW).coerceIn(-0.05f, 0.99f),
                y = (b.y / slideH).coerceIn(-0.05f, 0.99f),
                w = (b.w / slideW).coerceIn(0.005f, 1.05f),
                h = (b.h / slideH).coerceIn(0.005f, 1.05f),
                rotDeg = b.rotDeg
            )
        }

        fun lookupInheritedPh(type: String?, idx: String?): PptxPhInfo? {
            for (k in phKey(type, idx)) {
                inheritedPlaceholders[k]?.let { return it }
            }
            return null
        }

        fun resolveShapeBox(): PptxBoxEmu? {
            if (hasExplicitXfrm && rawW > 1f && rawH > 1f) {
                return mapBoxToNorm(PptxBoxEmu(rawX, rawY, rawW, rawH, rotDeg))
            }
            val inh = lookupInheritedPh(phType, phIdx)?.box
            if (inh != null) return inh
            return null
        }

        fun resetShapeDefaults() {
            hasExplicitXfrm = false
            rawX = 0f; rawY = 0f; rawW = 0f; rawH = 0f; rotDeg = 0f
            phType = null; phIdx = null; isTitle = false
            fillHex = null; borderHex = null; borderWidthPt = 0f
            verticalAnchor = "t"; hasNoFill = false
            shapeDefFontPt = null; shapeDefColorHex = null
            autoNumCounter = 0
            paragraphs.clear()
            inSpPr = false; inXfrm = false; inLn = false; inEffectLst = false
            inSolidFill = false; inGradFill = false; inNoFill = false; gradFillFirstStopCaptured = false
            inTxBody = false; inLstStyle = false; inDefRPr = false
        }

        MiniXmlPull.parseStreaming(xml) { tok ->
            when (tok) {
                is XmlToken.StartTag -> when (tok.localName) {
                    "sld", "sldLayout" -> {
                        if (tok.attributes["showMasterSp"] == "0") showMasterSp = false
                    }
                    "clrMap" -> {
                        listOf("bg1", "tx1", "bg2", "tx2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6")
                            .forEach { slot -> tok.attributes[slot]?.let { activeColorMap[slot] = it } }
                    }
                    "txStyles" -> inTxStyles = !tok.isSelfClosing
                    "titleStyle" -> if (inTxStyles && !tok.isSelfClosing) txStyleKind = "title"
                    "bodyStyle" -> if (inTxStyles && !tok.isSelfClosing) txStyleKind = "body"
                    "bg" -> if (!tok.isSelfClosing) { inBg = true; inNoFill = false }
                    "bgPr" -> if (inBg && !tok.isSelfClosing) inBgPr = true
                    "grpSp" -> {
                        if (!tok.isSelfClosing) {
                            grpStack.addLast(GroupTransform(0f, 0f, 1f, 1f, 0f, 0f, 1f, 1f))
                        }
                    }
                    "grpSpPr" -> {
                        if (!tok.isSelfClosing && grpStack.isNotEmpty() && !inSp && !inPic) {
                            inGrpSpPr = true
                            gOffX = 0f; gOffY = 0f; gExtX = 1f; gExtY = 1f
                            gChOffX = 0f; gChOffY = 0f; gChExtX = 1f; gChExtY = 1f
                        }
                    }
                    "sp" -> if (!tok.isSelfClosing) {
                        inSp = true
                        resetShapeDefaults()
                    }
                    "pic" -> if (!tok.isSelfClosing) {
                        inPic = true
                        hasExplicitXfrm = false
                        rawX = 0f; rawY = 0f; rawW = 0f; rawH = 0f; rotDeg = 0f
                        picBlipName = null; picBlipBytes = null
                        inSpPr = false; inXfrm = false; inLn = false; inEffectLst = false; inNoFill = false
                    }
                    "graphicFrame" -> if (!tok.isSelfClosing) {
                        inGraphicFrame = true
                        hasExplicitXfrm = false
                        rawX = 0f; rawY = 0f; rawW = 0f; rawH = 0f; rotDeg = 0f
                        inXfrm = false; inNoFill = false
                    }
                    "tbl" -> if (inGraphicFrame && !tok.isSelfClosing) {
                        inTable = true
                        tblRows.clear()
                        tblCellFills.clear()
                        tblGridCols.clear()
                        tblFontPt = 11f
                        tblHeaderFill = null
                    }
                    "gridCol" -> if (inTable) {
                        val wVal = tok.attributes["w"]?.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
                        tblGridCols.add(wVal)
                    }
                    "tr" -> if (inTable && !tok.isSelfClosing) {
                        inTblRow = true
                        tblCurRow = ArrayList()
                        tblCurRowFills = ArrayList()
                    }
                    "tc" -> if (inTblRow && !tok.isSelfClosing) {
                        inTblCell = true
                        curCellFill = null
                        inTcPr = false
                        tblCellBuf.clear()
                    }
                    "tcPr" -> if (inTblCell && !tok.isSelfClosing) inTcPr = true
                    "lnL", "lnR", "lnT", "lnB", "lnTlToBr", "lnBlToTr" -> if (inTcPr && !tok.isSelfClosing) inTblBorder = true
                    "ph" -> if (inSp) {
                        phType = tok.attributes["type"]
                        phIdx = tok.attributes["idx"]
                        if (phType == "title" || phType == "ctrTitle") isTitle = true
                    }
                    "spPr" -> inSpPr = !tok.isSelfClosing
                    "txBody" -> if (inSp) inTxBody = !tok.isSelfClosing
                    "bodyPr" -> if (inSp) {
                        tok.attributes["anchor"]?.let { verticalAnchor = it }
                    }
                    "lstStyle" -> if (inTxBody) inLstStyle = !tok.isSelfClosing
                    "xfrm" -> {
                        if (inGrpSpPr || inSpPr || inGraphicFrame) {
                            inXfrm = !tok.isSelfClosing
                            val rot = tok.attributes["rot"]?.toFloatOrNull()
                            if (rot != null && !inGrpSpPr) rotDeg = rot / 60000f
                        }
                    }
                    "off" -> if (inXfrm) {
                        val ox = tok.attributes["x"]?.toFloatOrNull()
                        val oy = tok.attributes["y"]?.toFloatOrNull()
                        if (inGrpSpPr) {
                            if (ox != null) gOffX = ox
                            if (oy != null) gOffY = oy
                        } else if (inSp || inPic || inGraphicFrame) {
                            if (ox != null) rawX = ox
                            if (oy != null) rawY = oy
                            hasExplicitXfrm = true
                        }
                    }
                    "ext" -> if (inXfrm) {
                        val cx = tok.attributes["cx"]?.toFloatOrNull()
                        val cy = tok.attributes["cy"]?.toFloatOrNull()
                        if (inGrpSpPr) {
                            if (cx != null) gExtX = cx
                            if (cy != null) gExtY = cy
                        } else if (inSp || inPic || inGraphicFrame) {
                            if (cx != null) rawW = cx
                            if (cy != null) rawH = cy
                            hasExplicitXfrm = true
                        }
                    }
                    "chOff" -> if (inGrpSpPr && inXfrm) {
                        tok.attributes["x"]?.toFloatOrNull()?.let { gChOffX = it }
                        tok.attributes["y"]?.toFloatOrNull()?.let { gChOffY = it }
                    }
                    "chExt" -> if (inGrpSpPr && inXfrm) {
                        tok.attributes["cx"]?.toFloatOrNull()?.let { gChExtX = it }
                        tok.attributes["cy"]?.toFloatOrNull()?.let { gChExtY = it }
                    }
                    "effectLst" -> if (!tok.isSelfClosing) inEffectLst = true
                    "ln" -> if (inSpPr && !tok.isSelfClosing) {
                        inLn = true
                        tok.attributes["w"]?.toFloatOrNull()?.let { borderWidthPt = (it / 12700f).coerceIn(0f, 6f) }
                    }
                    "noFill" -> {
                        if (inSpPr && !inLn && !inEffectLst) {
                            hasNoFill = true
                            fillHex = null
                        }
                        if (inLn) {
                            borderHex = null
                            borderWidthPt = 0f
                        }
                        if (!tok.isSelfClosing) inNoFill = true
                    }
                    "solidFill" -> if (!inEffectLst && !tok.isSelfClosing) inSolidFill = true
                    "gradFill" -> if (!inEffectLst && !tok.isSelfClosing) {
                        inGradFill = true
                        gradFillFirstStopCaptured = false
                    }
                    "blip" -> {
                        val rId = tok.attributes["embed"] ?: tok.attributes["r:embed"]
                        val target = rId?.let { rels[it] }
                        if (target != null) {
                            val resolved = resolveRelativeTarget(baseDir, target)
                            val bytes = zip.entries[resolved]
                            if (bytes != null && bytes.isNotEmpty()) {
                                when {
                                    inBg && inBgPr && bgImageBytes == null -> bgImageBytes = bytes
                                    inPic -> {
                                        picBlipName = resolved.substringAfterLast('/')
                                        picBlipBytes = bytes
                                    }
                                }
                            }
                        }
                    }
                    "srgbClr", "schemeClr", "sysClr" -> {
                        if (!inEffectLst && !inNoFill) {
                            val rawVal = if (tok.localName == "sysClr") {
                                tok.attributes["lastClr"] ?: if (tok.attributes["val"] == "windowText") "000000" else "FFFFFF"
                            } else {
                                tok.attributes["val"]
                            }
                            val resolved = resolveDrawingColor(tok.localName, rawVal, themeColors, activeColorMap)
                            if (resolved != null) {
                                val slot = when {
                                    inBg && inBgPr && (inSolidFill || (inGradFill && !gradFillFirstStopCaptured)) -> {
                                        if (inGradFill) gradFillFirstStopCaptured = true
                                        "bg"
                                    }
                                    inTable && inTblCell && inTcPr && !inTblBorder && inSolidFill -> "tblCell"
                                    inRun && inSolidFill -> "run"
                                    inDefRPr && inParagraph && inSolidFill -> "pDefRun"
                                    inDefRPr && inLstStyle && inSolidFill -> "shapeDefRun"
                                    inSp && inSpPr && inLn && inSolidFill -> "ln"
                                    inSp && inSpPr && !inLn && (inSolidFill || (inGradFill && !gradFillFirstStopCaptured)) -> {
                                        if (inGradFill) gradFillFirstStopCaptured = true
                                        "fill"
                                    }
                                    else -> ""
                                }
                                if (slot.isNotEmpty()) {
                                    commitPendingColor()
                                    activeColorHex = resolved
                                    activeColorSlot = slot
                                    if (tok.isSelfClosing) commitPendingColor()
                                }
                            }
                        }
                    }
                    "lumMod" -> if (activeColorHex != null) {
                        tok.attributes["val"]?.toFloatOrNull()?.let { activeLumMod = it / 100000f }
                    }
                    "lumOff" -> if (activeColorHex != null) {
                        tok.attributes["val"]?.toFloatOrNull()?.let { activeLumOff = it / 100000f }
                    }
                    "tint" -> if (activeColorHex != null) {
                        tok.attributes["val"]?.toFloatOrNull()?.let { activeTint = it / 100000f }
                    }
                    "shade" -> if (activeColorHex != null) {
                        tok.attributes["val"]?.toFloatOrNull()?.let { activeShade = it / 100000f }
                    }
                    "p" -> if (inSp && !inTable && !tok.isSelfClosing) {
                        inParagraph = true
                        align = "l"
                        pLevel = 0
                        isBullet = false
                        isAutoNum = false
                        lineSpacingMult = 1.15f
                        pDefFontPt = null
                        pDefColorHex = null
                        runs.clear()
                    }
                    "pPr" -> if (inParagraph) {
                        tok.attributes["algn"]?.let { align = it }
                        pLevel = tok.attributes["lvl"]?.toIntOrNull() ?: 0
                    }
                    "lnSpc" -> if (inParagraph && !tok.isSelfClosing) inLnSpc = true
                    "spcPct" -> if (inLnSpc) {
                        tok.attributes["val"]?.toFloatOrNull()?.let {
                            lineSpacingMult = (it / 100000f).coerceIn(0.85f, 2.2f)
                        }
                    }
                    "buNone" -> if (inParagraph) {
                        isBullet = false
                        isAutoNum = false
                    }
                    "buChar" -> if (inParagraph) {
                        isBullet = true
                        isAutoNum = false
                    }
                    "buAutoNum" -> if (inParagraph) {
                        isBullet = false
                        isAutoNum = true
                        val explicitStart = tok.attributes["startAt"]?.toIntOrNull()
                        if (explicitStart != null && autoNumCounter == 0) {
                            autoNumCounter = explicitStart - 1
                        }
                    }
                    "defRPr" -> {
                        inDefRPr = !tok.isSelfClosing
                        val szPt = tok.attributes["sz"]?.toFloatOrNull()?.div(100f)
                        if (szPt != null) {
                            when {
                                inTxStyles && txStyleKind == "title" && titleFontPt == null -> titleFontPt = szPt
                                inTxStyles && txStyleKind == "body" && bodyFontPt == null -> bodyFontPt = szPt
                                inParagraph -> pDefFontPt = szPt
                                inLstStyle && shapeDefFontPt == null -> shapeDefFontPt = szPt
                            }
                        }
                    }
                    "r" -> if (inParagraph && !tok.isSelfClosing) {
                        inRun = true
                        runBold = false
                        runItalic = false
                        runUnderline = false
                        runSize = null
                        runColor = null
                        textBuf.clear()
                    }
                    "fld" -> if (inParagraph && !tok.isSelfClosing) {
                        inFld = true
                        fldType = tok.attributes["type"].orEmpty()
                        inRun = true
                        runBold = false; runItalic = false; runUnderline = false
                        runSize = null; runColor = null
                        textBuf.clear()
                    }
                    "br" -> if (inParagraph) {
                        if (inRun && textBuf.isNotEmpty()) {
                            runs.add(
                                TextRun(
                                    text = textBuf.toString(),
                                    bold = runBold || isTitle,
                                    italic = runItalic,
                                    underline = runUnderline,
                                    fontSizeSp = runSize ?: pDefFontPt ?: shapeDefFontPt,
                                    colorHex = runColor ?: pDefColorHex ?: shapeDefColorHex
                                )
                            )
                            textBuf.clear()
                        }
                        runs.add(TextRun(text = "\n"))
                    }
                    "rPr" -> {
                        val sz = tok.attributes["sz"]?.toFloatOrNull()?.div(100f)
                        if (inTable && sz != null) tblFontPt = sz.coerceIn(7f, 20f)
                        if (inRun) {
                            if (tok.attributes["b"] == "1") runBold = true
                            if (tok.attributes["i"] == "1") runItalic = true
                            val u = tok.attributes["u"]
                            if (u != null && u != "none") runUnderline = true
                            if (sz != null) runSize = sz
                        }
                    }
                    "t" -> if (!tok.isSelfClosing && (inRun || inTblCell)) inText = true
                }
                is XmlToken.Text -> {
                    if (inText) {
                        if (inTblCell) {
                            tblCellBuf.append(tok.content)
                        } else if (inRun) {
                            textBuf.append(tok.content)
                        }
                    }
                }
                is XmlToken.EndTag -> when (tok.localName) {
                    "srgbClr", "schemeClr", "sysClr" -> commitPendingColor()
                    "solidFill" -> inSolidFill = false
                    "gradFill" -> inGradFill = false
                    "noFill" -> inNoFill = false
                    "effectLst" -> inEffectLst = false
                    "ln" -> inLn = false
                    "lnSpc" -> inLnSpc = false
                    "bgPr" -> inBgPr = false
                    "bg" -> { inBg = false; inNoFill = false }
                    "txStyles" -> { inTxStyles = false; txStyleKind = "" }
                    "titleStyle", "bodyStyle" -> if (inTxStyles) txStyleKind = ""
                    "lstStyle" -> inLstStyle = false
                    "defRPr" -> inDefRPr = false
                    "txBody" -> inTxBody = false
                    "xfrm" -> inXfrm = false
                    "grpSpPr" -> {
                        if (inGrpSpPr && grpStack.isNotEmpty()) {
                            grpStack.removeLast()
                            grpStack.addLast(GroupTransform(gOffX, gOffY, gExtX, gExtY, gChOffX, gChOffY, gChExtX, gChExtY))
                            inGrpSpPr = false
                        }
                    }
                    "grpSp" -> if (grpStack.isNotEmpty()) grpStack.removeLast()
                    "spPr" -> { inSpPr = false; inLn = false; inXfrm = false }
                    "t" -> inText = false
                    "lnL", "lnR", "lnT", "lnB", "lnTlToBr", "lnBlToTr" -> inTblBorder = false
                    "tcPr" -> { inTcPr = false; inTblBorder = false }
                    "tc" -> if (inTblCell) {
                        tblCurRow.add(tblCellBuf.toString().trim())
                        tblCurRowFills.add(curCellFill)
                        inTblCell = false
                        inTcPr = false
                        inTblBorder = false
                    }
                    "tr" -> if (inTblRow) {
                        if (tblCurRow.isNotEmpty()) {
                            tblRows.add(tblCurRow.toList())
                            tblCellFills.add(tblCurRowFills.toList())
                        }
                        inTblRow = false
                    }
                    "tbl" -> if (inTable) {
                        val box = resolveShapeBox()
                        if (box != null && tblRows.isNotEmpty() && (!isLayer || collectDecorative)) {
                            val effCols = tblGridCols.map { w -> if (w > 0f) w else 1f }
                            val totalW = effCols.sum().takeIf { it > 0f }
                            val normCols = if (totalW != null && effCols.isNotEmpty()) {
                                effCols.map { (it / totalW).coerceAtLeast(0.02f) }
                            } else emptyList()
                            elements.add(
                                SlideElement.Table(
                                    normX = box.x,
                                    normY = box.y,
                                    normW = box.w,
                                    normH = box.h,
                                    rows = tblRows.toList(),
                                    fontSizePt = tblFontPt,
                                    headerFillHex = tblHeaderFill,
                                    colWidths = normCols,
                                    cellFills = tblCellFills.toList()
                                )
                            )
                        }
                        inTable = false
                    }
                    "graphicFrame" -> inGraphicFrame = false
                    "r", "fld" -> if (inRun) {
                        val textOut = if (inFld && fldType == "slidenum" && slideNumber > 0) {
                            slideNumber.toString()
                        } else {
                            textBuf.toString()
                        }
                        if (textOut.isNotEmpty()) {
                            val inhPh = lookupInheritedPh(phType, phIdx)
                            val effSize = runSize ?: pDefFontPt ?: shapeDefFontPt ?: inhPh?.defaultFontPt
                                ?: if (isTitle) defaultTitlePt else defaultBodyPt
                            val effColor = runColor ?: pDefColorHex ?: shapeDefColorHex ?: inhPh?.defaultColorHex
                            runs.add(
                                TextRun(
                                    text = textOut,
                                    bold = runBold || isTitle,
                                    italic = runItalic,
                                    underline = runUnderline,
                                    fontSizeSp = effSize,
                                    colorHex = effColor
                                )
                            )
                        }
                        inRun = false
                        if (tok.localName == "fld") {
                            inFld = false
                            fldType = ""
                        }
                    }
                    "p" -> if (inTblCell) {
                        if (tblCellBuf.isNotEmpty() && !tblCellBuf.endsWith("\n")) tblCellBuf.append('\n')
                    } else if (inParagraph) {
                        val hasContent = runs.any { it.text.isNotEmpty() }
                        if (hasContent) {
                            val inhPh = lookupInheritedPh(phType, phIdx)
                            val effAlign = if (align != "l") align else (inhPh?.align ?: "l")
                            val listIdx = if (isAutoNum) {
                                ++autoNumCounter
                            } else {
                                autoNumCounter = 0
                                null
                            }
                            paragraphs.add(
                                SlideParagraph(
                                    runs = runs.toList(),
                                    isBullet = isBullet,
                                    listIndex = listIdx,
                                    level = pLevel,
                                    alignCenter = effAlign == "ctr",
                                    align = effAlign,
                                    lineSpacingMult = lineSpacingMult
                                )
                            )
                        }
                        inParagraph = false
                    }
                    "sp" -> {
                        val box = resolveShapeBox()
                        val isPlaceholder = !phType.isNullOrEmpty() || !phIdx.isNullOrEmpty()
                        val inhPh = lookupInheritedPh(phType, phIdx)
                        val effFill = if (hasNoFill) null else (fillHex ?: inhPh?.fillColorHex)
                        val effAnchor = if (verticalAnchor != "t") verticalAnchor else (inhPh?.verticalAnchor ?: "t")

                        if (isLayer && isPlaceholder) {
                            val info = PptxPhInfo(
                                box = box,
                                defaultFontPt = shapeDefFontPt ?: inhPh?.defaultFontPt,
                                defaultColorHex = shapeDefColorHex ?: inhPh?.defaultColorHex,
                                fillColorHex = effFill,
                                align = paragraphs.firstOrNull()?.align ?: inhPh?.align,
                                verticalAnchor = effAnchor
                            )
                            phKey(phType, phIdx).forEach { k -> collectedPh[k] = info }
                        } else if ((!isLayer || (collectDecorative && !isPlaceholder))) {
                            // Use resolved transform or inherited layout placeholder; fall back only for shapes with real text
                            val effBox = box ?: if (paragraphs.isNotEmpty() && !isLayer) {
                                PptxBoxEmu(0.08f, 0.12f, 0.84f, 0.30f)
                            } else null
                            // Keep visible text shapes AND filled/bordered decorative shapes (bars, cards, dividers!)
                            if (effBox != null && (paragraphs.isNotEmpty() || effFill != null || (borderHex != null && borderWidthPt > 0f))) {
                                elements.add(
                                    SlideElement.TextShape(
                                        normX = effBox.x,
                                        normY = effBox.y,
                                        normW = effBox.w,
                                        normH = effBox.h,
                                        fillColorHex = effFill,
                                        paragraphs = paragraphs.toList(),
                                        isTitle = isTitle,
                                        borderColorHex = borderHex,
                                        borderWidthPt = borderWidthPt,
                                        verticalAnchor = effAnchor,
                                        rotationDeg = effBox.rotDeg
                                    )
                                )
                            }
                        }
                        inSp = false
                    }
                    "pic" -> {
                        val bytes = picBlipBytes
                        val box = resolveShapeBox()
                        if (inPic && bytes != null && bytes.isNotEmpty() && box != null && (!isLayer || collectDecorative)) {
                            elements.add(
                                SlideElement.Picture(
                                    normX = box.x,
                                    normY = box.y,
                                    normW = box.w,
                                    normH = box.h,
                                    name = picBlipName ?: "image.png",
                                    bytes = bytes,
                                    rotationDeg = box.rotDeg
                                )
                            )
                        }
                        picBlipName = null
                        picBlipBytes = null
                        inPic = false
                    }
                }
            }
        }

        return SlideTreeResult(
            bgHex = bgHex,
            bgImageBytes = bgImageBytes,
            elements = elements,
            collectedPlaceholders = collectedPh,
            collectedColorMap = activeColorMap,
            titleFontPt = titleFontPt ?: defaultTitlePt,
            bodyFontPt = bodyFontPt ?: defaultBodyPt,
            showMasterSp = showMasterSp
        )
    }

    private fun parseSingleSlide(
        index: Int,
        xml: String,
        slideDir: String,
        slideRels: Map<String, String>,
        zip: SafeZipContents,
        slideW: Float,
        slideH: Float,
        themeColors: Map<String, String>,
        colorMap: Map<String, String>,
        inheritedPlaceholders: Map<String, PptxPhInfo>,
        inheritedBgHex: String?,
        inheritedBgImage: ByteArray?,
        inheritedDecorative: List<SlideElement>,
        defaultTitlePt: Float,
        defaultBodyPt: Float,
        notes: String
    ): PresentationSlide {
        val result = parseSlideTree(
            xml = xml,
            baseDir = slideDir,
            rels = slideRels,
            zip = zip,
            slideW = slideW,
            slideH = slideH,
            themeColors = themeColors,
            colorMap = colorMap,
            inheritedPlaceholders = inheritedPlaceholders,
            defaultTitlePt = defaultTitlePt,
            defaultBodyPt = defaultBodyPt,
            isLayer = false,
            collectDecorative = false,
            slideNumber = index
        )
        val combinedElements = ArrayList<SlideElement>(inheritedDecorative.size + result.elements.size)
        combinedElements.addAll(inheritedDecorative)
        combinedElements.addAll(result.elements)

        return PresentationSlide(
            index = index,
            backgroundHex = result.bgHex ?: inheritedBgHex,
            elements = combinedElements,
            notes = notes,
            backgroundImageBytes = result.bgImageBytes ?: inheritedBgImage
        )
    }
}
