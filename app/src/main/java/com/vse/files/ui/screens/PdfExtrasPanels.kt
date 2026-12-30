package com.vse.files.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vse.files.converter.PdfAdvancedEngine
import com.vse.files.converter.PdfShapeItem
import com.vse.files.converter.PdfShapeKind
import com.vse.files.converter.PdfTextOverlayBox
import com.vse.files.ui.theme.LocalVsePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val SHAPE_COLORS = listOf(
    "B93122" to Color(0xFFB93122),
    "141518" to Color(0xFF141518),
    "1D4ED8" to Color(0xFF1D4ED8),
    "15803D" to Color(0xFF15803D),
    "D97706" to Color(0xFFD97706)
)

@Composable
fun PdfCropPanel(
    pdfFilePath: String,
    pageCount: Int,
    isId: Boolean,
    onApplyCrop: (left: Float, top: Float, right: Float, bottom: Float, singlePageIdx: Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVsePalette.current
    var pageIdx by remember { mutableIntStateOf(0) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var left by remember { mutableFloatStateOf(0.05f) }
    var top by remember { mutableFloatStateOf(0.05f) }
    var right by remember { mutableFloatStateOf(0.05f) }
    var bottom by remember { mutableFloatStateOf(0.05f) }
    var applyAll by remember { mutableStateOf(true) }

    LaunchedEffect(pdfFilePath, pageIdx) {
        loading = true
        previewBmp = withContext(Dispatchers.IO) {
            PdfAdvancedEngine.renderPagePreview(File(pdfFilePath), pageIdx, 960)
        }
        loading = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { if (pageIdx > 0) pageIdx-- }, enabled = pageIdx > 0, shape = RoundedCornerShape(8.dp), modifier = Modifier.height(34.dp)) { Text("‹") }
                Text(if (isId) "Hal ${pageIdx + 1}/$pageCount" else "Pg ${pageIdx + 1}/$pageCount", style = MaterialTheme.typography.labelLarge, color = palette.ink)
                OutlinedButton(onClick = { if (pageIdx < pageCount - 1) pageIdx++ }, enabled = pageIdx < pageCount - 1, shape = RoundedCornerShape(8.dp), modifier = Modifier.height(34.dp)) { Text("›") }
            }
            OutlinedButton(
                onClick = { left = 0f; top = 0f; right = 0f; bottom = 0f },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(34.dp)
            ) { Text(if (isId) "Reset" else "Reset", fontSize = 12.sp) }
        }

        val ratio = previewBmp?.let { it.width.toFloat() / it.height.coerceAtLeast(1).toFloat() } ?: 0.71f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio.coerceIn(0.55f, 1.8f))
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .background(Color.White)
        ) {
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = palette.accent, modifier = Modifier.size(28.dp))
                }
            } else previewBmp?.let { bmp ->
                Image(bitmap = bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val shade = Color.Black.copy(alpha = 0.46f)
                val lx = left * size.width
                val ty = top * size.height
                val rx = size.width * (1f - right)
                val by = size.height * (1f - bottom)
                drawRect(shade, Offset.Zero, Size(size.width, ty))
                drawRect(shade, Offset(0f, by), Size(size.width, size.height - by))
                drawRect(shade, Offset(0f, ty), Size(lx, (by - ty).coerceAtLeast(0f)))
                drawRect(shade, Offset(rx, ty), Size((size.width - rx).coerceAtLeast(0f), (by - ty).coerceAtLeast(0f)))
                drawRect(palette.accent, Offset(lx, ty), Size((rx - lx).coerceAtLeast(0f), (by - ty).coerceAtLeast(0f)), style = Stroke(width = 3f))
            }
        }

        CropSliderRow(if (isId) "Kiri" else "Left", left) { left = it }
        CropSliderRow(if (isId) "Atas" else "Top", top) { top = it }
        CropSliderRow(if (isId) "Kanan" else "Right", right) { right = it }
        CropSliderRow(if (isId) "Bawah" else "Bottom", bottom) { bottom = it }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = applyAll, onCheckedChange = { applyAll = it })
            Text(
                if (isId) "Terapkan ke semua halaman ($pageCount hal)" else "Apply to all pages ($pageCount pages)",
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink
            )
        }

        Button(
            onClick = { onApplyCrop(left, top, right, bottom, if (applyAll) null else pageIdx) },
            enabled = (left + right + top + bottom) > 0.01f && (left + right < 0.85f) && (top + bottom < 0.85f),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text(if (isId) "Potong Margin PDF (Lossless)" else "Crop PDF Margins (Lossless)", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CropSliderRow(label: String, value: Float, onChange: (Float) -> Unit) {
    val p = LocalVsePalette.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = p.ink, modifier = Modifier.width(48.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..0.38f,
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent),
            modifier = Modifier.weight(1f)
        )
        Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = p.mute, modifier = Modifier.width(36.dp))
    }
}

