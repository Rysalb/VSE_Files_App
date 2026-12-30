package com.vse.files.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vse.files.converter.PdfAdvancedEngine
import com.vse.files.converter.PdfInkStroke
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.theme.LocalVsePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val HIGHLIGHT_SWATCHES = listOf(
    "FACC15" to Color(0xFFFACC15),
    "4ADE80" to Color(0xFF4ADE80),
    "F472B6" to Color(0xFFF472B6),
    "38BDF8" to Color(0xFF38BDF8)
)

private val PEN_SWATCHES = listOf(
    "B93122" to Color(0xFFB93122),
    "141518" to Color(0xFF141518),
    "1D4ED8" to Color(0xFF1D4ED8),
    "15803D" to Color(0xFF15803D)
)

@Composable
fun PdfDrawPanel(
    pdfFilePath: String,
    pageCount: Int,
    isId: Boolean,
    onApplyStrokes: (List<PdfInkStroke>) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVsePalette.current
    var pageIdx by remember { mutableIntStateOf(0) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var isHighlighter by remember { mutableStateOf(true) }
    var colorHex by remember { mutableStateOf("FACC15") }
    var penWidthPt by remember { mutableFloatStateOf(2.8f) }
    var hlWidthPt by remember { mutableFloatStateOf(14f) }

    val strokes = remember { mutableStateListOf<PdfInkStroke>() }
    val activePts = remember { mutableStateListOf<Pair<Float, Float>>() }

    LaunchedEffect(pdfFilePath, pageIdx) {
        loading = true
        previewBmp = withContext(Dispatchers.IO) {
            PdfAdvancedEngine.renderPagePreview(File(pdfFilePath), pageIdx, 960)
        }
        loading = false
    }

    val pageStrokes = strokes.filter { it.pageIndex == pageIdx }
    val swatches = if (isHighlighter) HIGHLIGHT_SWATCHES else PEN_SWATCHES
    val activeColor = remember(colorHex) {
        runCatching { Color(android.graphics.Color.parseColor("#$colorHex")) }.getOrDefault(Color(0xFFFACC15))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Page selector + Mode toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { if (pageIdx > 0) pageIdx-- },
                    enabled = pageIdx > 0,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp)
                ) { Text("‹", fontWeight = FontWeight.Bold) }
                Text(
                    if (isId) "Hal ${pageIdx + 1}/$pageCount" else "Pg ${pageIdx + 1}/$pageCount",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink
                )
                OutlinedButton(
                    onClick = { if (pageIdx < pageCount - 1) pageIdx++ },
                    enabled = pageIdx < pageCount - 1,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp)
                ) { Text("›", fontWeight = FontWeight.Bold) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = if (isHighlighter) palette.ink else palette.panel,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (isHighlighter) palette.ink else palette.border),
                    modifier = Modifier.height(34.dp).clip(RoundedCornerShape(8.dp)).clickable {
                        isHighlighter = true
                        if (HIGHLIGHT_SWATCHES.none { it.first == colorHex }) colorHex = HIGHLIGHT_SWATCHES.first().first
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 9.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(VseIcons.Highlighter, null, tint = if (isHighlighter) palette.bg else palette.ink, modifier = Modifier.size(15.dp))
                        Text(if (isId) "Sorot" else "Mark", fontSize = 11.sp, color = if (isHighlighter) palette.bg else palette.ink)
                    }
                }
                Surface(
                    color = if (!isHighlighter) palette.ink else palette.panel,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (!isHighlighter) palette.ink else palette.border),
                    modifier = Modifier.height(34.dp).clip(RoundedCornerShape(8.dp)).clickable {
                        isHighlighter = false
                        if (PEN_SWATCHES.none { it.first == colorHex }) colorHex = PEN_SWATCHES.first().first
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 9.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(VseIcons.PenDraw, null, tint = if (!isHighlighter) palette.bg else palette.ink, modifier = Modifier.size(15.dp))
                        Text(if (isId) "Pena" else "Pen", fontSize = 11.sp, color = if (!isHighlighter) palette.bg else palette.ink)
                    }
                }
            }
        }

        // Color + Thickness + Undo / Clear bar
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            swatches.forEach { (hex, c) ->
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (colorHex == hex) 2.5.dp else 1.dp, if (colorHex == hex) palette.accent else palette.border, CircleShape)
                        .clickable { colorHex = hex }
                )
            }
            Box(Modifier.width(1.dp).height(20.dp).background(palette.border))
            val sizes = if (isHighlighter) listOf(10f to "S", 14f to "M", 22f to "L") else listOf(1.8f to "S", 2.8f to "M", 5f to "L")
            sizes.forEach { (pt, lbl) ->
                val active = if (isHighlighter) hlWidthPt == pt else penWidthPt == pt
                Surface(
                    color = if (active) palette.accent else palette.panel,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, if (active) palette.accent else palette.border),
                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)).clickable {
                        if (isHighlighter) hlWidthPt = pt else penWidthPt = pt
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (active) palette.onAccent else palette.ink)
                    }
                }
            }
            Box(Modifier.width(1.dp).height(20.dp).background(palette.border))
            OutlinedButton(
                onClick = {
                    val idx = strokes.indexOfLast { it.pageIndex == pageIdx }
                    if (idx >= 0) strokes.removeAt(idx)
                },
                enabled = pageStrokes.isNotEmpty(),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(30.dp)
            ) { Text("↶", fontSize = 13.sp) }
            OutlinedButton(
                onClick = { strokes.removeAll { it.pageIndex == pageIdx } },
                enabled = pageStrokes.isNotEmpty(),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(30.dp)
            ) { Text(if (isId) "Bersih" else "Clear", fontSize = 11.sp) }
        }

        // Live Interactive Drawing Canvas over PDF Page Preview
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
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "PDF draw preview",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(pageIdx, isHighlighter, colorHex, penWidthPt, hlWidthPt, cwPx, chPx) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activePts.clear()
                                activePts.add((start.x / cwPx).coerceIn(0f, 1f) to (start.y / chPx).coerceIn(0f, 1f))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val pos = change.position
                                activePts.add((pos.x / cwPx).coerceIn(0f, 1f) to (pos.y / chPx).coerceIn(0f, 1f))
                            },
                            onDragEnd = {
                                if (activePts.size >= 2) {
                                    strokes.add(
                                        PdfInkStroke(
                                            pageIndex = pageIdx,
                                            points = activePts.toList(),
                                            colorHex = colorHex,
                                            strokeWidthPt = if (isHighlighter) hlWidthPt else penWidthPt,
                                            isHighlighter = isHighlighter
                                        )
                                    )
                                }
                                activePts.clear()
                            },
                            onDragCancel = { activePts.clear() }
                        )
                    }
            ) {
                val scalePx = size.width / 595f // A4 width reference
                pageStrokes.forEach { st ->
                    if (st.points.size >= 2) {
                        val p = Path().apply {
                            moveTo(st.points.first().first * size.width, st.points.first().second * size.height)
                            for (i in 1 until st.points.size) {
                                lineTo(st.points[i].first * size.width, st.points[i].second * size.height)
                            }
                        }
                        val col = runCatching { Color(android.graphics.Color.parseColor("#${st.colorHex}")) }
                            .getOrDefault(Color.Red)
                            .copy(alpha = if (st.isHighlighter) 0.36f else 1f)
                        drawPath(
                            path = p,
                            color = col,
                            style = Stroke(width = (st.strokeWidthPt * scalePx).coerceAtLeast(2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
                if (activePts.size >= 2) {
                    val p = Path().apply {
                        moveTo(activePts.first().first * size.width, activePts.first().second * size.height)
                        for (i in 1 until activePts.size) {
                            lineTo(activePts[i].first * size.width, activePts[i].second * size.height)
                        }
                    }
                    val curW = if (isHighlighter) hlWidthPt else penWidthPt
                    drawPath(
                        path = p,
                        color = activeColor.copy(alpha = if (isHighlighter) 0.36f else 1f),
                        style = Stroke(width = (curW * scalePx).coerceAtLeast(2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }

        Text(
            if (isId) "Coret langsung di atas halaman dengan jari. Warna stabilo otomatis transparan di file PDF."
            else "Draw directly on the page with your finger. Highlighter strokes stay translucent in the saved PDF.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.mute
        )

        Spacer(Modifier.height(2.dp))
        Button(
            onClick = { onApplyStrokes(strokes.toList()) },
            enabled = strokes.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text(
                if (isId) "Simpan Coretan ke PDF (${strokes.size})" else "Save Ink & Highlights (${strokes.size})",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
