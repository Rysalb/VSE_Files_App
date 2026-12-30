package com.vse.files.converter

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.util.Matrix
import com.vse.files.domain.OutlineNodeSpec
import com.vse.files.domain.PdfOutlineRemapRules
import com.vse.files.domain.PdfPageCoordMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Normalized (0f..1f from top-left of displayed page) permanent redaction rectangle.
 */
data class PdfRedactionBox(
    val id: String = UUID.randomUUID().toString().take(8),
    val pageIndex: Int,
    val normX: Float,
    val normY: Float,
    val normW: Float,
    val normH: Float,
    val showLabel: Boolean = true,
    val label: String = "REDACTED"
)

/**
 * Normalized (0f..1f from top-left) free-coordinate cover-and-replace text box overlay.
 */
data class PdfTextOverlayBox(
    val id: String = UUID.randomUUID().toString().take(8),
    val pageIndex: Int,
    val normX: Float,
    val normY: Float,
    val normW: Float,
    val normH: Float,
    val text: String,
    val fontSizePt: Float = 12f,
    val colorHex: String = "141518",
    val coverBgHex: String = "FFFFFF", // blank/empty = transparent
    val bold: Boolean = false
)

enum class PdfFormFieldKind { TEXT, CHECKBOX, RADIO, CHOICE }

data class PdfFormFieldInfo(
    val fullyQualifiedName: String,
    val label: String,
    val kind: PdfFormFieldKind,
    val value: String,
    val options: List<String> = emptyList(),
    val isReadOnly: Boolean = false
)

data class PdfCommentItem(
    val id: String = UUID.randomUUID().toString().take(10),
    val pageIndex: Int,
    val normX: Float = 0.85f,
    val normY: Float = 0.12f,
    val author: String = "VSE User",
    val text: String,
    val timestamp: String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date()),
    val parentId: String? = null
)

data class PdfInkStroke(
    val id: String = UUID.randomUUID().toString().take(8),
    val pageIndex: Int,
    val points: List<Pair<Float, Float>>, // normalized (0..1, 0..1) from top-left
    val colorHex: String = "B93122",
    val strokeWidthPt: Float = 2.6f,
    val isHighlighter: Boolean = false
)

data class PdfOutlineEntry(
    val title: String,
    val pageIndex: Int,
    val level: Int
)

enum class PdfShapeKind { RECT, CIRCLE, LINE, ARROW, UNDERLINE, STRIKE }

data class PdfShapeItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val pageIndex: Int,
    val kind: PdfShapeKind,
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val colorHex: String = "B93122",
    val strokeWidthPt: Float = 2.4f
)

data class PdfEncryptionOptions(
    val userPassword: String,
    val ownerPassword: String = "",
    val allowPrint: Boolean = true,
    val allowCopy: Boolean = true,
    val allowModify: Boolean = true
)

/**
 * Desktop-grade PDF operations powered by Apache PDFBox-Android (100% offline):
 * - Password Encrypt / Decrypt (AES-128 standard protection)
 * - Permanent Redaction (flattens redacted pages to pixels so hidden text is destroyed)
 * - Interactive AcroForm Reading & Filling
 * - Threaded Comments (PDAnnotationText + /NM + /IRT reply links)
 * - Free-Coordinate Cover-and-Replace Vector Text Overlays
 */
object PdfAdvancedEngine {

    suspend fun isPdfEncrypted(pdfFile: File): Boolean = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return@withContext false
        try {
            PDDocument.load(pdfFile).use { it.isEncrypted }
        } catch (_: InvalidPasswordException) {
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun encryptPdf(
        inputPdf: File,
        outputPdf: File,
        options: PdfEncryptionOptions
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val userPw = options.userPassword.trim()
            val ownerPw = options.ownerPassword.trim().ifEmpty { userPw }
            require(userPw.isNotEmpty() || ownerPw.isNotEmpty()) {
                "Password cannot be empty"
            }
            outputPdf.parentFile?.mkdirs()
            PDDocument.load(inputPdf).use { doc ->
                val ap = AccessPermission().apply {
                    setCanPrint(options.allowPrint)
                    setCanExtractContent(options.allowCopy)
                    setCanExtractForAccessibility(true)
                    setCanModify(options.allowModify)
                    setCanModifyAnnotations(options.allowModify)
                    setCanFillInForm(true)
                    setCanAssembleDocument(options.allowModify)
                }
                val policy = StandardProtectionPolicy(ownerPw, userPw, ap).apply {
                    encryptionKeyLength = 128
                    permissions = ap
                    isPreferAES = true
                }
                doc.protect(policy)
                val count = doc.numberOfPages
                doc.save(outputPdf)
                count
            }
        }
    }