@Composable
fun PdfShapesAndMediaPanel(
    pdfFilePath: String,
    pageCount: Int,
    isId: Boolean,
    onApplyShapes: (List<PdfShapeItem>) -> Unit,
    onInsertDate: (PdfTextOverlayBox) -> Unit,
    onInsertImage: (pageIndex: Int, bytes: ByteArray) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVsePalette.current
    val ctx = LocalContext.current
    var pageIdx by remember { mutableIntStateOf(0) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var selectedKind by remember { mutableStateOf(PdfShapeKind.RECT) }
    var colorHex by remember { mutableStateOf("B93122") }
    val shapes = remember { mutableStateListOf<PdfShapeItem>() }
    var dragStart by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var dragCur by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    val imageScope = androidx.compose.runtime.rememberCoroutineScope()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            imageScope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching {
                        ctx.contentResolver.openInputStream(uri)?.use { ins ->
                            val baos = java.io.ByteArrayOutputStream()
                            com.vse.files.parser.UniversalFileLoader.copyStreamBounded(ins, baos, maxBytes = 16L * 1024L * 1024L)
                            baos.toByteArray()
                        }
                    }.getOrNull()
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    onInsertImage(pageIdx, bytes)
                }
            }
        }
    }

    LaunchedEffect(pdfFilePath, pageIdx) {
        loading = true
        previewBmp = withContext(Dispatchers.IO) {
            PdfAdvancedEngine.renderPagePreview(File(pdfFilePath), pageIdx, 960)
        }
        loading = false
    }

    val pageShapes = shapes.filter { it.pageIndex == pageIdx }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { if (pageIdx > 0) pageIdx-- }, enabled = pageIdx > 0, shape = RoundedCornerShape(8.dp), modifier = Modifier.height(34.dp)) { Text("‹") }
                Text(if (isId) "Hal ${pageIdx + 1}/$pageCount" else "Pg ${pageIdx + 1}/$pageCount", style = MaterialTheme.typography.labelLarge, color = palette.ink)
                OutlinedButton(onClick = { if (pageIdx < pageCount - 1) pageIdx++ }, enabled = pageIdx < pageCount - 1, shape = RoundedCornerShape(8.dp), modifier = Modifier.height(34.dp)) { Text("›") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        val today = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(Date())
                        onInsertDate(
                            PdfTextOverlayBox(
                                pageIndex = pageIdx,
                                normX = 0.62f,
                                normY = 0.88f,
                                normW = 0.28f,
                                normH = 0.045f,
                                text = today,
                                fontSizePt = 11f,
                                colorHex = colorHex,
                                coverBgHex = "",
                                bold = true
                            )
                        )
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp)
                ) { Text(if (isId) "+ Tanggal" else "+ Date", fontSize = 11.sp) }
                OutlinedButton(
                    onClick = { imagePicker.launch("image/*") },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp)
                ) { Text(if (isId) "+ Gambar" else "+ Image", fontSize = 11.sp) }
            }
        }

        // Shape picker chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                PdfShapeKind.RECT to (if (isId) "Kotak" else "Rect"),
                PdfShapeKind.CIRCLE to (if (isId) "Lingkar" else "Circle"),
                PdfShapeKind.LINE to (if (isId) "Garis" else "Line"),
                PdfShapeKind.ARROW to (if (isId) "Panah" else "Arrow"),
                PdfShapeKind.UNDERLINE to (if (isId) "Garis Bwh" else "Underline"),
                PdfShapeKind.STRIKE to (if (isId) "Coret" else "Strike")
            ).forEach { (kind, lbl) ->
                val active = selectedKind == kind
                Surface(
                    color = if (active) palette.ink else palette.panel,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (active) palette.ink else palette.border),
                    modifier = Modifier.height(32.dp).clip(RoundedCornerShape(8.dp)).clickable { selectedKind = kind }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(lbl, fontSize = 11.sp, color = if (active) palette.bg else palette.ink)
                    }
                }
            }
        }

        // Color row + undo
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SHAPE_COLORS.forEach { (hex, c) ->
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (colorHex == hex) 2.5.dp else 1.dp, if (colorHex == hex) palette.accent else palette.border, CircleShape)
                        .clickable { colorHex = hex }
                )
            }
            Spacer(Modifier.width(4.dp))
            OutlinedButton(
                onClick = {
                    val idx = shapes.indexOfLast { it.pageIndex == pageIdx }
                    if (idx >= 0) shapes.removeAt(idx)
                },
                enabled = pageShapes.isNotEmpty(),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(30.dp)
            ) { Text("↶", fontSize = 13.sp) }
            OutlinedButton(
                onClick = { shapes.removeAll { it.pageIndex == pageIdx } },
                enabled = pageShapes.isNotEmpty(),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(30.dp)
            ) { Text(if (isId) "Bersih" else "Clear", fontSize = 11.sp) }
        }

        // Interactive preview canvas for dragging shapes
        val ratio = previewBmp?.let { it.width.toFloat() / it.height.coerceAtLeast(1).toFloat() } ?: 0.71f
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio.coerceIn(0.55f, 1.8f))
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .background(Color.White)
        ) {
            val density = LocalDensity.current
            val cwPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val chPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = palette.accent, modifier = Modifier.size(28.dp))
                }
            } else previewBmp?.let { bmp ->
                Image(bitmap = bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
            }

            Canvas(
                modifier = Modifier.fillMaxSize().pointerInput(pageIdx, selectedKind, colorHex, cwPx, chPx) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            val pt = (pos.x / cwPx).coerceIn(0f, 1f) to (pos.y / chPx).coerceIn(0f, 1f)
                            dragStart = pt; dragCur = pt
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pos = change.position
                            dragCur = (pos.x / cwPx).coerceIn(0f, 1f) to (pos.y / chPx).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val s = dragStart; val e = dragCur
                            if (s != null && e != null) {
                                shapes.add(PdfShapeItem(pageIndex = pageIdx, kind = selectedKind, x1 = s.first, y1 = s.second, x2 = e.first, y2 = e.second, colorHex = colorHex))
                            }
                            dragStart = null; dragCur = null
                        },
                        onDragCancel = { dragStart = null; dragCur = null }
                    )
                }
            ) {
                fun drawPreviewShape(kind: PdfShapeKind, x1n: Float, y1n: Float, x2n: Float, y2n: Float, hex: String) {
                    val c = runCatching { Color(android.graphics.Color.parseColor("#$hex")) }.getOrDefault(Color.Red)
                    val x1 = x1n * size.width; val y1 = y1n * size.height
                    val x2 = x2n * size.width; val y2 = y2n * size.height
                    val stroke = Stroke(width = 4f)
                    when (kind) {
                        PdfShapeKind.RECT -> drawRect(c, Offset(min(x1, x2), min(y1, y2)), Size(kotlin.math.abs(x2 - x1), kotlin.math.abs(y2 - y1)), style = stroke)
                        PdfShapeKind.CIRCLE -> drawOval(c, Offset(min(x1, x2), min(y1, y2)), Size(kotlin.math.abs(x2 - x1), kotlin.math.abs(y2 - y1)), style = stroke)
                        PdfShapeKind.LINE, PdfShapeKind.UNDERLINE, PdfShapeKind.STRIKE -> {
                            val yy = if (kind == PdfShapeKind.UNDERLINE || kind == PdfShapeKind.STRIKE) y1 else y2
                            drawLine(c, Offset(x1, y1), Offset(x2, yy), strokeWidth = 4f)
                        }
                        PdfShapeKind.ARROW -> {
                            drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = 4f)
                            val ang = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                            val head = 22.0
                            drawLine(c, Offset(x2, y2), Offset((x2 + head * cos(ang + Math.toRadians(150.0))).toFloat(), (y2 + head * sin(ang + Math.toRadians(150.0))).toFloat()), strokeWidth = 4f)
                            drawLine(c, Offset(x2, y2), Offset((x2 + head * cos(ang - Math.toRadians(150.0))).toFloat(), (y2 + head * sin(ang - Math.toRadians(150.0))).toFloat()), strokeWidth = 4f)
                        }
                    }
                }
                pageShapes.forEach { sh -> drawPreviewShape(sh.kind, sh.x1, sh.y1, sh.x2, sh.y2, sh.colorHex) }
                val s = dragStart; val e = dragCur
                if (s != null && e != null) drawPreviewShape(selectedKind, s.first, s.second, e.first, e.second, colorHex)
            }
        }

        HorizontalDivider(color = palette.border.copy(alpha = 0.4f))
        Button(
            onClick = { onApplyShapes(shapes.toList()) },
            enabled = shapes.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text(if (isId) "Simpan Bentuk ke PDF (${shapes.size})" else "Save Shapes to PDF (${shapes.size})", fontWeight = FontWeight.SemiBold)
        }
    }
}
