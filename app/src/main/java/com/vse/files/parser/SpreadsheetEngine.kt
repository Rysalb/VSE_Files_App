package com.vse.files.parser

import com.vse.files.domain.DetectedFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Pure-Kotlin spreadsheet helper for A1 cell coordinate decoding,
 * Excel serial date/number formatting, and RFC-4180 CSV/TSV parsing.
 */
object SpreadsheetEngine {

    private val excelEpoch = LocalDate.of(1899, 12, 30)
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)

    /**
     * Converts Excel cell coordinate like "AB12" into 0-based (row = 11, col = 27).
     */
    fun parseCellRef(ref: String): Pair<Int, Int>? {
        if (ref.isBlank()) return null
        var col = 0
        var i = 0
        while (i < ref.length && ref[i].isLetter()) {
            val ch = ref[i].uppercaseChar()
            if (ch !in 'A'..'Z') return null
            col = col * 26 + (ch - 'A' + 1)
            i++
        }
        if (i == 0 || i >= ref.length) return null
        val rowNum = ref.substring(i).toIntOrNull() ?: return null
        if (rowNum <= 0 || col <= 0) return null
        return (rowNum - 1) to (col - 1)
    }

    fun columnLabel(colIndex: Int): String {
        var n = colIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun stripFormatLiterals(formatCode: String): String {
        return formatCode
            .replace(Regex("\\\\."), "")
            .replace(Regex("\"[^\"]*\""), "")
            .replace(Regex("\\[[^\\]]*\\]"), "")
            .replace(Regex("_."), "")
    }

    fun isDateFormatId(numFmtId: Int, formatCode: String?): Boolean {
        if (numFmtId in 14..22 || numFmtId in 45..47) return true
        val code = formatCode?.lowercase(Locale.ROOT) ?: return false
        val stripped = stripFormatLiterals(code)
        return stripped.contains("yy") || stripped.contains("dd") ||
            (stripped.contains("mm") && (stripped.contains("/") || stripped.contains("-") || stripped.contains(":")))
    }

    fun formatNumericCell(raw: String, numFmtId: Int = 0, formatCode: String? = null): String {
        if (numFmtId == 49) return raw
        val d = raw.toDoubleOrNull() ?: return raw
        if (!d.isFinite()) return raw

        if (isDateFormatId(numFmtId, formatCode) && d >= 1.0 && d < 2958466.0) {
            val days = floor(d).toLong()
            val frac = d - days
            val date = excelEpoch.plusDays(days)
            return if (frac > 0.0001) {
                val totalMinutes = (frac * 1440.0).roundToLong()
                val dt = LocalDateTime.of(date.year, date.month, date.dayOfMonth, (totalMinutes / 60).toInt().coerceIn(0, 23), (totalMinutes % 60).toInt().coerceIn(0, 59))
                dt.format(dateTimeFormatter)
            } else {
                date.format(dateFormatter)
            }
        }

        val strippedFmt = formatCode?.let { stripFormatLiterals(it) }
        val isPct = numFmtId == 9 || numFmtId == 10 || (strippedFmt != null && strippedFmt.contains('%'))
        if (isPct) {
            val decimals = if (numFmtId == 10 || (strippedFmt != null && strippedFmt.contains(".00%"))) 2 else 1
            val pct = String.format(Locale.ROOT, "%.${decimals}f", d * 100.0).trimEnd('0').trimEnd('.')
            return "$pct%"
        }

        val asLong = d.toLong()
        return if (d == asLong.toDouble() && kotlin.math.abs(d) < 1e13) {
            asLong.toString()
        } else {
            val rounded = String.format(Locale.ROOT, "%.4f", d)
                .trimEnd('0')
                .trimEnd('.')
            if (rounded == "-0") "0" else rounded
        }
    }

    fun parseDelimited(
        meta: DocumentMeta,
        content: String,
        maxRows: Int = 5000,
        maxCols: Int = 200
    ): ParsedDocument.SpreadsheetDoc {
        val delimiter = if (meta.format == DetectedFormat.TSV) {
            '\t'
        } else {
            detectDelimiter(content)
        }

        val parsedRows = ArrayList<List<String>>()
        val currentRow = ArrayList<String>()
        val cellBuf = StringBuilder()
        var inQuotes = false
        var i = 0
        val clean = if (content.startsWith("\uFEFF")) content.substring(1) else content
        var truncated = false

        while (i < clean.length) {
            val ch = clean[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < clean.length && clean[i + 1] == '"') {
                        cellBuf.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    cellBuf.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        if (currentRow.size < maxCols) {
                            currentRow.add(cellBuf.toString())
                        }
                        cellBuf.clear()
                    }
                    '\r' -> {
                        if (i + 1 < clean.length && clean[i + 1] == '\n') i++
                        if (currentRow.size < maxCols) currentRow.add(cellBuf.toString())
                        cellBuf.clear()
                        parsedRows.add(currentRow.toList())
                        currentRow.clear()
                        if (parsedRows.size >= maxRows) {
                            truncated = true
                            break
                        }
                    }
                    '\n' -> {
                        if (currentRow.size < maxCols) currentRow.add(cellBuf.toString())
                        cellBuf.clear()
                        parsedRows.add(currentRow.toList())
                        currentRow.clear()
                        if (parsedRows.size >= maxRows) {
                            truncated = true
                            break
                        }
                    }
                    else -> cellBuf.append(ch)
                }
            }
            i++
        }

        if (!truncated && (cellBuf.isNotEmpty() || currentRow.isNotEmpty())) {
            if (currentRow.size < maxCols) currentRow.add(cellBuf.toString())
            parsedRows.add(currentRow.toList())
        }

        // Remove trailing single empty row from trailing newline
        if (parsedRows.isNotEmpty() && parsedRows.last().size == 1 && parsedRows.last()[0].isEmpty()) {
            parsedRows.removeAt(parsedRows.lastIndex)
        }

        val colCount = (parsedRows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
        val sheetRows = parsedRows.mapIndexed { rIdx, row ->
            List(colCount) { cIdx ->
                val raw = row.getOrElse(cIdx) { "" }
                val numeric = raw.trim().toDoubleOrNull() != null
                SheetCell(
                    row = rIdx,
                    col = cIdx,
                    displayValue = raw,
                    isHeader = rIdx == 0,
                    isNumeric = numeric
                )
            }
        }

        val sheet = SheetData(
            name = meta.fileName.substringBeforeLast('.').ifBlank { "Sheet 1" },
            maxRow = sheetRows.size,
            maxCol = colCount,
            rows = sheetRows,
            truncated = truncated
        )
        return ParsedDocument.SpreadsheetDoc(meta = meta, sheets = listOf(sheet))
    }

    private fun detectDelimiter(text: String): Char {
        val sampleLines = text.lineSequence().take(5).toList()
        if (sampleLines.isEmpty()) return ','
        val candidates = listOf(',', ';', '\t', '|')
        var best = ','
        var bestScore = -1
        for (c in candidates) {
            val counts = sampleLines.map { line -> line.count { it == c } }
            val minC = counts.minOrNull() ?: 0
            val sumC = counts.sum()
            if (sumC > 0 && minC == counts.first() && sumC > bestScore) {
                bestScore = sumC
                best = c
            } else if (sumC > bestScore && bestScore <= 0) {
                bestScore = sumC
                best = c
            }
        }
        return best
    }
}
