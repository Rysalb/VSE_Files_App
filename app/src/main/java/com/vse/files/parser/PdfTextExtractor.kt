package com.vse.files.parser

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.Inflater

/**
 * Pure-JVM Kotlin helper that decompresses PDF content streams and extracts readable
 * BT..ET text blocks for PDF-to-Word / PDF-to-Text offline conversions without native libs.
 */
object PdfTextExtractor {

    /**
     * Extracts readable text per PDF page (0-indexed list matching page order) for in-document search.
     * Returns empty strings for scanned image-only pages without embedded text streams.
     */
    fun extractPagesText(pdfBytes: ByteArray, maxLinesPerPage: Int = 800): List<String> {
        if (pdfBytes.isEmpty()) return emptyList()
        val streams = PdfObjectCodec.extractPageContentStreams(pdfBytes) ?: return emptyList()
        return streams.map { stream ->
            if (!stream.contains("BT") || !stream.contains("ET")) {
                ""
            } else {
                val lines = ArrayList<String>()
                parseTextOperators(stream, lines, maxLinesPerPage)
                lines.joinToString("\n")
            }
        }
    }

    fun extractParagraphs(pdfBytes: ByteArray, maxParagraphs: Int = 400): List<String> {
        if (pdfBytes.isEmpty()) return emptyList()
        val latin = String(pdfBytes, StandardCharsets.ISO_8859_1)
        val out = ArrayList<String>()
        var searchPos = 0

        while (out.size < maxParagraphs) {
            val streamIdx = findStreamKeyword(latin, searchPos)
            if (streamIdx < 0) break
            var dataStart = streamIdx + 6
            if (dataStart < latin.length && latin[dataStart] == '\r') dataStart++
            if (dataStart < latin.length && latin[dataStart] == '\n') dataStart++
            val endIdx = latin.indexOf("endstream", dataStart)
            if (endIdx < 0) break
            searchPos = endIdx + 9

            val sliceLen = (endIdx - dataStart).coerceIn(0, 8 * 1024 * 1024)
            if (sliceLen <= 0) continue
            val rawStream = pdfBytes.copyOfRange(dataStart, dataStart + sliceLen)
            val headerWindow = latin.substring((streamIdx - 220).coerceAtLeast(0), streamIdx)
            val contentText = if (headerWindow.contains("/FlateDecode")) {
                inflateQuietly(rawStream)?.let { String(it, StandardCharsets.ISO_8859_1) } ?: ""
            } else {
                String(rawStream, StandardCharsets.ISO_8859_1)
            }
            if (contentText.contains("BT") && contentText.contains("ET")) {
                parseTextOperators(contentText, out, maxParagraphs)
            }
        }
        return out
    }

    private fun findStreamKeyword(s: String, fromIndex: Int): Int {
        var pos = fromIndex
        while (pos < s.length) {
            val idx = s.indexOf("stream", pos)
            if (idx < 0) return -1
            val prevOk = idx == 0 || s[idx - 1].isWhitespace() || s[idx - 1] == '>'
            val after = idx + 6
            val nextOk = after < s.length && (s[after] == '\r' || s[after] == '\n')
            if (prevOk && nextOk) return idx
            pos = idx + 6
        }
        return -1
    }

    private fun inflateQuietly(compressed: ByteArray): ByteArray? {
        return runCatching {
            val inflater = Inflater()
            try {
                inflater.setInput(compressed)
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var guard = 0
                while (!inflater.finished() && guard < 4096) {
                    val count = inflater.inflate(buf)
                    if (count <= 0) {
                        if (inflater.needsInput() || inflater.needsDictionary()) break
                    } else {
                        out.write(buf, 0, count)
                    }
                    guard++
                }
                out.toByteArray()
            } finally {
                inflater.end()
            }
        }.getOrNull()
    }

