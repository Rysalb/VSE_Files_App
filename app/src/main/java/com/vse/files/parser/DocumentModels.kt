package com.vse.files.parser

import com.vse.files.domain.DetectedFormat

data class DocumentMeta(
    val fileName: String,
    val format: DetectedFormat,
    val sizeBytes: Long,
    val mimeType: String? = null,
    val sourceUri: String = ""
)

enum class ChangeType { NONE, INSERT, DELETE }

enum class ImageWrapMode { INLINE, SQUARE, TOP_BOTTOM }

data class WordFootnote(
    val id: Int,
    val text: String
)

data class WordExtraMeta(
    val headerText: String = "",
    val footerText: String = "",
    val showPageNumberInFooter: Boolean = false,
    val footnotes: List<WordFootnote> = emptyList()
)

data class TextRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val fontSizeSp: Float? = null,
    val colorHex: String? = null,
    val changeType: ChangeType = ChangeType.NONE,
    val changeAuthor: String = ""
)

sealed interface WordBlock {
    data class Heading(val level: Int, val runs: List<TextRun>) : WordBlock
    data class Paragraph(
        val runs: List<TextRun>,
        val isBullet: Boolean = false,
        val listIndex: Int? = null,
        val indentLevel: Int = 0,
        val pageBreakBefore: Boolean = false
    ) : WordBlock

    data class Table(val rows: List<List<String>>) : WordBlock
    data class EmbeddedImage(
        val name: String,
        val bytes: ByteArray,
        val wrapMode: ImageWrapMode = ImageWrapMode.INLINE,
        val align: String = "left",
        val widthPercent: Float = 100f
    ) : WordBlock {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is EmbeddedImage) return false
            return name == other.name &&
                wrapMode == other.wrapMode &&
                align == other.align &&
                widthPercent == other.widthPercent &&
                bytes.contentEquals(other.bytes)
        }

        override fun hashCode(): Int {
            var r = name.hashCode()
            r = 31 * r + wrapMode.hashCode()
            r = 31 * r + align.hashCode()
            r = 31 * r + widthPercent.hashCode()
            return 31 * r + bytes.contentHashCode()
        }
    }
}

enum class CellBorderKind { NONE, THIN, MEDIUM, THICK, DOUBLE, DASHED, DOTTED, HAIR }

data class SheetBorderEdge(
    val kind: CellBorderKind = CellBorderKind.NONE,
    val colorHex: String? = null
)

data class SheetCellBorders(
    val left: SheetBorderEdge = SheetBorderEdge(),
    val top: SheetBorderEdge = SheetBorderEdge(),
    val right: SheetBorderEdge = SheetBorderEdge(),
    val bottom: SheetBorderEdge = SheetBorderEdge()
)

data class SheetCellStyle(
    val fillHex: String? = null,
    val fontColorHex: String? = null,
    val fontSizePt: Float = 10f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val hAlign: String = "", // "", "left", "center", "right", "justify", "fill"
    val vAlign: String = "bottom", // "top", "center", "bottom"
    val wrapText: Boolean = false,
    val borders: SheetCellBorders? = null
)

data class MergedRange(
    val startRow: Int,
    val startCol: Int,
    val endRow: Int,
    val endCol: Int
)

data class SheetCell(
    val row: Int,
    val col: Int,
    val displayValue: String,
    val formula: String? = null,
    val isHeader: Boolean = false,
    val isNumeric: Boolean = false,
    val styleIndex: Int = -1,
    val hyperlink: String? = null
)

data class SheetData(
    val name: String,
    val maxRow: Int,
    val maxCol: Int,
    val rows: List<List<SheetCell>>,
    val columnWidths: List<Float> = emptyList(),
    val truncated: Boolean = false,
    val rowHeights: List<Float> = emptyList(),
    val mergedCells: List<MergedRange> = emptyList(),
    val styles: List<SheetCellStyle> = emptyList(),
    val freezeRows: Int = 0,
    val freezeCols: Int = 0,
    val showGridlines: Boolean = true,
    val sparseCells: Map<Long, SheetCell> = emptyMap(),
    val hyperlinkCount: Int = 0
) {
    fun cellAt(row: Int, col: Int): SheetCell? {
        if (sparseCells.isNotEmpty()) {
            val key = (row.toLong() shl 32) or (col.toLong() and 0xFFFFFFFFL)
            return sparseCells[key]
        }
        return rows.getOrNull(row)?.getOrNull(col)
    }
}

sealed interface SlideElement {
    val normX: Float
    val normY: Float
    val normW: Float
    val normH: Float

    data class TextShape(
        override val normX: Float,
        override val normY: Float,
        override val normW: Float,
        override val normH: Float,
        val fillColorHex: String?,
        val paragraphs: List<SlideParagraph>,
        val isTitle: Boolean = false,
        val borderColorHex: String? = null,
        val borderWidthPt: Float = 0f,
        val verticalAnchor: String = "t", // "t", "ctr", "b"
        val rotationDeg: Float = 0f
    ) : SlideElement

