package com.vse.files.parser

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import kotlin.math.min

/**
 * Pure-Kotlin Compound Binary File (OLE2 / MS-CFB) stream reader & BIFF8/Word/PPT extractor.
 * Allows opening legacy .doc, .xls, and .ppt files cleanly on smartphones without Apache POI bloat.
 */
object Ole2LegacyExtractor {

    private const val ENDOFCHAIN = -2
    private const val FREESECT = -1
    private val MAGIC = byteArrayOf(
        0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(),
        0xA1.toByte(), 0xB1.toByte(), 0x1A.toByte(), 0xE1.toByte()
    )

    data class StreamEntry(val name: String, val bytes: ByteArray)

    fun extractStreams(raw: ByteArray): Map<String, ByteArray> {
        if (raw.size < 512) return emptyMap()
        for (i in MAGIC.indices) {
            if (raw[i] != MAGIC[i]) return emptyMap()
        }

        val buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        val sectorShift = buf.getShort(30).toInt() and 0xFFFF
        val miniShift = buf.getShort(32).toInt() and 0xFFFF
        if (sectorShift !in 9..12) return emptyMap()
        val sectorSize = 1 shl sectorShift
        val miniSectorSize = 1 shl miniShift

        val firstDirSector = buf.getInt(48)
        val miniCutoff = buf.getInt(56).toLong() and 0xFFFFFFFFL
        val firstMiniFatSector = buf.getInt(60)
        val numDifat = buf.getInt(72)
        val firstDifatSector = buf.getInt(68)

        val totalSectors = (raw.size - 512) / sectorSize
        if (totalSectors <= 0) return emptyMap()

        fun sectorOffset(sec: Int): Int = 512 + sec * sectorSize

        // Gather FAT sector indices from DIFAT array in header (109 entries) + DIFAT chain
        val fatSectors = ArrayList<Int>()
        for (i in 0 until 109) {
            val s = buf.getInt(76 + i * 4)
            if (s >= 0 && s < totalSectors) fatSectors.add(s)
        }
        var difatSec = firstDifatSector
        var difatHops = 0
        while (difatSec >= 0 && difatSec < totalSectors && difatHops < numDifat + 4) {
            val off = sectorOffset(difatSec)
            val entriesPerSec = (sectorSize / 4) - 1
            for (i in 0 until entriesPerSec) {
                val s = buf.getInt(off + i * 4)
                if (s >= 0 && s < totalSectors) fatSectors.add(s)
            }
            difatSec = buf.getInt(off + entriesPerSec * 4)
            difatHops++
        }

        // Build FAT table
        val fat = IntArray(fatSectors.size * (sectorSize / 4)) { FREESECT }
        for ((idx, sec) in fatSectors.withIndex()) {
            val off = sectorOffset(sec)
            if (off + sectorSize <= raw.size) {
                val base = idx * (sectorSize / 4)
                for (j in 0 until sectorSize / 4) {
                    fat[base + j] = buf.getInt(off + j * 4)
                }
            }
        }

        fun readChain(startSec: Int, expectedLen: Int): ByteArray {
            if (startSec < 0 || startSec >= totalSectors) return ByteArray(0)
            val visited = HashSet<Int>()
            val out = ArrayList<ByteArray>()
            var sec = startSec
            var total = 0
            val cap = if (expectedLen > 0) min(expectedLen, 16 * 1024 * 1024) else 16 * 1024 * 1024
            while (sec >= 0 && sec < totalSectors && sec != ENDOFCHAIN && visited.add(sec) && total < cap) {
                val off = sectorOffset(sec)
                if (off + sectorSize > raw.size) break
                val take = min(sectorSize, cap - total)
                out.add(raw.copyOfRange(off, off + take))
                total += take
                sec = if (sec < fat.size) fat[sec] else ENDOFCHAIN
            }
            val res = ByteArray(total)
            var pos = 0
            for (chunk in out) {
                System.arraycopy(chunk, 0, res, pos, chunk.size)
                pos += chunk.size
            }
            return res
        }

        val dirBytes = readChain(firstDirSector, 2 * 1024 * 1024)
        if (dirBytes.size < 128) return emptyMap()

        val dirBuf = ByteBuffer.wrap(dirBytes).order(ByteOrder.LITTLE_ENDIAN)
        val entryCount = dirBytes.size / 128

        // Root entry holds the mini stream
        val rootStart = dirBuf.getInt(116)
        val rootSize = dirBuf.getInt(120)
        val miniStream = if (rootStart >= 0 && rootSize > 0) readChain(rootStart, rootSize) else ByteArray(0)
        val miniFatBytes = if (firstMiniFatSector >= 0) readChain(firstMiniFatSector, 512 * 1024) else ByteArray(0)
        val miniFat = IntArray(miniFatBytes.size / 4) { idx ->
            ByteBuffer.wrap(miniFatBytes, idx * 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt()
        }

        fun readMiniChain(startSec: Int, expectedLen: Int): ByteArray {
            if (miniStream.isEmpty() || startSec < 0) return ByteArray(0)
            val cap = min(expectedLen, miniStream.size)
            val res = ByteArray(cap)
            var pos = 0
            var sec = startSec
            val visited = HashSet<Int>()
            while (sec >= 0 && sec != ENDOFCHAIN && visited.add(sec) && pos < cap) {
                val off = sec * miniSectorSize
                if (off + miniSectorSize > miniStream.size) break
                val take = min(miniSectorSize, cap - pos)
                System.arraycopy(miniStream, off, res, pos, take)
                pos += take
                sec = if (sec < miniFat.size) miniFat[sec] else ENDOFCHAIN
            }
            return res
        }

        val streams = LinkedHashMap<String, ByteArray>()
        for (i in 0 until entryCount) {
            val base = i * 128
            val objType = dirBytes[base + 66].toInt() and 0xFF
            if (objType != 2) continue // only stream objects
            val nameByteLen = (dirBuf.getShort(base + 64).toInt() and 0xFFFF).coerceIn(0, 64)
            if (nameByteLen < 2) continue
            val name = String(dirBytes, base, nameByteLen - 2, Charsets.UTF_16LE)
            val startSec = dirBuf.getInt(base + 116)
            val size = (dirBuf.getInt(base + 120).toLong() and 0xFFFFFFFFL).toInt().coerceAtLeast(0)
            val streamData = if (size < miniCutoff && miniStream.isNotEmpty()) {
                readMiniChain(startSec, size)
            } else {
                readChain(startSec, size)
            }
            streams[name] = streamData
        }
        return streams
    }

    fun parseLegacyDoc(meta: DocumentMeta, raw: ByteArray): ParsedDocument {
        val streams = extractStreams(raw)
        val wordStream = streams["WordDocument"]
            ?: return ParsedDocument.ErrorDoc(
                meta = meta,
                message = "Could not locate WordDocument stream inside legacy .doc file.",
                fallbackHex = UniversalParsers.buildBinaryFallback(meta, raw)
            )

        // Check FIB encryption flag (offset 10-11, bit 0x0100 fEncrypted)
        if (wordStream.size >= 12) {
            val flags = ByteBuffer.wrap(wordStream, 10, 2).order(ByteOrder.LITTLE_ENDIAN).getShort().toInt()
            if ((flags and 0x0100) != 0) {
                return ParsedDocument.LockedDoc(
                    meta = meta,
                    reason = "This legacy .doc file is password-encrypted."
                )
            }
        }

        val paragraphs = extractReadableDocRuns(wordStream)
        val blocks = paragraphs.map { line ->
            WordBlock.Paragraph(runs = listOf(TextRun(line)))
        }
        return ParsedDocument.WordDoc(
            meta = meta,
            blocks = blocks,
            notice = "Legacy .doc (97-2003 binary): showing extracted text paragraphs; complex layout formatting is simplified."
        )
    }

    fun parseLegacyXls(meta: DocumentMeta, raw: ByteArray): ParsedDocument {
        val streams = extractStreams(raw)
        val workbook = streams["Workbook"] ?: streams["Book"]
            ?: return ParsedDocument.ErrorDoc(
                meta = meta,
                message = "Could not locate Workbook stream inside legacy .xls file.",
                fallbackHex = UniversalParsers.buildBinaryFallback(meta, raw)
            )

        // Walk BIFF8 records: 2-byte type, 2-byte len, payload
        val sst = ArrayList<String>()
        val sheetNames = ArrayList<String>()
        val sheetOffsets = ArrayList<Int>()
        val allCells = ArrayList<MutableMap<Pair<Int, Int>, SheetCell>>()

        var pos = 0
        var activeSheetIdx = -1
        var encrypted = false

        while (pos + 4 <= workbook.size) {
            val recType = u16(workbook, pos)
            val recLen = u16(workbook, pos + 2)
            pos += 4
            if (recLen < 0 || pos + recLen > workbook.size) break

            when (recType) {
                0x002F -> encrypted = true // FILEPASS
                0x0085 -> { // BOUNDSHEET
                    if (recLen >= 8) {
                        val offset = u32(workbook, pos)
                        val nameLen = workbook[pos + 6].toInt() and 0xFF
                        val flags = workbook[pos + 7].toInt() and 0xFF
                        val isUnicode = (flags and 0x01) != 0
                        val nameStart = pos + 8
                        val name = if (isUnicode && nameStart + nameLen * 2 <= pos + recLen) {
                            String(workbook, nameStart, nameLen * 2, Charsets.UTF_16LE)
                        } else if (!isUnicode && nameStart + nameLen <= pos + recLen) {
                            String(workbook, nameStart, nameLen, Charset.forName("windows-1252"))
                        } else {
                            "Sheet ${sheetNames.size + 1}"
                        }
                        sheetNames.add(name)
                        sheetOffsets.add(offset)
                        allCells.add(HashMap())
                    }
                }
                0x00FC -> { // SST
                    parseBiff8Sst(workbook, pos, recLen, sst)
                }
                0x0809 -> { // BOF
                    val bofStart = pos - 4
                    val matched = sheetOffsets.indexOfFirst { it == bofStart }
                    if (matched >= 0) activeSheetIdx = matched
                }
                0x00FD -> if (activeSheetIdx in allCells.indices && recLen >= 10) { // LABELSST
                    val r = u16(workbook, pos)
                    val c = u16(workbook, pos + 2)
                    val sstIdx = u32(workbook, pos + 6)
                    val text = sst.getOrElse(sstIdx) { "" }
                    allCells[activeSheetIdx][r to c] = SheetCell(r, c, text, isHeader = r == 0)
                }
                0x0204 -> if (activeSheetIdx in allCells.indices && recLen >= 8) { // LABEL
                    val r = u16(workbook, pos)
                    val c = u16(workbook, pos + 2)
                    val len = u16(workbook, pos + 6)
                    if (pos + 8 + len <= pos + recLen) {
                        val text = String(workbook, pos + 8, len, Charset.forName("windows-1252"))
                        allCells[activeSheetIdx][r to c] = SheetCell(r, c, text, isHeader = r == 0)
                    }
                }
                0x0203 -> if (activeSheetIdx in allCells.indices && recLen >= 14) { // NUMBER
                    val r = u16(workbook, pos)
                    val c = u16(workbook, pos + 2)
                    val d = ByteBuffer.wrap(workbook, pos + 6, 8).order(ByteOrder.LITTLE_ENDIAN).getDouble()
                    val text = SpreadsheetEngine.formatNumericCell(d.toString())
                    allCells[activeSheetIdx][r to c] = SheetCell(r, c, text, isHeader = r == 0, isNumeric = true)
                }
                0x027E -> if (activeSheetIdx in allCells.indices && recLen >= 10) { // RK
                    val r = u16(workbook, pos)
                    val c = u16(workbook, pos + 2)
                    val rk = u32(workbook, pos + 6)
                    val d = decodeRk(rk)
                    val text = SpreadsheetEngine.formatNumericCell(d.toString())
                    allCells[activeSheetIdx][r to c] = SheetCell(r, c, text, isHeader = r == 0, isNumeric = true)
                }
            }
            pos += recLen
        }

        if (encrypted) {
            return ParsedDocument.LockedDoc(
                meta = meta,
                reason = "This legacy .xls workbook is password-encrypted."
            )
        }

        if (allCells.isEmpty()) {
            val strings = extractReadableDocRuns(workbook)
            val rows = strings.mapIndexed { idx, s -> listOf(SheetCell(idx, 0, s)) }
            return ParsedDocument.SpreadsheetDoc(
                meta = meta,
                sheets = listOf(SheetData("Extracted", rows.size, 1, rows)),
                notice = "Legacy .xls stream contained no standard BIFF8 sheet cells; showing extracted text values."
            )
        }

        val sheets = allCells.mapIndexed { idx, cellMap ->
            val name = sheetNames.getOrElse(idx) { "Sheet ${idx + 1}" }
            if (cellMap.isEmpty()) {
                SheetData(name, 0, 0, emptyList())
            } else {
                val maxR = (cellMap.keys.maxOf { it.first } + 1).coerceAtMost(2000)
                val maxC = (cellMap.keys.maxOf { it.second } + 1).coerceAtMost(100)
                val rows = List(maxR) { r ->
                    List(maxC) { c ->
                        cellMap[r to c] ?: SheetCell(r, c, "", isHeader = r == 0)
                    }
                }
                SheetData(name, maxR, maxC, rows)
            }
        }

        return ParsedDocument.SpreadsheetDoc(
            meta = meta,
            sheets = sheets,
            notice = "Legacy .xls (97-2003 BIFF8): showing sheet cells; formula recalculation and legacy styling are simplified."
        )
    }

    fun parseLegacyPpt(meta: DocumentMeta, raw: ByteArray): ParsedDocument {
        val streams = extractStreams(raw)
        val pptStream = streams["PowerPoint Document"]
            ?: return ParsedDocument.ErrorDoc(
                meta = meta,
                message = "Could not locate PowerPoint Document stream inside legacy .ppt file.",
                fallbackHex = UniversalParsers.buildBinaryFallback(meta, raw)
            )

        // Extract TextCharsAtom (0x0FA0 UTF-16LE) and TextBytesAtom (0x0FA8 CP1252) grouped by SlideContainer (0x03EE)
        val slides = ArrayList<PresentationSlide>()
        val slideTexts = ArrayList<String>()
        var slideNum = 1
        var i = 0
        while (i + 8 <= pptStream.size) {
            val verInst = u16(pptStream, i)
            val recType = u16(pptStream, i + 2)
            val recLen = u32(pptStream, i + 4)
            val ver = verInst and 0x0F
            if (recType == 0x03EE && ver == 0x0F) { // Slide container
                if (slideTexts.isNotEmpty()) {
                    slides.add(buildLegacySlide(slideNum++, slideTexts))
                    slideTexts.clear()
                }
                i += 8
                continue
            }
            if (ver != 0x0F && recLen in 1..65536 && i + 8 + recLen <= pptStream.size) {
                when (recType) {
                    0x0FA0 -> { // TextCharsAtom (UTF-16LE)
                        val text = String(pptStream, i + 8, recLen, Charsets.UTF_16LE)
                            .replace('\r', '\n').trim()
                        if (text.isNotBlank()) slideTexts.add(text)
                    }
                    0x0FA8 -> { // TextBytesAtom (CP1252)
                        val text = String(pptStream, i + 8, recLen, Charset.forName("windows-1252"))
                            .replace('\r', '\n').trim()
                        if (text.isNotBlank()) slideTexts.add(text)
                    }
                }
                i += 8 + recLen
            } else {
                i += 8
            }
        }
        if (slideTexts.isNotEmpty()) {
            slides.add(buildLegacySlide(slideNum, slideTexts))
        }

        if (slides.isEmpty()) {
            val fallbackLines = extractReadableDocRuns(pptStream)
            if (fallbackLines.isNotEmpty()) {
                slides.add(buildLegacySlide(1, fallbackLines))
            }
        }

        return ParsedDocument.PresentationDoc(
            meta = meta,
            aspectRatio = 4f / 3f,
            slides = slides,
            notice = "Legacy .ppt (97-2003 binary): showing extracted slide text blocks; vector graphics and animations are simplified."
        )
    }

    private fun buildLegacySlide(index: Int, blocks: List<String>): PresentationSlide {
        val elements = ArrayList<SlideElement>()
        val title = blocks.firstOrNull().orEmpty()
        if (title.isNotBlank()) {
            elements.add(
                SlideElement.TextShape(
                    normX = 0.08f, normY = 0.08f, normW = 0.84f, normH = 0.2f,
                    fillColorHex = null,
                    paragraphs = listOf(SlideParagraph(listOf(TextRun(title, bold = true, fontSizeSp = 22f)))),
                    isTitle = true
                )
            )
        }
        val body = blocks.drop(1).flatMap { it.lines() }.filter { it.isNotBlank() }
        if (body.isNotEmpty()) {
            elements.add(
                SlideElement.TextShape(
                    normX = 0.08f, normY = 0.30f, normW = 0.84f, normH = 0.62f,
                    fillColorHex = null,
                    paragraphs = body.map { SlideParagraph(listOf(TextRun(it, fontSizeSp = 15f)), isBullet = true) }
                )
            )
        }
        return PresentationSlide(index = index, backgroundHex = "FFFFFF", elements = elements)
    }

    private fun parseBiff8Sst(buf: ByteArray, offset: Int, len: Int, out: MutableList<String>) {
        if (len < 8) return
        val totalUnique = u32(buf, offset + 4).coerceIn(0, 20000)
        var p = offset + 8
        val end = offset + len
        for (idx in 0 until totalUnique) {
            if (p + 3 > end) break
            val cch = u16(buf, p)
            val flags = buf[p + 2].toInt() and 0xFF
            p += 3
            val hasRich = (flags and 0x08) != 0
            val hasExt = (flags and 0x04) != 0
            val isUnicode = (flags and 0x01) != 0
            val rtCount = if (hasRich && p + 2 <= end) { val v = u16(buf, p); p += 2; v } else 0
            val extLen = if (hasExt && p + 4 <= end) { val v = u32(buf, p); p += 4; v } else 0
            val byteLen = if (isUnicode) cch * 2 else cch
            if (p + byteLen > end) break
            val str = if (isUnicode) {
                String(buf, p, byteLen, Charsets.UTF_16LE)
            } else {
                String(buf, p, byteLen, Charset.forName("windows-1252"))
            }
            out.add(str)
            p += byteLen + rtCount * 4 + extLen
        }
    }

    private fun decodeRk(rk: Int): Double {
        val isInt = (rk and 0x02) != 0
        val div100 = (rk and 0x01) != 0
        val base = if (isInt) {
            (rk shr 2).toDouble()
        } else {
            val bits = (rk and -4).toLong() shl 32
            java.lang.Double.longBitsToDouble(bits)
        }
        return if (div100) base / 100.0 else base
    }

    private fun extractReadableDocRuns(bytes: ByteArray): List<String> {
        val results = LinkedHashSet<String>()
        // Scan ASCII/CP1252 printable chunks
        val sb = StringBuilder()
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            if (v in 0x20..0x7E || v == 0x0A || v == 0x0D || v == 0x09) {
                sb.append(if (v == 0x0D) '\n' else v.toChar())
            } else {
                if (sb.length >= 6) {
                    sb.toString().lines().map { it.trim() }.filter { isMeaningfulText(it) }
                        .forEach { results.add(it) }
                }
                sb.clear()
            }
        }
        if (sb.length >= 6) {
            sb.toString().lines().map { it.trim() }.filter { isMeaningfulText(it) }
                .forEach { results.add(it) }
        }
        return results.take(800)
    }

    private fun isMeaningfulText(s: String): Boolean {
        if (s.length < 3) return false
        val letters = s.count { it.isLetterOrDigit() }
        return letters >= 2 && s != "Root Entry" && !s.startsWith("Microsoft") && !s.startsWith("Normal.dot")
    }

    private fun u16(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

    private fun u32(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)
}
