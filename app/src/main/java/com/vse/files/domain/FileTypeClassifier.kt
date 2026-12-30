package com.vse.files.domain

import java.util.Locale

enum class FileFormatCategory(val badgeLabel: String) {
    PDF("PDF"),
    WORD("WORD"),
    EXCEL("EXCEL"),
    POWERPOINT("PPT"),
    IMAGE("IMG"),
    MARKDOWN("MD"),
    TEXT_CODE("TEXT"),
    ARCHIVE("ZIP"),
    BINARY("BIN")
}

enum class DetectedFormat(val category: FileFormatCategory, val label: String, val shortStamp: String) {
    PDF(FileFormatCategory.PDF, "PDF", "PDF"),
    DOCX(FileFormatCategory.WORD, "DOCX", "DOCX"),
    DOC_LEGACY(FileFormatCategory.WORD, "DOC", "DOC"),
    RTF(FileFormatCategory.WORD, "RTF", "RTF"),
    XLSX(FileFormatCategory.EXCEL, "XLSX", "XLSX"),
    XLS_LEGACY(FileFormatCategory.EXCEL, "XLS", "XLS"),
    CSV(FileFormatCategory.EXCEL, "CSV", "CSV"),
    TSV(FileFormatCategory.EXCEL, "TSV", "TSV"),
    PPTX(FileFormatCategory.POWERPOINT, "PPTX", "PPTX"),
    PPT_LEGACY(FileFormatCategory.POWERPOINT, "PPT", "PPT"),
    IMAGE(FileFormatCategory.IMAGE, "IMAGE", "IMG"),
    MARKDOWN(FileFormatCategory.MARKDOWN, "MARKDOWN", "MD"),
    HTML(FileFormatCategory.TEXT_CODE, "HTML", "HTML"),
    JSON(FileFormatCategory.TEXT_CODE, "JSON", "JSON"),
    XML(FileFormatCategory.TEXT_CODE, "XML", "XML"),
    CODE_TEXT(FileFormatCategory.TEXT_CODE, "TEXT", "TXT"),
    ZIP_ARCHIVE(FileFormatCategory.ARCHIVE, "ARCHIVE", "ZIP"),
    BINARY_UNKNOWN(FileFormatCategory.BINARY, "BINARY", "BIN")
}

/**
 * Classifies files cleanly by magic bytes, inner OOXML entry hints, and extension fallback.
 */
object FileTypeClassifier {

    private val imageExts = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic", "heif", "ico")
    private val markdownExts = setOf("md", "markdown", "mdx")
    private val htmlExts = setOf("html", "htm", "xhtml")
    private val jsonExts = setOf("json", "jsonl", "geojson")
    private val xmlExts = setOf("xml", "svg", "plist", "xaml", "xhtml", "pom")
    private val textCodeExts = setOf(
        "txt", "log", "ini", "cfg", "conf", "env", "properties", "yaml", "yml", "toml",
        "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "c", "cpp", "h", "hpp",
        "cs", "go", "rs", "rb", "php", "sh", "bash", "ps1", "sql", "css", "scss", "gradle"
    )
    private val archiveExts = setOf("zip", "jar", "apk", "aab", "epub", "cbz", "odt", "ods", "odp")

    fun extensionOf(fileName: String): String {
        val clean = fileName.substringAfterLast('/').substringAfterLast('\\')
        val dot = clean.lastIndexOf('.')
        return if (dot > 0 && dot < clean.length - 1) {
            clean.substring(dot + 1).lowercase(Locale.ROOT)
        } else {
            ""
        }
    }

