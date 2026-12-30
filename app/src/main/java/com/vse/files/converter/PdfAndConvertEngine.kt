package com.vse.files.converter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix as PdfMatrix
import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.PdfToolsMath
import com.vse.files.parser.DocumentSerializer
import com.vse.files.parser.JpegPdfPage
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.PdfBoxTextEngine
import com.vse.files.parser.PdfComposeSelection
import com.vse.files.parser.PdfObjectCodec
import com.vse.files.parser.PdfTextExtractor
import com.vse.files.parser.SheetCell
import com.vse.files.parser.SheetData
import com.vse.files.parser.SlideElement
import com.vse.files.parser.TextRun
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.parser.WordBlock
import com.vse.files.scanner.ScanImageProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PdfPageOp(
    val sourcePageIndex: Int,
    val rotationDeg: Int = 0,
    val stampText: String = "",
    val isBlank: Boolean = false,
    val stampPosition: String = "bottom", // "top", "center", "bottom"
    val stampSizePt: Float = 16f,
    val stampColorHex: String = "B93122",
    val stampIsWatermark: Boolean = false,
    val signaturePngBytes: ByteArray? = null,
    val signaturePosition: String = "bottom_right" // "bottom_left", "bottom_center", "bottom_right"
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PdfPageOp) return false
        return sourcePageIndex == other.sourcePageIndex &&
            rotationDeg == other.rotationDeg &&
            stampText == other.stampText &&
            isBlank == other.isBlank &&
            stampPosition == other.stampPosition &&
            stampSizePt == other.stampSizePt &&
            stampColorHex == other.stampColorHex &&
            stampIsWatermark == other.stampIsWatermark &&
            signaturePosition == other.signaturePosition &&
            ((signaturePngBytes == null && other.signaturePngBytes == null) ||
                (signaturePngBytes != null && other.signaturePngBytes != null && signaturePngBytes.contentEquals(other.signaturePngBytes)))
    }

    override fun hashCode(): Int {
        var r = sourcePageIndex
        r = 31 * r + rotationDeg
        r = 31 * r + stampText.hashCode()
        r = 31 * r + isBlank.hashCode()
        return 31 * r + (signaturePngBytes?.contentHashCode() ?: 0)
    }
}

data class PdfToolResult(
    val outputFile: File,
    val outputFormat: DetectedFormat,
    val pageCount: Int,
    val thumbnailFile: File? = null,
    val notice: String? = null,
    val beforeBytes: Long = 0L,
    val afterBytes: Long = 0L
)

/**
 * Offline Android PDF & format conversion engine powered by pure-Kotlin PdfObjectCodec,
 * DocumentSerializer, Android PdfRenderer, PdfDocument, and Canvas/StaticLayout.
 */
object PdfAndConvertEngine {

    private const val PAGE_W_A4 = 1240
    private const val PAGE_H_A4 = 1754
    private const val MAX_IN_MEMORY_PDF_BYTES = 25L * 1024L * 1024L
    private const val MAX_VECTOR_COMPOSE_BYTES = 20L * 1024L * 1024L

