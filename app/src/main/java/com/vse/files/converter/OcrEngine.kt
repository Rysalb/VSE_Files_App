package com.vse.files.converter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.vse.files.domain.OcrTextRules
import com.vse.files.parser.PdfBoxTextEngine
import com.vse.files.parser.UniversalFileLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class OcrLineBox(
    val text: String,
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float
)

data class OcrPageResult(
    val plainText: String,
    val lines: List<OcrLineBox>
)

data class SearchablePdfStats(
    val pageCount: Int,
    val ocrPagesCount: Int,
    val charCount: Int,
    val passthroughPagesCount: Int = 0
)

/**
 * Lightweight on-device OCR & Searchable PDF engine powered by Google Play Services
 * ML Kit Text Recognition (unbundled Latin model — keeps APK size minimal ~1-2 MB).
 * Also includes a clean 2-sided ID Card / KTP A4 PDF composer.
 */
object OcrEngine {

    private const val MAX_OCR_PAGES = OcrTextRules.MAX_OCR_PAGES

    /**
     * Pure-JVM helper: converts any Unicode text into WinAnsi/ASCII-safe text so PDFBox
     * Type-1 Helvetica invisible text layers never throw encoding exceptions.
     */
    fun sanitizeForPdfTextLayer(raw: String): String = OcrTextRules.sanitizeForPdfTextLayer(raw)

    /**
     * Pure-JVM helper: estimates font size in points for an invisible OCR line bounding box.
     */
    fun estimateFontSizePt(boxHeightPt: Float): Float = OcrTextRules.estimateFontSizePt(boxHeightPt)

