package com.vse.files.parser

import com.vse.files.domain.DetectedFormat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class MailMergeDataSet(
    val sourceName: String,
    val headers: List<String>,
    val rows: List<Map<String, String>>
)

/**
 * Pure-Kotlin offline Word Mail Merge engine.
 * Finds `{{field}}` placeholders in a Word document, loads rows from CSV/TSV or XLSX,
 * and produces either a ZIP of individual DOCX files or a single merged DOCX.
 */
object WordMailMergeEngine {

    private val PLACEHOLDER_REGEX = Regex("\\{\\{\\s*([A-Za-z0-9_ .-]+?)\\s*\\}\\}")

    fun extractPlaceholders(
        blocks: List<WordBlock>,
        headerText: String = "",
        footerText: String = ""
    ): List<String> {
        val found = LinkedHashSet<String>()
        fun scan(text: String) {
            PLACEHOLDER_REGEX.findAll(text).forEach { m ->
                val key = m.groupValues[1].trim()
                if (key.isNotEmpty()) found.add(key)
            }
        }
        scan(headerText)
        scan(footerText)
        for (b in blocks) {
            when (b) {
                is WordBlock.Heading -> scan(b.runs.joinToString("") { it.text })
                is WordBlock.Paragraph -> scan(b.runs.joinToString("") { it.text })
                is WordBlock.Table -> b.rows.forEach { r -> r.forEach(::scan) }
                is WordBlock.EmbeddedImage -> Unit
            }
        }
        return found.toList()
    }

    fun parseDataSet(fileName: String, bytes: ByteArray): Result<MailMergeDataSet> = runCatching {
        val lower = fileName.lowercase(Locale.ROOT)
        if (lower.endsWith(".xlsx")) {
            val zip = OoxmlParsers.readSafeZip(ByteArrayInputStream(bytes)).getOrThrow()
            val meta = DocumentMeta(fileName, DetectedFormat.XLSX, bytes.size.toLong())
            val parsed = OoxmlParsers.parseXlsx(meta, zip) as? ParsedDocument.SpreadsheetDoc
                ?: error("Could not read spreadsheet rows from $fileName")
            val sheet = parsed.sheets.firstOrNull() ?: error("Workbook has no sheets")
            val rawRows = sheet.rows.map { r -> r.map { it.displayValue.trim() } }
            buildDataSetFromGrid(fileName, rawRows)
        } else {
            val text = bytes.toString(StandardCharsets.UTF_8).removePrefix("\uFEFF")
            val delim = if (lower.endsWith(".tsv") || (!lower.endsWith(".csv") && text.lineSequence().firstOrNull()?.contains('\t') == true)) '\t' else ','
            val grid = parseDelimitedLines(text, delim)
            buildDataSetFromGrid(fileName, grid)
        }
    }

    private fun buildDataSetFromGrid(fileName: String, grid: List<List<String>>): MailMergeDataSet {
        require(grid.isNotEmpty()) { "Data file is empty" }
        val headers = grid.first().mapIndexed { idx, h -> h.trim().ifEmpty { "Column${idx + 1}" } }
        require(headers.isNotEmpty()) { "No header columns found" }
        val rows = grid.drop(1)
            .filter { row -> row.any { it.isNotBlank() } }
            .map { row ->
                LinkedHashMap<String, String>().apply {
                    headers.forEachIndexed { idx, h ->
                        put(h, row.getOrElse(idx) { "" })
                    }
                }
            }
        require(rows.isNotEmpty()) { "No data rows found below header row" }
        return MailMergeDataSet(fileName, headers, rows)
    }

    fun parseDelimitedLines(text: String, delimiter: Char): List<List<String>> {
        val rows = ArrayList<List<String>>()
        val currentRow = ArrayList<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            cell.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cell.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == delimiter -> {
                    currentRow.add(cell.toString().trim())
                    cell.clear()
                }
                ch == '\r' -> Unit
                ch == '\n' -> {
                    currentRow.add(cell.toString().trim())
                    cell.clear()
                    if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> cell.append(ch)
            }
            i++
        }
        currentRow.add(cell.toString().trim())
        if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
        return rows
    }

    fun replacePlaceholders(text: String, row: Map<String, String>): String {
        val normMap = row.entries.associate { it.key.trim().lowercase(Locale.ROOT) to it.value }
        return PLACEHOLDER_REGEX.replace(text) { m ->
            val key = m.groupValues[1].trim().lowercase(Locale.ROOT)
            normMap[key] ?: m.value
        }
    }

    fun applyRowToBlocks(blocks: List<WordBlock>, row: Map<String, String>): List<WordBlock> {
        return blocks.map { b ->
            when (b) {
                is WordBlock.Heading -> b.copy(runs = b.runs.map { it.copy(text = replacePlaceholders(it.text, row)) })
                is WordBlock.Paragraph -> b.copy(runs = b.runs.map { it.copy(text = replacePlaceholders(it.text, row)) })
                is WordBlock.Table -> b.copy(rows = b.rows.map { r -> r.map { c -> replacePlaceholders(c, row) } })
                is WordBlock.EmbeddedImage -> b
            }
        }
    }

    fun mergeToSingleDocx(
        templateBlocks: List<WordBlock>,
        meta: WordExtraMeta,
        dataSet: MailMergeDataSet
    ): ByteArray {
        val merged = ArrayList<WordBlock>()
        dataSet.rows.forEachIndexed { idx, row ->
            if (idx > 0) {
                merged.add(WordBlock.Paragraph(listOf(TextRun("────────────────────", colorHex = "9CA3AF"))))
            }
            merged.addAll(applyRowToBlocks(templateBlocks, row))
        }
        val firstRow = dataSet.rows.first()
        val mergedMeta = meta.copy(
            headerText = replacePlaceholders(meta.headerText, firstRow),
            footerText = replacePlaceholders(meta.footerText, firstRow)
        )
        return DocumentSerializer.writeDocx(merged, mergedMeta)
    }

    fun mergeToBatchDocxZip(
        baseName: String,
        templateBlocks: List<WordBlock>,
        meta: WordExtraMeta,
        dataSet: MailMergeDataSet
    ): ByteArray {
        val safeBase = baseName.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "merged" }
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            dataSet.rows.forEachIndexed { idx, row ->
                val filledBlocks = applyRowToBlocks(templateBlocks, row)
                val filledMeta = meta.copy(
                    headerText = replacePlaceholders(meta.headerText, row),
                    footerText = replacePlaceholders(meta.footerText, row)
                )
                val labelHint = row.values.firstOrNull { it.isNotBlank() }
                    ?.replace(Regex("[^A-Za-z0-9_-]"), "_")
                    ?.take(28)
                    ?.trim('_')
                    .orEmpty()
                val suffix = if (labelHint.isNotEmpty()) "_$labelHint" else ""
                val entryName = String.format(Locale.ROOT, "%s_%02d%s.docx", safeBase, idx + 1, suffix)
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(DocumentSerializer.writeDocx(filledBlocks, filledMeta))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
