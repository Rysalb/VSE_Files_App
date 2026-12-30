package com.vse.files.parser

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.Inflater

data class JpegPdfPage(
    val jpegBytes: ByteArray,
    val pixelWidth: Int,
    val pixelHeight: Int
)

data class PdfComposeSelection(
    val docIndex: Int,
    val pageIndex: Int,
    val extraRotateDeg: Int = 0,
    val stampText: String = ""
)

/**
 * Pure-Kotlin PDF binary reader/writer for:
 * 1) Writing true JPEG /DCTDecode PDFs (so Compress PDF strictly shrinks image PDFs cleanly).
 * 2) Structurally merging, splitting, rotating, reordering, and vector-stamping classic PDFs
 *    without rasterizing selectable vector text into bitmaps.
 */
object PdfObjectCodec {

    fun writeJpegImagePdf(pages: List<JpegPdfPage>): ByteArray {
        require(pages.isNotEmpty()) { "At least 1 page required" }
        val baos = ByteArrayOutputStream()
        val offsets = ArrayList<Int>()

        fun writeAscii(s: String) {
            baos.write(s.toByteArray(StandardCharsets.ISO_8859_1))
        }

        writeAscii("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n")

        // Object layout: 1 = Catalog, 2 = Pages; each page i -> (3 + i*3)=Page, +1=Contents, +2=Image
        val pageIds = pages.indices.map { 3 + it * 3 }
        offsets.add(baos.size())
        writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        offsets.add(baos.size())
        val kids = pageIds.joinToString(" ") { "$it 0 R" }
        writeAscii("2 0 obj\n<< /Type /Pages /Kids [$kids] /Count ${pages.size} >>\nendobj\n")

        pages.forEachIndexed { idx, pg ->
            val pageObjId = 3 + idx * 3
            val contentObjId = pageObjId + 1
            val imageObjId = pageObjId + 2
            val wPt = 595f
            val hPt = (wPt * pg.pixelHeight.coerceAtLeast(1).toFloat() / pg.pixelWidth.coerceAtLeast(1).toFloat())
                .coerceIn(200f, 1600f)
            val wStr = String.format(Locale.ROOT, "%.2f", wPt)
            val hStr = String.format(Locale.ROOT, "%.2f", hPt)
            val streamText = "q $wStr 0 0 $hStr 0 0 cm /Im1 Do Q\n"
            val streamBytes = streamText.toByteArray(StandardCharsets.ISO_8859_1)

            offsets.add(baos.size())
            writeAscii(
                "$pageObjId 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $wStr $hStr] " +
                    "/Resources << /ProcSet [/PDF /ImageC] /XObject << /Im1 $imageObjId 0 R >> >> " +
                    "/Contents $contentObjId 0 R >>\nendobj\n"
            )

            offsets.add(baos.size())
            writeAscii("$contentObjId 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n")
            baos.write(streamBytes)
            writeAscii("\nendstream\nendobj\n")

            offsets.add(baos.size())
            writeAscii(
                "$imageObjId 0 obj\n<< /Type /XObject /Subtype /Image /Width ${pg.pixelWidth} /Height ${pg.pixelHeight} " +
                    "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${pg.jpegBytes.size} >>\nstream\n"
            )
            baos.write(pg.jpegBytes)
            writeAscii("\nendstream\nendobj\n")
        }

        val xrefStart = baos.size()
        val totalObjs = offsets.size + 1
        writeAscii("xref\n0 $totalObjs\n0000000000 65535 f \n")
        for (off in offsets) {
            writeAscii(String.format(Locale.ROOT, "%010d 00000 n \n", off))
        }
        writeAscii("trailer\n<< /Size $totalObjs /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        return baos.toByteArray()
    }

    private data class RawPdfObj(
        val dictAndBodyLatin: String,
        val rawStream: ByteArray?
    )

    private data class ParsedPdfDoc(
        val rootObjNum: Int,
        val objects: Map<Int, RawPdfObj>,
        val pages: List<LeafPage>,
        val pageTreeNodes: Set<Int>
    )

    private data class LeafPage(
        val pageObjNum: Int,
        val mediaBox: String?,
        val cropBox: String?,
        val resources: String?,
        val baseRotate: Int
    )

    fun countStructuralPages(pdfBytes: ByteArray): Int =
        parsePdf(pdfBytes)?.pages?.size ?: -1

    /**
     * Returns decompressed content-stream text per leaf page in exact document order
     * so in-document PDF search jumps to the exact matching page number.
     */
    fun extractPageContentStreams(pdfBytes: ByteArray): List<String>? {
        val parsed = parsePdf(pdfBytes) ?: return null
        return parsed.pages.map { leaf ->
            val pageObj = parsed.objects[leaf.pageObjNum] ?: return@map ""
            val dict = splitTopLevelDictEntries(pageObj.dictAndBodyLatin) ?: return@map ""
            val contentsVal = dict["Contents"] ?: return@map ""
            val refs = findIndirectRefsOutsideStrings(contentsVal)
            val sb = StringBuilder()
            if (refs.isNotEmpty()) {
                for (refId in refs) {
                    val obj = parsed.objects[refId] ?: continue
                    val raw = obj.rawStream ?: continue
                    val textBytes = if (obj.dictAndBodyLatin.contains("/FlateDecode")) {
                        inflate(raw) ?: continue
                    } else {
                        raw
                    }
                    sb.append(String(textBytes, StandardCharsets.ISO_8859_1)).append('\n')
                }
            } else {
                val raw = pageObj.rawStream
                if (raw != null) {
                    val textBytes = if (pageObj.dictAndBodyLatin.contains("/FlateDecode")) {
                        inflate(raw) ?: raw
                    } else raw
                    sb.append(String(textBytes, StandardCharsets.ISO_8859_1))
                }
            }
            sb.toString()
        }
    }

    fun composePages(
        sources: List<ByteArray>,
        selections: List<PdfComposeSelection>
    ): ByteArray? {
        if (sources.isEmpty() || selections.isEmpty()) return null
        val parsedDocs = sources.map { parsePdf(it) ?: return null }
        for (sel in selections) {
            val doc = parsedDocs.getOrNull(sel.docIndex) ?: return null
            if (sel.pageIndex !in doc.pages.indices) return null
        }

        val out = ByteArrayOutputStream()
        val offsets = ArrayList<Int>()
        var nextObjId = 3 // 1=Catalog, 2=Pages

        fun writeAscii(s: String) {
            out.write(s.toByteArray(StandardCharsets.ISO_8859_1))
        }

        // Per-document dependency remapping (docIdx -> (oldObjNum -> newObjNum))
        val docMaps = Array(sources.size) { HashMap<Int, Int>() }
        val emittedBodies = ArrayList<Pair<Int, ByteArray>>() // objId to body-after-"N 0 obj\n"

        fun copyReferencedObject(docIdx: Int, oldNum: Int, activePageObjNum: Int): Int? {
            val parsed = parsedDocs[docIdx]
            if (oldNum in parsed.pageTreeNodes && oldNum != activePageObjNum) {
                return null
            }
            val map = docMaps[docIdx]
            map[oldNum]?.let { return it }
            val raw = parsed.objects[oldNum] ?: return null
            val newId = nextObjId++
            map[oldNum] = newId

            val rawRefs = findIndirectRefsOutsideStrings(raw.dictAndBodyLatin)
            for (r in rawRefs) {
                if (r != oldNum && parsed.objects.containsKey(r)) {
                    copyReferencedObject(docIdx, r, activePageObjNum)
                }
            }
            val rewrittenDict = rewriteRefsOutsideStrings(raw.dictAndBodyLatin, map)
            val bodyOut = ByteArrayOutputStream()
            bodyOut.write(rewrittenDict.toByteArray(StandardCharsets.ISO_8859_1))
            if (raw.rawStream != null) {
                bodyOut.write("\nstream\n".toByteArray(StandardCharsets.ISO_8859_1))
                bodyOut.write(raw.rawStream)
                bodyOut.write("\nendstream".toByteArray(StandardCharsets.ISO_8859_1))
            }
            emittedBodies.add(newId to bodyOut.toByteArray())
            return newId
        }

        val pageIds = ArrayList<Int>(selections.size)
        for (sel in selections) {
            val doc = parsedDocs[sel.docIndex]
            val leaf = doc.pages[sel.pageIndex]
            val origPageObj = doc.objects[leaf.pageObjNum] ?: return null
            val pageNewId = nextObjId++
            pageIds.add(pageNewId)
            val map = docMaps[sel.docIndex]
            map[leaf.pageObjNum] = pageNewId

            val entries = splitTopLevelDictEntries(origPageObj.dictAndBodyLatin)?.toMutableMap() ?: return null
            entries.remove("Parent")
            entries.remove("Type")
            if (!entries.containsKey("MediaBox")) {
                entries["MediaBox"] = leaf.mediaBox ?: "[0 0 595 842]"
            }
            if (!entries.containsKey("CropBox") && leaf.cropBox != null) {
                entries["CropBox"] = leaf.cropBox
            }
            if (!entries.containsKey("Resources") && leaf.resources != null) {
                entries["Resources"] = leaf.resources
            }
            val finalRotate = (((leaf.baseRotate + sel.extraRotateDeg) % 360) + 360) % 360
            if (finalRotate != 0) {
                entries["Rotate"] = finalRotate.toString()
            } else {
                entries.remove("Rotate")
            }

            // Collect & copy all objects referenced by this page dict without crossing into other /Page nodes
            val combinedValues = entries.values.joinToString(" ")
            for (r in findIndirectRefsOutsideStrings(combinedValues)) {
                if (doc.objects.containsKey(r)) {
                    copyReferencedObject(sel.docIndex, r, leaf.pageObjNum)
                }
            }

            // Rewrite refs in page dict entries (mapping uncopied/other-page refs cleanly to null)
            val rewrittenEntries = LinkedHashMap<String, String>()
            rewrittenEntries["Type"] = "/Page"
            rewrittenEntries["Parent"] = "2 0 R"
            for ((k, v) in entries) {
                rewrittenEntries[k] = rewriteRefsOutsideStrings(v, map)
            }

            val stamp = sel.stampText.trim()
            if (stamp.isNotEmpty()) {
                val fontId = nextObjId++
                emittedBodies.add(
                    fontId to "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
                        .toByteArray(StandardCharsets.ISO_8859_1)
                )
                val resRaw = rewrittenEntries["Resources"] ?: "<< >>"
                val resolvedResDict = resolveDictValue(resRaw, emittedBodies) ?: "<< >>"
                val resEntries = splitTopLevelDictEntries(resolvedResDict)?.toMutableMap() ?: LinkedHashMap()
                val fontDictRaw = resEntries["Font"] ?: "<< >>"
                val resolvedFontDict = resolveDictValue(fontDictRaw, emittedBodies) ?: "<< >>"
                val fontEntries = splitTopLevelDictEntries(resolvedFontDict)?.toMutableMap() ?: LinkedHashMap()
                fontEntries["VseStampF1"] = "$fontId 0 R"
                resEntries["Font"] = buildDict(fontEntries)
                rewrittenEntries["Resources"] = buildDict(resEntries)

                val encodedStamp = encodeWinAnsiPdfLiteral(stamp)
                val estWidth = (stamp.length * 6.2f + 22f).coerceIn(80f, 380f)
                val wrapSaveId = nextObjId++
                val wrapSaveBytes = "q\n".toByteArray(StandardCharsets.ISO_8859_1)
                emittedBodies.add(
                    wrapSaveId to ("<< /Length ${wrapSaveBytes.size} >>\nstream\n".toByteArray(StandardCharsets.ISO_8859_1) +
                        wrapSaveBytes + "\nendstream".toByteArray(StandardCharsets.ISO_8859_1))
                )
                val stampCmd = "\nQ\nq 0.97 0.96 0.94 rg 32 24 ${fmt(estWidth)} 24 re f " +
                    "0.72 0.20 0.13 RG 1 w 32 24 ${fmt(estWidth)} 24 re S " +
                    "BT /VseStampF1 10 Tf 0.72 0.20 0.13 rg 40 32 Td ($encodedStamp) Tj ET Q\n"
                val stampBytes = stampCmd.toByteArray(StandardCharsets.ISO_8859_1)
                val stampStreamId = nextObjId++
                emittedBodies.add(
                    stampStreamId to ("<< /Length ${stampBytes.size} >>\nstream\n".toByteArray(StandardCharsets.ISO_8859_1) +
                        stampBytes + "\nendstream".toByteArray(StandardCharsets.ISO_8859_1))
                )
                val origCont = rewrittenEntries["Contents"]
                rewrittenEntries["Contents"] = when {
                    origCont == null -> "$stampStreamId 0 R"
                    origCont.trimStart().startsWith("[") -> {
                        val inner = origCont.trim().removePrefix("[").removeSuffix("]").trim()
                        "[ $wrapSaveId 0 R $inner $stampStreamId 0 R ]"
                    }
                    else -> "[ $wrapSaveId 0 R $origCont $stampStreamId 0 R ]"
                }
            }

            emittedBodies.add(pageNewId to buildDict(rewrittenEntries).toByteArray(StandardCharsets.ISO_8859_1))
        }

        // Write PDF header + Catalog (1) + Pages (2) + ordered objects 3..max
        writeAscii("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n")
        val allSorted = emittedBodies.sortedBy { it.first }
        // Verify contiguous 3..nextObjId-1 or fill blanks if needed
        val byId = HashMap<Int, ByteArray>(allSorted.size + 2)
        byId[1] = "<< /Type /Catalog /Pages 2 0 R >>".toByteArray(StandardCharsets.ISO_8859_1)
        val kids = pageIds.joinToString(" ") { "$it 0 R" }
        byId[2] = "<< /Type /Pages /Kids [$kids] /Count ${pageIds.size} >>".toByteArray(StandardCharsets.ISO_8859_1)
        for ((id, body) in allSorted) {
            byId[id] = body
        }

        for (id in 1 until nextObjId) {
            offsets.add(out.size())
            writeAscii("$id 0 obj\n")
            out.write(byId[id] ?: "null".toByteArray(StandardCharsets.ISO_8859_1))
            writeAscii("\nendobj\n")
        }

        val xrefStart = out.size()
        writeAscii("xref\n0 $nextObjId\n0000000000 65535 f \n")
        for (off in offsets) {
            writeAscii(String.format(Locale.ROOT, "%010d 00000 n \n", off))
        }
        writeAscii("trailer\n<< /Size $nextObjId /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        return out.toByteArray()
    }

    private fun resolveDictValue(raw: String, emitted: List<Pair<Int, ByteArray>>): String? {
        val t = raw.trim()
        if (t.startsWith("<<")) return t
        val ref = Regex("""^(\d+)\s+\d+\s+R$""").matchEntire(t)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val bytes = emitted.firstOrNull { it.first == ref }?.second ?: return null
        return String(bytes, StandardCharsets.ISO_8859_1).trim().takeIf { it.startsWith("<<") }
    }

    private fun parsePdf(bytes: ByteArray): ParsedPdfDoc? {
        val latin = String(bytes, StandardCharsets.ISO_8859_1)
        if (!latin.startsWith("%PDF-")) return null
        val objects = HashMap<Int, RawPdfObj>()

        // Match classic indirect objects; find matching stream/endstream safely without touching binary stream internals
        var pos = 0
        val objHdr = Regex("""(?:^|[\r\n])\s*(\d+)\s+\d+\s+obj\b""")
        while (pos < latin.length) {
            val m = objHdr.find(latin, pos) ?: break
            val objNum = m.groupValues[1].toIntOrNull() ?: break
            val bodyStart = skipWs(latin, m.range.last + 1)
            val endObjIdx = findEndObjOutsideStream(latin, bodyStart) ?: break
            val segment = latin.substring(bodyStart, endObjIdx)

            val streamTagIdx = findDictEndBeforeStream(segment)
            if (streamTagIdx >= 0) {
                val dictPart = segment.substring(0, streamTagIdx).trim()
                var rawStart = bodyStart + streamTagIdx + 6
                if (rawStart < bytes.size && bytes[rawStart] == '\r'.code.toByte()) rawStart++
                if (rawStart < bytes.size && bytes[rawStart] == '\n'.code.toByte()) rawStart++

                val directLen = Regex("""/Length\s+(\d+)(?!\s+\d+\s+R)\b""").find(dictPart)
                    ?.groupValues?.get(1)?.toIntOrNull()
                val explicitEnd = if (directLen != null && directLen >= 0 && rawStart + directLen <= bytes.size) {
                    val tailStart = rawStart + directLen
                    val probeTail = latin.substring(tailStart, minOf(latin.length, tailStart + 12))
                    if (probeTail.trimStart().startsWith("endstream")) tailStart else -1
                } else {
                    -1
                }

                if (explicitEnd >= rawStart) {
                    objects[objNum] = RawPdfObj(dictPart, bytes.copyOfRange(rawStart, explicitEnd))
                } else {
                    val endStreamIdx = latin.lastIndexOf("endstream", endObjIdx)
                    if (endStreamIdx > rawStart) {
                        var rawEnd = endStreamIdx
                        if (rawEnd > rawStart && bytes[rawEnd - 1] == '\n'.code.toByte()) rawEnd--
                        if (rawEnd > rawStart && bytes[rawEnd - 1] == '\r'.code.toByte()) rawEnd--
                        objects[objNum] = RawPdfObj(dictPart, bytes.copyOfRange(rawStart, rawEnd))
                    } else {
                        objects[objNum] = RawPdfObj(dictPart, null)
                    }
                }
            } else {
                objects[objNum] = RawPdfObj(segment.trim(), null)
            }
            pos = endObjIdx + 6
        }

        // Unpack any /ObjStm compressed objects (PDF 1.5+)
        val objStmEntries = objects.values.filter {
            it.rawStream != null && it.dictAndBodyLatin.contains("/ObjStm") && it.dictAndBodyLatin.contains("/FlateDecode")
        }
        for (stm in objStmEntries) {
            val entries = splitTopLevelDictEntries(stm.dictAndBodyLatin) ?: continue
            val countN = entries["N"]?.trim()?.toIntOrNull() ?: continue
            val firstOff = entries["First"]?.trim()?.toIntOrNull() ?: continue
            val rawData = stm.rawStream ?: continue
            val inflated = inflate(rawData) ?: continue
            val txt = String(inflated, StandardCharsets.ISO_8859_1)
            if (firstOff > txt.length) continue
            val headerTokens = txt.substring(0, firstOff).trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }
            for (k in 0 until minOf(countN, headerTokens.size / 2)) {
                val id = headerTokens[k * 2]
                val relOff = firstOff + headerTokens[k * 2 + 1]
                val nextOff = if (k + 1 < countN && (k + 1) * 2 + 1 < headerTokens.size) {
                    firstOff + headerTokens[(k + 1) * 2 + 1]
                } else {
                    txt.length
                }
                if (relOff in 0..nextOff && nextOff <= txt.length) {
                    objects.putIfAbsent(id, RawPdfObj(txt.substring(relOff, nextOff).trim(), null))
                }
            }
        }

        if (objects.isEmpty()) return null

        // Refuse encrypted PDFs explicitly (trailer or PDF 1.5 XRef streams, any PDF whitespace)
        val encryptKeyRegex = Regex("""/Encrypt(?:\s|<<|\[|$)""")
        if (encryptKeyRegex.containsMatchIn(latin)) {
            val lastTrailer = latin.lastIndexOf("trailer")
            if (lastTrailer >= 0 && encryptKeyRegex.containsMatchIn(latin.substring(lastTrailer))) return null
            if (objects.values.any {
                    val d = it.dictAndBodyLatin
                    (d.contains("/XRef") && encryptKeyRegex.containsMatchIn(d)) ||
                        (d.contains("/Filter") && d.contains("/Standard"))
                }
            ) return null
        }

        val rootNum = findRootObjNum(latin, objects) ?: return null
        val catalog = objects[rootNum] ?: return null
        val catalogDict = splitTopLevelDictEntries(catalog.dictAndBodyLatin) ?: return null
        val pagesRef = extractRefNum(catalogDict["Pages"]) ?: return null

        val leaves = ArrayList<LeafPage>()
        val pageTreeNodes = HashSet<Int>()
        for ((objId, rawObj) in objects) {
            val d = splitTopLevelDictEntries(rawObj.dictAndBodyLatin) ?: continue
            val t = d["Type"]?.trim()
            if (t == "/Page" || t == "/Pages") pageTreeNodes.add(objId)
        }
        val visited = HashSet<Int>()

        fun walkPages(
            nodeNum: Int,
            inhMediaBox: String?,
            inhCropBox: String?,
            inhResources: String?,
            inhRotate: Int
        ) {
            if (!visited.add(nodeNum)) return
            pageTreeNodes.add(nodeNum)
            val obj = objects[nodeNum] ?: return
            val dict = splitTopLevelDictEntries(obj.dictAndBodyLatin) ?: return
            val mb = dict["MediaBox"] ?: inhMediaBox
            val cb = dict["CropBox"] ?: inhCropBox
            val res = dict["Resources"] ?: inhResources
            val rot = dict["Rotate"]?.trim()?.toIntOrNull() ?: inhRotate

            val type = dict["Type"]?.trim()
            val kidsRaw = dict["Kids"]
            if (type == "/Page" || (type == null && kidsRaw == null && dict.containsKey("Contents"))) {
                leaves.add(LeafPage(nodeNum, mb, cb, res, rot))
            } else if (kidsRaw != null && (type == "/Pages" || type == null)) {
                for (kid in findIndirectRefsOutsideStrings(kidsRaw)) {
                    walkPages(kid, mb, cb, res, rot)
                }
            }
        }

        walkPages(pagesRef, null, null, null, 0)
        if (leaves.isEmpty()) return null
        return ParsedPdfDoc(rootNum, objects, leaves, pageTreeNodes)
    }

    private fun findRootObjNum(latin: String, objects: Map<Int, RawPdfObj>): Int? {
        val trIdx = latin.lastIndexOf("trailer")
        if (trIdx >= 0) {
            val tail = latin.substring(trIdx)
            val m = Regex("""/Root\s+(\d+)\s+\d+\s+R""").find(tail)
            if (m != null) return m.groupValues[1].toIntOrNull()
        }
        // PDF 1.5+ /Type /XRef stream holds /Root
        for ((_, obj) in objects) {
            if (obj.dictAndBodyLatin.contains("/Type") && obj.dictAndBodyLatin.contains("/XRef")) {
                val m = Regex("""/Root\s+(\d+)\s+\d+\s+R""").find(obj.dictAndBodyLatin)
                if (m != null) return m.groupValues[1].toIntOrNull()
            }
        }
        return objects.entries.firstOrNull { (_, v) ->
            v.dictAndBodyLatin.contains("/Type") && v.dictAndBodyLatin.contains("/Catalog")
        }?.key
    }

    private fun findEndObjOutsideStream(latin: String, start: Int): Int? {
        var i = start
        val n = latin.length
        var inStream = false
        while (i < n) {
            if (!inStream) {
                if (latin[i] == '(') {
                    i = skipPdfString(latin, i)
                    continue
                }
                if (latin[i] == '%' ) {
                    val eol = latin.indexOf('\n', i)
                    i = if (eol < 0) n else eol + 1
                    continue
                }
                if (latin.startsWith("stream", i) && isStreamKeyword(latin, i)) {
                    inStream = true
                    i += 6
                    continue
                }
                if (latin.startsWith("endobj", i) &&
                    (i == 0 || latin[i - 1].isWhitespace() || latin[i - 1] == '>' || latin[i - 1] == ']')
                ) {
                    return i
                }
                i++
            } else {
                val endStm = latin.indexOf("endstream", i)
                if (endStm < 0) return null
                inStream = false
                i = endStm + 9
            }
        }
        return null
    }

    private fun findDictEndBeforeStream(seg: String): Int {
        var i = 0
        val n = seg.length
        while (i < n) {
            if (seg[i] == '(') {
                i = skipPdfString(seg, i)
                continue
            }
            if (seg.startsWith("stream", i) && isStreamKeyword(seg, i)) {
                return i
            }
            i++
        }
        return -1
    }

    private fun isStreamKeyword(s: String, idx: Int): Boolean {
        val prevOk = idx == 0 || s[idx - 1].isWhitespace() || s[idx - 1] == '>'
        val after = idx + 6
        val nextOk = after < s.length && (s[after] == '\r' || s[after] == '\n')
        return prevOk && nextOk
    }

    private fun skipPdfString(s: String, start: Int): Int {
        var i = start + 1
        var depth = 1
        while (i < s.length && depth > 0) {
            val c = s[i]
            if (c == '\\') {
                i += 2
                continue
            }
            if (c == '(') depth++
            else if (c == ')') depth--
            i++
        }
        return i
    }

    private fun splitTopLevelDictEntries(raw: String): Map<String, String>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("<<")) return null
        var i = 2
        val n = trimmed.length
        val out = LinkedHashMap<String, String>()

