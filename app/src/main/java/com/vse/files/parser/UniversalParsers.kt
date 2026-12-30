package com.vse.files.parser

import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.FileTypeClassifier
import java.io.ByteArrayInputStream
import java.util.Locale
import kotlin.math.min

/**
 * Pure-Kotlin parsers for RTF, Text/Code/Markdown/HTML, Archives, and Binary Hex Inspector fallback.
 */
object UniversalParsers {

    private const val MAX_TEXT_PREVIEW_BYTES = 1024 * 1024 // 1 MB fast preview cap
    private const val MAX_HEX_PREVIEW_BYTES = 16 * 1024 // 16 KB (1024 rows)

    fun parseBytes(meta: DocumentMeta, bytes: ByteArray): ParsedDocument {
        if (bytes.isEmpty()) {
            return ParsedDocument.ErrorDoc(
                meta = meta,
                message = "This file is empty (0 bytes) and contains no readable content."
            )
        }

        return when (meta.format) {
            DetectedFormat.DOCX -> parseOoxmlWithFallback(meta, bytes, "DOCX") { OoxmlParsers.parseDocx(meta, it) }
            DetectedFormat.XLSX -> parseOoxmlWithFallback(meta, bytes, "XLSX") { OoxmlParsers.parseXlsx(meta, it) }
            DetectedFormat.PPTX -> parseOoxmlWithFallback(meta, bytes, "PPTX") { OoxmlParsers.parsePptx(meta, it) }
            DetectedFormat.DOC_LEGACY -> Ole2LegacyExtractor.parseLegacyDoc(meta, bytes)
            DetectedFormat.XLS_LEGACY -> Ole2LegacyExtractor.parseLegacyXls(meta, bytes)
            DetectedFormat.PPT_LEGACY -> Ole2LegacyExtractor.parseLegacyPpt(meta, bytes)
            DetectedFormat.RTF -> parseRtf(meta, bytes.decodeToString())
            DetectedFormat.CSV, DetectedFormat.TSV -> {
                val slice = if (bytes.size > 4 * 1024 * 1024) bytes.copyOf(4 * 1024 * 1024) else bytes
                SpreadsheetEngine.parseDelimited(meta, slice.decodeToString())
            }
            DetectedFormat.ZIP_ARCHIVE -> {
                OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes), captureBytes = false).fold(
                    onSuccess = { zip ->
                        ParsedDocument.ArchiveDoc(
                            meta = meta,
                            entries = zip.entryInfos,
                            totalUncompressedBytes = zip.totalBytes,
                            truncated = zip.truncated,
                            warning = zip.rejectionWarning
                        )
                    },
                    onFailure = { err ->
                        ParsedDocument.ErrorDoc(
                            meta = meta,
                            message = "Could not inspect archive: ${err.message ?: "corrupt ZIP"}",
                            fallbackHex = buildBinaryFallback(meta, bytes)
                        )
                    }
                )
            }
            DetectedFormat.MARKDOWN,
            DetectedFormat.HTML,
            DetectedFormat.JSON,
            DetectedFormat.XML,
            DetectedFormat.CODE_TEXT -> parseTextOrCode(meta, bytes)
            DetectedFormat.BINARY_UNKNOWN,
            DetectedFormat.PDF,
            DetectedFormat.IMAGE -> buildBinaryFallback(meta, bytes)
        }
    }

    private inline fun parseOoxmlWithFallback(
        meta: DocumentMeta,
        bytes: ByteArray,
        formatLabel: String,
        parser: (OoxmlParsers.SafeZipContents) -> ParsedDocument
    ): ParsedDocument {
        val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        if (!isZip) {
            return ParsedDocument.ErrorDoc(
                meta = meta,
                message = "Not a valid ZIP/$formatLabel archive.",
                fallbackHex = buildBinaryFallback(meta, bytes)
            )
        }
        return OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).fold(
            onSuccess = { zip ->
                val result = parser(zip)
                if (result is ParsedDocument.ErrorDoc && result.fallbackHex == null) {
                    result.copy(fallbackHex = buildBinaryFallback(meta, bytes))
                } else {
                    result
                }
            },
            onFailure = { err ->
                ParsedDocument.ErrorDoc(
                    meta = meta,
                    message = "Could not open $formatLabel archive: ${err.message ?: "corrupt ZIP structure"}",
                    fallbackHex = buildBinaryFallback(meta, bytes)
                )
            }
        )
    }

    fun parseTextOrCode(meta: DocumentMeta, bytes: ByteArray): ParsedDocument.TextCodeDoc {
        val truncated = bytes.size > MAX_TEXT_PREVIEW_BYTES
        val slice = if (truncated) bytes.copyOf(MAX_TEXT_PREVIEW_BYTES) else bytes
        val text = slice.decodeToString().removePrefix("\uFEFF")
        val ext = FileTypeClassifier.extensionOf(meta.fileName).uppercase(Locale.ROOT)
        val lang = when (meta.format) {
            DetectedFormat.MARKDOWN -> "MARKDOWN"
            DetectedFormat.HTML -> "HTML"
            DetectedFormat.JSON -> "JSON"
            DetectedFormat.XML -> "XML"
            else -> ext.ifBlank { "TEXT" }
        }
        return ParsedDocument.TextCodeDoc(
            meta = meta,
            text = text,
            isMarkdown = meta.format == DetectedFormat.MARKDOWN,
            isHtml = meta.format == DetectedFormat.HTML,
            languageLabel = lang,
            lineCount = text.count { it == '\n' } + 1,
            truncated = truncated
        )
    }

    fun parseRtf(meta: DocumentMeta, rtf: String): ParsedDocument.WordDoc {
        val out = StringBuilder()
        val ignorableGroups = setOf(
            "fonttbl", "colortbl", "stylesheet", "info", "pict", "object",
            "header", "footer", "headerl", "headerr", "headerf", "footerl", "footerr", "footerf"
        )
        var depth = 0
        var ignoreDepth = Int.MAX_VALUE
        var i = 0
        while (i < rtf.length) {
            val ch = rtf[i]
            when (ch) {
                '{' -> {
                    depth++
                    i++
                }
                '}' -> {
                    if (depth == ignoreDepth) ignoreDepth = Int.MAX_VALUE
                    depth = (depth - 1).coerceAtLeast(0)
                    i++
                }
                '\\' -> {
                    if (i + 1 >= rtf.length) break
                    val next = rtf[i + 1]
                    when (next) {
                        '\\', '{', '}' -> {
                            if (depth < ignoreDepth) out.append(next)
                            i += 2
                        }
                        '*' -> {
                            if (ignoreDepth == Int.MAX_VALUE) ignoreDepth = depth
                            i += 2
                        }
                        '\'' -> {
                            if (i + 3 < rtf.length && depth < ignoreDepth) {
                                val code = rtf.substring(i + 2, i + 4).toIntOrNull(16)
                                if (code != null) out.append(code.toChar())
                            }
                            i += 4
                        }
                        '~' -> {
                            if (depth < ignoreDepth) out.append(' ')
                            i += 2
                        }
                        '\r', '\n' -> {
                            if (depth < ignoreDepth) out.append('\n')
                            i += 2
                        }
                        else -> {
                            var j = i + 1
                            while (j < rtf.length && rtf[j].isLetter()) j++
                            val word = rtf.substring(i + 1, j)
                            var k = j
                            if (k < rtf.length && (rtf[k] == '-' || rtf[k].isDigit())) {
                                if (rtf[k] == '-') k++
                                while (k < rtf.length && rtf[k].isDigit()) k++
                            }
                            val param = if (k > j) rtf.substring(j, k).toIntOrNull() else null
                            if (k < rtf.length && rtf[k] == ' ') k++

                            if (word in ignorableGroups && ignoreDepth == Int.MAX_VALUE) {
                                ignoreDepth = depth
                            } else if (depth < ignoreDepth) {
                                when (word) {
                                    "par", "line" -> out.append('\n')
                                    "tab" -> out.append("    ")
                                    "u" -> if (param != null) {
                                        val code = if (param < 0) param + 65536 else param
                                        out.append(code.toChar())
                                        if (k < rtf.length && rtf[k] == '?') k++
                                    }
                                }
                            }
                            i = k
                        }
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (depth < ignoreDepth) out.append(ch)
                    i++
                }
            }
        }

        val blocks = out.toString()
            .lines()
            .map { it.trimEnd() }
            .filter { it.isNotEmpty() }
            .map { WordBlock.Paragraph(listOf(TextRun(it))) }

        return ParsedDocument.WordDoc(meta = meta, blocks = blocks)
    }

    fun buildBinaryFallback(meta: DocumentMeta, bytes: ByteArray): ParsedDocument.BinaryFallbackDoc {
        val magicDesc = describeMagicBytes(bytes)
        val strings = extractPrintableStrings(bytes)
        val limit = min(bytes.size, MAX_HEX_PREVIEW_BYTES)
        val rows = ArrayList<HexRow>((limit + 7) / 8)
        var off = 0
        while (off < limit) {
            val end = min(off + 8, limit)
            val hex = StringBuilder(24)
            val ascii = StringBuilder(8)
            for (k in off until off + 8) {
                if (k < end) {
                    val v = bytes[k].toInt() and 0xFF
                    hex.append(String.format(Locale.ROOT, "%02X ", v))
                    ascii.append(if (v in 0x20..0x7E) v.toChar() else '.')
                } else {
                    hex.append("   ")
                }
            }
            rows.add(HexRow(offset = off, hexBytes = hex.toString().trimEnd(), asciiText = ascii.toString()))
            off += 8
        }
        return ParsedDocument.BinaryFallbackDoc(
            meta = meta,
            magicDescription = magicDesc,
            readableStrings = strings,
            hexRows = rows,
            totalPreviewedBytes = limit
        )
    }

    fun describeMagicBytes(bytes: ByteArray): String {
        if (bytes.size < 4) return "Short binary stream (${bytes.size} bytes)"
        val hex4 = String.format(
            Locale.ROOT,
            "%02X %02X %02X %02X",
            bytes[0].toInt() and 0xFF,
            bytes[1].toInt() and 0xFF,
            bytes[2].toInt() and 0xFF,
            bytes[3].toInt() and 0xFF
        )
        return when {
            bytes.size >= 16 && String(bytes, 0, 15, Charsets.US_ASCII) == "SQLite format 3" ->
                "SQLite 3 Database ($hex4)"
            bytes[0] == 0x7F.toByte() && bytes[1] == 'E'.code.toByte() &&
                bytes[2] == 'L'.code.toByte() && bytes[3] == 'F'.code.toByte() ->
                "ELF Executable / Shared Library ($hex4)"
            bytes[0] == 'M'.code.toByte() && bytes[1] == 'Z'.code.toByte() ->
                "Windows PE / MZ Binary ($hex4)"
            bytes[0] == 0x1F.toByte() && bytes[1] == 0x8B.toByte() ->
                "GZIP Compressed Archive ($hex4)"
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'a'.code.toByte() &&
                bytes[2] == 'r'.code.toByte() && bytes[3] == '!'.code.toByte() ->
                "RAR Archive ($hex4)"
            bytes[0] == '7'.code.toByte() && bytes[1] == 'z'.code.toByte() ->
                "7-Zip Archive ($hex4)"
            bytes[0] == 'd'.code.toByte() && bytes[1] == 'e'.code.toByte() &&
                bytes[2] == 'x'.code.toByte() ->
                "Android Dalvik Executable (DEX)"
            bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() &&
                bytes[2] == '3'.code.toByte() ->
                "MP3 Audio with ID3 Tag ($hex4)"
            bytes.size >= 8 && String(bytes, 4, 4, Charsets.US_ASCII) == "ftyp" ->
                "ISO Base Media / MP4 Container ($hex4)"
            bytes[0] == 'O'.code.toByte() && bytes[1] == 'g'.code.toByte() &&
                bytes[2] == 'g'.code.toByte() && bytes[3] == 'S'.code.toByte() ->
                "Ogg Media Stream ($hex4)"
            bytes[0] == 0x00.toByte() && bytes[1] == 'a'.code.toByte() &&
                bytes[2] == 's'.code.toByte() && bytes[3] == 'm'.code.toByte() ->
                "WebAssembly Binary (WASM)"
            else -> "Raw Binary Stream (Header $hex4)"
        }
    }

    private fun extractPrintableStrings(bytes: ByteArray): List<String> {
        val out = LinkedHashSet<String>()
        val sb = StringBuilder()
        val limit = min(bytes.size, 256 * 1024)
        for (i in 0 until limit) {
            val v = bytes[i].toInt() and 0xFF
            if (v in 0x20..0x7E) {
                sb.append(v.toChar())
            } else {
                if (sb.length >= 4) {
                    out.add(sb.toString().trim())
                    if (out.size >= 150) break
                }
                sb.clear()
            }
        }
        if (sb.length >= 4 && out.size < 150) {
            out.add(sb.toString().trim())
        }
        return out.asSequence()
            .map { it.trim() }
            .filter { candidate ->
                if (candidate.length < 4) return@filter false
                val alnum = candidate.count { it.isLetterOrDigit() }
                val weirdPunct = candidate.count {
                    !it.isLetterOrDigit() && it !in setOf(' ', '_', '-', '.', '/', ':', '(', ')', ',', '@', '?', '=', '&', '+', '%')
                }
                alnum >= 4 && weirdPunct == 0 && alnum * 100 / candidate.length >= 60
            }
            .toList()
    }
}