    suspend fun getPdfPageCount(pdfFile: File): Int = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return@withContext 0
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        }.getOrDefault(0)
    }

    suspend fun mergePdfs(
        inputFiles: List<File>,
        outputFile: File,
        thumbnailOut: File? = null
    ): Result<PdfToolResult> = withContext(Dispatchers.IO) {
        runCatching {
            val counts = inputFiles.map { f ->
                val cnt = getPdfPageCount(f)
                require(cnt > 0) { "PDF has no readable pages: ${f.name}" }
                cnt
            }
            val expectedTotal = PdfToolsMath.validateMergeQueue(counts).getOrThrow()
            outputFile.parentFile?.mkdirs()

            // Try structural vector-preserving PDF merge first
            val totalInputBytes = inputFiles.sumOf { it.length() }
            if (totalInputBytes <= MAX_VECTOR_COMPOSE_BYTES) {
                val srcBytes = inputFiles.map { it.readBytes() }
                val selections = ArrayList<PdfComposeSelection>(expectedTotal)
                counts.forEachIndexed { docIdx, pageCnt ->
                    for (pIdx in 0 until pageCnt) {
                        selections.add(PdfComposeSelection(docIndex = docIdx, pageIndex = pIdx))
                    }
                }
                val composed = PdfObjectCodec.composePages(srcBytes, selections)
                if (composed != null) {
                    outputFile.writeBytes(composed)
                    if (getPdfPageCount(outputFile) == expectedTotal) {
                        renderFirstPageThumbnail(outputFile, thumbnailOut)
                        return@runCatching PdfToolResult(outputFile, DetectedFormat.PDF, expectedTotal, thumbnailOut)
                    }
                }
            }

            // Fallback bitmap flattening for exotic compressed xref/object-stream PDFs
            val outDoc = PdfDocument()
            var outPageNum = 1
            var thumbSaved = false
            try {
                for (file in inputFiles) {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            for (i in 0 until renderer.pageCount) {
                                val bmp = renderRendererPage(renderer, i, targetWidthPx = 1440)
                                val info = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, outPageNum++).create()
                                val page = outDoc.startPage(info)
                                page.canvas.drawColor(Color.WHITE)
                                page.canvas.drawBitmap(bmp, 0f, 0f, null)
                                outDoc.finishPage(page)
                                if (!thumbSaved && thumbnailOut != null) {
                                    saveThumbnail(bmp, thumbnailOut)
                                    thumbSaved = true
                                }
                                bmp.recycle()
                            }
                        }
                    }
                }
                FileOutputStream(outputFile).use { outDoc.writeTo(it) }
            } finally {
                outDoc.close()
            }
            PdfToolResult(
                outputFile = outputFile,
                outputFormat = DetectedFormat.PDF,
                pageCount = expectedTotal,
                thumbnailFile = thumbnailOut?.takeIf { thumbSaved },
                notice = "Merged via page render ($expectedTotal pages)"
            )
        }
    }

    suspend fun rebuildPdfWithPageOps(
        inputPdf: File,
        outputPdf: File,
        ops: List<PdfPageOp>,
        thumbnailOut: File? = null,
        compressJpegQuality: Int? = null,
        addPageNumbers: Boolean = false
    ): Result<PdfToolResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(ops.isNotEmpty()) { "At least 1 page is required in PDF" }
            outputPdf.parentFile?.mkdirs()

            // Preferred path: Apache PDFBox vector composition (preserves selectable text, supports
            // blank pages, duplicates, rotations, vector stamps, diagonal watermarks, page numbers & signatures!)
            if (compressJpegQuality == null) {
                val pdfBoxOk = runCatching {
                    rebuildWithPdfBox(inputPdf, outputPdf, ops, addPageNumbers)
                    getPdfPageCount(outputPdf) == ops.size
                }.getOrDefault(false)
                if (pdfBoxOk) {
                    renderFirstPageThumbnail(outputPdf, thumbnailOut)
                    return@runCatching PdfToolResult(outputPdf, DetectedFormat.PDF, ops.size, thumbnailOut)
                }
            }

            // Secondary vector fallback (pure Kotlin PdfObjectCodec) when simple ops only
            val hasRichOps = addPageNumbers || ops.any { it.isBlank || it.signaturePngBytes != null || it.stampIsWatermark }
            if (compressJpegQuality == null && !hasRichOps && inputPdf.length() <= MAX_VECTOR_COMPOSE_BYTES) {
                val srcBytes = inputPdf.readBytes()
                val selections = ops.map { op ->
                    PdfComposeSelection(
                        docIndex = 0,
                        pageIndex = op.sourcePageIndex,
                        extraRotateDeg = op.rotationDeg,
                        stampText = op.stampText
                    )
                }
                val composed = PdfObjectCodec.composePages(listOf(srcBytes), selections)
                if (composed != null) {
                    outputPdf.writeBytes(composed)
                    if (getPdfPageCount(outputPdf) == ops.size) {
                        renderFirstPageThumbnail(outputPdf, thumbnailOut)
                        return@runCatching PdfToolResult(outputPdf, DetectedFormat.PDF, ops.size, thumbnailOut)
                    }
                }
            }

            if (compressJpegQuality != null) {
                val q = compressJpegQuality.coerceIn(40, 92)
                val targetW = when {
                    q <= 58 -> 1020
                    q <= 74 -> 1220
                    else -> 1440
                }
                val jpegPages = encodeRenderedJpegPages(inputPdf, ops, targetW, q, thumbnailOut)
                outputPdf.writeBytes(PdfObjectCodec.writeJpegImagePdf(jpegPages))
                return@runCatching PdfToolResult(outputPdf, DetectedFormat.PDF, ops.size, thumbnailOut)
            }

            val outDoc = PdfDocument()
            var thumbSaved = false
            try {
                ParcelFileDescriptor.open(inputPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val maxIdx = renderer.pageCount - 1
                        ops.forEachIndexed { idx, op ->
                            val safeIdx = op.sourcePageIndex.coerceIn(0, maxIdx)
                            val rawBmp = renderRendererPage(renderer, safeIdx, 1440)
                            val finalBmp = rotateBitmapIfNeeded(rawBmp, ((op.rotationDeg % 360) + 360) % 360)

                            val info = PdfDocument.PageInfo.Builder(finalBmp.width, finalBmp.height, idx + 1).create()
                            val page = outDoc.startPage(info)
                            page.canvas.drawColor(Color.WHITE)
                            page.canvas.drawBitmap(finalBmp, 0f, 0f, null)

                            val stamp = op.stampText.trim()
                            if (stamp.isNotEmpty()) {
                                drawStampOnCanvas(page.canvas, stamp, finalBmp.width, finalBmp.height)
                            }
                            outDoc.finishPage(page)

                            if (!thumbSaved && thumbnailOut != null) {
                                saveThumbnail(finalBmp, thumbnailOut)
                                thumbSaved = true
                            }
                            finalBmp.recycle()
                        }
                    }
                }
                FileOutputStream(outputPdf).use { outDoc.writeTo(it) }
            } finally {
                outDoc.close()
            }
            PdfToolResult(outputPdf, DetectedFormat.PDF, ops.size, thumbnailOut?.takeIf { thumbSaved })
        }
    }

    suspend fun splitPdf(
        inputPdf: File,
        pageSpec: String,
        outputPdf: File,
        thumbnailOut: File? = null
    ): Result<PdfToolResult> = withContext(Dispatchers.IO) {
        val total = getPdfPageCount(inputPdf)
        val indices = PdfToolsMath.parsePageSpec(pageSpec, total).getOrElse { return@withContext Result.failure(it) }
        val ops = indices.map { PdfPageOp(sourcePageIndex = it) }
        rebuildPdfWithPageOps(inputPdf, outputPdf, ops, thumbnailOut)
    }

    suspend fun compressPdf(
        inputPdf: File,
        outputPdf: File,
        quality: Int = 72,
        thumbnailOut: File? = null
    ): Result<PdfToolResult> = withContext(Dispatchers.IO) {
        val beforeBytes = inputPdf.length()
        val total = getPdfPageCount(inputPdf)
        if (total <= 0) return@withContext Result.failure(IllegalArgumentException("PDF has no pages"))
        val ops = (0 until total).map { PdfPageOp(sourcePageIndex = it) }
        val res = rebuildPdfWithPageOps(inputPdf, outputPdf, ops, thumbnailOut, compressJpegQuality = quality.coerceIn(40, 92))
            .getOrElse { return@withContext Result.failure(it) }
        var afterBytes = outputPdf.length()
        var finalNotice: String
        if (afterBytes >= beforeBytes) {
            // Try compact fallback once; if still not smaller (e.g. tiny vector PDF), keep original untouched size
            val lighterPages = encodeRenderedJpegPages(inputPdf, ops, 820, min(quality, 52), null)
            val lighterPdf = PdfObjectCodec.writeJpegImagePdf(lighterPages)
            if (lighterPdf.size.toLong() < beforeBytes) {
                outputPdf.writeBytes(lighterPdf)
                afterBytes = lighterPdf.size.toLong()
                val pct = (((beforeBytes - afterBytes) * 100.0) / beforeBytes.coerceAtLeast(1L)).roundToInt().coerceIn(1, 99)
                finalNotice = "${UniversalFileLoader.formatBytes(beforeBytes)} -> ${UniversalFileLoader.formatBytes(afterBytes)} (-$pct%)"
            } else {
                inputPdf.copyTo(outputPdf, overwrite = true)
                afterBytes = beforeBytes
                renderFirstPageThumbnail(outputPdf, thumbnailOut)
                finalNotice = "Already compact (${UniversalFileLoader.formatBytes(beforeBytes)}); kept original size"
            }
        } else {
            val pct = (((beforeBytes - afterBytes) * 100.0) / beforeBytes.coerceAtLeast(1L)).roundToInt().coerceIn(1, 99)
            finalNotice = "${UniversalFileLoader.formatBytes(beforeBytes)} -> ${UniversalFileLoader.formatBytes(afterBytes)} (-$pct%)"
        }
        Result.success(
            res.copy(
                notice = finalNotice,
                beforeBytes = beforeBytes,
                afterBytes = afterBytes
            )
        )
    }

    private fun encodeRenderedJpegPages(
        inputPdf: File,
        ops: List<PdfPageOp>,
        targetWidthPx: Int,
        jpegQuality: Int,
        thumbnailOut: File?
    ): List<JpegPdfPage> {
        val list = ArrayList<JpegPdfPage>(ops.size)
        var thumbSaved = false
        ParcelFileDescriptor.open(inputPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val maxIdx = renderer.pageCount - 1
                ops.forEach { op ->
                    val safeIdx = op.sourcePageIndex.coerceIn(0, maxIdx)
                    val bmp = rotateBitmapIfNeeded(
                        renderRendererPage(renderer, safeIdx, targetWidthPx),
                        ((op.rotationDeg % 360) + 360) % 360
                    )
                    if (!thumbSaved && thumbnailOut != null) {
                        saveThumbnail(bmp, thumbnailOut)
                        thumbSaved = true
                    }
                    val jpgOut = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality, jpgOut)
                    list.add(JpegPdfPage(jpgOut.toByteArray(), bmp.width, bmp.height))
                    bmp.recycle()
                }
            }
        }
        return list
    }

    suspend fun convertDocument(
        context: Context,
        parsed: ParsedDocument,
        sourceFile: File?,
        targetFormat: DetectedFormat,
        outputFile: File,
        thumbnailOut: File? = null
    ): Result<PdfToolResult> = withContext(Dispatchers.IO) {
        runCatching {
            outputFile.parentFile?.mkdirs()
            when {
                parsed is ParsedDocument.PdfDoc && targetFormat == DetectedFormat.DOCX -> {
                    val pdf = sourceFile ?: File(parsed.localFilePath)
                    convertPdfToDocx(pdf, parsed.meta.fileName, outputFile)
                }
                parsed is ParsedDocument.PdfDoc && targetFormat == DetectedFormat.XLSX -> {
                    val pdf = sourceFile ?: File(parsed.localFilePath)
                    convertPdfToXlsx(pdf, outputFile)
                }
                parsed is ParsedDocument.PdfDoc && targetFormat == DetectedFormat.CODE_TEXT -> {
                    val pdf = sourceFile ?: File(parsed.localFilePath)
                    val pagesTxt = PdfBoxTextEngine.extractPagesText(pdf)
                    val joined = pagesTxt
                        .mapIndexedNotNull { idx, t ->
                            val clean = t.trim()
                            if (clean.isEmpty()) null else if (pagesTxt.size > 1) "--- Page ${idx + 1} ---\n$clean" else clean
                        }
                        .joinToString("\n\n")
                    val text = joined.ifBlank { "No embedded selectable text found (${parsed.pageCount} pages)." }
                    outputFile.writeText(text, StandardCharsets.UTF_8)
                    PdfToolResult(outputFile, DetectedFormat.CODE_TEXT, parsed.pageCount)
                }
                parsed is ParsedDocument.PdfDoc && targetFormat == DetectedFormat.IMAGE -> {
                    val pdf = sourceFile ?: File(parsed.localFilePath)
                    exportPdfToPngOrZip(pdf, outputFile)
                }
                parsed is ParsedDocument.WordDoc && targetFormat == DetectedFormat.PDF -> {
                    renderWordToPdf(parsed, outputFile, thumbnailOut)
                }
                parsed is ParsedDocument.WordDoc && targetFormat == DetectedFormat.DOCX -> {
                    val extra = com.vse.files.parser.WordExtraMeta(
                        headerText = parsed.headerText,
                        footerText = parsed.footerText,
                        showPageNumberInFooter = parsed.showPageNumberInFooter,
                        footnotes = parsed.footnotes
                    )
                    outputFile.writeBytes(DocumentSerializer.writeDocx(parsed.blocks, extra))
                    PdfToolResult(outputFile, DetectedFormat.DOCX, 1)
                }
                parsed is ParsedDocument.WordDoc && targetFormat == DetectedFormat.MARKDOWN -> {
                    outputFile.writeText(wordBlocksToMarkdown(parsed.blocks), StandardCharsets.UTF_8)
                    PdfToolResult(outputFile, DetectedFormat.MARKDOWN, 1)
                }
                parsed is ParsedDocument.WordDoc && targetFormat == DetectedFormat.HTML -> {
                    val md = wordBlocksToMarkdown(parsed.blocks)
                    outputFile.writeText(DocumentSerializer.markdownToHtml(md, parsed.meta.fileName), StandardCharsets.UTF_8)
                    PdfToolResult(outputFile, DetectedFormat.HTML, 1)
                }
                parsed is ParsedDocument.SpreadsheetDoc && targetFormat == DetectedFormat.PDF -> {
                    renderSpreadsheetToPdf(parsed, outputFile, thumbnailOut)
                }
                parsed is ParsedDocument.SpreadsheetDoc && targetFormat == DetectedFormat.CSV -> {
                    val first = parsed.sheets.firstOrNull() ?: SheetData("Sheet1", 0, 0, emptyList())
                    outputFile.writeText(DocumentSerializer.writeDelimited(first, ','), StandardCharsets.UTF_8)
                    PdfToolResult(outputFile, DetectedFormat.CSV, 1)
                }
                parsed is ParsedDocument.SpreadsheetDoc && targetFormat == DetectedFormat.XLSX -> {
                    outputFile.writeBytes(DocumentSerializer.writeXlsx(parsed.sheets))
                    PdfToolResult(outputFile, DetectedFormat.XLSX, parsed.sheets.size.coerceAtLeast(1))
                }
                parsed is ParsedDocument.PresentationDoc && targetFormat == DetectedFormat.PDF -> {
                    renderPresentationToPdf(parsed, outputFile, thumbnailOut)
                }
                parsed is ParsedDocument.PresentationDoc && targetFormat == DetectedFormat.PPTX -> {
                    outputFile.writeBytes(DocumentSerializer.writePptx(parsed.slides, parsed.aspectRatio))
                    PdfToolResult(outputFile, DetectedFormat.PPTX, parsed.slides.size.coerceAtLeast(1))
                }
                parsed is ParsedDocument.TextCodeDoc && targetFormat == DetectedFormat.PDF -> {
                    renderTextDocToPdf(parsed, outputFile, thumbnailOut)
                }
                parsed is ParsedDocument.TextCodeDoc && targetFormat == DetectedFormat.HTML -> {
                    val html = DocumentSerializer.markdownToHtml(parsed.text, parsed.meta.fileName)
                    outputFile.writeText(html, StandardCharsets.UTF_8)
                    PdfToolResult(outputFile, DetectedFormat.HTML, 1)
                }
                parsed is ParsedDocument.TextCodeDoc && targetFormat == DetectedFormat.MARKDOWN -> {
                    val md = if (parsed.isHtml) DocumentSerializer.htmlToMarkdown(parsed.text) else parsed.text
                    outputFile.writeText(md, StandardCharsets.UTF_8)
                    PdfToolResult(outputFile, DetectedFormat.MARKDOWN, 1)
                }
                parsed is ParsedDocument.TextCodeDoc && targetFormat == DetectedFormat.DOCX -> {
                    val plain = if (parsed.isHtml) DocumentSerializer.htmlToMarkdown(parsed.text) else parsed.text
                    val blocks = plain.lines().map { line ->
                        when {
                            line.startsWith("# ") -> WordBlock.Heading(1, listOf(TextRun(line.removePrefix("# "), bold = true)))
                            line.startsWith("## ") -> WordBlock.Heading(2, listOf(TextRun(line.removePrefix("## "), bold = true)))
                            line.startsWith("- ") || line.startsWith("* ") -> WordBlock.Paragraph(listOf(TextRun(line.drop(2))), isBullet = true)
                            else -> WordBlock.Paragraph(listOf(TextRun(line)))
                        }
                    }
                    outputFile.writeBytes(DocumentSerializer.writeDocx(blocks))
                    PdfToolResult(outputFile, DetectedFormat.DOCX, 1)
                }
                parsed is ParsedDocument.ImageDoc && targetFormat == DetectedFormat.PDF -> {
                    val bmp = ScanImageProcessor.decodeBitmapForEdit(context, parsed.meta.sourceUri, 2048)
                        ?: UniversalFileLoader.decodeSampledBitmap(filePath = parsed.localFilePath, maxEdgePx = 2048)
                        ?: error("Image bitmap unreadable")
                    val doc = PdfDocument()
                    try {
                        val info = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, 1).create()
                        val page = doc.startPage(info)
                        page.canvas.drawColor(Color.WHITE)
                        page.canvas.drawBitmap(bmp, 0f, 0f, null)
                        doc.finishPage(page)
                        thumbnailOut?.let { saveThumbnail(bmp, it) }
                        FileOutputStream(outputFile).use { doc.writeTo(it) }
                    } finally {
                        bmp.recycle()
                        doc.close()
                    }
                    PdfToolResult(outputFile, DetectedFormat.PDF, 1, thumbnailOut)
                }
                parsed is ParsedDocument.ImageDoc && targetFormat == DetectedFormat.DOCX -> {
                    val imgFile = File(parsed.localFilePath)
                    require(imgFile.length() <= MAX_IN_MEMORY_PDF_BYTES) {
                        "Image exceeds 25 MB embedding limit (${UniversalFileLoader.formatBytes(imgFile.length())})"
                    }
                    val imgBytes = imgFile.readBytes()
                    val blocks = listOf(
                        WordBlock.Heading(1, listOf(TextRun(parsed.meta.fileName.substringBeforeLast('.'), bold = true))),
                        WordBlock.EmbeddedImage(parsed.meta.fileName, imgBytes)
                    )
                    outputFile.writeBytes(DocumentSerializer.writeDocx(blocks))
                    PdfToolResult(outputFile, DetectedFormat.DOCX, 1)
                }
                else -> error("Conversion from ${parsed.meta.format.label} to ${targetFormat.label} is not supported")
            }
        }
    }

    private fun rebuildWithPdfBox(
        inputPdf: File,
        outputPdf: File,
        ops: List<PdfPageOp>,
        addPageNumbers: Boolean
    ) {
        PDDocument.load(inputPdf).use { srcDoc ->
            PDDocument().use { dstDoc ->
                val totalOut = ops.size
                ops.forEachIndexed { outIdx, op ->
                    val page: PDPage = if (op.isBlank || srcDoc.numberOfPages == 0) {
                        PDPage(PDRectangle.A4).also { dstDoc.addPage(it) }
                    } else {
                        val safeIdx = op.sourcePageIndex.coerceIn(0, srcDoc.numberOfPages - 1)
                        val srcPage = srcDoc.getPage(safeIdx)
                        dstDoc.importPage(srcPage).also { imported ->
                            val newRot = ((srcPage.rotation + op.rotationDeg) % 360 + 360) % 360
                            imported.rotation = newRot
                        }
                    }

                    val hasOverlay = op.stampText.isNotBlank() || op.signaturePngBytes != null || addPageNumbers
                    if (hasOverlay) {
                        val box = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                        val pw = box.width
                        val ph = box.height

                        if (op.stampText.isNotBlank()) {
                            val safeAscii = sanitizeForType1(op.stampText.trim())
                            if (safeAscii.isNotEmpty()) {
                                val rgb = parseHexRgbFloats(op.stampColorHex)
                                PDPageContentStream(dstDoc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                                    cs.setNonStrokingColor(rgb[0], rgb[1], rgb[2])
                                    if (op.stampIsWatermark) {
                                        val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.22f }
                                        cs.setGraphicsStateParameters(gs)
                                        val fontSize = op.stampSizePt.coerceIn(24f, 64f)
                                        val textW = PDType1Font.HELVETICA_BOLD.getStringWidth(safeAscii) / 1000f * fontSize
                                        cs.beginText()
                                        cs.setFont(PDType1Font.HELVETICA_BOLD, fontSize)
                                        val angle = Math.toRadians(35.0)
                                        cs.setTextMatrix(PdfMatrix.getRotateInstance(angle, pw * 0.5f - textW * 0.35f, ph * 0.45f))
                                        cs.showText(safeAscii)
                                        cs.endText()
                                    } else {
                                        val fontSize = op.stampSizePt.coerceIn(8f, 42f)
                                        val textW = PDType1Font.HELVETICA_BOLD.getStringWidth(safeAscii) / 1000f * fontSize
                                        val tx = ((pw - textW) * 0.5f).coerceAtLeast(24f)
                                        val ty = when (op.stampPosition) {
                                            "top" -> ph - 48f
                                            "center" -> ph * 0.5f
                                            else -> 44f
                                        }
                                        cs.beginText()
                                        cs.setFont(PDType1Font.HELVETICA_BOLD, fontSize)
                                        cs.newLineAtOffset(tx, ty)
                                        cs.showText(safeAscii)
                                        cs.endText()
                                    }
                                }
                            }
                        }

                        if (addPageNumbers) {
                            val label = "${outIdx + 1} / $totalOut"
                            val fSize = 10f
                            val labelW = PDType1Font.HELVETICA.getStringWidth(label) / 1000f * fSize
                            PDPageContentStream(dstDoc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                                cs.setNonStrokingColor(0.35f, 0.37f, 0.40f)
                                cs.beginText()
                                cs.setFont(PDType1Font.HELVETICA, fSize)
                                cs.newLineAtOffset((pw - labelW) * 0.5f, 20f)
                                cs.showText(label)
                                cs.endText()
                            }
                        }

                        val sigBytes = op.signaturePngBytes
                        if (sigBytes != null && sigBytes.isNotEmpty()) {
                            runCatching {
                                val pdImg = PDImageXObject.createFromByteArray(dstDoc, sigBytes, "sig_$outIdx.png")
                                val sigW = (pw * 0.28f).coerceIn(100f, 200f)
                                val sigH = (sigW * (pdImg.height.coerceAtLeast(1).toFloat() / pdImg.width.coerceAtLeast(1).toFloat())).coerceIn(36f, 110f)
                                val sx = when (op.signaturePosition) {
                                    "bottom_left" -> 36f
                                    "bottom_center" -> (pw - sigW) * 0.5f
                                    else -> (pw - sigW - 36f).coerceAtLeast(24f)
                                }
                                val sy = 38f
                                PDPageContentStream(dstDoc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                                    cs.drawImage(pdImg, sx, sy, sigW, sigH)
                                }
                            }
                        }
                    }
                }
                dstDoc.save(outputPdf)
            }
        }
    }

    private fun sanitizeForType1(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            if (ch.code in 32..126) sb.append(ch)
            else if (ch in '\u00C0'..'\u00FF') sb.append(ch)
            else if (ch == '\u2013' || ch == '\u2014') sb.append('-')
            else if (ch == '\u2022') sb.append('*')
            else if (ch == '\u2018' || ch == '\u2019') sb.append('\'')
            else if (ch == '\u201C' || ch == '\u201D') sb.append('"')
        }
        return sb.toString().trim()
    }

    private fun parseHexRgbFloats(hex: String): FloatArray {
        val clean = hex.trim().removePrefix("#").take(6)
        val c = clean.toIntOrNull(16) ?: 0xB93122
        return floatArrayOf(
            ((c shr 16) and 0xFF) / 255f,
            ((c shr 8) and 0xFF) / 255f,
            (c and 0xFF) / 255f
        )
    }

    private fun convertPdfToXlsx(pdfFile: File, outputXlsx: File): PdfToolResult {
        val pages = PdfBoxTextEngine.extractPagesText(pdfFile)
        val sheets = if (pages.isEmpty()) {
            listOf(
                SheetData(
                    name = "Page 1",
                    maxRow = 1,
                    maxCol = 1,
                    rows = listOf(listOf(SheetCell(0, 0, "No selectable text found")))
                )
            )
        } else {
            pages.take(25).mapIndexed { pIdx, text ->
                val rawLines = text.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
                val splitRows = rawLines.map { line ->
                    when {
                        line.contains('\t') -> line.split('\t').map { it.trim() }
                        line.contains(Regex("\\s{2,}")) -> line.split(Regex("\\s{2,}")).map { it.trim() }
                        line.contains('|') -> line.split('|').map { it.trim() }.filter { it.isNotEmpty() }
                        else -> listOf(line.trim())
                    }
                }
                val maxCols = (splitRows.maxOfOrNull { it.size } ?: 1).coerceIn(1, 20)
                val sheetRows = splitRows.take(500).mapIndexed { rIdx, cols ->
                    List(maxCols) { cIdx ->
                        val v = cols.getOrElse(cIdx) { "" }
                        SheetCell(
                            row = rIdx,
                            col = cIdx,
                            displayValue = v,
                            isHeader = rIdx == 0,
                            isNumeric = v.replace(",", "").toDoubleOrNull() != null
                        )
                    }
                }
                SheetData(
                    name = "Page ${pIdx + 1}",
                    maxRow = sheetRows.size,
                    maxCol = maxCols,
                    rows = sheetRows
                )
            }
        }
        outputXlsx.writeBytes(DocumentSerializer.writeXlsx(sheets))
        val note = if (pages.size > 25) "Exported first 25 of ${pages.size} pages to Excel tabs" else null
        return PdfToolResult(outputXlsx, DetectedFormat.XLSX, pages.size.coerceAtLeast(1), notice = note)
    }

    private fun convertPdfToDocx(pdfFile: File, title: String, outputDocx: File): PdfToolResult {
        val blocks = ArrayList<WordBlock>()
        val extractedPages = PdfBoxTextEngine.extractStructuredPages(pdfFile)
        val pageCount = extractedPages.size.coerceAtLeast(runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        }.getOrDefault(0))

        val totalTextPages = extractedPages.count { it.hasSubstantialText }
        var imageFallbackPages = 0

        if (extractedPages.isEmpty() || totalTextPages == 0) {
            // Purely scanned image-only PDF: preserve each page cleanly as crisp embedded image
            blocks.add(WordBlock.Heading(1, listOf(TextRun(title.substringBeforeLast('.'), bold = true))))
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val limit = min(renderer.pageCount, 24)
                    for (i in 0 until limit) {
                        val bmp = renderRendererPage(renderer, i, targetWidthPx = 1120)
                        val jpgOut = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, 84, jpgOut)
                        bmp.recycle()
                        blocks.add(WordBlock.EmbeddedImage("pdf_page_${i + 1}.jpg", jpgOut.toByteArray()))
                        imageFallbackPages++
                    }
                }
            }
        } else {
            // Hybrid smart export:
            // - Pages with real Unicode text -> clean editable Word headings, bullets & paragraphs (NO duplicate blurry JPEGs!)
            // - Scanned image-only pages (like ID cards / certificates) -> embedded crisp page images!
            var rendererHolder: PdfRenderer? = null
            var pfdHolder: ParcelFileDescriptor? = null
            try {
                for (pg in extractedPages) {
                    if (pg.hasSubstantialText && pg.blocks.isNotEmpty()) {
                        blocks.addAll(pg.blocks)
                    } else if (imageFallbackPages < 20) {
                        if (rendererHolder == null) {
                            pfdHolder = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                            rendererHolder = PdfRenderer(pfdHolder)
                        }
                        if (pg.pageIndex in 0 until rendererHolder.pageCount) {
                            val bmp = renderRendererPage(rendererHolder, pg.pageIndex, targetWidthPx = 1120)
                            val jpgOut = ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.JPEG, 84, jpgOut)
                            bmp.recycle()
                            blocks.add(WordBlock.EmbeddedImage("pdf_page_${pg.pageIndex + 1}.jpg", jpgOut.toByteArray()))
                            imageFallbackPages++
                        }
                    }
                }
            } finally {
                runCatching { rendererHolder?.close() }
                runCatching { pfdHolder?.close() }
            }
        }

        outputDocx.writeBytes(DocumentSerializer.writeDocx(blocks))
        val notice = if (imageFallbackPages > 0 && totalTextPages > 0) {
            "$totalTextPages text pages converted + $imageFallbackPages scanned pages embedded"
        } else if (totalTextPages == 0) {
            "Scanned PDF: $imageFallbackPages pages embedded as images"
        } else null
        return PdfToolResult(outputDocx, DetectedFormat.DOCX, pageCount.coerceAtLeast(1), notice = notice)
    }

    private fun exportPdfToPngOrZip(pdfFile: File, targetFile: File): PdfToolResult {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val total = renderer.pageCount
                if (total <= 1) {
                    val pngFile = File(targetFile.parentFile, targetFile.nameWithoutExtension + ".png")
                    val bmp = renderRendererPage(renderer, 0, targetWidthPx = 1440)
                    FileOutputStream(pngFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    bmp.recycle()
                    return PdfToolResult(pngFile, DetectedFormat.IMAGE, 1)
                } else {
                    val zipFile = File(targetFile.parentFile, targetFile.nameWithoutExtension + "_pages.zip")
                    ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                        val limit = min(total, 40)
                        for (i in 0 until limit) {
                            val bmp = renderRendererPage(renderer, i, targetWidthPx = 1200)
                            val entryName = String.format(Locale.ROOT, "page_%02d.png", i + 1)
                            zos.putNextEntry(ZipEntry(entryName))
                            bmp.compress(Bitmap.CompressFormat.PNG, 95, zos)
                            zos.closeEntry()
                            bmp.recycle()
                        }
                    }
                    val truncNotice = if (total > 40) "Exported first 40 of $total pages to ZIP" else null
                    return PdfToolResult(zipFile, DetectedFormat.ZIP_ARCHIVE, total, notice = truncNotice)
                }
            }
        }
    }

    private fun renderWordToPdf(
        doc: ParsedDocument.WordDoc,
        outputPdf: File,
        thumbnailOut: File?
    ): PdfToolResult {
        val margin = 84f
        val contentW = (PAGE_W_A4 - margin * 2).toInt()
        val maxBottom = PAGE_H_A4 - margin
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 21, 24); textSize = 24f }
        val boldPaint = TextPaint(bodyPaint).apply { typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD) }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(205, 200, 190); style = Paint.Style.STROKE; strokeWidth = 1.5f }
        val headerBgPaint = Paint().apply { color = Color.rgb(237, 233, 224) }

        val headerFooterPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(107, 114, 128); textSize = 18f }

        fun drawHeaderFooter(c: Canvas, pNum: Int) {
            if (doc.headerText.isNotBlank()) {
                c.drawText(doc.headerText.take(90), margin, 48f, headerFooterPaint)
            }
            val footerParts = buildList {
                if (doc.footerText.isNotBlank()) add(doc.footerText.take(70))
                if (doc.showPageNumberInFooter) add("Page $pNum")
            }
            if (footerParts.isNotEmpty()) {
                c.drawText(footerParts.joinToString(" · "), margin, PAGE_H_A4 - 36f, headerFooterPaint)
            }
        }

        val pdfDoc = PdfDocument()
        var pageNum = 1
        var currentPage = pdfDoc.startPage(PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNum++).create())
        var canvas = currentPage.canvas
        canvas.drawColor(Color.WHITE)
        drawHeaderFooter(canvas, pageNum - 1)
        var y = margin

        fun nextPage() {
            pdfDoc.finishPage(currentPage)
            currentPage = pdfDoc.startPage(PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNum++).create())
            canvas = currentPage.canvas
            canvas.drawColor(Color.WHITE)
            drawHeaderFooter(canvas, pageNum - 1)
            y = margin
        }

        var truncatedCells = false
        for (block in doc.blocks) {
            when (block) {
                is WordBlock.Heading -> {
                    val p = TextPaint(boldPaint).apply {
                        textSize = when (block.level) { 1 -> 42f; 2 -> 34f; else -> 28f }
                    }
                    val layout = StaticLayout.Builder.obtain(block.runs.joinToString("") { it.text }, 0, block.runs.sumOf { it.text.length }, p, contentW).build()
                    if (y + layout.height > maxBottom) nextPage()
                    canvas.save(); canvas.translate(margin, y); layout.draw(canvas); canvas.restore()
                    y += layout.height + 18f
                }
                is WordBlock.Paragraph -> {
                    val prefix = when {
                        block.isBullet -> "•  "
                        block.listIndex != null -> "${block.listIndex}.  "
                        else -> ""
                    }
                    val txt = prefix + block.runs.joinToString("") { it.text }
                    val indentPx = block.indentLevel * 28f
                    val p = if (block.runs.any { it.bold }) TextPaint(bodyPaint).apply { isFakeBoldText = true } else bodyPaint
                    val w = (contentW - indentPx.toInt()).coerceAtLeast(180)
                    val layout = StaticLayout.Builder.obtain(txt, 0, txt.length, p, w).setLineSpacing(6f, 1f).build()
                    if (y + layout.height > maxBottom) nextPage()
                    canvas.save(); canvas.translate(margin + indentPx, y); layout.draw(canvas); canvas.restore()
                    y += layout.height + 12f
                }
                is WordBlock.Table -> {
                    val cols = (block.rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
                    val colW = contentW.toFloat() / cols
                    val cellPaint = TextPaint(bodyPaint).apply { textSize = 20f }
                    block.rows.forEachIndexed { rIdx, row ->
                        val rowH = 44f
                        if (y + rowH > maxBottom) nextPage()
                        if (rIdx == 0) canvas.drawRect(margin, y, margin + contentW, y + rowH, headerBgPaint)
                        for (c in 0 until cols) {
                            val left = margin + c * colW
                            canvas.drawRect(left, y, left + colW, y + rowH, borderPaint)
                            val valStr = row.getOrElse(c) { "" }
                            if (valStr.length > 28) truncatedCells = true
                            cellPaint.isFakeBoldText = rIdx == 0
                            canvas.drawText(valStr.take(28), left + 10f, y + 28f, cellPaint)
                        }
                        y += rowH
                    }
                    y += 16f
                }
                is WordBlock.EmbeddedImage -> {
                    val bmp = UniversalFileLoader.decodeSampledBitmap(bytes = block.bytes, maxEdgePx = 1200)
                    if (bmp != null) {
                        val maxW = contentW.toFloat() * (block.widthPercent.coerceIn(20f, 100f) / 100f)
                        val scale = min(maxW / bmp.width.coerceAtLeast(1), 520f / bmp.height.coerceAtLeast(1))
                        val drawW = (bmp.width * scale).roundToInt().coerceAtLeast(40)
                        val drawH = (bmp.height * scale).roundToInt().coerceAtLeast(40)
                        val drawLeft = when (block.align.lowercase(Locale.ROOT)) {
                            "center" -> (margin + (contentW - drawW) * 0.5f).toInt()
                            "right" -> (margin + contentW - drawW).toInt()
                            else -> margin.toInt()
                        }
                        if (y + drawH > maxBottom) nextPage()
                        canvas.drawBitmap(bmp, null, Rect(drawLeft, y.toInt(), drawLeft + drawW, y.toInt() + drawH), null)
                        bmp.recycle()
                        y += drawH + 16f
                    }
                }
            }
        }
        if (doc.footnotes.isNotEmpty()) {
            if (y + 60f > maxBottom) nextPage()
            canvas.drawLine(margin, y + 8f, margin + contentW * 0.35f, y + 8f, borderPaint)
            y += 24f
            val fnPaint = TextPaint(bodyPaint).apply { textSize = 18f; color = Color.rgb(75, 85, 99) }
            doc.footnotes.forEach { fn ->
                val txt = "${fn.id}. ${fn.text}"
                val layout = StaticLayout.Builder.obtain(txt, 0, txt.length, fnPaint, contentW).build()
                if (y + layout.height > maxBottom) nextPage()
                canvas.save(); canvas.translate(margin, y); layout.draw(canvas); canvas.restore()
                y += layout.height + 6f
            }
        }
        pdfDoc.finishPage(currentPage)
        FileOutputStream(outputPdf).use { pdfDoc.writeTo(it) }
        pdfDoc.close()
        val count = pageNum - 1
        renderFirstPageThumbnail(outputPdf, thumbnailOut)
        val note = if (truncatedCells) "Long table cells trimmed to 28 chars in PDF layout" else null
        return PdfToolResult(outputPdf, DetectedFormat.PDF, count, thumbnailOut, notice = note)
    }

    private fun renderSpreadsheetToPdf(
        doc: ParsedDocument.SpreadsheetDoc,
        outputPdf: File,
        thumbnailOut: File?
    ): PdfToolResult {
        val pageW = PAGE_H_A4 // Landscape A4 for tables
        val pageH = PAGE_W_A4
        val margin = 72f
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 21, 24); textSize = 30f; typeface = Typeface.DEFAULT_BOLD }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 21, 24); textSize = 20f }
        val borderPaint = Paint().apply { color = Color.rgb(205, 200, 190); style = Paint.Style.STROKE; strokeWidth = 1.2f }
        val headerBg = Paint().apply { color = Color.rgb(237, 233, 224) }

        val pdfDoc = PdfDocument()
        var pageNum = 1
        var clippedGrid = false
        for (sheet in doc.sheets) {
            if (sheet.maxCol > 10 || sheet.rows.size > 400) clippedGrid = true
            val cols = sheet.maxCol.coerceIn(1, 10)
            val colW = (pageW - margin * 2) / cols
            val rowH = 38f
            var page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create())
            var canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            canvas.drawText("${doc.meta.fileName} · ${sheet.name}", margin, margin + 22f, titlePaint)
            var y = margin + 48f

            for ((rIdx, row) in sheet.rows.take(400).withIndex()) {
                if (y + rowH > pageH - margin) {
                    pdfDoc.finishPage(page)
                    page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create())
                    canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    y = margin
                }
                if (rIdx == 0) canvas.drawRect(margin, y, margin + colW * cols, y + rowH, headerBg)
                for (c in 0 until cols) {
                    val left = margin + c * colW
                    canvas.drawRect(left, y, left + colW, y + rowH, borderPaint)
                    val cell = row.getOrNull(c)
                    val rawVal = cell?.displayValue.orEmpty()
                    if (rawVal.length > 24) clippedGrid = true
                    val txt = rawVal.take(24)
                    cellPaint.isFakeBoldText = rIdx == 0
                    val tw = cellPaint.measureText(txt)
                    val tx = if (cell?.isNumeric == true) (left + colW - 10f - tw).coerceAtLeast(left + 8f) else left + 8f
                    canvas.drawText(txt, tx, y + 25f, cellPaint)
                }
                y += rowH
            }
            pdfDoc.finishPage(page)
        }
        FileOutputStream(outputPdf).use { pdfDoc.writeTo(it) }
        pdfDoc.close()
        renderFirstPageThumbnail(outputPdf, thumbnailOut)
        val note = if (clippedGrid) "Exported up to 10 cols × 400 rows per sheet cleanly" else null
        return PdfToolResult(outputPdf, DetectedFormat.PDF, pageNum - 1, thumbnailOut, notice = note)
    }

    private fun renderPresentationToPdf(
        doc: ParsedDocument.PresentationDoc,
        outputPdf: File,
        thumbnailOut: File?
    ): PdfToolResult {
        val pageW = 1440
        val pageH = (pageW / doc.aspectRatio.coerceIn(1.2f, 2.0f)).roundToInt() + 180
        val slideH = (pageW / doc.aspectRatio.coerceIn(1.2f, 2.0f)).roundToInt()
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 21, 24); textSize = 26f }
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(85, 88, 95); textSize = 22f }
        val borderPaint = Paint().apply { color = Color.rgb(214, 208, 196); style = Paint.Style.STROKE; strokeWidth = 2f }

        val pdfDoc = PdfDocument()
        doc.slides.forEachIndexed { idx, slide ->
            val page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create())
            val c = page.canvas
            c.drawColor(Color.rgb(247, 245, 240))
            val bg = slide.backgroundHex?.let { runCatching { Color.parseColor("#${it.removePrefix("#")}") }.getOrNull() } ?: Color.WHITE
            val bgLuma = (0.299f * Color.red(bg) + 0.587f * Color.green(bg) + 0.114f * Color.blue(bg)) / 255f
            val slideDark = bgLuma < 0.45f
            c.drawRect(0f, 0f, pageW.toFloat(), slideH.toFloat(), Paint().apply { color = bg })
            c.drawLine(0f, slideH.toFloat(), pageW.toFloat(), slideH.toFloat(), borderPaint)

            slide.elements.forEach { elem ->
                val x = elem.normX * pageW
                val y = elem.normY * slideH
                val w = elem.normW * pageW
                val h = elem.normH * slideH
                when (elem) {
                    is SlideElement.Picture -> {
                        val bmp = UniversalFileLoader.decodeSampledBitmap(bytes = elem.bytes, maxEdgePx = 1200)
                        if (bmp != null) {
                            c.drawBitmap(bmp, null, Rect(x.toInt(), y.toInt(), (x + w).toInt(), (y + h).toInt()), null)
                            bmp.recycle()
                        }
                    }
                    is SlideElement.Table -> {
                        val rows = elem.rows
                        val colCount = rows.maxOfOrNull { it.size } ?: 0
                        if (rows.isNotEmpty() && colCount > 0) {
                            val cellW = w / colCount
                            val cellH = (h / rows.size).coerceAtLeast(22f)
                            val hdrBg = elem.headerFillHex?.let { runCatching { Color.parseColor("#${it.removePrefix("#")}") }.getOrNull() }
                                ?: Color.rgb(30, 41, 59)
                            val borderP = Paint().apply { color = Color.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 1f }
                            rows.forEachIndexed { rIdx, row ->
                                val ry = y + rIdx * cellH
                                for (cIdx in 0 until colCount) {
                                    val rx = x + cIdx * cellW
                                    val cellBg = if (rIdx == 0) hdrBg else if (rIdx % 2 == 1) Color.WHITE else Color.rgb(248, 250, 252)
                                    c.drawRect(rx, ry, rx + cellW, ry + cellH, Paint().apply { color = cellBg })
                                    c.drawRect(rx, ry, rx + cellW, ry + cellH, borderP)
                                    val txt = row.getOrElse(cIdx) { "" }
                                    textPaint.color = if (rIdx == 0) Color.WHITE else Color.rgb(20, 21, 24)
                                    textPaint.textSize = (elem.fontSizePt * 1.25f).coerceIn(11f, 20f)
                                    textPaint.isFakeBoldText = rIdx == 0
                                    val layout = StaticLayout.Builder.obtain(txt, 0, txt.length, textPaint, (cellW - 8f).toInt().coerceAtLeast(24)).build()
                                    c.save(); c.translate(rx + 4f, ry + 4f); layout.draw(c); c.restore()
                                }
                            }
                        }
                    }
                    is SlideElement.TextShape -> {
                        var ty = y + 8f
                        val shapeColor = elem.fillColorHex?.let { runCatching { Color.parseColor("#${it.removePrefix("#")}") }.getOrNull() }
                        val shapeDark = if (shapeColor != null) {
                            (0.299f * Color.red(shapeColor) + 0.587f * Color.green(shapeColor) + 0.114f * Color.blue(shapeColor)) / 255f < 0.45f
                        } else {
                            slideDark
                        }
                        if (shapeColor != null) {
                            c.drawRect(x, y, x + w, y + h, Paint().apply { color = shapeColor })
                        }
                        val fallbackInk = if (shapeDark) Color.rgb(248, 250, 252) else Color.rgb(20, 21, 24)
                        elem.paragraphs.forEach { para ->
                            val prefix = when {
                                para.listIndex != null -> "${para.listIndex}. "
                                para.isBullet -> "• "
                                else -> ""
                            }
                            val txt = prefix + para.runs.joinToString("") { it.text }
                            val explicitRunColor = para.runs.firstOrNull { !it.colorHex.isNullOrBlank() }?.colorHex?.let {
                                runCatching { Color.parseColor("#${it.removePrefix("#")}") }.getOrNull()
                            }
                            val sp = ((para.runs.firstOrNull()?.fontSizeSp ?: if (elem.isTitle) 26f else 18f) * 1.45f).coerceIn(18f, 48f)
                            textPaint.color = explicitRunColor ?: fallbackInk
                            textPaint.textSize = sp
                            textPaint.isFakeBoldText = elem.isTitle || para.runs.any { it.bold }
                            val layout = StaticLayout.Builder.obtain(txt, 0, txt.length, textPaint, w.toInt().coerceAtLeast(100))
                                .setAlignment(if (para.alignCenter) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                                .build()
                            c.save(); c.translate(x, ty); layout.draw(c); c.restore()
                            ty += layout.height + 8f
                        }
                    }
                }
            }
            if (slide.notes.isNotBlank()) {
                val nTxt = "Notes (${slide.index}): ${slide.notes}"
                val nLayout = StaticLayout.Builder.obtain(nTxt, 0, nTxt.length, notePaint, pageW - 80).build()
                c.save(); c.translate(40f, slideH + 24f); nLayout.draw(c); c.restore()
            }
            pdfDoc.finishPage(page)
        }
        FileOutputStream(outputPdf).use { pdfDoc.writeTo(it) }
        pdfDoc.close()
        renderFirstPageThumbnail(outputPdf, thumbnailOut)
        return PdfToolResult(outputPdf, DetectedFormat.PDF, doc.slides.size.coerceAtLeast(1), thumbnailOut)
    }

    private fun renderTextDocToPdf(
        doc: ParsedDocument.TextCodeDoc,
        outputPdf: File,
        thumbnailOut: File?
    ): PdfToolResult {
        val margin = 80f
        val width = (PAGE_W_A4 - margin * 2).toInt()
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 21, 24)
            textSize = 22f
            typeface = if (doc.isMarkdown || doc.isHtml) Typeface.SERIF else Typeface.MONOSPACE
        }
        val plain = if (doc.isHtml) DocumentSerializer.htmlToMarkdown(doc.text) else doc.text
        val pdfDoc = PdfDocument()
        var pageNum = 1
        var page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNum++).create())
        var c = page.canvas
        c.drawColor(Color.WHITE)
        var y = margin

        for (line in plain.lines()) {
            val safe = if (line.isEmpty()) " " else line
            val layout = StaticLayout.Builder.obtain(safe, 0, safe.length, paint, width).build()
            if (y + layout.height > PAGE_H_A4 - margin) {
                pdfDoc.finishPage(page)
                page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNum++).create())
                c = page.canvas
                c.drawColor(Color.WHITE)
                y = margin
            }
            c.save(); c.translate(margin, y); layout.draw(c); c.restore()
            y += layout.height + 6f
        }
        pdfDoc.finishPage(page)
        FileOutputStream(outputPdf).use { pdfDoc.writeTo(it) }
        pdfDoc.close()
        renderFirstPageThumbnail(outputPdf, thumbnailOut)
        return PdfToolResult(outputPdf, DetectedFormat.PDF, pageNum - 1, thumbnailOut)
    }

    private fun wordBlocksToMarkdown(blocks: List<WordBlock>): String {
        val sb = StringBuilder()
        for (block in blocks) {
            when (block) {
                is WordBlock.Heading -> sb.append("#".repeat(block.level.coerceIn(1, 3))).append(' ')
                    .append(block.runs.joinToString("") { it.text }).append("\n\n")
                is WordBlock.Paragraph -> {
                    val prefix = when {
                        block.isBullet -> "- "
                        block.listIndex != null -> "${block.listIndex}. "
                        else -> ""
                    }
                    sb.append(prefix).append(block.runs.joinToString("") { it.text }).append("\n\n")
                }
                is WordBlock.Table -> {
                    block.rows.forEachIndexed { idx, row ->
                        sb.append("| ").append(row.joinToString(" | ")).append(" |\n")
                        if (idx == 0) sb.append("| ").append(row.joinToString(" | ") { "---" }).append(" |\n")
                    }
                    sb.append('\n')
                }
                is WordBlock.EmbeddedImage -> sb.append("![${block.name}](${block.name})\n\n")
            }
        }
        return sb.toString().trim()
    }

    private fun renderRendererPage(renderer: PdfRenderer, pageIdx: Int, targetWidthPx: Int): Bitmap {
        renderer.openPage(pageIdx).use { page ->
            val w = targetWidthPx.coerceAtLeast(320)
            val h = (w.toFloat() * page.height.coerceAtLeast(1) / page.width.coerceAtLeast(1)).roundToInt().coerceAtLeast(320)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bmp
        }
    }

    private fun rotateBitmapIfNeeded(bmp: Bitmap, deg: Int): Bitmap {
        if (deg == 0) return bmp
        val m = Matrix().apply { postRotate(deg.toFloat()) }
        val rot = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        if (rot != bmp) bmp.recycle()
        return rot
    }

    private fun drawStampOnCanvas(canvas: Canvas, stamp: String, pageW: Int, pageH: Int) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 247, 245, 240) }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(184, 50, 34); style = Paint.Style.STROKE; strokeWidth = 2.5f }
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(184, 50, 34); textSize = (pageW * 0.025f).coerceIn(22f, 40f); typeface = Typeface.DEFAULT_BOLD }
        val pad = 18f
        val tw = txtPaint.measureText(stamp)
        val boxLeft = (pageW - tw - pad * 3).coerceAtLeast(32f)
        val boxTop = (pageH - 96f).coerceAtLeast(32f)
        canvas.drawRoundRect(boxLeft, boxTop, boxLeft + tw + pad * 2, boxTop + 56f, 10f, 10f, bgPaint)
        canvas.drawRoundRect(boxLeft, boxTop, boxLeft + tw + pad * 2, boxTop + 56f, 10f, 10f, borderPaint)
        canvas.drawText(stamp, boxLeft + pad, boxTop + 37f, txtPaint)
    }

    private fun renderFirstPageThumbnail(pdfFile: File, thumbnailOut: File?) {
        if (thumbnailOut == null) return
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount > 0) {
                        val bmp = renderRendererPage(renderer, 0, 320)
                        saveThumbnail(bmp, thumbnailOut)
                        bmp.recycle()
                    }
                }
            }
        }
    }

    private fun saveThumbnail(source: Bitmap, outFile: File) {
        outFile.parentFile?.mkdirs()
        val thumbW = 300
        val ratio = thumbW.toFloat() / max(1, source.width)
        val thumbH = (source.height * ratio).roundToInt().coerceAtLeast(120)
        val scaled = Bitmap.createScaledBitmap(source, thumbW, thumbH, true)
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        if (scaled != source) scaled.recycle()
    }
}