        fun skipCommentsAndWs(idx: Int): Int {
            var p = idx
            while (p < n) {
                if (trimmed[p].isWhitespace()) { p++; continue }
                if (trimmed[p] == '%') {
                    while (p < n && trimmed[p] != '\n' && trimmed[p] != '\r') p++
                    continue
                }
                break
            }
            return p
        }

        while (i < n) {
            i = skipCommentsAndWs(i)
            if (i + 1 < n && trimmed[i] == '>' && trimmed[i + 1] == '>') break
            if (i >= n || trimmed[i] != '/') {
                i++
                continue
            }
            val keyStart = i + 1
            var keyEnd = keyStart
            while (keyEnd < n && !trimmed[keyEnd].isWhitespace() &&
                trimmed[keyEnd] !in charArrayOf('/', '<', '>', '[', ']', '(', ')', '%')
            ) {
                keyEnd++
            }
            val key = trimmed.substring(keyStart, keyEnd)
            i = skipCommentsAndWs(keyEnd)
            val valStart = i
            var valEnd = valStart
            var dictDepth = 0
            var arrDepth = 0
            var strDepth = 0
            loop@ while (valEnd < n) {
                val c = trimmed[valEnd]
                if (strDepth > 0) {
                    if (c == '\\') { valEnd += 2; continue }
                    if (c == '(') strDepth++
                    else if (c == ')') strDepth--
                    valEnd++
                    continue
                }
                when {
                    c == '(' -> { strDepth++; valEnd++ }
                    c == '<' && valEnd + 1 < n && trimmed[valEnd + 1] == '<' -> { dictDepth++; valEnd += 2 }
                    c == '>' && valEnd + 1 < n && trimmed[valEnd + 1] == '>' -> {
                        if (dictDepth == 0 && arrDepth == 0) break@loop
                        dictDepth--
                        valEnd += 2
                        if (dictDepth == 0 && arrDepth == 0) break@loop
                    }
                    c == '[' -> { arrDepth++; valEnd++ }
                    c == ']' -> {
                        arrDepth--
                        valEnd++
                        if (dictDepth == 0 && arrDepth == 0) break@loop
                    }
                    dictDepth == 0 && arrDepth == 0 && c == '/' -> {
                        val prevToken = trimmed.substring(valStart, valEnd).trim()
                        if (prevToken.isNotEmpty()) break@loop
                        valEnd++
                    }
                    else -> valEnd++
                }
            }
            if (key.isNotEmpty() && valEnd > valStart) {
                val valueStr = trimmed.substring(valStart, valEnd).trim()
                // Note: strip trailing key start if value didn't advance cleanly
                out[key] = valueStr
            }
            i = valEnd
        }
        return out
    }

    private fun buildDict(entries: Map<String, String>): String = buildString {
        append("<< ")
        entries.forEach { (k, v) ->
            append('/').append(k).append(' ').append(v).append(' ')
        }
        append(">>")
    }

    private fun extractRefNum(v: String?): Int? =
        v?.trim()?.let { Regex("""^(\d+)\s+\d+\s+R$""").matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }

    private fun findIndirectRefsOutsideStrings(s: String): List<Int> {
        val out = ArrayList<Int>()
        scanOutsideStrings(s) { chunk ->
            Regex("""\b(\d+)\s+\d+\s+R\b""").findAll(chunk).forEach { m ->
                m.groupValues[1].toIntOrNull()?.let { out.add(it) }
            }
            chunk
        }
        return out
    }

    private fun rewriteRefsOutsideStrings(s: String, map: Map<Int, Int>): String =
        scanOutsideStrings(s) { chunk ->
            Regex("""\b(\d+)\s+\d+\s+R\b""").replace(chunk) { m ->
                val oldId = m.groupValues[1].toIntOrNull()
                val mapped = if (oldId != null) map[oldId] else null
                if (mapped != null && mapped > 0) "$mapped 0 R" else "null"
            }
        }

    private fun encodeWinAnsiPdfLiteral(text: String): String {
        val sb = StringBuilder(text.length + 8)
        for (ch in text) {
            val winCode = when (ch) {
                '\u20AC' -> 0x80
                '\u201A' -> 0x82
                '\u0192' -> 0x83
                '\u201E' -> 0x84
                '\u2026' -> 0x85
                '\u2020' -> 0x86
                '\u2021' -> 0x87
                '\u2030' -> 0x89
                '\u2039' -> 0x8B
                '\u2018' -> 0x91
                '\u2019' -> 0x92
                '\u201C' -> 0x93
                '\u201D' -> 0x94
                '\u2022' -> 0x95
                '\u2013' -> 0x96
                '\u2014' -> 0x97
                '\u2122' -> 0x99
                '\u203A' -> 0x9B
                in '\u0020'..'\u007E' -> ch.code
                in '\u00A0'..'\u00FF' -> ch.code
                else -> 0x20
            }
            when {
                winCode == '('.code || winCode == ')'.code || winCode == '\\'.code -> sb.append('\\').append(winCode.toChar())
                winCode in 32..126 -> sb.append(winCode.toChar())
                else -> sb.append('\\').append(winCode.toString(8).padStart(3, '0'))
            }
        }
        return sb.toString()
    }

    private inline fun scanOutsideStrings(s: String, transform: (String) -> String): String {
        val sb = StringBuilder(s.length)
        var i = 0
        var plainStart = 0
        while (i < s.length) {
            if (s[i] == '(') {
                if (i > plainStart) sb.append(transform(s.substring(plainStart, i)))
                val strEnd = skipPdfString(s, i)
                sb.append(s, i, strEnd)
                i = strEnd
                plainStart = i
            } else {
                i++
            }
        }
        if (plainStart < s.length) sb.append(transform(s.substring(plainStart)))
        return sb.toString()
    }

    private fun skipWs(s: String, start: Int): Int {
        var i = start
        while (i < s.length && s[i].isWhitespace()) i++
        return i
    }

    private fun inflate(compressed: ByteArray): ByteArray? = runCatching {
        val inf = Inflater()
        try {
            inf.setInput(compressed)
            val baos = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var guard = 0
            while (!inf.finished() && guard < 4096) {
                val n = inf.inflate(buf)
                if (n <= 0) {
                    if (inf.needsInput() || inf.needsDictionary()) break
                } else {
                    baos.write(buf, 0, n)
                }
                guard++
            }
            baos.toByteArray()
        } finally {
            inf.end()
        }
    }.getOrNull()

    private fun fmt(v: Float): String = String.format(Locale.ROOT, "%.2f", v)
}