    private fun parseTextOperators(stream: String, out: MutableList<String>, maxParagraphs: Int) {
        val currentLine = StringBuilder()
        var inText = false
        var inArray = false
        var pendingSpace = false

        fun flushLine() {
            val cleaned = currentLine.toString().replace(Regex("\\s+"), " ").trim()
            if (cleaned.isNotEmpty() && out.size < maxParagraphs) {
                out.add(cleaned)
            }
            currentLine.clear()
            pendingSpace = false
        }

        fun appendFragment(frag: String) {
            if (frag.isEmpty()) return
            if (pendingSpace && currentLine.isNotEmpty() &&
                !currentLine.last().isWhitespace() && !frag.first().isWhitespace()
            ) {
                currentLine.append(' ')
            }
            currentLine.append(frag)
            pendingSpace = false
        }

        var i = 0
        val n = stream.length
        while (i < n && out.size < maxParagraphs) {
            val ch = stream[i]
            when {
                ch == '%' -> {
                    while (i < n && stream[i] != '\n' && stream[i] != '\r') i++
                }
                ch == '[' -> {
                    if (inText) inArray = true
                    i++
                }
                ch == ']' -> {
                    inArray = false
                    i++
                }
                ch == '(' -> {
                    val (lit, nextIdx) = readLiteralString(stream, i)
                    i = nextIdx
                    if (inText) {
                        var k = i
                        while (k < n && stream[k].isWhitespace()) k++
                        if (k < n && (stream[k] == '\'' || stream[k] == '"')) {
                            flushLine()
                            i = k + 1
                            appendFragment(lit)
                            pendingSpace = true
                        } else {
                            appendFragment(lit)
                        }
                    }
                }
                ch == '<' -> {
                    if (i + 1 < n && stream[i + 1] != '<') {
                        val close = stream.indexOf('>', i + 1)
                        if (close > i) {
                            if (inText) {
                                appendFragment(decodeHexPdfString(stream.substring(i + 1, close)))
                            }
                            i = close + 1
                        } else {
                            i++
                        }
                    } else {
                        i += 2
                    }
                }
                inText && inArray && (ch == '-' || ch.isDigit() || ch == '.') -> {
                    val start = i
                    i++
                    while (i < n && (stream[i].isDigit() || stream[i] == '.')) i++
                    val num = stream.substring(start, i).toDoubleOrNull()
                    if (num != null && num <= -120.0) {
                        pendingSpace = true
                    }
                }
                inText && stream.startsWith("Tj", i) && isWordBoundary(stream, i, 2) -> {
                    pendingSpace = true
                    i += 2
                }
                inText && stream.startsWith("TJ", i) && isWordBoundary(stream, i, 2) -> {
                    pendingSpace = true
                    i += 2
                }
                stream.startsWith("BT", i) && isWordBoundary(stream, i, 2) -> {
                    flushLine()
                    inText = true
                    inArray = false
                    i += 2
                }
                stream.startsWith("ET", i) && isWordBoundary(stream, i, 2) -> {
                    flushLine()
                    inText = false
                    inArray = false
                    i += 2
                }
                inText && ((stream.startsWith("Td", i) || stream.startsWith("TD", i) || stream.startsWith("T*", i) || stream.startsWith("Tm", i)) &&
                    isWordBoundary(stream, i, 2)) -> {
                    if (currentLine.isNotEmpty()) flushLine()
                    i += 2
                }
                else -> i++
            }
        }
        flushLine()
    }

    private fun isWordBoundary(s: String, idx: Int, len: Int): Boolean {
        val prevOk = idx == 0 || s[idx - 1].isWhitespace() || s[idx - 1] == ']' || s[idx - 1] == ')'
        val nextIdx = idx + len
        val nextOk = nextIdx >= s.length || s[nextIdx].isWhitespace()
        return prevOk && nextOk
    }

    private fun readLiteralString(s: String, openIdx: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var depth = 0
        var i = openIdx
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                val next = s[i + 1]
                when (next) {
                    'n' -> { sb.append(' '); i += 2 }
                    'r' -> { i += 2 }
                    't' -> { sb.append(' '); i += 2 }
                    '(', ')', '\\' -> { sb.append(next); i += 2 }
                    in '0'..'7' -> {
                        var octEnd = i + 2
                        while (octEnd < s.length && octEnd < i + 4 && s[octEnd] in '0'..'7') octEnd++
                        val code = s.substring(i + 1, octEnd).toIntOrNull(8) ?: 32
                        appendPdfByteChar(sb, code)
                        i = octEnd
                    }
                    else -> { sb.append(next); i += 2 }
                }
                continue
            }
            if (c == '(') {
                if (depth > 0) sb.append('(')
                depth++
            } else if (c == ')') {
                depth--
                if (depth <= 0) {
                    return sb.toString() to (i + 1)
                }
                sb.append(')')
            } else if (c.code in 32..255) {
                appendPdfByteChar(sb, c.code)
            }
            i++
        }
        return sb.toString() to s.length
    }

    private fun appendPdfByteChar(sb: StringBuilder, code: Int) {
        when (code) {
            in 32..126 -> sb.append(code.toChar())
            0x80 -> sb.append('\u20AC')
            0x91, 0x92 -> sb.append('\'')
            0x93, 0x94 -> sb.append('"')
            0x95 -> sb.append('\u2022')
            0x96 -> sb.append('\u2013')
            0x97 -> sb.append('\u2014')
            in 0xA0..0xFF -> sb.append(code.toChar())
        }
    }

    private fun decodeHexPdfString(hexRaw: String): String {
        val clean = hexRaw.filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        if (clean.length < 2) return ""
        val even = if (clean.length % 2 == 1) clean + "0" else clean
        val bytes = ByteArray(even.length / 2) { i ->
            even.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        } else {
            val sb = StringBuilder(bytes.size)
            for (b in bytes) appendPdfByteChar(sb, b.toInt() and 0xFF)
            sb.toString()
        }
    }
}
