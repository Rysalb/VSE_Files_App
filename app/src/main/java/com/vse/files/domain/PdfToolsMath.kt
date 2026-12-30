package com.vse.files.domain

/**
 * Pure-Kotlin PDF merge / split validation and page selection utilities.
 */
object PdfToolsMath {

    const val MAX_MERGE_FILES = 25
    const val MAX_TOTAL_PAGES = 500

    /**
     * Parses a 1-based page specification like "1-3, 5, 8-7" into 0-based page indices.
     * Blank or "all" selects all pages (0 until totalPages).
     */
    fun parsePageSpec(spec: String, totalPages: Int): Result<List<Int>> {
        if (totalPages <= 0) {
            return Result.failure(IllegalArgumentException("PDF has no pages"))
        }
        val clean = spec.trim()
        if (clean.isEmpty() || clean.equals("all", ignoreCase = true)) {
            return Result.success((0 until totalPages).toList())
        }
        val seen = LinkedHashSet<Int>()
        for (partRaw in clean.split(',')) {
            val part = partRaw.trim()
            if (part.isEmpty()) {
                return Result.failure(IllegalArgumentException("Empty page segment in '$spec'"))
            }
            if ('-' in part) {
                val bounds = part.split('-')
                if (bounds.size != 2) {
                    return Result.failure(IllegalArgumentException("Invalid page range '$part'"))
                }
                val start = bounds[0].trim().toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Non-numeric range start in '$part'"))
                val end = bounds[1].trim().toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Non-numeric range end in '$part'"))
                if (start < 1 || end < 1 || start > totalPages || end > totalPages) {
                    return Result.failure(IllegalArgumentException("Page range $part outside 1..$totalPages"))
                }
                val step = if (start <= end) 1 else -1
                var p = start
                while (true) {
                    seen.add(p - 1)
                    if (p == end) break
                    p += step
                }
            } else {
                val single = part.toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid page number '$part'"))
                if (single < 1 || single > totalPages) {
                    return Result.failure(IllegalArgumentException("Page $single outside 1..$totalPages"))
                }
                seen.add(single - 1)
            }
        }
        if (seen.isEmpty()) {
            return Result.failure(IllegalArgumentException("No valid pages selected"))
        }
        return Result.success(seen.toList())
    }

    /**
     * Validates a PDF merge queue before rendering pages.
     */
    fun validateMergeQueue(pageCounts: List<Int>): Result<Int> {
        if (pageCounts.size < 2) {
            return Result.failure(IllegalArgumentException("Select at least 2 PDF files to merge"))
        }
        if (pageCounts.size > MAX_MERGE_FILES) {
            return Result.failure(IllegalArgumentException("Maximum $MAX_MERGE_FILES files per merge"))
        }
        if (pageCounts.any { it <= 0 }) {
            return Result.failure(IllegalArgumentException("Every merged PDF must contain at least 1 page"))
        }
        val total = pageCounts.sum()
        if (total > MAX_TOTAL_PAGES) {
            return Result.failure(IllegalArgumentException("Merged total $total exceeds $MAX_TOTAL_PAGES pages"))
        }
        return Result.success(total)
    }

    /**
     * Lists supported conversion targets for any source format cleanly in priority order.
     */
    fun supportedConversionTargets(source: DetectedFormat): List<DetectedFormat> = when (source) {
        DetectedFormat.PDF -> listOf(DetectedFormat.DOCX, DetectedFormat.XLSX, DetectedFormat.IMAGE, DetectedFormat.CODE_TEXT)
        DetectedFormat.DOCX, DetectedFormat.DOC_LEGACY, DetectedFormat.RTF ->
            listOf(DetectedFormat.PDF, DetectedFormat.DOCX, DetectedFormat.MARKDOWN, DetectedFormat.HTML)
        DetectedFormat.XLSX, DetectedFormat.XLS_LEGACY ->
            listOf(DetectedFormat.PDF, DetectedFormat.CSV, DetectedFormat.XLSX)
        DetectedFormat.CSV, DetectedFormat.TSV ->
            listOf(DetectedFormat.PDF, DetectedFormat.XLSX, DetectedFormat.CSV)
        DetectedFormat.PPTX, DetectedFormat.PPT_LEGACY ->
            listOf(DetectedFormat.PDF, DetectedFormat.PPTX)
        DetectedFormat.MARKDOWN ->
            listOf(DetectedFormat.PDF, DetectedFormat.HTML, DetectedFormat.DOCX)
        DetectedFormat.HTML ->
            listOf(DetectedFormat.PDF, DetectedFormat.MARKDOWN, DetectedFormat.DOCX)
        DetectedFormat.JSON, DetectedFormat.XML, DetectedFormat.CODE_TEXT ->
            listOf(DetectedFormat.PDF, DetectedFormat.DOCX)
        DetectedFormat.IMAGE ->
            listOf(DetectedFormat.PDF, DetectedFormat.DOCX)
        DetectedFormat.ZIP_ARCHIVE, DetectedFormat.BINARY_UNKNOWN -> emptyList()
    }.filter { it != source }
}