    suspend fun decryptPdf(
        inputPdf: File,
        outputPdf: File,
        password: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            outputPdf.parentFile?.mkdirs()
            PDDocument.load(inputPdf, password).use { doc ->
                doc.isAllSecurityToBeRemoved = true
                val count = doc.numberOfPages
                doc.save(outputPdf)
                count
            }
        }
    }

    /**
     * Permanently redacts regions by rendering affected pages to flat bitmaps, painting solid
     * opaque black rectangles directly over pixel data, and replacing those pages in the output PDF.
     * Underlying text streams, vectors, and annotations on redacted pages are completely destroyed.
     * Untouched pages remain pure vector pages.
     */
    suspend fun redactPdf(
        inputPdf: File,
        outputPdf: File,
        redactions: List<PdfRedactionBox>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(redactions.isNotEmpty()) { "Add at least one redaction box" }
            outputPdf.parentFile?.mkdirs()
            val byPage = redactions.groupBy { it.pageIndex }

            ParcelFileDescriptor.open(inputPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    PDDocument.load(inputPdf).use { srcDoc ->
                        require(!srcDoc.isEncrypted) { "Decrypt password-protected PDF before redacting" }
                        PDDocument().use { dstDoc ->
                            srcDoc.documentInformation?.let { dstDoc.documentInformation = it }
                            val total = srcDoc.numberOfPages
                            for (pIdx in 0 until total) {
                                val boxes = byPage[pIdx]
                                val srcPage = srcDoc.getPage(pIdx)
                                if (boxes.isNullOrEmpty()) {
                                    dstDoc.importPage(srcPage)
                                } else {
                                    val srcBox = srcPage.cropBox ?: srcPage.mediaBox ?: PDRectangle.A4
                                    val rotated = ((srcPage.rotation % 180) + 180) % 180 == 90
                                    val ptW = if (rotated) srcBox.height else srcBox.width
                                    val ptH = if (rotated) srcBox.width else srcBox.height

                                    val renderW = 1654 // crisp ~200 DPI A4
                                    val bmp = renderer.openPage(pIdx).use { page ->
                                        val h = (renderW.toFloat() * page.height.coerceAtLeast(1) / page.width.coerceAtLeast(1))
                                            .roundToInt().coerceAtLeast(320)
                                        Bitmap.createBitmap(renderW, h, Bitmap.Config.ARGB_8888).also {
                                            it.eraseColor(Color.WHITE)
                                            page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        }
                                    }

                                    val jpegOut = ByteArrayOutputStream()
                                    try {
                                        val canvas = Canvas(bmp)
                                        val fillPaint = Paint().apply {
                                            color = Color.BLACK
                                            style = Paint.Style.FILL
                                        }
                                        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                            color = Color.WHITE
                                            typeface = Typeface.DEFAULT_BOLD
                                            textAlign = Paint.Align.CENTER
                                        }

                                        for (b in boxes) {
                                            val left = (b.normX.coerceIn(0f, 1f) * bmp.width)
                                            val top = (b.normY.coerceIn(0f, 1f) * bmp.height)
                                            val right = ((b.normX + b.normW).coerceIn(0f, 1f) * bmp.width)
                                            val bottom = ((b.normY + b.normH).coerceIn(0f, 1f) * bmp.height)
                                            if (right > left + 2f && bottom > top + 2f) {
                                                canvas.drawRect(left, top, right, bottom, fillPaint)
                                                if (b.showLabel && b.label.isNotBlank() && (bottom - top) >= 26f && (right - left) >= 80f) {
                                                    labelPaint.textSize = min((bottom - top) * 0.42f, 24f).coerceAtLeast(10f)
                                                    val cy = (top + bottom) * 0.5f - (labelPaint.descent() + labelPaint.ascent()) * 0.5f
                                                    canvas.drawText(b.label, (left + right) * 0.5f, cy, labelPaint)
                                                }
                                            }
                                        }

                                        bmp.compress(Bitmap.CompressFormat.JPEG, 92, jpegOut)
                                    } finally {
                                        bmp.recycle()
                                    }

                                    val newPage = PDPage(PDRectangle(ptW, ptH))
                                    dstDoc.addPage(newPage)
                                    val imgObj = PDImageXObject.createFromByteArray(dstDoc, jpegOut.toByteArray(), "redacted_$pIdx.jpg")
                                    PDPageContentStream(dstDoc, newPage).use { cs ->
                                        cs.drawImage(imgObj, 0f, 0f, ptW, ptH)
                                    }
                                }
                            }
                            copyDocumentOutline(srcDoc, dstDoc)
                            dstDoc.save(outputPdf)
                            total
                        }
                    }
                }
            }
        }
    }

    /**
     * Applies free-coordinate cover-and-replace text boxes directly onto vector PDF pages.
     * Coordinates use normalized top-left origin (0..1) matching screen preview layout.
     */
    suspend fun applyTextOverlays(
        inputPdf: File,
        outputPdf: File,
        overlays: List<PdfTextOverlayBox>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(overlays.isNotEmpty()) { "Add at least one text overlay box" }
            outputPdf.parentFile?.mkdirs()
            val byPage = overlays.groupBy { it.pageIndex }

            PDDocument.load(inputPdf).use { doc ->
                for ((pIdx, items) in byPage) {
                    if (pIdx !in 0 until doc.numberOfPages) continue
                    val page = doc.getPage(pIdx)
                    val box = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                    val xform = PdfPageCoordMath.visualToPageTransform(page.rotation, box.lowerLeftX, box.lowerLeftY, box.width, box.height)
                    val pw = xform.visualWidth
                    val ph = xform.visualHeight

                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        cs.saveGraphicsState()
                        cs.transform(Matrix(xform.a, xform.b, xform.c, xform.d, xform.e, xform.f))
                        for (item in items) {
                            val rx = item.normX.coerceIn(0f, 0.98f) * pw
                            val rw = (item.normW.coerceIn(0.04f, 1f) * pw)
                            val rh = (item.normH.coerceIn(0.02f, 1f) * ph)
                            val ry = ph - (item.normY.coerceIn(0f, 0.98f) * ph) - rh

                            if (item.coverBgHex.isNotBlank()) {
                                val bg = parseHexRgbFloats(item.coverBgHex, defaultRgb = 0xFFFFFF)
                                cs.setNonStrokingColor(bg[0], bg[1], bg[2])
                                cs.addRect(rx, ry, rw, rh)
                                cs.fill()
                            }

                            val lines = sanitizeAscii(item.text).split('\n')
                            val fg = parseHexRgbFloats(item.colorHex, defaultRgb = 0x141518)
                            val font = if (item.bold) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA
                            val fSize = item.fontSizePt.coerceIn(6f, 48f)
                            val lineH = fSize * 1.25f

                            cs.setNonStrokingColor(fg[0], fg[1], fg[2])
                            var ty = ry + rh - fSize - 2f
                            for (rawLine in lines) {
                                val wrapped = wrapTextForPdf(rawLine, font, fSize, (rw - 6f).coerceAtLeast(16f))
                                for (wl in wrapped) {
                                    if (ty < ry - 2f) break
                                    cs.beginText()
                                    cs.setFont(font, fSize)
                                    cs.newLineAtOffset(rx + 3f, ty)
                                    cs.showText(wl)
                                    cs.endText()
                                    ty -= lineH
                                }
                            }
                        }
                        cs.restoreGraphicsState()
                    }
                }
                val total = doc.numberOfPages
                doc.save(outputPdf)
                total
            }
        }
    }

    /**
     * Reads interactive AcroForm fields from a PDF document.
     */
    suspend fun readAcroFormFields(pdfFile: File): List<PdfFormFieldInfo> = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return@withContext emptyList()
        runCatching {
            PDDocument.load(pdfFile).use { doc ->
                val form = doc.documentCatalog?.acroForm ?: return@use emptyList()
                val out = ArrayList<PdfFormFieldInfo>()
                for (field in form.fieldTree) {
                    val fqn = field.fullyQualifiedName ?: continue
                    val label = field.alternateFieldName?.takeIf { it.isNotBlank() } ?: fqn.substringAfterLast('.')
                    when (field) {
                        is PDTextField -> out.add(
                            PdfFormFieldInfo(
                                fullyQualifiedName = fqn,
                                label = label,
                                kind = PdfFormFieldKind.TEXT,
                                value = field.value.orEmpty(),
                                isReadOnly = field.isReadOnly
                            )
                        )
                        is PDCheckBox -> out.add(
                            PdfFormFieldInfo(
                                fullyQualifiedName = fqn,
                                label = label,
                                kind = PdfFormFieldKind.CHECKBOX,
                                value = if (field.isChecked) "true" else "false",
                                isReadOnly = field.isReadOnly
                            )
                        )
                        is PDRadioButton -> out.add(
                            PdfFormFieldInfo(
                                fullyQualifiedName = fqn,
                                label = label,
                                kind = PdfFormFieldKind.RADIO,
                                value = field.value.orEmpty(),
                                options = field.onValues?.toList().orEmpty(),
                                isReadOnly = field.isReadOnly
                            )
                        )
                        is PDChoice -> out.add(
                            PdfFormFieldInfo(
                                fullyQualifiedName = fqn,
                                label = label,
                                kind = PdfFormFieldKind.CHOICE,
                                value = field.value?.firstOrNull().orEmpty(),
                                options = field.options.orEmpty(),
                                isReadOnly = field.isReadOnly
                            )
                        )
                    }
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Fills interactive AcroForm fields and saves back to a PDF.
     */
    suspend fun fillAcroForm(
        inputPdf: File,
        outputPdf: File,
        values: Map<String, String>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            outputPdf.parentFile?.mkdirs()
            PDDocument.load(inputPdf).use { doc ->
                val form = doc.documentCatalog?.acroForm ?: error("PDF has no interactive AcroForm fields")
                form.needAppearances = true
                val failedFields = ArrayList<String>()
                for ((name, rawVal) in values) {
                    val field = form.getField(name) ?: continue
                    if (field.isReadOnly) continue
                    runCatching {
                        when (field) {
                            is PDTextField -> field.setValue(rawVal)
                            is PDCheckBox -> if (rawVal.equals("true", true)) field.check() else field.unCheck()
                            is PDRadioButton -> if (rawVal.isNotBlank()) field.setValue(rawVal)
                            is PDChoice -> if (rawVal.isNotBlank()) field.setValue(rawVal)
                        }
                    }.onFailure { failedFields.add(name) }
                }
                require(failedFields.isEmpty()) {
                    "Could not update form field(s): ${failedFields.joinToString(", ")}"
                }
                val total = doc.numberOfPages
                doc.save(outputPdf)
                total
            }
        }
    }

    /**
     * Reads threaded PDF text annotations (including /IRT parent reply links).
     */
    suspend fun readComments(pdfFile: File): List<PdfCommentItem> = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return@withContext emptyList()
        runCatching {
            PDDocument.load(pdfFile).use { doc ->
                val out = ArrayList<PdfCommentItem>()
                for (pIdx in 0 until doc.numberOfPages) {
                    val page = doc.getPage(pIdx)
                    val box = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                    val pw = box.width.coerceAtLeast(1f)
                    val ph = box.height.coerceAtLeast(1f)
                    val annots = page.annotations ?: continue
                    for (annot in annots) {
                        if (annot !is PDAnnotationText) continue
                        val txt = annot.contents.orEmpty().trim()
                        if (txt.isEmpty()) continue
                        val rect = annot.rectangle
                        val nx = if (rect != null) ((rect.lowerLeftX - box.lowerLeftX) / pw).coerceIn(0f, 1f) else 0.85f
                        val ny = if (rect != null) (1f - (rect.upperRightY - box.lowerLeftY) / ph).coerceIn(0f, 1f) else 0.12f
                        val nm = annot.annotationName?.takeIf { it.isNotBlank() } ?: "c_${pIdx}_${out.size}"
                        val irt = annot.cosObject.getDictionaryObject(COSName.getPDFName("IRT"))
                        val parentNm = when (irt) {
                            is COSDictionary -> irt.getString(COSName.NM)
                            is COSString -> irt.string
                            else -> null
                        }
                        val author = annot.titlePopup?.takeIf { it.isNotBlank() } ?: "VSE User"
                        val ts = annot.cosObject.getString(COSName.M)?.removePrefix("D:")?.take(12).orEmpty()
                        out.add(
                            PdfCommentItem(
                                id = nm,
                                pageIndex = pIdx,
                                normX = nx,
                                normY = ny,
                                author = author,
                                text = txt,
                                timestamp = ts.ifBlank { "note" },
                                parentId = parentNm
                            )
                        )
                    }
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Replaces VSE/text sticky-note annotations with the provided threaded comment list using
     * standard PDF /NM + /IRT reply references (compatible with desktop PDF readers).
     */
    suspend fun saveComments(
        inputPdf: File,
        outputPdf: File,
        comments: List<PdfCommentItem>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            outputPdf.parentFile?.mkdirs()
            PDDocument.load(inputPdf).use { doc ->
                val byPage = comments.groupBy { it.pageIndex }
                for (pIdx in 0 until doc.numberOfPages) {
                    val page = doc.getPage(pIdx)
                    val box = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                    val pw = box.width.coerceAtLeast(1f)
                    val ph = box.height.coerceAtLeast(1f)

                    // Preserve non-text annotations (links, widgets, stamps)
                    val kept = page.annotations.filterNot { it is PDAnnotationText }.toMutableList()
                    val createdById = LinkedHashMap<String, PDAnnotationText>()

                    val pageComments = byPage[pIdx].orEmpty()
                    for (c in pageComments) {
                        val ann = PDAnnotationText().apply {
                            annotationName = c.id
                            contents = c.text
                            titlePopup = c.author
                            setOpen(false)
                            name = PDAnnotationText.NAME_COMMENT
                            val px = box.lowerLeftX + c.normX.coerceIn(0.02f, 0.94f) * pw
                            val py = box.lowerLeftY + (1f - c.normY.coerceIn(0.02f, 0.94f)) * ph
                            rectangle = PDRectangle(px, py - 20f, 20f, 20f)
                            val pdfDate = if (c.timestamp.startsWith("D:")) c.timestamp else {
                                "D:" + SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.ROOT).format(Date())
                            }
                            cosObject.setString(COSName.M, pdfDate)
                        }
                        createdById[c.id] = ann
                        kept.add(ann)
                    }
                    // Wire /IRT parent dictionary pointers for threaded replies
                    for (c in pageComments) {
                        val pid = c.parentId ?: continue
                        val child = createdById[c.id] ?: continue
                        val parent = createdById[pid] ?: continue
                        child.cosObject.setItem(COSName.getPDFName("IRT"), parent.cosObject)
                        child.cosObject.setName(COSName.getPDFName("RT"), "R")
                    }
                    page.annotations = kept
                }
                val total = doc.numberOfPages
                doc.save(outputPdf)
                total
            }
        }
    }

    private fun wrapTextForPdf(line: String, font: PDType1Font, fontSize: Float, maxWidth: Float): List<String> {
        if (line.isEmpty()) return listOf("")
        val words = line.split(' ')
        val out = ArrayList<String>()
        val cur = StringBuilder()
        for (w in words) {
            val candidate = if (cur.isEmpty()) w else "$cur $w"
            val widthPt = runCatching { font.getStringWidth(candidate) / 1000f * fontSize }.getOrDefault(candidate.length * fontSize * 0.55f)
            if (widthPt <= maxWidth || cur.isEmpty()) {
                cur.clear()
                cur.append(candidate)
            } else {
                out.add(cur.toString())
                cur.clear()
                cur.append(w)
            }
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    private fun sanitizeAscii(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when {
                ch == '\n' -> sb.append('\n')
                ch.code in 32..126 -> sb.append(ch)
                ch in '\u00C0'..'\u00FF' -> sb.append(ch)
                ch == '\u2013' || ch == '\u2014' -> sb.append('-')
                ch == '\u2022' -> sb.append('*')
                ch == '\u2018' || ch == '\u2019' -> sb.append('\'')
                ch == '\u201C' || ch == '\u201D' -> sb.append('"')
            }
        }
        return sb.toString()
    }

    private fun parseHexRgbFloats(hex: String, defaultRgb: Int): FloatArray {
        val clean = hex.trim().removePrefix("#").take(6)
        val c = clean.toIntOrNull(16) ?: defaultRgb
        return floatArrayOf(
            ((c shr 16) and 0xFF) / 255f,
            ((c shr 8) and 0xFF) / 255f,
            (c and 0xFF) / 255f
        )
    }

    /**
     * Draws freehand vector pen ink and translucent highlighter strokes directly into PDF pages.
     * Coordinates are normalized (0..1) from top-left of the displayed page.
     */
    suspend fun applyInkAnnotations(
        inputPdf: File,
        outputPdf: File,
        strokes: List<PdfInkStroke>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(strokes.isNotEmpty()) { "Draw at least one stroke first" }
            outputPdf.parentFile?.mkdirs()
            val byPage = strokes.groupBy { it.pageIndex }

            PDDocument.load(inputPdf).use { doc ->
                for ((pIdx, pageStrokes) in byPage) {
                    if (pIdx !in 0 until doc.numberOfPages) continue
                    val page = doc.getPage(pIdx)
                    val box = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                    val xform = PdfPageCoordMath.visualToPageTransform(page.rotation, box.lowerLeftX, box.lowerLeftY, box.width, box.height)
                    val pw = xform.visualWidth
                    val ph = xform.visualHeight

                    for (stroke in pageStrokes) {
                        if (stroke.points.size < 2) continue
                        val rgb = parseHexRgbFloats(stroke.colorHex, defaultRgb = 0xFACC15)
                        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                            cs.saveGraphicsState()
                            cs.transform(Matrix(xform.a, xform.b, xform.c, xform.d, xform.e, xform.f))
                            if (stroke.isHighlighter) {
                                val gs = PDExtendedGraphicsState().apply {
                                    strokingAlphaConstant = 0.36f
                                }
                                cs.setGraphicsStateParameters(gs)
                            }
                            cs.setStrokingColor(rgb[0], rgb[1], rgb[2])
                            cs.setLineWidth(stroke.strokeWidthPt.coerceIn(1f, 32f))
                            cs.setLineCapStyle(1) // round cap
                            cs.setLineJoinStyle(1) // round join
                            val first = stroke.points.first()
                            cs.moveTo(
                                first.first.coerceIn(0f, 1f) * pw,
                                (1f - first.second.coerceIn(0f, 1f)) * ph
                            )
                            for (i in 1 until stroke.points.size) {
                                val pt = stroke.points[i]
                                cs.lineTo(
                                    pt.first.coerceIn(0f, 1f) * pw,
                                    (1f - pt.second.coerceIn(0f, 1f)) * ph
                                )
                            }
                            cs.stroke()
                            cs.restoreGraphicsState()
                        }
                    }
                }
                val total = doc.numberOfPages
                doc.save(outputPdf)
                total
            }
        }
    }

    /**
     * Extracts and remaps document outline (Table of Contents) bookmarks from srcDoc onto dstDoc
     * so TOC links survive page replacement during permanent redaction.
     */
    internal fun copyDocumentOutline(srcDoc: PDDocument, dstDoc: PDDocument): Int {
        val srcRoot = srcDoc.documentCatalog?.documentOutline ?: return 0
        val visited = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<PDOutlineNode, Boolean>())

        fun readSpecs(node: PDOutlineNode, depth: Int): List<OutlineNodeSpec> {
            if (depth > PdfOutlineRemapRules.DEFAULT_MAX_DEPTH) return emptyList()
            val out = ArrayList<OutlineNodeSpec>()
            var child = node.firstChild
            var safety = 0
            while (child != null && safety++ < PdfOutlineRemapRules.DEFAULT_MAX_NODES && visited.add(child)) {
                val pageIdx = runCatching {
                    val p = child.findDestinationPage(srcDoc)
                    if (p != null) srcDoc.pages.indexOf(p) else -1
                }.getOrDefault(-1)
                val children = readSpecs(child, depth + 1)
                if (pageIdx >= 0) {
                    out.add(
                        OutlineNodeSpec(
                            title = child.title.orEmpty(),
                            pageIndex = pageIdx,
                            isOpen = runCatching { child.isNodeOpen }.getOrDefault(true),
                            children = children
                        )
                    )
                }
                child = child.nextSibling
            }
            return out
        }

        val cleaned = PdfOutlineRemapRules.sanitizeOutlineTree(
            readSpecs(srcRoot, 1),
            totalPages = dstDoc.numberOfPages
        )
        if (cleaned.isEmpty()) return 0

        val dstOutline = PDDocumentOutline()
        fun attach(parent: PDOutlineNode, list: List<OutlineNodeSpec>) {
            for (spec in list) {
                val item = PDOutlineItem().apply {
                    title = spec.title
                    destination = PDPageFitDestination().apply { page = dstDoc.getPage(spec.pageIndex) }
                }
                parent.addLast(item)
                if (spec.children.isNotEmpty()) {
                    attach(item, spec.children)
                    if (spec.isOpen) item.openNode() else item.closeNode()
                }
            }
        }
        attach(dstOutline, cleaned)
        dstDoc.documentCatalog.documentOutline = dstOutline
        return PdfOutlineRemapRules.countNodes(cleaned)
    }

    /**
     * Reads embedded PDF bookmarks / Table of Contents (PDDocumentOutline).
     */
    suspend fun readPdfOutline(pdfFile: File): List<PdfOutlineEntry> = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return@withContext emptyList()
        runCatching {
            PDDocument.load(pdfFile).use { doc ->
                val root = doc.documentCatalog?.documentOutline ?: return@use emptyList()
                val out = ArrayList<PdfOutlineEntry>()
                fun walk(node: com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode, level: Int) {
                    var child = node.firstChild
                    while (child != null && out.size < 200) {
                        val title = child.title.orEmpty().trim()
                        val pageIdx = runCatching {
                            val page = child.findDestinationPage(doc)
                            if (page != null) doc.pages.indexOf(page) else -1
                        }.getOrDefault(-1)
                        if (title.isNotEmpty() && pageIdx >= 0) {
                            out.add(PdfOutlineEntry(title, pageIdx, level))
                        }
                        if (level < 4) walk(child, level + 1)
                        child = child.nextSibling
                    }
                }
                walk(root, 0)
                out
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Applies vector shapes (Rect, Circle, Line, Arrow, Underline, Strikethrough) onto PDF pages.
     */
    suspend fun applyShapes(
        inputPdf: File,
        outputPdf: File,
        shapes: List<PdfShapeItem>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(shapes.isNotEmpty()) { "Add at least one shape first" }
            outputPdf.parentFile?.mkdirs()
            val byPage = shapes.groupBy { it.pageIndex }
            PDDocument.load(inputPdf).use { doc ->
                for ((pIdx, list) in byPage) {
                    if (pIdx !in 0 until doc.numberOfPages) continue
                    val page = doc.getPage(pIdx)
                    val box = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                    val xform = PdfPageCoordMath.visualToPageTransform(page.rotation, box.lowerLeftX, box.lowerLeftY, box.width, box.height)
                    val pw = xform.visualWidth; val ph = xform.visualHeight
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        cs.saveGraphicsState()
                        cs.transform(Matrix(xform.a, xform.b, xform.c, xform.d, xform.e, xform.f))
                        for (sh in list) {
                            val rgb = parseHexRgbFloats(sh.colorHex, defaultRgb = 0xB93122)
                            cs.setStrokingColor(rgb[0], rgb[1], rgb[2])
                            cs.setLineWidth(sh.strokeWidthPt.coerceIn(1f, 12f))
                            cs.setLineCapStyle(1); cs.setLineJoinStyle(1)
                            val px1 = sh.x1.coerceIn(0f, 1f) * pw
                            val py1 = (1f - sh.y1.coerceIn(0f, 1f)) * ph
                            val px2 = sh.x2.coerceIn(0f, 1f) * pw
                            val py2 = (1f - sh.y2.coerceIn(0f, 1f)) * ph
                            when (sh.kind) {
                                PdfShapeKind.RECT -> {
                                    cs.addRect(min(px1, px2), min(py1, py2), kotlin.math.abs(px2 - px1), kotlin.math.abs(py2 - py1))
                                    cs.stroke()
                                }
                                PdfShapeKind.CIRCLE -> {
                                    val cx = (px1 + px2) * 0.5f; val cy = (py1 + py2) * 0.5f
                                    val rx = kotlin.math.abs(px2 - px1) * 0.5f; val ry = kotlin.math.abs(py2 - py1) * 0.5f
                                    val k = 0.5522848f
                                    cs.moveTo(cx + rx, cy)
                                    cs.curveTo(cx + rx, cy + ry * k, cx + rx * k, cy + ry, cx, cy + ry)
                                    cs.curveTo(cx - rx * k, cy + ry, cx - rx, cy + ry * k, cx - rx, cy)
                                    cs.curveTo(cx - rx, cy - ry * k, cx - rx * k, cy - ry, cx, cy - ry)
                                    cs.curveTo(cx + rx * k, cy - ry, cx + rx, cy - ry * k, cx + rx, cy)
                                    cs.stroke()
                                }
                                PdfShapeKind.LINE, PdfShapeKind.UNDERLINE, PdfShapeKind.STRIKE -> {
                                    val yLine = if (sh.kind == PdfShapeKind.UNDERLINE || sh.kind == PdfShapeKind.STRIKE) py1 else py2
                                    cs.moveTo(px1, py1); cs.lineTo(px2, yLine); cs.stroke()
                                }
                                PdfShapeKind.ARROW -> {
                                    cs.moveTo(px1, py1); cs.lineTo(px2, py2); cs.stroke()
                                    val angle = kotlin.math.atan2((py2 - py1).toDouble(), (px2 - px1).toDouble())
                                    val head = 12.0
                                    val a1 = angle + Math.toRadians(150.0)
                                    val a2 = angle - Math.toRadians(150.0)
                                    cs.moveTo(px2, py2)
                                    cs.lineTo((px2 + head * kotlin.math.cos(a1)).toFloat(), (py2 + head * kotlin.math.sin(a1)).toFloat())
                                    cs.moveTo(px2, py2)
                                    cs.lineTo((px2 + head * kotlin.math.cos(a2)).toFloat(), (py2 + head * kotlin.math.sin(a2)).toFloat())
                                    cs.stroke()
                                }
                            }
                        }
                        cs.restoreGraphicsState()
                    }
                }
                val total = doc.numberOfPages
                doc.save(outputPdf)
                total
            }
        }
    }

    /**
     * Embeds an image onto a PDF page at normalized (0..1) top-left coordinates.
     */
    suspend fun applyImageOverlay(
        inputPdf: File,
        outputPdf: File,
        pageIndex: Int,
        imageBytes: ByteArray,
        normX: Float = 0.25f,
        normY: Float = 0.35f,
        normW: Float = 0.45f
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(imageBytes.isNotEmpty()) { "Image data is empty" }
            outputPdf.parentFile?.mkdirs()
            PDDocument.load(inputPdf).use { doc ->
                val pIdx = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
                val page = doc.getPage(pIdx)
                val box = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                val xform = PdfPageCoordMath.visualToPageTransform(page.rotation, box.lowerLeftX, box.lowerLeftY, box.width, box.height)
                val pw = xform.visualWidth
                val ph = xform.visualHeight
                val imgObj = PDImageXObject.createFromByteArray(doc, imageBytes, "img_overlay.png")
                val drawW = (pw * normW.coerceIn(0.1f, 0.92f))
                val aspect = imgObj.height.coerceAtLeast(1).toFloat() / imgObj.width.coerceAtLeast(1).toFloat()
                val drawH = (drawW * aspect).coerceAtMost(ph * 0.8f)
                val px = normX.coerceIn(0f, 0.9f) * pw
                val py = (ph - (normY.coerceIn(0f, 0.9f) * ph) - drawH).coerceAtLeast(0f)
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.saveGraphicsState()
                    cs.transform(Matrix(xform.a, xform.b, xform.c, xform.d, xform.e, xform.f))
                    cs.drawImage(imgObj, px, py, drawW, drawH)
                    cs.restoreGraphicsState()
                }
                val total = doc.numberOfPages
                doc.save(outputPdf)
                total
            }
        }
    }

    /**
     * Lossless vector PDF margin crop via CropBox adjustment.
     */
    suspend fun cropPdfMargins(
        inputPdf: File,
        outputPdf: File,
        leftFrac: Float,
        topFrac: Float,
        rightFrac: Float,
        bottomFrac: Float,
        singlePageIndex: Int? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            // Validates bounds up-front regardless of rotation
            PdfPageCoordMath.mapVisualCropFractionsToPage(leftFrac, topFrac, rightFrac, bottomFrac, 0)
            outputPdf.parentFile?.mkdirs()
            PDDocument.load(inputPdf).use { doc ->
                for (i in 0 until doc.numberOfPages) {
                    if (singlePageIndex != null && i != singlePageIndex) continue
                    val page = doc.getPage(i)
                    val m = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                    val fr = PdfPageCoordMath.mapVisualCropFractionsToPage(leftFrac, topFrac, rightFrac, bottomFrac, page.rotation)
                    val newLlx = m.lowerLeftX + m.width * fr.left
                    val newLly = m.lowerLeftY + m.height * fr.bottom
                    val newUrx = m.upperRightX - m.width * fr.right
                    val newUry = m.upperRightY - m.height * fr.top
                    if (newUrx > newLlx + 40f && newUry > newLly + 40f) {
                        page.cropBox = PDRectangle(newLlx, newLly, newUrx - newLlx, newUry - newLly)
                    }
                }
                val total = doc.numberOfPages
                doc.save(outputPdf)
                total
            }
        }
    }

    /**
     * Creates a blank PDF document from scratch with custom page count, size (A4/Letter/Legal), and orientation.
     */
    suspend fun createBlankPdf(
        outputPdf: File,
        pageCount: Int = 1,
        paperSize: String = "A4",
        landscape: Boolean = false
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val count = pageCount.coerceIn(1, 50)
            outputPdf.parentFile?.mkdirs()
            val base = when (paperSize.uppercase(Locale.ROOT)) {
                "LETTER" -> PDRectangle.LETTER
                "LEGAL" -> PDRectangle.LEGAL
                else -> PDRectangle.A4
            }
            val rect = if (landscape) PDRectangle(base.height, base.width) else base
            PDDocument().use { doc ->
                repeat(count) { doc.addPage(PDPage(rect)) }
                doc.save(outputPdf)
            }
            count
        }
    }

    /**
     * Convenience helper for rendering a single PDF page to a Bitmap for overlay/redaction editors.
     */
    fun renderPagePreview(pdfFile: File, pageIndex: Int, widthPx: Int = 960): Bitmap? {
        return runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val w = max(320, widthPx)
                        val h = (w.toFloat() * page.height.coerceAtLeast(1) / page.width.coerceAtLeast(1))
                            .roundToInt().coerceAtLeast(320)
                        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                            it.eraseColor(Color.WHITE)
                            page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }
            }
        }.getOrNull()
    }
}
