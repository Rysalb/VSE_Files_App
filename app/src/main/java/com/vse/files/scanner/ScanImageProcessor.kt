package com.vse.files.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import com.vse.files.data.ExportDpi
import com.vse.files.data.PdfPageSize
import com.vse.files.domain.DocumentQuad
import com.vse.files.domain.ExportReceipt
import com.vse.files.domain.FilterPreset
import com.vse.files.domain.QuadGeometry
import com.vse.files.domain.ScanPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ScanImageProcessor {

    suspend fun decodeBitmapForEdit(
        context: Context,
        uriString: String,
        maxEdge: Int = 2048
    ): Bitmap? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openUriStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

        var sample = 1
        val longest = max(bounds.outWidth, bounds.outHeight)
        while (longest / sample > maxEdge) {
            sample *= 2
        }

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = openUriStream(context, uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return@withContext null

        val exifAngle = readExifRotation(context, uri)
        if (exifAngle != 0f) {
            val m = Matrix().apply { postRotate(exifAngle) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
            if (rotated != decoded) decoded.recycle()
            rotated
        } else {
            decoded
        }
    }

    fun detectQuad(bitmap: Bitmap): DocumentQuad {
        val targetMax = 200
        val scale = targetMax.toFloat() / max(bitmap.width, bitmap.height).coerceAtLeast(1)
        val w = (bitmap.width * scale).roundToInt().coerceIn(24, targetMax)
        val h = (bitmap.height * scale).roundToInt().coerceIn(24, targetMax)
        val small = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        if (small != bitmap) small.recycle()

        val luma = FloatArray(w * h) { idx ->
            val p = pixels[idx]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            0.299f * r + 0.587f * g + 0.114f * b
        }
        return QuadGeometry.detectDocumentQuadFromLuma(luma, w, h)
    }

    fun warpAndEnhance(
        source: Bitmap,
        quad: DocumentQuad,
        rotationSteps: Int,
        filter: FilterPreset,
        brightness: Int,
        contrast: Int,
        maxEdge: Int = 1800
    ): Bitmap {
        val aspect = QuadGeometry.estimateTargetAspectRatio(quad, source.width, source.height)
        val dstW: Int
        val dstH: Int
        if (aspect >= 1f) {
            dstW = maxEdge.coerceAtMost(max(source.width, 900))
            dstH = (dstW / aspect).roundToInt().coerceAtLeast(320)
        } else {
            dstH = maxEdge.coerceAtMost(max(source.height, 900))
            dstW = (dstH * aspect).roundToInt().coerceAtLeast(320)
        }

        val srcPoly = floatArrayOf(
            quad.topLeft.x * source.width, quad.topLeft.y * source.height,
            quad.topRight.x * source.width, quad.topRight.y * source.height,
            quad.bottomRight.x * source.width, quad.bottomRight.y * source.height,
            quad.bottomLeft.x * source.width, quad.bottomLeft.y * source.height
        )
        val dstPoly = floatArrayOf(
            0f, 0f,
            dstW.toFloat(), 0f,
            dstW.toFloat(), dstH.toFloat(),
            0f, dstH.toFloat()
        )

        val matrix = Matrix()
        val ok = matrix.setPolyToPoly(srcPoly, 0, dstPoly, 0, 4)

        val warped = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(warped)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (ok) {
            canvas.drawBitmap(source, matrix, paint)
        } else {
            canvas.drawBitmap(source, null, android.graphics.Rect(0, 0, dstW, dstH), paint)
        }

        val rotated = if (rotationSteps % 4 != 0) {
            val rm = Matrix().apply { postRotate((rotationSteps * 90).toFloat()) }
            val out = Bitmap.createBitmap(warped, 0, 0, warped.width, warped.height, rm, true)
            if (out != warped) warped.recycle()
            out
        } else {
            warped
        }

        return applyFilterAndTone(rotated, filter, brightness, contrast)
    }

    fun applyFilterAndTone(
        bitmap: Bitmap,
        filter: FilterPreset,
        brightness: Int,
        contrast: Int
    ): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

        if (filter == FilterPreset.ORIGINAL && brightness == 0 && contrast == 100) {
            Canvas(result).drawBitmap(bitmap, 0f, 0f, null)
            return result
        }

        if (filter == FilterPreset.CRISP_BW) {
            // Fast O(W*H) integral-image adaptive threshold reusing a single IntArray integral buffer
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val bOffset = brightness * 1.6f
            val cScale = contrast / 100f
            for (i in pixels.indices) {
                val p = pixels[i]
                val luma = 0.299f * ((p shr 16) and 0xFF) +
                    0.587f * ((p shr 8) and 0xFF) +
                    0.114f * (p and 0xFF)
                pixels[i] = ((luma - 128f) * cScale + 128f + bOffset).roundToInt().coerceIn(0, 255)
            }

            // Build integral image in IntArray (255 * 2480^2 < 1.6B fits signed 32-bit Int)
            val stride = w + 1
            val integral = IntArray(stride * (h + 1))
            for (y in 1..h) {
                var rowSum = 0
                val gOff = (y - 1) * w
                val iOff = y * stride
                val prevOff = (y - 1) * stride
                for (x in 1..w) {
                    rowSum += pixels[gOff + (x - 1)]
                    integral[iOff + x] = integral[prevOff + x] + rowSum
                }
            }

            val radius = max(12, min(w, h) / 24)
            for (y in 0 until h) {
                val y0 = max(0, y - radius)
                val y1 = min(h - 1, y + radius)
                val rowIdx = y * w
                for (x in 0 until w) {
                    val x0 = max(0, x - radius)
                    val x1 = min(w - 1, x + radius)
                    val count = (x1 - x0 + 1) * (y1 - y0 + 1)
                    val sum = integral[(y1 + 1) * stride + (x1 + 1)] -
                        integral[y0 * stride + (x1 + 1)] -
                        integral[(y1 + 1) * stride + x0] +
                        integral[y0 * stride + x0]
                    val localMean = sum.toFloat() / count
                    val valGray = pixels[rowIdx + x]
                    pixels[rowIdx + x] = if (valGray < localMean * 0.90f && valGray < 210) {
                        Color.rgb(18, 20, 24)
                    } else {
                        Color.WHITE
                    }
                }
            }
            result.setPixels(pixels, 0, w, 0, 0, w, h)
            return result
        }

        val working = if (filter == FilterPreset.MAGIC_COLOR) {
            whitenPaperBackground(bitmap)
        } else {
            bitmap
        }

        // ORIGINAL / GRAYSCALE / MAGIC_COLOR via ColorMatrix
        val cm = ColorMatrix()
        when (filter) {
            FilterPreset.GRAYSCALE -> cm.setSaturation(0f)
            FilterPreset.MAGIC_COLOR -> cm.setSaturation(1.22f)
            else -> Unit
        }

        val effectiveContrast = if (filter == FilterPreset.MAGIC_COLOR) {
            (contrast / 100f) * 1.24f
        } else {
            contrast / 100f
        }
        val effectiveBright = if (filter == FilterPreset.MAGIC_COLOR) {
            brightness * 1.5f + 12f
        } else {
            brightness * 1.5f
        }
        val translate = (-0.5f * effectiveContrast + 0.5f) * 255f + effectiveBright
        val toneMatrix = ColorMatrix(
            floatArrayOf(
                effectiveContrast, 0f, 0f, 0f, translate,
                0f, effectiveContrast, 0f, 0f, translate,
                0f, 0f, effectiveContrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(toneMatrix)

        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(working, 0f, 0f, paint)
        if (working != bitmap) working.recycle()
        return result
    }

    /**
     * Local 8x8 white-point paper illumination normalization so shadowed gray paper brightens cleanly
     * while ink and color stamps retain saturation.
     */
    private fun whitenPaperBackground(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val gx = 8
        val gy = 8
        val bgMax = FloatArray(gx * gy) { 180f }
        for (by in 0 until gy) {
            val yStart = by * h / gy
            val yEnd = max(yStart + 1, (by + 1) * h / gy)
            for (bx in 0 until gx) {
                val xStart = bx * w / gx
                val xEnd = max(xStart + 1, (bx + 1) * w / gx)
                var maxLum = 96f
                val yStep = max(1, (yEnd - yStart) / 10)
                val xStep = max(1, (xEnd - xStart) / 10)
                var y = yStart
                while (y < yEnd) {
                    var x = xStart
                    val row = y * w
                    while (x < xEnd) {
                        val c = pixels[row + x]
                        val lum = 0.299f * ((c shr 16) and 0xFF) +
                            0.587f * ((c shr 8) and 0xFF) +
                            0.114f * (c and 0xFF)
                        if (lum > maxLum) maxLum = lum
                        x += xStep
                    }
                    y += yStep
                }
                bgMax[by * gx + bx] = maxLum.coerceIn(110f, 255f)
            }
        }

        for (y in 0 until h) {
            val fy = (y.toFloat() / h.coerceAtLeast(1) * gy - 0.5f).coerceIn(0f, (gy - 1).toFloat())
            val y0 = fy.toInt().coerceIn(0, gy - 1)
            val y1 = min(gy - 1, y0 + 1)
            val wy = fy - y0
            val row = y * w
            for (x in 0 until w) {
                val fx = (x.toFloat() / w.coerceAtLeast(1) * gx - 0.5f).coerceIn(0f, (gx - 1).toFloat())
                val x0 = fx.toInt().coerceIn(0, gx - 1)
                val x1 = min(gx - 1, x0 + 1)
                val wx = fx - x0
                val top = bgMax[y0 * gx + x0] * (1f - wx) + bgMax[y0 * gx + x1] * wx
                val bot = bgMax[y1 * gx + x0] * (1f - wx) + bgMax[y1 * gx + x1] * wx
                val localWhite = (top * (1f - wy) + bot * wy).coerceIn(135f, 255f)
                val c = pixels[row + x]
                val rIn = (c shr 16) and 0xFF
                val gIn = (c shr 8) and 0xFF
                val bIn = c and 0xFF
                val pixLum = 0.299f * rIn + 0.587f * gIn + 0.114f * bIn
                // Smooth Hermite ramp preserves gradients across walls/shadows while lifting off-white paper
                val lumT = ((pixLum - 40f) / 140f).coerceIn(0f, 1f)
                val smoothLum = lumT * lumT * (3f - 2f * lumT)
                val whiteT = ((localWhite - 140f) / 70f).coerceIn(0f, 1f)
                val smoothWhite = whiteT * whiteT * (3f - 2f * whiteT)
                val rawGain = (246f / localWhite).coerceIn(1f, 1.45f)
                val gain = 1f + (smoothLum * smoothWhite) * (rawGain - 1f)
                val r = (rIn * gain).roundToInt().coerceIn(0, 255)
                val g = (gIn * gain).roundToInt().coerceIn(0, 255)
                val b = (bIn * gain).roundToInt().coerceIn(0, 255)
                pixels[row + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    suspend fun exportMultiPagePdf(
        context: Context,
        pages: List<ScanPage>,
        documentId: String,
        title: String,
        outputPdfFile: File,
        coverThumbFile: File,
        pageSize: PdfPageSize = PdfPageSize.A4,
        exportDpi: ExportDpi = ExportDpi.STANDARD_150
    ): Result<ExportReceipt> = withContext(Dispatchers.IO) {
        runCatching {
            require(pages.isNotEmpty()) { "No pages to export" }
            outputPdfFile.parentFile?.mkdirs()
            coverThumbFile.parentFile?.mkdirs()

            val pdf = PdfDocument()
            try {
                pages.forEachIndexed { idx, page ->
                    val decodeEdge = max(2200, exportDpi.maxEdgePx)
                    val src = decodeBitmapForEdit(context, page.sourceUri, maxEdge = decodeEdge)
                        ?: throw IllegalStateException("Unable to read scanned page ${idx + 1}")
                    val enhanced = try {
                        warpAndEnhance(
                            source = src,
                            quad = page.quad,
                            rotationSteps = page.rotationSteps,
                            filter = page.filter,
                            brightness = page.brightness,
                            contrast = page.contrast,
                            maxEdge = exportDpi.maxEdgePx
                        )
                    } finally {
                        src.recycle()
                    }

                    try {
                        if (idx == 0) {
                            val thumbScale = 480f / max(enhanced.width, enhanced.height).coerceAtLeast(1)
                            val tw = (enhanced.width * thumbScale).roundToInt().coerceAtLeast(120)
                            val th = (enhanced.height * thumbScale).roundToInt().coerceAtLeast(160)
                            val thumb = Bitmap.createScaledBitmap(enhanced, tw, th, true)
                            FileOutputStream(coverThumbFile).use { fos ->
                                thumb.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                            }
                            if (thumb != enhanced) thumb.recycle()
                        }

                        // Honor user-configured PDF page size and export DPI
                        val isLandscapeImg = enhanced.width > enhanced.height
                        val scaleDpi = exportDpi.dpi / 72f
                        val pageW: Int
                        val pageH: Int
                        if (pageSize == PdfPageSize.FIT_IMAGE) {
                            pageW = (1240 * (exportDpi.dpi / 150f)).roundToInt().coerceIn(600, 3200)
                            pageH = ((pageW.toFloat() / enhanced.width.toFloat()) * enhanced.height.toFloat())
                                .roundToInt()
                                .coerceIn(480, 3600)
                        } else {
                            val baseW = if (isLandscapeImg) pageSize.heightPt else pageSize.widthPt
                            val baseH = if (isLandscapeImg) pageSize.widthPt else pageSize.heightPt
                            pageW = (baseW * scaleDpi).roundToInt().coerceIn(600, 3200)
                            pageH = (baseH * scaleDpi).roundToInt().coerceIn(600, 3600)
                        }
                        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                        val pdfPage = pdf.startPage(pageInfo)
                        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                        pdfPage.canvas.drawColor(Color.WHITE)
                        if (pageSize == PdfPageSize.FIT_IMAGE) {
                            pdfPage.canvas.drawBitmap(
                                enhanced,
                                null,
                                android.graphics.Rect(0, 0, pageW, pageH),
                                paint
                            )
                        } else {
                            // Fit enhanced page cleanly inside chosen paper format with crisp white margin
                            val pad = (min(pageW, pageH) * 0.025f).roundToInt()
                            val availW = (pageW - pad * 2).toFloat()
                            val availH = (pageH - pad * 2).toFloat()
                            val fitScale = min(availW / enhanced.width.toFloat(), availH / enhanced.height.toFloat())
                            val drawW = (enhanced.width * fitScale).roundToInt()
                            val drawH = (enhanced.height * fitScale).roundToInt()
                            val left = (pageW - drawW) / 2
                            val top = (pageH - drawH) / 2
                            pdfPage.canvas.drawBitmap(
                                enhanced,
                                null,
                                android.graphics.Rect(left, top, left + drawW, top + drawH),
                                paint
                            )
                        }
                        pdf.finishPage(pdfPage)
                    } finally {
                        enhanced.recycle()
                    }
                }

                FileOutputStream(outputPdfFile).use { fos ->
                    pdf.writeTo(fos)
                }
            } finally {
                pdf.close()
            }

            ExportReceipt(
                documentId = documentId,
                title = title,
                pageCount = pages.size,
                filePath = outputPdfFile.absolutePath
            )
        }
    }

    private fun openUriStream(context: Context, uri: Uri) =
        if (uri.scheme == "file" && uri.path != null) {
            File(uri.path!!).inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        }

    private fun readExifRotation(context: Context, uri: Uri): Float {
        return runCatching {
            openUriStream(context, uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }
}