    data class Picture(
        override val normX: Float,
        override val normY: Float,
        override val normW: Float,
        override val normH: Float,
        val name: String,
        val bytes: ByteArray,
        val rotationDeg: Float = 0f
    ) : SlideElement {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Picture) return false
            return normX == other.normX && normY == other.normY &&
                normW == other.normW && normH == other.normH &&
                name == other.name && rotationDeg == other.rotationDeg &&
                bytes.contentEquals(other.bytes)
        }

        override fun hashCode(): Int {
            var res = normX.hashCode()
            res = 31 * res + normY.hashCode()
            res = 31 * res + name.hashCode()
            res = 31 * res + rotationDeg.hashCode()
            return 31 * res + bytes.contentHashCode()
        }
    }

    data class Table(
        override val normX: Float,
        override val normY: Float,
        override val normW: Float,
        override val normH: Float,
        val rows: List<List<String>>,
        val fontSizePt: Float = 11f,
        val headerFillHex: String? = null,
        val colWidths: List<Float> = emptyList(),
        val cellFills: List<List<String?>> = emptyList()
    ) : SlideElement
}

data class SlideParagraph(
    val runs: List<TextRun>,
    val isBullet: Boolean = false,
    val listIndex: Int? = null,
    val level: Int = 0,
    val alignCenter: Boolean = false,
    val align: String = "l", // "l", "ctr", "r", "just"
    val lineSpacingMult: Float = 1.15f
)

data class PresentationSlide(
    val index: Int,
    val backgroundHex: String?,
    val elements: List<SlideElement>,
    val notes: String = "",
    val backgroundImageBytes: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PresentationSlide) return false
        return index == other.index &&
            backgroundHex == other.backgroundHex &&
            elements == other.elements &&
            notes == other.notes &&
            ((backgroundImageBytes == null && other.backgroundImageBytes == null) ||
                (backgroundImageBytes != null && other.backgroundImageBytes != null && backgroundImageBytes.contentEquals(other.backgroundImageBytes)))
    }

    override fun hashCode(): Int {
        var r = index
        r = 31 * r + (backgroundHex?.hashCode() ?: 0)
        r = 31 * r + elements.hashCode()
        r = 31 * r + notes.hashCode()
        return 31 * r + (backgroundImageBytes?.contentHashCode() ?: 0)
    }
}

data class ArchiveEntryInfo(
    val path: String,
    val isDirectory: Boolean,
    val uncompressedSize: Long,
    val compressedSize: Long
)

data class HexRow(
    val offset: Int,
    val hexBytes: String,
    val asciiText: String
)

sealed interface ParsedDocument {
    val meta: DocumentMeta

    data class PdfDoc(
        override val meta: DocumentMeta,
        val localFilePath: String,
        val pageCount: Int
    ) : ParsedDocument

    data class WordDoc(
        override val meta: DocumentMeta,
        val blocks: List<WordBlock>,
        val notice: String? = null,
        val headerText: String = "",
        val footerText: String = "",
        val showPageNumberInFooter: Boolean = false,
        val footnotes: List<WordFootnote> = emptyList()
    ) : ParsedDocument

    data class SpreadsheetDoc(
        override val meta: DocumentMeta,
        val sheets: List<SheetData>,
        val notice: String? = null
    ) : ParsedDocument

    data class PresentationDoc(
        override val meta: DocumentMeta,
        val aspectRatio: Float,
        val slides: List<PresentationSlide>,
        val notice: String? = null,
        val slideWidthPt: Float = 960f,
        val slideHeightPt: Float = 540f
    ) : ParsedDocument

    data class ImageDoc(
        override val meta: DocumentMeta,
        val localFilePath: String,
        val width: Int,
        val height: Int,
        val exifSummary: List<Pair<String, String>>
    ) : ParsedDocument

    data class TextCodeDoc(
        override val meta: DocumentMeta,
        val text: String,
        val isMarkdown: Boolean = false,
        val isHtml: Boolean = false,
        val languageLabel: String = "TEXT",
        val lineCount: Int,
        val truncated: Boolean = false
    ) : ParsedDocument

    data class ArchiveDoc(
        override val meta: DocumentMeta,
        val entries: List<ArchiveEntryInfo>,
        val totalUncompressedBytes: Long,
        val truncated: Boolean = false,
        val warning: String? = null
    ) : ParsedDocument

    data class BinaryFallbackDoc(
        override val meta: DocumentMeta,
        val magicDescription: String,
        val readableStrings: List<String>,
        val hexRows: List<HexRow>,
        val totalPreviewedBytes: Int
    ) : ParsedDocument

    data class LockedDoc(
        override val meta: DocumentMeta,
        val reason: String,
        val localFilePath: String = ""
    ) : ParsedDocument

    data class ErrorDoc(
        override val meta: DocumentMeta,
        val message: String,
        val fallbackHex: BinaryFallbackDoc? = null
    ) : ParsedDocument
}
