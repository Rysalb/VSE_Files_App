package com.vse.files.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vse.files.converter.PdfAdvancedEngine
import com.vse.files.converter.PdfCommentItem
import com.vse.files.converter.PdfEncryptionOptions
import com.vse.files.converter.PdfFormFieldInfo
import com.vse.files.converter.PdfFormFieldKind
import com.vse.files.converter.PdfRedactionBox
import com.vse.files.converter.PdfTextOverlayBox
import com.vse.files.domain.NormTextRect
import com.vse.files.domain.TextSnapRules
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.theme.LocalVsePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val OVERLAY_INK_COLORS = listOf(
    "141518" to Color(0xFF141518),
    "B93122" to Color(0xFFB93122),
    "1D4ED8" to Color(0xFF1D4ED8),
    "15803D" to Color(0xFF15803D)
)

@Composable
private fun CompactPageSelector(
    pageIndex: Int,
    pageCount: Int,
    isId: Boolean,
    onChange: (Int) -> Unit
) {
    val palette = LocalVsePalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = { if (pageIndex > 0) onChange(pageIndex - 1) },
            enabled = pageIndex > 0,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.height(34.dp)
        ) { Text("‹", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        Text(
            text = if (isId) "Hal ${pageIndex + 1} / $pageCount" else "Page ${pageIndex + 1} / $pageCount",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = palette.ink
        )
        OutlinedButton(
            onClick = { if (pageIndex < pageCount - 1) onChange(pageIndex + 1) },
            enabled = pageIndex < pageCount - 1,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.height(34.dp)
        ) { Text("›", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun PdfRedactPanel(
    pdfFilePath: String,
    pageCount: Int,
    isId: Boolean,
    onApplyRedactions: (List<PdfRedactionBox>) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVsePalette.current
    var pageIdx by remember { mutableIntStateOf(0) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var showLabel by remember { mutableStateOf(true) }
    val boxes = remember { mutableStateListOf<PdfRedactionBox>() }
    var selectedBoxId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pdfFilePath, pageIdx) {
        loading = true
        val prev = previewBmp
        val next = withContext(Dispatchers.IO) {
            PdfAdvancedEngine.renderPagePreview(File(pdfFilePath), pageIdx, 960)
        }
        previewBmp = next
        if (prev != null && prev != next && !prev.isRecycled) prev.recycle()
        loading = false
    }
    DisposableEffect(Unit) {
        onDispose {
            val b = previewBmp
            previewBmp = null
            if (b != null && !b.isRecycled) b.recycle()
        }
    }

    val pageBoxes = boxes.filter { it.pageIndex == pageIdx }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = palette.accent.copy(alpha = 0.09f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f))
        ) {
            Text(
                text = if (isId)
                    "Redaksi permanen: halaman yang diredaksi akan diratakan (flatten) menjadi gambar sehingga teks di bawah kotak hitam benar-benar terhapus permanen."
                else
                    "Permanent redaction: redacted pages are flattened to raster images so underlying text streams are destroyed permanently.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink,
                modifier = Modifier.padding(10.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CompactPageSelector(pageIdx, pageCount.coerceAtLeast(1), isId) { pageIdx = it }
            Button(
                onClick = {
                    val b = PdfRedactionBox(
                        pageIndex = pageIdx,
                        normX = 0.14f,
                        normY = 0.22f + (pageBoxes.size % 4) * 0.12f,
                        normW = 0.56f,
                        normH = 0.08f,
                        showLabel = showLabel
                    )
                    boxes.add(b)
                    selectedBoxId = b.id
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.ink, contentColor = palette.bg),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(36.dp)
            ) { Text(if (isId) "+ Kotak Hitam" else "+ Redact Box", fontSize = 12.sp) }
        }

        // Interactive draggable preview surface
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
                    contentDescription = "PDF preview",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            }

            pageBoxes.forEach { box ->
                val isSelected = box.id == selectedBoxId
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset((box.normX * cwPx).roundToInt(), (box.normY * chPx).roundToInt())
                        }
                        .size(
                            width = with(density) { (box.normW * cwPx).toDp() },
                            height = with(density) { (box.normH * chPx).toDp() }
                        )
                        .background(Color.Black.copy(alpha = 0.92f))
                        .border(if (isSelected) 2.dp else 0.dp, palette.accent)
                        .clickable { selectedBoxId = box.id }
                        .pointerInput(box.id, cwPx, chPx) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val idx = boxes.indexOfFirst { it.id == box.id }
                                if (idx >= 0) {
                                    val cur = boxes[idx]
                                    boxes[idx] = cur.copy(
                                        normX = (cur.normX + drag.x / cwPx).coerceIn(0f, (1f - cur.normW).coerceAtLeast(0f)),
                                        normY = (cur.normY + drag.y / chPx).coerceIn(0f, (1f - cur.normH).coerceAtLeast(0f))
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (box.showLabel && box.normH >= 0.045f) {
                        Text("REDACTED", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Size controls for selected redaction box
        val selIdx = boxes.indexOfFirst { it.id == selectedBoxId }
        if (selIdx >= 0) {
            val sel = boxes[selIdx]
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (isId) "Lebar:" else "W:", style = MaterialTheme.typography.labelSmall, color = palette.mute)
                OutlinedButton(onClick = { boxes[selIdx] = sel.copy(normW = (sel.normW - 0.08f).coerceIn(0.08f, 1f)) }, modifier = Modifier.height(32.dp)) { Text("−", fontSize = 12.sp) }
                OutlinedButton(onClick = { boxes[selIdx] = sel.copy(normW = (sel.normW + 0.08f).coerceIn(0.08f, 1f)) }, modifier = Modifier.height(32.dp)) { Text("+", fontSize = 12.sp) }
                Text(if (isId) "Tinggi:" else "H:", style = MaterialTheme.typography.labelSmall, color = palette.mute)
                OutlinedButton(onClick = { boxes[selIdx] = sel.copy(normH = (sel.normH - 0.03f).coerceIn(0.03f, 0.6f)) }, modifier = Modifier.height(32.dp)) { Text("−", fontSize = 12.sp) }
                OutlinedButton(onClick = { boxes[selIdx] = sel.copy(normH = (sel.normH + 0.03f).coerceIn(0.03f, 0.6f)) }, modifier = Modifier.height(32.dp)) { Text("+", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = { boxes.removeAt(selIdx); selectedBoxId = null },
                    modifier = Modifier.height(32.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f))
                ) { Text(if (isId) "Hapus" else "Del", fontSize = 11.sp, color = palette.accentInk) }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = showLabel, onCheckedChange = {
                    showLabel = it
                    for (i in boxes.indices) boxes[i] = boxes[i].copy(showLabel = it)
                })
                Text(if (isId) "Tampilkan label REDACTED" else "Show REDACTED label", style = MaterialTheme.typography.bodySmall, color = palette.ink)
            }
            Text(if (isId) "${boxes.size} kotak" else "${boxes.size} box(es)", style = MaterialTheme.typography.labelMedium, color = palette.mute)
        }

        Button(
            onClick = { onApplyRedactions(boxes.toList()) },
            enabled = boxes.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(44.dp)
        ) {
            Text(
                if (isId) "Terapkan Redaksi Permanen (${boxes.size})" else "Apply Permanent Redaction (${boxes.size})",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun PdfOverlayPanel(
    pdfFilePath: String,
    pageCount: Int,
    isId: Boolean,
    defaultAddMode: Boolean = false,
    sharedOverlays: SnapshotStateList<PdfTextOverlayBox>? = null,
    onDirtyChange: (Boolean) -> Unit = {},
    onApplyOverlays: (List<PdfTextOverlayBox>) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVsePalette.current
    var pageIdx by remember { mutableIntStateOf(0) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    val localOverlays = remember { mutableStateListOf<PdfTextOverlayBox>() }
    val overlays = sharedOverlays ?: localOverlays
    var selectedId by remember { mutableStateOf<String?>(null) }
    var previewZoom by remember { mutableFloatStateOf(1f) }
    var snapEnabled by remember { mutableStateOf(true) }
    var activeSnapX by remember { mutableStateOf(false) }
    var activeSnapY by remember { mutableStateOf(false) }
    var activeSnapLeft by remember { mutableStateOf(false) }
    var activeSnapRight by remember { mutableStateOf(false) }

    LaunchedEffect(pdfFilePath, pageIdx) {
        loading = true
        val prev = previewBmp
        val next = withContext(Dispatchers.IO) {
            PdfAdvancedEngine.renderPagePreview(File(pdfFilePath), pageIdx, 1080)
        }
        previewBmp = next
        if (prev != null && prev != next && !prev.isRecycled) prev.recycle()
        loading = false
    }
    DisposableEffect(Unit) {
        onDispose {
            val b = previewBmp
            previewBmp = null
            if (b != null && !b.isRecycled) b.recycle()
        }
    }

    val pageOverlays = overlays.filter { it.pageIndex == pageIdx }
    val selIdx = overlays.indexOfFirst { it.id == selectedId }

    fun updateSelRect(transform: (NormTextRect) -> NormTextRect) {
        if (selIdx < 0) return
        val cur = overlays[selIdx]
        val next = transform(NormTextRect(cur.normX, cur.normY, cur.normW, cur.normH))
        overlays[selIdx] = cur.copy(normX = next.x, normY = next.y, normW = next.w, normH = next.h)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CompactPageSelector(pageIdx, pageCount.coerceAtLeast(1), isId) { pageIdx = it }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = if (snapEnabled) palette.ink else palette.surfaceAlt,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable { snapEnabled = !snapEnabled }
                ) {
                    Text(
                        text = if (snapEnabled) (if (isId) "Snap Aktif" else "Snap ON") else (if (isId) "Snap Mati" else "Snap OFF"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (snapEnabled) palette.bg else palette.ink,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                Button(
                    onClick = {
                        val o = PdfTextOverlayBox(
                            pageIndex = pageIdx,
                            normX = 0.22f,
                            normY = (0.18f + (pageOverlays.size % 5) * 0.1f).coerceAtMost(0.8f),
                            normW = if (defaultAddMode) 0.42f else 0.48f,
                            normH = if (defaultAddMode) 0.065f else 0.08f,
                            text = if (isId) "Teks Baru" else "New Text",
                            coverBgHex = if (defaultAddMode) "" else "FFFFFF"
                        )
                        overlays.add(o)
                        selectedId = o.id
                        onDirtyChange(true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.ink, contentColor = palette.bg),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(
                        if (defaultAddMode) (if (isId) "+ Tambah Teks" else "+ Add Text") else (if (isId) "+ Kotak Teks" else "+ Text Box"),
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        // Preview zoom toggle row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isId) "Geser teks • sudut kanan-bawah untuk ubah lebar • tombol panah untuk presisi"
                else "Drag text • bottom-right handle to resize • D-pad to nudge finely",
                style = MaterialTheme.typography.labelSmall,
                color = palette.mute,
                modifier = Modifier.weight(1f),
                maxLines = 2
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(1f to "1×", 1.5f to "1.5×", 2f to "2×").forEach { (z, lbl) ->
                    Surface(
                        color = if (previewZoom == z) palette.accent else palette.surfaceAlt,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { previewZoom = z }
                    ) {
                        Text(lbl, fontSize = 10.5.sp, color = if (previewZoom == z) Color.White else palette.ink, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                    }
                }
            }
        }

        val ratio = previewBmp?.let { it.width.toFloat() / it.height.coerceAtLeast(1).toFloat() } ?: 0.71f
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val baseWidthDp = maxWidth
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (previewZoom > 1.05f) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .then(if (previewZoom > 1.05f) Modifier.width(baseWidthDp * previewZoom) else Modifier.fillMaxWidth())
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
                        contentDescription = "PDF overlay preview",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Live snap alignment crosshairs
                if (activeSnapX) {
                    Box(Modifier.offset { IntOffset((cwPx * 0.5f).roundToInt(), 0) }.width(1.dp).fillMaxSize().background(palette.accent.copy(alpha = 0.85f)))
                }
                if (activeSnapY) {
                    Box(Modifier.offset { IntOffset(0, (chPx * 0.5f).roundToInt()) }.fillMaxWidth().height(1.dp).background(palette.accent.copy(alpha = 0.85f)))
                }
                if (activeSnapLeft) {
                    Box(Modifier.offset { IntOffset((cwPx * TextSnapRules.MARGIN_LEFT).roundToInt(), 0) }.width(1.dp).fillMaxSize().background(Color(0xFF2563EB).copy(alpha = 0.7f)))
                }
                if (activeSnapRight) {
                    Box(Modifier.offset { IntOffset((cwPx * TextSnapRules.MARGIN_RIGHT).roundToInt(), 0) }.width(1.dp).fillMaxSize().background(Color(0xFF2563EB).copy(alpha = 0.7f)))
                }

                pageOverlays.forEach { box ->
                    val isSelected = box.id == selectedId
                    val bg = if (box.coverBgHex.isNotBlank()) Color.White.copy(alpha = 0.96f) else Color.Transparent
                    val fg = OVERLAY_INK_COLORS.firstOrNull { it.first == box.colorHex }?.second ?: Color(0xFF141518)
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset((box.normX * cwPx).roundToInt(), (box.normY * chPx).roundToInt())
                            }
                            .size(
                                width = with(density) { (box.normW * cwPx).toDp() },
                                height = with(density) { (box.normH * chPx).toDp() }
                            )
                            .background(bg)
                            .border(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) palette.accent else Color(0xFF3B82F6).copy(alpha = 0.75f)
                            )
                            .clickable { selectedId = box.id }
                            .pointerInput(box.id, cwPx, chPx, snapEnabled) {
                                var rawX = 0f
                                var rawY = 0f
                                detectDragGestures(
                                    onDragStart = {
                                        val start = overlays.firstOrNull { it.id == box.id }
                                        rawX = start?.normX ?: box.normX
                                        rawY = start?.normY ?: box.normY
                                    },
                                    onDragEnd = {
                                        activeSnapX = false; activeSnapY = false
                                        activeSnapLeft = false; activeSnapRight = false
                                    },
                                    onDragCancel = {
                                        activeSnapX = false; activeSnapY = false
                                        activeSnapLeft = false; activeSnapRight = false
                                    }
                                ) { change, drag ->
                                    change.consume()
                                    val i = overlays.indexOfFirst { it.id == box.id }
                                    if (i >= 0) {
                                        val cur = overlays[i]
                                        rawX = (rawX + drag.x / cwPx).coerceIn(0f, (1f - cur.normW).coerceAtLeast(0f))
                                        rawY = (rawY + drag.y / chPx).coerceIn(0f, (1f - cur.normH).coerceAtLeast(0f))
                                        val res = TextSnapRules.applySnap(
                                            NormTextRect(rawX, rawY, cur.normW, cur.normH),
                                            snapEnabled = snapEnabled
                                        )
                                        activeSnapX = res.snappedCenterX
                                        activeSnapY = res.snappedCenterY
                                        activeSnapLeft = res.snappedLeftMargin
                                        activeSnapRight = res.snappedRightMargin
                                        overlays[i] = cur.copy(normX = res.rect.x, normY = res.rect.y, normW = res.rect.w, normH = res.rect.h)
                                        onDirtyChange(true)
                                    }
                                }
                            }
                    ) {
                        Text(
                            text = box.text,
                            color = fg,
                            fontSize = (box.fontSizePt * 0.65f * previewZoom).coerceIn(7f, 34f).sp,
                            fontWeight = if (box.bold) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        // Corner resize drag handle when selected
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(topStart = 5.dp))
                                    .background(palette.accent)
                                    .pointerInput(box.id, cwPx, chPx) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            val i = overlays.indexOfFirst { it.id == box.id }
                                            if (i >= 0) {
                                                val cur = overlays[i]
                                                val next = TextSnapRules.resize(
                                                    NormTextRect(cur.normX, cur.normY, cur.normW, cur.normH),
                                                    drag.x / cwPx,
                                                    drag.y / chPx
                                                )
                                                overlays[i] = cur.copy(normW = next.w, normH = next.h)
                                                onDirtyChange(true)
                                            }
                                        }
                                    }
                            )
                        }
                    }
                }
            }
        }
        }

        if (selIdx >= 0) {
            val sel = overlays[selIdx]
            Surface(
                color = palette.panel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Live precision coordinates + Center X + Duplicate + Delete
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "X: ${"%.1f".format(sel.normX * 100)}% · Y: ${"%.1f".format(sel.normY * 100)}% · W: ${"%.1f".format(sel.normW * 100)}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.accentInk
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(color = palette.surfaceAlt, shape = RoundedCornerShape(6.dp), modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                updateSelRect { TextSnapRules.centerHorizontally(it) }
                            }) { Text(if (isId) "Tengah X" else "Center X", fontSize = 10.sp, color = palette.ink, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)) }
                            Surface(color = palette.surfaceAlt, shape = RoundedCornerShape(6.dp), modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                val clamped = TextSnapRules.clampRect(NormTextRect(sel.normX, sel.normY + 0.06f, sel.normW, sel.normH))
                                val dup = sel.copy(id = java.util.UUID.randomUUID().toString().take(8), normX = clamped.x, normY = clamped.y, normW = clamped.w, normH = clamped.h)
                                overlays.add(dup)
                                selectedId = dup.id
                                onDirtyChange(true)
                            }) { Text(if (isId) "Salin" else "Dup", fontSize = 10.sp, color = palette.ink, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)) }
                            Surface(color = palette.accent.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp), modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                overlays.removeAt(selIdx); selectedId = null
                                onDirtyChange(overlays.isNotEmpty())
                            }) { Text(if (isId) "Hapus" else "Del", fontSize = 10.sp, color = palette.accentInk, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)) }
                        }
                    }

                    BasicTextField(
                        value = sel.text,
                        onValueChange = { overlays[selIdx] = sel.copy(text = it) },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceAlt)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )

                    // Precision Nudge D-Pad (0.5% step!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(if (isId) "Geser halus:" else "Nudge:", style = MaterialTheme.typography.labelSmall, color = palette.mute)
                        listOf(
                            "←" to (-TextSnapRules.NUDGE_STEP to 0f),
                            "↑" to (0f to -TextSnapRules.NUDGE_STEP),
                            "↓" to (0f to TextSnapRules.NUDGE_STEP),
                            "→" to (TextSnapRules.NUDGE_STEP to 0f)
                        ).forEach { (glyph, delta) ->
                            OutlinedButton(
                                onClick = { updateSelRect { TextSnapRules.nudge(it, delta.first, delta.second) } },
                                shape = RoundedCornerShape(7.dp),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(34.dp)
                            ) { Text(glyph, fontSize = 14.sp, color = palette.ink) }
                        }
                        Spacer(Modifier.weight(1f))
                        Text("${sel.fontSizePt.roundToInt()} pt", style = MaterialTheme.typography.labelSmall, color = palette.ink)
                        OutlinedButton(onClick = { overlays[selIdx] = sel.copy(fontSizePt = (sel.fontSizePt - 1f).coerceIn(6f, 48f)) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(32.dp)) { Text("−", fontSize = 13.sp) }
                        OutlinedButton(onClick = { overlays[selIdx] = sel.copy(fontSizePt = (sel.fontSizePt + 1f).coerceIn(6f, 48f)) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(32.dp)) { Text("+", fontSize = 13.sp) }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { overlays[selIdx] = sel.copy(bold = !sel.bold) }, modifier = Modifier.height(32.dp)) {
                            Text("B", fontWeight = if (sel.bold) FontWeight.ExtraBold else FontWeight.Normal, color = if (sel.bold) palette.accentInk else palette.ink)
                        }
                        OVERLAY_INK_COLORS.forEach { (hex, c) ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (sel.colorHex == hex) 2.5.dp else 1.dp, if (sel.colorHex == hex) palette.accent else palette.border, CircleShape)
                                    .clickable { overlays[selIdx] = sel.copy(colorHex = hex) }
                            )
                        }
                        OutlinedButton(onClick = {
                            overlays[selIdx] = sel.copy(coverBgHex = if (sel.coverBgHex.isBlank()) "FFFFFF" else "")
                        }, modifier = Modifier.height(32.dp)) {
                            Text(if (sel.coverBgHex.isNotBlank()) (if (isId) "Latar Putih" else "White Bg") else (if (isId) "Transparan" else "Clear Bg"), fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = { updateSelRect { TextSnapRules.resize(it, 0.05f, 0f) } }, modifier = Modifier.height(32.dp)) { Text("W+", fontSize = 11.sp) }
                        OutlinedButton(onClick = { updateSelRect { TextSnapRules.resize(it, -0.05f, 0f) } }, modifier = Modifier.height(32.dp)) { Text("W−", fontSize = 11.sp) }
                    }
                }
            }
        }

        Button(
            onClick = { onApplyOverlays(overlays.toList()) },
            enabled = overlays.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(44.dp)
        ) {
            Text(
                if (isId) "Simpan Teks ke PDF (${overlays.size})" else "Apply Text to PDF (${overlays.size})",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun PdfFormsPanel(
    pdfFilePath: String,
    isId: Boolean,
    onSaveForm: (Map<String, String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVsePalette.current
    var loading by remember { mutableStateOf(true) }
    var fields by remember { mutableStateOf<List<PdfFormFieldInfo>>(emptyList()) }
    val values = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(pdfFilePath) {
        loading = true
        val loaded = PdfAdvancedEngine.readAcroFormFields(File(pdfFilePath))
        fields = loaded
        values.clear()
        loaded.forEach { values[it.fullyQualifiedName] = it.value }
        loading = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when {
            loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = palette.accent)
            }
            fields.isEmpty() -> Surface(
                color = palette.panel,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (isId) "Tidak ada field AcroForm interaktif" else "No interactive AcroForm fields found",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.ink
                    )
                    Text(
                        if (isId)
                            "PDF ini tidak memiliki kolom formulir bawaan. Untuk mengisi formulir cetak biasa, gunakan tab Overlay atau Sign."
                        else
                            "This PDF does not contain fillable form fields. For flat forms, use the Overlay or Sign tab instead.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mute
                    )
                }
            }
            else -> {
                Text(
                    if (isId) "${fields.size} field formulir terdeteksi" else "${fields.size} fillable fields detected",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.ink
                )
                fields.forEach { f ->
                    Surface(
                        color = palette.panel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(f.label, style = MaterialTheme.typography.labelLarge, color = palette.ink)
                            when (f.kind) {
                                PdfFormFieldKind.TEXT -> {
                                    BasicTextField(
                                        value = values[f.fullyQualifiedName].orEmpty(),
                                        onValueChange = { if (!f.isReadOnly) values[f.fullyQualifiedName] = it },
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                                        cursorBrush = SolidColor(palette.accent),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.surfaceAlt)
                                            .padding(horizontal = 10.dp, vertical = 9.dp)
                                    )
                                }
                                PdfFormFieldKind.CHECKBOX -> {
                                    val checked = values[f.fullyQualifiedName].equals("true", true)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = checked,
                                            enabled = !f.isReadOnly,
                                            onCheckedChange = { values[f.fullyQualifiedName] = if (it) "true" else "false" }
                                        )
                                        Text(if (checked) (if (isId) "Dicentang" else "Checked") else (if (isId) "Kosong" else "Unchecked"), style = MaterialTheme.typography.bodySmall, color = palette.ink)
                                    }
                                }
                                PdfFormFieldKind.RADIO, PdfFormFieldKind.CHOICE -> {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        f.options.forEach { opt ->
                                            val sel = values[f.fullyQualifiedName] == opt
                                            Surface(
                                                color = if (sel) palette.ink else palette.surfaceAlt,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.clickable(enabled = !f.isReadOnly) {
                                                    values[f.fullyQualifiedName] = opt
                                                }
                                            ) {
                                                Text(
                                                    opt,
                                                    fontSize = 12.sp,
                                                    color = if (sel) palette.bg else palette.ink,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = { onSaveForm(values.toMap()) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text(if (isId) "Simpan Nilai Formulir ke PDF" else "Save Form Values to PDF", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun PdfCommentsPanel(
    pdfFilePath: String,
    pageCount: Int,
    isId: Boolean,
    onSaveComments: (List<PdfCommentItem>) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVsePalette.current
    var pageIdx by remember { mutableIntStateOf(0) }
    var author by remember { mutableStateOf("VSE User") }
    var draftText by remember { mutableStateOf("") }
    var replyTargetId by remember { mutableStateOf<String?>(null) }
    val comments = remember { mutableStateListOf<PdfCommentItem>() }
    var loadedOnce by remember { mutableStateOf(false) }

    LaunchedEffect(pdfFilePath) {
        if (!loadedOnce) {
            comments.clear()
            comments.addAll(PdfAdvancedEngine.readComments(File(pdfFilePath)))
            loadedOnce = true
        }
    }

    val pageComments = comments.filter { it.pageIndex == pageIdx }
    val roots = pageComments.filter { it.parentId == null }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CompactPageSelector(pageIdx, pageCount.coerceAtLeast(1), isId) {
                pageIdx = it
                replyTargetId = null
            }
            Text(if (isId) "${comments.size} catatan" else "${comments.size} note(s)", style = MaterialTheme.typography.labelMedium, color = palette.mute)
        }

        Surface(
            color = palette.panel,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (replyTargetId != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isId) "Membalas komentar…" else "Replying to thread…", style = MaterialTheme.typography.labelSmall, color = palette.accentInk)
                        Text(if (isId) "Batal" else "Cancel", style = MaterialTheme.typography.labelSmall, color = palette.mute, modifier = Modifier.clickable { replyTargetId = null })
                    }
                }
                BasicTextField(
                    value = author,
                    onValueChange = { author = it },
                    textStyle = MaterialTheme.typography.labelLarge.copy(color = palette.ink),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceAlt)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                BasicTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                    cursorBrush = SolidColor(palette.accent),
                    decorationBox = { inner ->
                        if (draftText.isEmpty()) Text(if (isId) "Tulis komentar halaman ini…" else "Write a comment for this page…", color = palette.mute, fontSize = 13.sp)
                        inner()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceAlt)
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                )
                Button(
                    onClick = {
                        val txt = draftText.trim()
                        if (txt.isNotEmpty()) {
                            comments.add(
                                PdfCommentItem(
                                    pageIndex = pageIdx,
                                    normY = (0.12f + (roots.size % 6) * 0.1f).coerceAtMost(0.88f),
                                    author = author.trim().ifBlank { "VSE User" },
                                    text = txt,
                                    parentId = replyTargetId
                                )
                            )
                            draftText = ""
                            replyTargetId = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.ink, contentColor = palette.bg),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.align(Alignment.End).height(34.dp)
                ) { Text(if (replyTargetId != null) (if (isId) "Balas" else "Reply") else (if (isId) "Tambah" else "Add"), fontSize = 12.sp) }
            }
        }

        if (roots.isEmpty()) {
            Text(
                if (isId) "Belum ada komentar di halaman ini." else "No comments on this page yet.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mute,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            roots.forEach { root ->
                val replies = pageComments.filter { it.parentId == root.id }
                Surface(
                    color = palette.panel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(root.author, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = palette.ink)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(if (isId) "Balas" else "Reply", style = MaterialTheme.typography.labelSmall, color = palette.accentInk, modifier = Modifier.clickable { replyTargetId = root.id })
                                IconButton(
                                    onClick = { comments.removeAll { it.id == root.id || it.parentId == root.id } },
                                    modifier = Modifier.size(20.dp)
                                ) { Icon(VseIcons.Delete, contentDescription = null, tint = palette.mute, modifier = Modifier.size(16.dp)) }
                            }
                        }
                        Text(root.text, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                        if (replies.isNotEmpty()) {
                            HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                            replies.forEach { rep ->
                                Row(modifier = Modifier.fillMaxWidth().padding(start = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("↳ ${rep.author}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.mute)
                                        Text(rep.text, style = MaterialTheme.typography.bodySmall, color = palette.ink)
                                    }
                                    IconButton(onClick = { comments.removeAll { it.id == rep.id } }, modifier = Modifier.size(20.dp)) {
                                        Icon(VseIcons.Close, contentDescription = null, tint = palette.mute, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = { onSaveComments(comments.toList()) },
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(44.dp)
        ) {
            Text(if (isId) "Simpan Komentar Berutas ke PDF" else "Save Threaded Comments to PDF", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun PdfLockPanel(
    isId: Boolean,
    onEncrypt: (PdfEncryptionOptions) -> Unit,
    onDecrypt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVsePalette.current
    var userPassword by remember { mutableStateOf("") }
    var ownerPassword by remember { mutableStateOf("") }
    var allowPrint by remember { mutableStateOf(true) }
    var allowCopy by remember { mutableStateOf(true) }
    var allowModify by remember { mutableStateOf(true) }
    var decryptPassword by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = palette.panel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (isId) "Enkripsi Password PDF (AES-128)" else "Encrypt PDF with Password (AES-128)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.ink
                )
                BasicTextField(
                    value = userPassword,
                    onValueChange = { userPassword = it },
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                    cursorBrush = SolidColor(palette.accent),
                    decorationBox = { inner ->
                        if (userPassword.isEmpty()) Text(if (isId) "Password buka file (wajib)" else "Open password (required)", color = palette.mute, fontSize = 13.sp)
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(palette.surfaceAlt).padding(12.dp)
                )
                BasicTextField(
                    value = ownerPassword,
                    onValueChange = { ownerPassword = it },
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                    cursorBrush = SolidColor(palette.accent),
                    decorationBox = { inner ->
                        if (ownerPassword.isEmpty()) Text(if (isId) "Password pemilik (opsional)" else "Owner password (optional)", color = palette.mute, fontSize = 13.sp)
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(palette.surfaceAlt).padding(12.dp)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isId) "Izinkan cetak (Print)" else "Allow printing", style = MaterialTheme.typography.bodySmall, color = palette.ink)
                    Switch(checked = allowPrint, onCheckedChange = { allowPrint = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isId) "Izinkan salin teks (Copy)" else "Allow copying text", style = MaterialTheme.typography.bodySmall, color = palette.ink)
                    Switch(checked = allowCopy, onCheckedChange = { allowCopy = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isId) "Izinkan ubah dokumen (Modify)" else "Allow editing", style = MaterialTheme.typography.bodySmall, color = palette.ink)
                    Switch(checked = allowModify, onCheckedChange = { allowModify = it })
                }
                Button(
                    onClick = { onEncrypt(PdfEncryptionOptions(userPassword, ownerPassword, allowPrint, allowCopy, allowModify)) },
                    enabled = userPassword.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) { Text(if (isId) "Kunci & Simpan Salinan PDF" else "Lock & Save PDF Copy", fontWeight = FontWeight.SemiBold) }
            }
        }

        Surface(
            color = palette.panel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (isId) "Hapus Proteksi Password (Dekripsi)" else "Remove Password Protection (Decrypt)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.ink
                )
                BasicTextField(
                    value = decryptPassword,
                    onValueChange = { decryptPassword = it },
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                    cursorBrush = SolidColor(palette.accent),
                    decorationBox = { inner ->
                        if (decryptPassword.isEmpty()) Text(if (isId) "Masukkan password saat ini" else "Enter current password", color = palette.mute, fontSize = 13.sp)
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(palette.surfaceAlt).padding(12.dp)
                )
                OutlinedButton(
                    onClick = { onDecrypt(decryptPassword) },
                    enabled = decryptPassword.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) { Text(if (isId) "Buka Kunci & Simpan Salinan" else "Decrypt & Save Unlocked Copy", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