    suspend fun recognizeBitmap(bitmap: Bitmap): Result<OcrPageResult> = withContext(Dispatchers.Default) {
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            suspendCancellableCoroutine { cont ->
                val img = InputImage.fromBitmap(bitmap, 0)
                client.process(img)
                    .addOnSuccessListener { visionText ->
                        val w = bitmap.width.coerceAtLeast(1).toFloat()
                        val h = bitmap.height.coerceAtLeast(1).toFloat()
                        val lines = ArrayList<OcrLineBox>()
                        for (block in visionText.textBlocks) {
                            for (line in block.lines) {
                                val txt = line.text.trim()
                                val box = line.boundingBox
                                if (txt.isNotEmpty() && box != null) {
                                    lines.add(
                                        OcrLineBox(
                                            text = txt,
                                            normLeft = (box.left / w).coerceIn(0f, 1f),
                                            normTop = (box.top / h).coerceIn(0f, 1f),
                                            normRight = (box.right / w).coerceIn(0f, 1f),
                                            normBottom = (box.bottom / h).coerceIn(0f, 1f)
                                        )
                                    )
                                }
                            }
                        }
                        if (cont.isActive) {
                            cont.resume(Result.success(OcrPageResult(visionText.text.orEmpty().trim(), lines)))
                        }
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) {
                            cont.resume(Result.failure(err))
                        }
                    }
            }
        } finally {
            runCatching { client.close() }
        }
    }

    /**
     * Extracts text from an image file or PDF file (automatically falls back to ML Kit OCR
     * for scanned/image-only PDF pages that lack embedded Unicode text).
     */
    suspend fun extractTextFromFile(
        context: Context,
        uriString: String,
        localFile: File,
        isPdf: Boolean,
        isId: Boolean = false,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isPdf) {
                onProgress(1, 1)
                val bmp = decodeScaledBitmap(context, uriString, localFile, maxEdgePx = 1800)
                    ?: error(if (isId) "Gagal membaca gambar untuk OCR" else "Unable to decode image for OCR")
                try {
                    val res = recognizeBitmap(bmp).getOrThrow()
                    res.plainText.ifBlank {
                        if (isId) "(Tidak ada teks terbaca)" else "(No readable text detected)"
                    }
                } finally {
                    bmp.recycle()
                }
            } else {
                val embedded = runCatching { PdfBoxTextEngine.extractPagesText(localFile) }.getOrDefault(emptyList())
                val sb = StringBuilder()
                ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val plan = OcrTextRules.computeOcrPlan(renderer.pageCount)
                        for (i in 0 until plan.ocrPages) {
                            onProgress(i + 1, plan.ocrPages)
                            val existing = embedded.getOrNull(i).orEmpty().trim()
                            val pageText = if (existing.count { !it.isWhitespace() } >= 24) {
                                existing
                            } else {
                                val bmp = renderPageBitmap(renderer, i, 1440)
                                try {
                                    recognizeBitmap(bmp).getOrThrow().plainText
                                } finally {
                                    bmp.recycle()
                                }
                            }
                            if (plan.totalPages > 1) {
                                sb.append("--- ").append(if (isId) "Halaman" else "Page").append(' ').append(i + 1).append(" ---\n")
                            }
                            sb.append(pageText.ifBlank { if (isId) "(halaman kosong)" else "(blank page)" }).append("\n\n")
                        }
                        if (plan.passthroughPages > 0) {
                            val start = plan.ocrPages + 1
                            val end = plan.totalPages
                            sb.append(
                                if (isId) "--- Halaman $start–$end dilewati (batas OCR $MAX_OCR_PAGES halaman) ---"
                                else "--- Pages $start–$end omitted (${MAX_OCR_PAGES}-page OCR cap) ---"
                            )
                        }
                    }
                }
                sb.toString().trim()
            }
        }
    }

    /**
     * Converts a scanned/image PDF into a genuine **Searchable & Copyable PDF** by running
     * ML Kit Text Recognition page-by-page and embedding an invisible Unicode text layer
     * (`RenderingMode.NEITHER`) aligned with each recognized line bounding box.
     */
    suspend fun makeSearchablePdf(
        inputPdf: File,
        outputPdf: File,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<SearchablePdfStats> = withContext(Dispatchers.IO) {
        runCatching {
            require(inputPdf.exists() && inputPdf.length() > 0L) { "PDF file unreadable" }
            outputPdf.parentFile?.mkdirs()

            val embeddedText = runCatching { PdfBoxTextEngine.extractPagesText(inputPdf) }.getOrDefault(emptyList())
            var ocrPages = 0
            var totalChars = 0

            ParcelFileDescriptor.open(inputPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    PDDocument.load(inputPdf).use { srcDoc ->
                        PDDocument().use { dstDoc ->
                            val plan = OcrTextRules.computeOcrPlan(srcDoc.numberOfPages)
                            for (i in 0 until plan.ocrPages) {
                                onProgress(i + 1, plan.ocrPages)
                                val srcText = embeddedText.getOrNull(i).orEmpty()
                                val hasRealText = srcText.count { !it.isWhitespace() } >= 40
                                if (hasRealText) {
                                    // Preserve crisp vector page untouched
                                    dstDoc.importPage(srcDoc.getPage(i))
                                    totalChars += srcText.length
                                } else {
                                    val srcPage = srcDoc.getPage(i)
                                    val srcBox = srcPage.cropBox ?: srcPage.mediaBox ?: PDRectangle.A4
                                    val rot = ((srcPage.rotation % 180) + 180) % 180 == 90
                                    val ptW = if (rot) srcBox.height else srcBox.width
                                    val ptH = if (rot) srcBox.width else srcBox.height

                                    val bmp = renderPageBitmap(renderer, i, 1500)
                                    try {
                                        val ocrRes = recognizeBitmap(bmp).getOrThrow()
                                        ocrPages++
                                        val newPage = PDPage(PDRectangle(ptW, ptH))
                                        dstDoc.addPage(newPage)
                                        val pdImg = JPEGFactory.createFromImage(dstDoc, bmp, 0.84f)
                                        PDPageContentStream(dstDoc, newPage).use { cs ->
                                            cs.drawImage(pdImg, 0f, 0f, ptW, ptH)
                                            cs.setRenderingMode(RenderingMode.NEITHER)
                                            drawInvisibleTextLayer(cs, ocrRes.lines, ptW, ptH)
                                        }
                                        totalChars += ocrRes.plainText.length
                                    } finally {
                                        bmp.recycle()
                                    }
                                }
                            }
                            // Preserve pages past MAX_OCR_PAGES verbatim so zero pages are ever dropped silently
                            for (i in plan.ocrPages until plan.totalPages) {
                                dstDoc.importPage(srcDoc.getPage(i))
                            }
                            dstDoc.save(outputPdf)
                            SearchablePdfStats(
                                pageCount = plan.totalPages,
                                ocrPagesCount = ocrPages,
                                charCount = totalChars,
                                passthroughPagesCount = plan.passthroughPages
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Converts a single photo/image into a crisp **Searchable PDF** page with invisible OCR text layer.
     */
    suspend fun imageToSearchablePdf(
        context: Context,
        uriString: String,
        localFile: File?,
        outputPdf: File
    ): Result<SearchablePdfStats> = withContext(Dispatchers.IO) {
        runCatching {
            outputPdf.parentFile?.mkdirs()
            val bmp = decodeScaledBitmap(context, uriString, localFile, maxEdgePx = 1800)
                ?: error("Unable to decode image for OCR")
            try {
                val ocrRes = recognizeBitmap(bmp).getOrThrow()
                val pageW = 595f
                val pageH = (pageW * (bmp.height.coerceAtLeast(1).toFloat() / bmp.width.coerceAtLeast(1).toFloat()))
                    .coerceIn(280f, 1100f)

                PDDocument().use { dstDoc ->
                    val page = PDPage(PDRectangle(pageW, pageH))
                    dstDoc.addPage(page)
                    val pdImg = JPEGFactory.createFromImage(dstDoc, bmp, 0.86f)
                    PDPageContentStream(dstDoc, page).use { cs ->
                        cs.drawImage(pdImg, 0f, 0f, pageW, pageH)
                        cs.setRenderingMode(RenderingMode.NEITHER)
                        drawInvisibleTextLayer(cs, ocrRes.lines, pageW, pageH)
                    }
                    dstDoc.save(outputPdf)
                }
                SearchablePdfStats(pageCount = 1, ocrPagesCount = 1, charCount = ocrRes.plainText.length)
            } finally {
                bmp.recycle()
            }
        }
    }

    /**
     * Composes a crisp Front + Back ID Card / KTP PDF onto **1 single A4 page** with clean border guides.
     */
    suspend fun composeIdCardPdf(
        context: Context,
        frontUri: String,
        backUri: String?,
        outputPdf: File,
        frontLabel: String = "FRONT",
        backLabel: String = "BACK"
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            outputPdf.parentFile?.mkdirs()
            val a4W = 1240
            val a4H = 1754
            val sheet = Bitmap.createBitmap(a4W, a4H, Bitmap.Config.ARGB_8888)
            try {
                val c = Canvas(sheet)
                c.drawColor(Color.WHITE)

                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(100, 105, 115)
                    textSize = 26f
                    textAlign = Paint.Align.CENTER
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(210, 206, 198)
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }

                fun drawCardSlot(uriStr: String, centerY: Float, caption: String) {
                    val bmp = decodeScaledBitmap(context, uriStr, null, maxEdgePx = 1400)
                        ?: error("Unable to decode $caption image")
                    try {
                        val slotW = a4W * 0.78f
                        val slotH = 560f
                        val scale = min(slotW / bmp.width.coerceAtLeast(1), slotH / bmp.height.coerceAtLeast(1))
                        val drawW = bmp.width * scale
                        val drawH = bmp.height * scale
                        val left = (a4W - drawW) * 0.5f
                        val top = centerY - drawH * 0.5f
                        val dstRect = RectF(left, top, left + drawW, top + drawH)
                        c.drawBitmap(bmp, null, dstRect, null)
                        c.drawRoundRect(dstRect, 12f, 12f, borderPaint)
                        c.drawText(caption, a4W * 0.5f, dstRect.bottom + 38f, labelPaint)
                    } finally {
                        bmp.recycle()
                    }
                }

                if (backUri.isNullOrBlank()) {
                    drawCardSlot(frontUri, a4H * 0.5f, frontLabel)
                } else {
                    drawCardSlot(frontUri, a4H * 0.30f, frontLabel)
                    // Dashed center fold guide
                    val guidePaint = Paint().apply {
                        color = Color.rgb(220, 220, 220)
                        strokeWidth = 2f
                    }
                    var gx = 100f
                    while (gx < a4W - 100f) {
                        c.drawLine(gx, a4H * 0.5f, (gx + 24f).coerceAtMost(a4W - 100f), a4H * 0.5f, guidePaint)
                        gx += 40f
                    }
                    drawCardSlot(backUri, a4H * 0.70f, backLabel)
                }

                PDDocument().use { dstDoc ->
                    val page = PDPage(PDRectangle.A4)
                    dstDoc.addPage(page)
                    val pdImg = JPEGFactory.createFromImage(dstDoc, sheet, 0.90f)
                    PDPageContentStream(dstDoc, page).use { cs ->
                        cs.drawImage(pdImg, 0f, 0f, PDRectangle.A4.width, PDRectangle.A4.height)
                    }
                    dstDoc.save(outputPdf)
                }
            } finally {
                sheet.recycle()
            }
            1
        }
    }

    private fun drawInvisibleTextLayer(
        cs: PDPageContentStream,
        lines: List<OcrLineBox>,
        pageW: Float,
        pageH: Float
    ) {
        val font = PDType1Font.HELVETICA
        for (line in lines) {
            val safe = sanitizeForPdfTextLayer(line.text)
            if (safe.isEmpty()) continue
            val x = line.normLeft * pageW
            val boxW = ((line.normRight - line.normLeft) * pageW).coerceAtLeast(10f)
            val boxH = ((line.normBottom - line.normTop) * pageH).coerceAtLeast(6f)
            val fontSize = estimateFontSizePt(boxH)
            val y = pageH - (line.normBottom * pageH) + (boxH * 0.14f)

            val rawWidth = runCatching { font.getStringWidth(safe) / 1000f * fontSize }.getOrDefault(0f)
            val hScale = if (rawWidth > 1f) ((boxW / rawWidth) * 100f).coerceIn(50f, 180f) else 100f

            runCatching {
                cs.beginText()
                cs.setFont(font, fontSize)
                cs.setHorizontalScaling(hScale)
                cs.newLineAtOffset(x, y)
                cs.showText(safe)
                cs.endText()
            }
        }
        runCatching { cs.setHorizontalScaling(100f) }
    }

    private fun renderPageBitmap(renderer: PdfRenderer, pageIdx: Int, targetW: Int): Bitmap {
        renderer.openPage(pageIdx).use { page ->
            val w = max(480, targetW)
            val h = (w.toFloat() * page.height.coerceAtLeast(1) / page.width.coerceAtLeast(1))
                .roundToInt().coerceAtLeast(480)
            return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                it.eraseColor(Color.WHITE)
                page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
    }

    private fun decodeScaledBitmap(
        context: Context,
        uriString: String,
        localFile: File?,
        maxEdgePx: Int
    ): Bitmap? {
        fun applyExifRotation(bmp: Bitmap, orientation: Int): Bitmap {
            val deg = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (deg == 0f) return bmp
            val m = AndroidMatrix().apply { postRotate(deg) }
            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (rotated !== bmp) bmp.recycle()
            return rotated
        }

        if (localFile != null && localFile.exists()) {
            val bmp = UniversalFileLoader.decodeSampledBitmap(filePath = localFile.absolutePath, maxEdgePx = maxEdgePx)
                ?: return null
            val orient = runCatching { ExifInterface(localFile.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            return applyExifRotation(bmp, orient)
        }
        val uri = Uri.parse(uriString)
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val path = uri.path!!
            val bmp = UniversalFileLoader.decodeSampledBitmap(filePath = path, maxEdgePx = maxEdgePx)
                ?: return null
            val orient = runCatching { ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            return applyExifRotation(bmp, orient)
        }
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { ins ->
                val baos = ByteArrayOutputStream()
                UniversalFileLoader.copyStreamBounded(ins, baos, maxBytes = 24L * 1024L * 1024L)
                baos.toByteArray()
            }
        }.getOrNull() ?: return null
        val bmp = UniversalFileLoader.decodeSampledBitmap(bytes = bytes, maxEdgePx = maxEdgePx) ?: return null
        val orient = runCatching { ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        return applyExifRotation(bmp, orient)
    }
}