    fun classify(
        fileName: String,
        headerBytes: ByteArray,
        zipEntryNames: Set<String> = emptySet(),
        mimeType: String? = null
    ): DetectedFormat {
        val ext = extensionOf(fileName)

        // 1. Magic-byte detection takes precedence over extension spoofing
        if (startsWithAscii(headerBytes, "%PDF-")) {
            return DetectedFormat.PDF
        }
        if (isImageMagic(headerBytes)) {
            return DetectedFormat.IMAGE
        }
        if (startsWithAscii(headerBytes, "{\\rtf")) {
            return DetectedFormat.RTF
        }

        // 2. ZIP container detection -> distinguish OOXML vs plain archive
        if (isZipMagic(headerBytes)) {
            if (zipEntryNames.isNotEmpty()) {
                if (zipEntryNames.any { it.equals("word/document.xml", ignoreCase = true) }) {
                    return DetectedFormat.DOCX
                }
                if (zipEntryNames.any { it.equals("xl/workbook.xml", ignoreCase = true) }) {
                    return DetectedFormat.XLSX
                }
                if (zipEntryNames.any { it.equals("ppt/presentation.xml", ignoreCase = true) }) {
                    return DetectedFormat.PPTX
                }
            }
            return when (ext) {
                "docx", "docm" -> DetectedFormat.DOCX
                "xlsx", "xlsm" -> DetectedFormat.XLSX
                "pptx", "pptm" -> DetectedFormat.PPTX
                else -> DetectedFormat.ZIP_ARCHIVE
            }
        }

        // 3. Legacy OLE2 Compound Binary (\xD0\xCF\x11\xE0\xA1\xB1\x1A\xE1)
        if (isOle2Magic(headerBytes)) {
            return when (ext) {
                "xls", "xlt" -> DetectedFormat.XLS_LEGACY
                "ppt", "pps" -> DetectedFormat.PPT_LEGACY
                else -> DetectedFormat.DOC_LEGACY
            }
        }

        // 4. Extension & MIME heuristics
        return when {
            ext == "pdf" -> DetectedFormat.PDF
            ext == "docx" || ext == "docm" -> DetectedFormat.DOCX
            ext == "doc" -> DetectedFormat.DOC_LEGACY
            ext == "rtf" -> DetectedFormat.RTF
            ext == "xlsx" || ext == "xlsm" -> DetectedFormat.XLSX
            ext == "xls" -> DetectedFormat.XLS_LEGACY
            ext == "csv" -> DetectedFormat.CSV
            ext == "tsv" -> DetectedFormat.TSV
            ext == "pptx" || ext == "pptm" -> DetectedFormat.PPTX
            ext == "ppt" -> DetectedFormat.PPT_LEGACY
            ext in imageExts -> DetectedFormat.IMAGE
            ext in markdownExts -> DetectedFormat.MARKDOWN
            ext in htmlExts -> DetectedFormat.HTML
            ext in jsonExts -> DetectedFormat.JSON
            ext in xmlExts -> DetectedFormat.XML
            ext in textCodeExts -> DetectedFormat.CODE_TEXT
            ext in archiveExts -> DetectedFormat.ZIP_ARCHIVE
            mimeType?.startsWith("image/") == true -> DetectedFormat.IMAGE
            mimeType == "application/pdf" -> DetectedFormat.PDF
            mimeType == "text/csv" || mimeType == "text/comma-separated-values" -> DetectedFormat.CSV
            mimeType == "text/tab-separated-values" -> DetectedFormat.TSV
            mimeType == "text/markdown" -> DetectedFormat.MARKDOWN
            mimeType == "text/html" -> DetectedFormat.HTML
            mimeType == "application/json" -> DetectedFormat.JSON
            mimeType == "application/xml" || mimeType == "text/xml" -> DetectedFormat.XML
            mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> DetectedFormat.DOCX
            mimeType == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> DetectedFormat.XLSX
            mimeType == "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> DetectedFormat.PPTX
            mimeType?.startsWith("text/") == true -> DetectedFormat.CODE_TEXT
            looksLikePlainText(headerBytes) -> {
                val head = headerBytes.decodeToString().trimStart()
                when {
                    head.startsWith("{") || head.startsWith("[") -> DetectedFormat.JSON
                    head.startsWith("<!DOCTYPE html", ignoreCase = true) ||
                        head.startsWith("<html", ignoreCase = true) -> DetectedFormat.HTML
                    head.startsWith("<?xml", ignoreCase = true) -> DetectedFormat.XML
                    else -> DetectedFormat.CODE_TEXT
                }
            }
            else -> DetectedFormat.BINARY_UNKNOWN
        }
    }

    fun looksLikePlainText(sample: ByteArray): Boolean {
        if (sample.isEmpty()) return false
        var textScore = 0
        val limit = minOf(sample.size, 1024)
        for (i in 0 until limit) {
            val b = sample[i].toInt() and 0xFF
            if (b == 0) return false
            if (b in 0x20..0x7E || b == 0x09 || b == 0x0A || b == 0x0D || b >= 0x80) {
                textScore++
            } else {
                return false
            }
        }
        return textScore > 0
    }

    private fun startsWithAscii(bytes: ByteArray, prefix: String): Boolean {
        if (bytes.size < prefix.length) return false
        for (i in prefix.indices) {
            if ((bytes[i].toInt() and 0xFF) != prefix[i].code) return false
        }
        return true
    }

    private fun isZipMagic(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte()) &&
            (bytes[3] == 0x04.toByte() || bytes[3] == 0x06.toByte() || bytes[3] == 0x08.toByte())

    private fun isOle2Magic(bytes: ByteArray): Boolean =
        bytes.size >= 8 &&
            bytes[0] == 0xD0.toByte() &&
            bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() &&
            bytes[3] == 0xE0.toByte() &&
            bytes[4] == 0xA1.toByte() &&
            bytes[5] == 0xB1.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0xE1.toByte()

    private fun isImageMagic(bytes: ByteArray): Boolean {
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        ) return true // PNG
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        ) return true // JPEG
        if (bytes.size >= 6 &&
            startsWithAscii(bytes, "GIF8")
        ) return true // GIF
        if (bytes.size >= 12 &&
            startsWithAscii(bytes, "RIFF") &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        ) return true // WEBP
        if (bytes.size >= 2 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()) {
            return true // BMP
        }
        return false
    }
}
