package com.vse.files.domain

import java.text.Normalizer

data class OcrPagePlan(
    val totalPages: Int,
    val ocrPages: Int,
    val passthroughPages: Int
)

/**
 * Pure-Kotlin OCR pagination and PDF invisible text-layer sanitization rules.
 */
object OcrTextRules {

    const val MAX_OCR_PAGES: Int = 40

    fun computeOcrPlan(totalPages: Int): OcrPagePlan {
        require(totalPages >= 0) { "Total pages cannot be negative" }
        val ocr = totalPages.coerceAtMost(MAX_OCR_PAGES)
        val passthrough = (totalPages - ocr).coerceAtLeast(0)
        return OcrPagePlan(
            totalPages = totalPages,
            ocrPages = ocr,
            passthroughPages = passthrough
        )
    }

    /**
     * Converts Unicode text into WinAnsi/ASCII-safe text so PDFBox Type-1 Helvetica invisible
     * text layers never throw encoding exceptions while preserving common symbols cleanly.
     */
    fun sanitizeForPdfTextLayer(raw: String): String {
        val replaced = raw
            .replace('\u00A0', ' ')
            .replace("\uFB01", "fi")
            .replace("\uFB02", "fl")
            .replace("\uFB00", "ff")
            .replace("\uFB03", "ffi")
            .replace("\uFB04", "ffl")
            .replace('\u2013', '-')
            .replace('\u2014', '-')
            .replace('\u2018', '\'')
            .replace('\u2019', '\'')
            .replace('\u201C', '"')
            .replace('\u201D', '"')
            .replace('\u2022', '*')
            .replace('\u2026', '.')
            .replace("\u20AC", "EUR")
            .replace("\u00A3", "GBP")
            .replace("\u00A5", "JPY")
            .replace("\u00A9", "(c)")
            .replace("\u00AE", "(R)")
            .replace("\u00B0", " deg")
        val normalized = Normalizer.normalize(replaced, Normalizer.Form.NFD)
        val sb = StringBuilder(normalized.length)
        for (ch in normalized) {
            val code = ch.code
            if (code in 32..126) sb.append(ch)
            else if (ch == '\t') sb.append(' ')
        }
        return sb.toString().replace(Regex("\\s{2,}"), " ").trim()
    }

    fun estimateFontSizePt(boxHeightPt: Float): Float {
        require(boxHeightPt.isFinite() && boxHeightPt >= 0f) { "Box height must be finite and non-negative" }
        return (boxHeightPt * 0.82f).coerceIn(5f, 48f)
    }
}
