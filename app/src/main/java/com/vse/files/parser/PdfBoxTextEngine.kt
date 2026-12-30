package com.vse.files.parser

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File
import java.io.StringWriter
import kotlin.math.abs

/**
 * Structured representation of extracted PDF content blocks for accurate PDF -> DOCX conversion.
 */
data class PdfPageExtraction(
    val pageIndex: Int, // 0-based
    val plainText: String,
    val blocks: List<WordBlock>,
    val hasSubstantialText: Boolean
)

/**
 * High-accuracy Android PDF text engine backed by Apache PDFBox-Android.
 * Properly decodes /ToUnicode CMaps, Identity-H CID fonts, TrueType subsets, ligatures,
 * and baseline Y coordinates — fixing the "+29 glyph shift" gibberish produced by raw stream parsing.
 */
object PdfBoxTextEngine {

    /**
     * Extracts clean Unicode text per page (0-indexed list matching document order).
     */
    fun extractPagesText(pdfFile: File): List<String> {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return emptyList()
        return runCatching {
            PDDocument.load(pdfFile).use { doc ->
                val count = doc.numberOfPages
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                }
                val out = ArrayList<String>(count)
                for (p in 1..count) {
                    stripper.startPage = p
                    stripper.endPage = p
                    val txt = stripper.getText(doc).orEmpty()
                        .replace("\r\n", "\n")
                        .replace("\r", "\n")
                        .trim()
                    out.add(txt)
                }
                out
            }
        }.getOrElse {
            // Safe fallback to pure-Kotlin extractor if PDFBox fails on an unusual stream
            runCatching { PdfTextExtractor.extractPagesText(pdfFile.readBytes()) }.getOrDefault(emptyList())
        }
    }

    /**
     * Extracts structured headings, bullets, and merged paragraphs per PDF page so PDF -> Word
     * produces crisp, genuinely editable DOCX documents while flagging image-only scanned pages.
     */
    fun extractStructuredPages(pdfFile: File): List<PdfPageExtraction> {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return emptyList()
        return runCatching {
            PDDocument.load(pdfFile).use { doc ->
                val count = doc.numberOfPages
                val results = ArrayList<PdfPageExtraction>(count)

                for (p in 1..count) {
                    val lines = ArrayList<ExtractedLine>()
                    val stripper = object : PDFTextStripper() {
                        init {
                            sortByPosition = true
                            startPage = p
                            endPage = p
                        }

                        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
                            val raw = text.orEmpty().trim()
                            if (raw.isEmpty() || textPositions.isNullOrEmpty()) return
                            val first = textPositions.first()
                            val avgSize = textPositions.map { it.fontSizeInPt.takeIf { s -> s > 1f } ?: it.heightDir }
                                .filter { it > 1f }
                                .average()
                                .takeIf { !it.isNaN() }?.toFloat() ?: 11f
                            val isBold = textPositions.any { tp ->
                                val fn = tp.font?.name.orEmpty().lowercase()
                                fn.contains("bold") || fn.contains("black") || fn.contains("heavy") || fn.contains("demi") || fn.contains("semibold")
                            }
                            lines.add(
                                ExtractedLine(
                                    text = cleanExtractedText(raw),
                                    y = first.yDirAdj,
                                    x = first.xDirAdj,
                                    fontSize = avgSize,
                                    isBold = isBold
                                )
                            )
                        }
                    }
                    // Drive PDFTextStripper through a StringWriter to populate `lines` and plain text
                    val sw = StringWriter()
                    stripper.writeText(doc, sw)
                    val plainText = sw.toString().replace("\r\n", "\n").replace("\r", "\n").trim()

                    val blocks = groupLinesIntoWordBlocks(lines)
                    val nonWsChars = plainText.count { !it.isWhitespace() }
                    results.add(
                        PdfPageExtraction(
                            pageIndex = p - 1,
                            plainText = plainText,
                            blocks = blocks,
                            hasSubstantialText = nonWsChars >= 24
                        )
                    )
                }
                results
            }
        }.getOrElse {
            // Fallback using pure-Kotlin extractor
            val pages = runCatching { PdfTextExtractor.extractPagesText(pdfFile.readBytes()) }.getOrDefault(emptyList())
            pages.mapIndexed { idx, txt ->
                val blocks = txt.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { WordBlock.Paragraph(listOf(TextRun(it))) }
                PdfPageExtraction(idx, txt, blocks, txt.count { !it.isWhitespace() } >= 24)
            }
        }
    }

    private data class ExtractedLine(
        val text: String,
        val y: Float,
        val x: Float,
        val fontSize: Float,
        val isBold: Boolean
    )

    private fun cleanExtractedText(s: String): String {
        return s
            .replace('\u00A0', ' ')
            .replace("\uFB01", "fi")
            .replace("\uFB02", "fl")
            .replace("\uFB00", "ff")
            .replace("\uFB03", "ffi")
            .replace("\uFB04", "ffl")
            .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    private fun groupLinesIntoWordBlocks(rawLines: List<ExtractedLine>): List<WordBlock> {
        if (rawLines.isEmpty()) return emptyList()

        // Step 1: merge fragments sitting on the same horizontal baseline (within 3.5 pt)
        val sorted = rawLines.sortedWith(compareBy<ExtractedLine> { (it.y / 3f).toInt() }.thenBy { it.x })
        val mergedRows = ArrayList<ExtractedLine>()
        for (seg in sorted) {
            val prev = mergedRows.lastOrNull()
            if (prev != null && abs(seg.y - prev.y) <= 3.5f) {
                val sep = if (prev.text.endsWith(" ") || seg.text.startsWith(" ") ||
                    seg.text.startsWith(",") || seg.text.startsWith(".") || seg.text.startsWith(":")
                ) "" else " "
                mergedRows[mergedRows.lastIndex] = prev.copy(
                    text = (prev.text + sep + seg.text).trim(),
                    fontSize = maxOf(prev.fontSize, seg.fontSize),
                    isBold = prev.isBold && seg.isBold
                )
            } else {
                mergedRows.add(seg)
            }
        }

        // Estimate body font size using median font size weighted slightly toward common sizes
        val sizes = mergedRows.map { it.fontSize }.sorted()
        val bodySize = sizes[sizes.size / 2].coerceIn(8f, 16f)

        // Step 2: group consecutive body lines into real paragraphs, keep headings & bullets distinct
        val blocks = ArrayList<WordBlock>()
        val paraBuf = StringBuilder()
        var paraBold = false
        var paraBullet = false
        var lastY = -1f
        var lastSize = bodySize

        fun flushPara() {
            val txt = paraBuf.toString().replace(Regex("\\s+"), " ").trim()
            if (txt.isNotEmpty()) {
                blocks.add(
                    WordBlock.Paragraph(
                        runs = listOf(TextRun(txt, bold = paraBold)),
                        isBullet = paraBullet
                    )
                )
            }
            paraBuf.clear()
            paraBold = false
            paraBullet = false
        }

        for (row in mergedRows) {
            val t = row.text.trim()
            if (t.isEmpty()) continue
            val isHeading = (row.fontSize >= bodySize * 1.28f && t.length <= 140) ||
                (row.isBold && row.fontSize >= bodySize * 1.05f && t.length <= 72 && !t.endsWith(".") && !t.contains("  "))
            val isBulletLine = t.startsWith("•") || t.startsWith("●") || t.startsWith("▪") ||
                t.startsWith("- ") || t.startsWith("– ") || t.startsWith("* ")

            val gapY = if (lastY >= 0f) row.y - lastY else 0f
            val isLargeGap = gapY > maxOf(lastSize, row.fontSize) * 1.65f

            when {
                isHeading -> {
                    flushPara()
                    val level = when {
                        row.fontSize >= bodySize * 1.65f -> 1
                        row.fontSize >= bodySize * 1.25f -> 2
                        else -> 3
                    }
                    blocks.add(WordBlock.Heading(level, listOf(TextRun(t, bold = true))))
                }
                isBulletLine -> {
                    flushPara()
                    val clean = t.removePrefix("•").removePrefix("●").removePrefix("▪")
                        .removePrefix("-").removePrefix("–").removePrefix("*").trim()
                    paraBullet = true
                    paraBold = false
                    paraBuf.append(clean)
                }
                isLargeGap -> {
                    flushPara()
                    paraBold = row.isBold
                    paraBuf.append(t)
                }
                else -> {
                    if (paraBuf.isNotEmpty()) {
                        // Join hyphenated line wraps cleanly
                        if (paraBuf.endsWith("-") && t.firstOrNull()?.isLowerCase() == true) {
                            paraBuf.deleteCharAt(paraBuf.length - 1)
                            paraBuf.append(t)
                        } else {
                            paraBuf.append(' ').append(t)
                        }
                    } else {
                        paraBold = row.isBold
                        paraBuf.append(t)
                    }
                }
            }
            lastY = row.y
            lastSize = row.fontSize
        }
        flushPara()
        return blocks
    }
}
