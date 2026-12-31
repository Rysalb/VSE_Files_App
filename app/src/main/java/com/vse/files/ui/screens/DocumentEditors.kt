package com.vse.files.ui.screens

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.view.HapticFeedbackConstants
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.Locale
import com.vse.files.converter.PdfCommentItem
import com.vse.files.converter.PdfEncryptionOptions
import com.vse.files.converter.PdfInkStroke
import com.vse.files.converter.PdfPageOp
import com.vse.files.converter.PdfRedactionBox
import com.vse.files.converter.PdfShapeItem
import com.vse.files.converter.PdfTextOverlayBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import com.vse.files.data.LibraryEntry
import com.vse.files.parser.ChangeType
import com.vse.files.parser.DocumentSerializer
import com.vse.files.parser.ImageWrapMode
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.PresentationSlide
import com.vse.files.parser.SheetCell
import com.vse.files.parser.SheetData
import com.vse.files.parser.SlideElement
import com.vse.files.parser.SlideParagraph
import com.vse.files.parser.SpreadsheetEngine
import com.vse.files.parser.TextRun
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.parser.WordBlock
import com.vse.files.parser.WordExtraMeta
import com.vse.files.parser.WordFootnote
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.strings.AppStrings
import com.vse.files.ui.theme.LocalVsePalette

private val EDITOR_SWATCHES = listOf(
    "141518" to Color(0xFF141518),
    "B93122" to Color(0xFFB93122),
    "1D4ED8" to Color(0xFF1D4ED8),
    "15803D" to Color(0xFF15803D),
    "6B7280" to Color(0xFF6B7280)
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PdfEditorView(
    doc: ParsedDocument.PdfDoc,
    strings: AppStrings,
    isId: Boolean = false,
    initialTab: Int = 0,
    onDirtyChange: (Boolean) -> Unit = {},
    onApplyRedactions: (List<PdfRedactionBox>) -> Unit = {},
    onApplyOverlays: (List<PdfTextOverlayBox>) -> Unit = {},
    onApplyInk: (List<PdfInkStroke>) -> Unit = {},
    onApplyShapes: (List<PdfShapeItem>) -> Unit = {},
    onApplyDateOverlay: (PdfTextOverlayBox) -> Unit = {},
    onApplyImageOverlay: (Int, ByteArray) -> Unit = { _, _ -> },
    onCropPdf: (Float, Float, Float, Float, Int?) -> Unit = { _, _, _, _, _ -> },
    onSaveForms: (Map<String, String>) -> Unit = {},
    onSaveComments: (List<PdfCommentItem>) -> Unit = {},
    onEncryptPdf: (PdfEncryptionOptions) -> Unit = {},
    onDecryptPdf: (String) -> Unit = {},
    onSavePdfOps: (List<PdfPageOp>, Boolean) -> Unit
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    val ops = remember(doc) {
        mutableStateListOf(*Array(doc.pageCount.coerceAtLeast(1)) { PdfPageOp(sourcePageIndex = it) })
    }
    // Undo / Redo stacks for PdfCraft page workbench
    val undoStack = remember { mutableStateListOf<List<PdfPageOp>>() }
    val redoStack = remember { mutableStateListOf<List<PdfPageOp>>() }
    fun commitOps(mutate: () -> Unit) {
        undoStack.add(ops.toList())
        if (undoStack.size > 25) undoStack.removeAt(0)
        redoStack.clear()
        mutate()
        onDirtyChange(true)
    }

    var activeTab by remember(doc.meta.sourceUri, initialTab) { mutableIntStateOf(initialTab) } // 0=Pages, 1=Stamp, 2=Sign, 3=EditText, 4=Redact, 5=Forms, 6=Notes, 7=Lock, 8=Draw/Highlight, 9=Shapes/Media, 10=Crop, 11=AddText
    var selectedCategory by remember(doc.meta.sourceUri, initialTab) {
        mutableIntStateOf(
            when (initialTab) {
                3, 11 -> 0
                8, 4, 6, 1, 9 -> 1
                2 -> 2
                5, 7 -> 3
                else -> 4
            }
        )
    }
    val sharedOverlays = remember(doc.meta.sourceUri) { mutableStateListOf<PdfTextOverlayBox>() }
    var addPageNumbers by remember { mutableStateOf(false) }

    // Stamp / Watermark state
    var stampDraft by remember { mutableStateOf("") }
    var stampAllPages by remember { mutableStateOf(false) }
    var stampWatermark by remember { mutableStateOf(false) }
    var stampPos by remember { mutableStateOf("bottom") }
    var stampColorHex by remember { mutableStateOf("B93122") }

    // Signature pad state
    val sigStrokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var sigPadSize by remember { mutableStateOf(IntSize(600, 260)) }
    var sigColorHex by remember { mutableStateOf("141518") }
    var sigPos by remember { mutableStateOf("bottom_right") }
    var sigTargetPageIdx by remember { mutableIntStateOf(0) }
    var sigAttachedBadge by remember { mutableStateOf(false) }

    fun renderSignaturePng(): ByteArray? {
        if (sigStrokes.isEmpty() || sigPadSize.width < 10 || sigPadSize.height < 10) return null
        val bmp = Bitmap.createBitmap(sigPadSize.width, sigPadSize.height, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#$sigColorHex")
            style = AndroidPaint.Style.STROKE
            strokeWidth = 7f
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }
        sigStrokes.forEach { pts ->
            if (pts.size >= 2) {
                val path = AndroidPath().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                }
                c.drawPath(path, paint)
            }
        }
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Clean Redesigned PDF Editor Header: Active Tool Title + Undo/Redo + Save
        Surface(color = p.surfaceAlt) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val toolTitle = when (activeTab) {
                        8 -> if (isId) "Coret & Stabilo" else "Draw & Highlight"
                        3 -> if (isId) "Edit Teks" else "Edit Text"
                        11 -> if (isId) "Tambah Teks Presisi" else "Add Text"
                        1 -> strings.pdfTabAnnotate
                        2 -> strings.pdfTabSign
                        4 -> if (isId) "Redaksi Permanen" else "Permanent Redact"
                        5 -> if (isId) "Formulir AcroForm" else "AcroForm Fields"
                        6 -> if (isId) "Komentar Berutas" else "Threaded Notes"
                        7 -> if (isId) "Kunci & Dekripsi" else "Password Lock"
                        9 -> if (isId) "Bentuk, Tanggal & Gambar" else "Shapes, Date & Image"
                        10 -> if (isId) "Potong Margin PDF" else "Crop PDF Margins"
                        else -> strings.pdfTabPages
                    }
                    Text(
                        text = toolTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.ink,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = p.panel,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = undoStack.isNotEmpty()) {
                                redoStack.add(ops.toList())
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                ops.clear(); ops.addAll(prev)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("↶", color = if (undoStack.isNotEmpty()) p.ink else p.mute.copy(alpha = 0.35f), fontSize = 18.sp)
                        }
                    }
                    Surface(
                        color = p.panel,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = redoStack.isNotEmpty()) {
                                undoStack.add(ops.toList())
                                val nxt = redoStack.removeAt(redoStack.lastIndex)
                                ops.clear(); ops.addAll(nxt)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("↷", color = if (redoStack.isNotEmpty()) p.ink else p.mute.copy(alpha = 0.35f), fontSize = 18.sp)
                        }
                    }
                    val showHeaderSave = activeTab in listOf(0, 1, 2) || (activeTab in listOf(3, 11) && sharedOverlays.isNotEmpty())
                    if (showHeaderSave) {
                        Button(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onDirtyChange(false)
                                if (activeTab in listOf(3, 11) && sharedOverlays.isNotEmpty()) {
                                    onApplyOverlays(sharedOverlays.toList())
                                } else {
                                    onSavePdfOps(ops.toList(), addPageNumbers)
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Icon(VseIcons.Check, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.applyPdfEdits, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = p.border)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (activeTab) {
            0 -> {
                // Quick Actions Bar for Pages Card Table
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.panel)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            commitOps { ops.add(PdfPageOp(sourcePageIndex = 0, isBlank = true)) }
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, p.border),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Text(strings.pdfAddBlankLabel, style = MaterialTheme.typography.labelMedium, color = p.ink)
                    }
                    OutlinedButton(
                        onClick = {
                            commitOps {
                                for (i in ops.indices) {
                                    ops[i] = ops[i].copy(rotationDeg = (ops[i].rotationDeg + 90) % 360)
                                }
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, p.border),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Text(strings.rotateAllLabel, style = MaterialTheme.typography.labelMedium, color = p.ink)
                    }
                    Surface(
                        color = if (addPageNumbers) p.ink else p.surfaceAlt,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (addPageNumbers) p.ink else p.border),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                addPageNumbers = !addPageNumbers
                                onDirtyChange(true)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(strings.pdfPageNumbersLabel, style = MaterialTheme.typography.labelMedium, color = if (addPageNumbers) p.bg else p.ink)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text("${ops.size} ${strings.pagesLabel}", style = MaterialTheme.typography.labelMedium, color = p.mute)
                }
                HorizontalDivider(color = p.border)

                // Responsive Page Card Table (2 cols portrait, 3 cols landscape!)
                val pdfCols = if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) 3 else 2
                LazyVerticalGrid(
                    columns = GridCells.Fixed(pdfCols),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gridItemsIndexed(ops) { idx, op ->
                        var bmp by remember(doc.localFilePath, op.sourcePageIndex, op.isBlank) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(doc.localFilePath, op.sourcePageIndex, op.isBlank) {
                            bmp = if (op.isBlank) null else UniversalFileLoader.renderPdfPage(doc.localFilePath, op.sourcePageIndex, targetWidthPx = 420)
                        }
                        DisposableEffect(doc.localFilePath, op.sourcePageIndex, op.isBlank) {
                            onDispose { bmp?.recycle(); bmp = null }
                        }

                        Surface(
                            color = p.panel,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (op.stampText.isNotBlank() || op.signaturePngBytes != null) p.accentInk.copy(alpha = 0.65f) else p.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.76f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White)
                                        .border(0.5.dp, p.border, RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val img = bmp
                                    if (img != null) {
                                        Image(
                                            bitmap = img.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().graphicsLayer(rotationZ = op.rotationDeg.toFloat())
                                        )
                                    } else if (op.isBlank) {
                                        Text("A4", style = MaterialTheme.typography.labelLarge, color = Color(0xFF94A3B8))
                                    }
                                    // Corner page badge
                                    Surface(
                                        color = p.ink.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = p.bg,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (op.stampText.isNotBlank() || op.signaturePngBytes != null) {
                                        Surface(
                                            color = p.accent,
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                        ) {
                                            Text(
                                                text = if (op.signaturePngBytes != null) "✍" else "T",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = p.onAccent,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { commitOps { ops[idx] = op.copy(rotationDeg = (op.rotationDeg + 90) % 360) } },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(VseIcons.RotateRight, strings.rotate90, tint = p.ink, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { commitOps { ops.add(idx + 1, op.copy()) } },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(VseIcons.ContentCopy, strings.pdfDuplicateLabel, tint = p.ink, modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(
                                        onClick = { if (idx > 0) commitOps { val m = ops.removeAt(idx); ops.add(idx - 1, m) } },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(VseIcons.ChevronLeft, strings.moveLeftDesc, tint = if (idx > 0) p.ink else p.mute.copy(0.3f), modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { if (idx < ops.lastIndex) commitOps { val m = ops.removeAt(idx); ops.add(idx + 1, m) } },
                                        enabled = idx < ops.lastIndex,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(VseIcons.ChevronRight, strings.moveRightDesc, tint = if (idx < ops.lastIndex) p.ink else p.mute.copy(0.3f), modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { if (ops.size > 1) commitOps { ops.removeAt(idx) } },
                                        enabled = ops.size > 1,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(VseIcons.Delete, strings.delete, tint = if (ops.size > 1) p.accentInk else p.mute.copy(0.3f), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                // Stamp / Watermark Annotation Panel
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(color = p.panel, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, p.border), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(strings.pdfTabAnnotate, style = MaterialTheme.typography.titleMedium, color = p.ink)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(p.surfaceAlt, RoundedCornerShape(8.dp))
                                    .border(1.dp, p.border, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                if (stampDraft.isEmpty()) Text(strings.pdfStampHint, style = MaterialTheme.typography.bodyMedium, color = p.mute)
                                BasicTextField(
                                    value = stampDraft,
                                    onValueChange = { stampDraft = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                                    cursorBrush = SolidColor(p.accent),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(false to strings.pdfTargetCurrent, true to strings.pdfTargetAll).forEach { (all, label) ->
                                    val sel = stampAllPages == all
                                    Surface(
                                        color = if (sel) p.ink else p.surfaceAlt,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (sel) p.ink else p.border),
                                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { stampAllPages = all }
                                    ) { Text(label, style = MaterialTheme.typography.labelMedium, color = if (sel) p.bg else p.ink, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                                }
                                Surface(
                                    color = if (stampWatermark) p.accent else p.surfaceAlt,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (stampWatermark) p.accent else p.border),
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { stampWatermark = !stampWatermark }
                                ) { Text(strings.pdfWatermarkLabel, style = MaterialTheme.typography.labelMedium, color = if (stampWatermark) p.onAccent else p.ink, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                            }
                            if (!stampWatermark) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("top" to strings.pdfPosTop, "center" to strings.pdfPosCenter, "bottom" to strings.pdfPosBottom).forEach { (pos, label) ->
                                        val sel = stampPos == pos
                                        Surface(
                                            color = if (sel) p.ink else p.surfaceAlt,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, if (sel) p.ink else p.border),
                                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { stampPos = pos }
                                        ) { Text(label, style = MaterialTheme.typography.labelMedium, color = if (sel) p.bg else p.ink, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                EDITOR_SWATCHES.take(4).forEach { (hex, col) ->
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(col)
                                            .border(if (stampColorHex == hex) 3.dp else 1.dp, if (stampColorHex == hex) p.accent else p.border, CircleShape)
                                            .clickable { stampColorHex = hex }
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    val txt = stampDraft.trim()
                                    if (txt.isNotEmpty()) {
                                        commitOps {
                                            for (i in ops.indices) {
                                                if (stampAllPages || i == 0) {
                                                    ops[i] = ops[i].copy(
                                                        stampText = txt,
                                                        stampPosition = stampPos,
                                                        stampColorHex = stampColorHex,
                                                        stampIsWatermark = stampWatermark,
                                                        stampSizePt = if (stampWatermark) 44f else 16f
                                                    )
                                                }
                                            }
                                        }
                                        activeTab = 0
                                    }
                                },
                                enabled = stampDraft.isNotBlank(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(strings.pdfApplyAnnotate)
                            }
                        }
                    }
                }
            }
            2 -> {
                // Smooth Finger-Draw Signature Pad
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(strings.pdfSignHint, style = MaterialTheme.typography.titleMedium, color = p.ink)
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, p.border),
                        modifier = Modifier.fillMaxWidth().height(210.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged { sigPadSize = it }
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            currentStroke = listOf(start)
                                            sigAttachedBadge = false
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            currentStroke = currentStroke + change.position
                                        },
                                        onDragEnd = {
                                            if (currentStroke.size >= 2) sigStrokes.add(currentStroke)
                                            currentStroke = emptyList()
                                        }
                                    )
                                }
                        ) {
                            val drawCol = Color(android.graphics.Color.parseColor("#$sigColorHex"))
                            val all = sigStrokes + listOf(currentStroke)
                            all.forEach { pts ->
                                if (pts.size >= 2) {
                                    val path = ComposePath().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                                    }
                                    drawPath(path, color = drawCol, style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        EDITOR_SWATCHES.take(3).forEach { (hex, col) ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(if (sigColorHex == hex) 3.dp else 1.dp, if (sigColorHex == hex) p.accent else p.border, CircleShape)
                                    .clickable { sigColorHex = hex }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        listOf("bottom_left" to "L", "bottom_center" to "C", "bottom_right" to "R").forEach { (pos, lbl) ->
                            val sel = sigPos == pos
                            Surface(
                                color = if (sel) p.ink else p.surfaceAlt,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).clickable { sigPos = pos }
                            ) { Box(contentAlignment = Alignment.Center) { Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (sel) p.bg else p.ink) } }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ops.indices.forEach { pIdx ->
                            val sel = sigTargetPageIdx == pIdx
                            Surface(
                                color = if (sel) p.ink else p.surfaceAlt,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { sigTargetPageIdx = pIdx }
                            ) {
                                Text("${if (isId) "Hal" else "Page"} ${pIdx + 1}", style = MaterialTheme.typography.labelMedium, color = if (sel) p.bg else p.ink, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { sigStrokes.clear(); currentStroke = emptyList(); sigAttachedBadge = false },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text(strings.pdfSignClear, color = p.ink) }
                        Button(
                            onClick = {
                                val png = renderSignaturePng()
                                if (png != null && sigTargetPageIdx in ops.indices) {
                                    commitOps {
                                        ops[sigTargetPageIdx] = ops[sigTargetPageIdx].copy(
                                            signaturePngBytes = png,
                                            signaturePosition = sigPos
                                        )
                                    }
                                    sigAttachedBadge = true
                                    activeTab = 0
                                }
                            },
                            enabled = sigStrokes.isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                            modifier = Modifier.weight(1.4f).heightIn(min = 48.dp)
                        ) {
                            Text("${strings.pdfSignApply} ${sigTargetPageIdx + 1}")
                        }
                    }
                    if (sigAttachedBadge) {
                        Text("✓", color = p.accentInk, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            3, 11 -> {
                PdfOverlayPanel(
                    pdfFilePath = doc.localFilePath,
                    pageCount = doc.pageCount,
                    isId = isId,
                    defaultAddMode = activeTab == 11,
                    sharedOverlays = sharedOverlays,
                    onDirtyChange = onDirtyChange,
                    onApplyOverlays = { list ->
                        onDirtyChange(false)
                        onApplyOverlays(list)
                    }
                )
            }
            4 -> {
                PdfRedactPanel(
                    pdfFilePath = doc.localFilePath,
                    pageCount = doc.pageCount,
                    isId = isId,
                    onApplyRedactions = onApplyRedactions
                )
            }
            5 -> {
                PdfFormsPanel(
                    pdfFilePath = doc.localFilePath,
                    isId = isId,
                    onSaveForm = onSaveForms
                )
            }
            6 -> {
                PdfCommentsPanel(
                    pdfFilePath = doc.localFilePath,
                    pageCount = doc.pageCount,
                    isId = isId,
                    onSaveComments = onSaveComments
                )
            }
            7 -> {
                PdfLockPanel(
                    isId = isId,
                    onEncrypt = onEncryptPdf,
                    onDecrypt = onDecryptPdf
                )
            }
            8 -> {
                PdfDrawPanel(
                    pdfFilePath = doc.localFilePath,
                    pageCount = doc.pageCount,
                    isId = isId,
                    onApplyStrokes = onApplyInk
                )
            }
            9 -> {
                PdfShapesAndMediaPanel(
                    pdfFilePath = doc.localFilePath,
                    pageCount = doc.pageCount,
                    isId = isId,
                    onApplyShapes = onApplyShapes,
                    onInsertDate = onApplyDateOverlay,
                    onInsertImage = onApplyImageOverlay
                )
            }
            10 -> {
                PdfCropPanel(
                    pdfFilePath = doc.localFilePath,
                    pageCount = doc.pageCount,
                    isId = isId,
                    onApplyCrop = onCropPdf
                )
            }
        }
        }

        // Complete 5-Category PDF Editor Bar (Edit | Annotate | Sign | Fill out | Pages) + Sub-Tool Strip (Image 5)
        val curCategory = selectedCategory
        val subTools = when (curCategory) {
            0 -> listOf(
                Triple(3, VseIcons.PenDraw, if (isId) "Edit teks" else "Edit text"),
                Triple(11, com.vse.files.ui.components.ToolIcons.PdfToText, if (isId) "Tambah teks" else "Add text"),
                Triple(9, com.vse.files.ui.components.ToolIcons.ImageToPdf, if (isId) "Gambar/Tgl" else "Image/Date")
            )
            1 -> listOf(
                Triple(8, VseIcons.Highlighter, if (isId) "Coret" else "Draw"),
                Triple(9, com.vse.files.ui.components.ToolIcons.CropFrame, if (isId) "Bentuk" else "Shapes"),
                Triple(4, com.vse.files.ui.components.ToolIcons.RedactBar, if (isId) "Redaksi" else "Redact"),
                Triple(6, VseIcons.FileDoc, if (isId) "Catatan" else "Notes"),
                Triple(1, com.vse.files.ui.components.ToolIcons.WatermarkStamp, if (isId) "Stempel" else "Stamp")
            )
            2 -> emptyList()
            3 -> listOf(
                Triple(5, com.vse.files.ui.components.ToolIcons.FormCheck, if (isId) "Formulir" else "AcroForm"),
                Triple(7, VseIcons.Lock, if (isId) "Kunci" else "Lock/Unlock")
            )
            else -> listOf(
                Triple(0, VseIcons.GridTools, if (isId) "Atur Hal" else "Organize"),
                Triple(10, com.vse.files.ui.components.ToolIcons.CropFrame, if (isId) "Potong" else "Crop")
            )
        }

        Surface(color = p.panel, shadowElevation = 4.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (subTools.isNotEmpty()) {
                    HorizontalDivider(color = p.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(p.surfaceAlt.copy(alpha = 0.65f))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        subTools.forEach { (idx, ico, lbl) ->
                            val selected = activeTab == idx
                            Surface(
                                color = if (selected) p.ink else p.panel,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) p.ink else p.border),
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { activeTab = idx }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Icon(ico, contentDescription = null, tint = if (selected) p.bg else p.ink, modifier = Modifier.size(15.dp))
                                    Text(lbl, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (selected) p.bg else p.ink, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = p.border)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val categories = listOf(
                        Triple(0, 3, (if (isId) "Edit" else "Edit") to VseIcons.PenDraw),
                        Triple(1, 8, (if (isId) "Anotasi" else "Annotate") to VseIcons.Highlighter),
                        Triple(2, 2, (if (isId) "Tanda" else "Sign") to com.vse.files.ui.components.ToolIcons.SignNib),
                        Triple(3, 5, (if (isId) "Isi Form" else "Fill out") to com.vse.files.ui.components.ToolIcons.FormCheck),
                        Triple(4, 0, (if (isId) "Halaman" else "Pages") to VseIcons.GridTools)
                    )
                    categories.forEach { (catIdx, defaultTab, labelIcon) ->
                        val active = curCategory == catIdx
                        val tint = if (active) p.accentInk else p.mute
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) p.accent.copy(alpha = 0.1f) else Color.Transparent)
                                .clickable {
                                    selectedCategory = catIdx
                                    activeTab = defaultTab
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(labelIcon.second, contentDescription = labelIcon.first, tint = tint, modifier = Modifier.size(20.dp))
                            Text(labelIcon.first, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = tint, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private sealed interface EditableWordItem {
    data class Heading(
        val level: Int,
        val text: String,
        val colorHex: String? = null,
        val originalText: String = text,
        val originalRuns: List<TextRun> = emptyList()
    ) : EditableWordItem
    data class Paragraph(
        val style: Int, // 0=body, 1=bullet, 2=numbered
        val text: String,
        val indentLevel: Int = 0,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val fontSizeSp: Float? = null,
        val colorHex: String? = null,
        val originalStyle: Int = style,
        val originalText: String = text,
        val originalRuns: List<TextRun> = emptyList()
    ) : EditableWordItem
    data class Table(val rows: List<List<String>>) : EditableWordItem
    data class Picture(
        val name: String,
        val bytes: ByteArray,
        val wrapMode: ImageWrapMode = ImageWrapMode.INLINE,
        val align: String = "left",
        val widthPercent: Float = 100f
    ) : EditableWordItem {
        override fun equals(other: Any?): Boolean = other is Picture && name == other.name &&
            wrapMode == other.wrapMode && align == other.align && widthPercent == other.widthPercent &&
            bytes.contentEquals(other.bytes)
        override fun hashCode(): Int = 31 * (31 * name.hashCode() + wrapMode.hashCode()) + bytes.contentHashCode()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordEditorView(
    doc: ParsedDocument.WordDoc,
    strings: AppStrings,
    isId: Boolean = false,
    initialRibbonTab: Int = 0,
    library: List<LibraryEntry> = emptyList(),
    onDirtyChange: (Boolean) -> Unit = {},
    onExportMailMerge: (List<WordBlock>, WordExtraMeta, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onSaveWordWithMeta: ((List<WordBlock>, WordExtraMeta) -> Unit)? = null,
    onSaveWord: (List<WordBlock>) -> Unit
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val items = remember(doc) {
        doc.blocks.map { blk ->
            when (blk) {
                is WordBlock.Heading -> {
                    val txt = blk.runs.joinToString("") { it.text }
                    EditableWordItem.Heading(blk.level, txt, blk.runs.firstOrNull()?.colorHex, txt, blk.runs)
                }
                is WordBlock.Paragraph -> {
                    val st = when {
                        blk.isBullet -> 1
                        blk.listIndex != null -> 2
                        else -> 0
                    }
                    val txt = blk.runs.joinToString("") { it.text }
                    EditableWordItem.Paragraph(
                        style = st,
                        text = txt,
                        indentLevel = blk.indentLevel,
                        bold = blk.runs.isNotEmpty() && blk.runs.all { it.bold },
                        italic = blk.runs.isNotEmpty() && blk.runs.all { it.italic },
                        underline = blk.runs.isNotEmpty() && blk.runs.all { it.underline },
                        fontSizeSp = blk.runs.firstOrNull()?.fontSizeSp,
                        colorHex = blk.runs.firstOrNull()?.colorHex,
                        originalStyle = st,
                        originalText = txt,
                        originalRuns = blk.runs
                    )
                }
                is WordBlock.Table -> EditableWordItem.Table(blk.rows)
                is WordBlock.EmbeddedImage -> EditableWordItem.Picture(blk.name, blk.bytes, blk.wrapMode, blk.align, blk.widthPercent)
            }
        }.toMutableStateList()
    }

    // Desktop-parity Word metadata state (Header/Footer, Footnotes, Track Changes, Rich-span selection)
    var headerText by remember(doc) { mutableStateOf(doc.headerText) }
    var footerText by remember(doc) { mutableStateOf(doc.footerText) }
    var showPageNumbers by remember(doc) { mutableStateOf(doc.showPageNumberInFooter) }
    val footnotes = remember(doc) { doc.footnotes.toMutableStateList() }
    var trackChangesMode by remember { mutableStateOf(false) }
    var activeSelection by remember { mutableStateOf(TextRange.Zero) }
    fun buildExtraMeta(): WordExtraMeta = WordExtraMeta(headerText, footerText, showPageNumbers, footnotes.toList())

    // WordCraft Undo / Redo history + Ribbon state
    val undoStack = remember { mutableStateListOf<List<EditableWordItem>>() }
    val redoStack = remember { mutableStateListOf<List<EditableWordItem>>() }
    var activeIdx by remember { mutableIntStateOf(0) }
    var ribbonTab by remember(doc.meta.sourceUri, initialRibbonTab) { mutableIntStateOf(initialRibbonTab) } // 0=Home, 1=Insert, 2=Outline, 3=Find, 4=Layout, 5=Track, 6=Mail Merge
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var findFeedback by remember { mutableStateOf<String?>(null) }

    fun pushUndo() {
        undoStack.add(items.toList())
        if (undoStack.size > 30) undoStack.removeAt(0)
        redoStack.clear()
        onDirtyChange(true)
    }

    val totalWords = remember(items.toList()) {
        items.sumOf { it ->
            val t = when (it) {
                is EditableWordItem.Heading -> it.text
                is EditableWordItem.Paragraph -> it.text
                is EditableWordItem.Table -> it.rows.flatten().joinToString(" ")
                is EditableWordItem.Picture -> ""
            }.trim()
            if (t.isEmpty()) 0 else t.split(Regex("\\s+")).size
        }
    }
    val totalChars = remember(items.toList()) {
        items.sumOf {
            when (it) {
                is EditableWordItem.Heading -> it.text.length
                is EditableWordItem.Paragraph -> it.text.length
                is EditableWordItem.Table -> it.rows.flatten().sumOf { c -> c.length }
                is EditableWordItem.Picture -> 0
            }
        }
    }

    fun toWordBlocks(): List<WordBlock> {
        var listCounter = 0
        return items.map { item ->
            when (item) {
                is EditableWordItem.Heading -> {
                    listCounter = 0
                    val preservedRuns = if (item.originalRuns.isNotEmpty() && item.text == item.originalText && item.colorHex == item.originalRuns.firstOrNull()?.colorHex) {
                        item.originalRuns
                    } else {
                        listOf(TextRun(item.text, bold = true, colorHex = item.colorHex))
                    }
                    WordBlock.Heading(item.level, preservedRuns)
                }
                is EditableWordItem.Paragraph -> {
                    val origAllBold = item.originalRuns.isNotEmpty() && item.originalRuns.all { it.bold }
                    val origAllItalic = item.originalRuns.isNotEmpty() && item.originalRuns.all { it.italic }
                    val origAllUnder = item.originalRuns.isNotEmpty() && item.originalRuns.all { it.underline }
                    val preservedRuns = if (
                        item.originalRuns.isNotEmpty() &&
                        item.text == item.originalText &&
                        item.bold == origAllBold &&
                        item.italic == origAllItalic &&
                        item.underline == origAllUnder &&
                        item.fontSizeSp == item.originalRuns.firstOrNull()?.fontSizeSp &&
                        item.colorHex == item.originalRuns.firstOrNull()?.colorHex
                    ) {
                        item.originalRuns
                    } else {
                        listOf(
                            TextRun(
                                text = item.text,
                                bold = item.bold,
                                italic = item.italic,
                                underline = item.underline,
                                colorHex = item.colorHex,
                                fontSizeSp = item.fontSizeSp
                            )
                        )
                    }
                    when (item.style) {
                        1 -> { listCounter = 0; WordBlock.Paragraph(preservedRuns, isBullet = true, indentLevel = item.indentLevel) }
                        2 -> { listCounter++; WordBlock.Paragraph(preservedRuns, listIndex = listCounter, indentLevel = item.indentLevel) }
                        else -> { listCounter = 0; WordBlock.Paragraph(preservedRuns, indentLevel = item.indentLevel) }
                    }
                }
                is EditableWordItem.Table -> { listCounter = 0; WordBlock.Table(item.rows) }
                is EditableWordItem.Picture -> {
                    listCounter = 0
                    WordBlock.EmbeddedImage(item.name, item.bytes, item.wrapMode, item.align, item.widthPercent)
                }
            }
        }
    }

    val activeItem = items.getOrNull(activeIdx)

    Column(modifier = Modifier.fillMaxSize()) {
        // WordCraft-style Ribbon Tabs + Undo/Redo + Save
        Surface(color = p.surfaceAlt) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val moreSelected = ribbonTab in listOf(2, 3, 5, 6)
                        listOf(
                            0 to (if (isId) "Edit" else "Edit"),
                            1 to strings.wordTabInsert,
                            4 to (if (isId) "Tata Letak" else "Layout"),
                            99 to (if (isId) "Lainnya" else "More")
                        ).forEach { (tabIdx, label) ->
                            val active = if (tabIdx == 99) moreSelected else ribbonTab == tabIdx
                            Surface(
                                color = if (active) p.ink else p.panel,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (active) p.ink else p.border),
                                modifier = Modifier.heightIn(min = 38.dp).clip(RoundedCornerShape(8.dp)).clickable {
                                    ribbonTab = if (tabIdx == 99) {
                                        if (moreSelected) ribbonTab else 3
                                    } else tabIdx
                                }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 11.dp)) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) p.bg else p.ink, maxLines = 1)
                                }
                            }
                        }
                    }
                    Surface(
                        color = p.panel,
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(7.dp)).clickable(enabled = undoStack.isNotEmpty()) {
                            redoStack.add(items.toList())
                            val prev = undoStack.removeAt(undoStack.lastIndex)
                            items.clear(); items.addAll(prev)
                        }
                    ) { Box(contentAlignment = Alignment.Center) { Text("↶", color = if (undoStack.isNotEmpty()) p.ink else p.mute.copy(0.3f), fontSize = 17.sp) } }
                    Surface(
                        color = p.panel,
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(7.dp)).clickable(enabled = redoStack.isNotEmpty()) {
                            undoStack.add(items.toList())
                            val nxt = redoStack.removeAt(redoStack.lastIndex)
                            items.clear(); items.addAll(nxt)
                        }
                    ) { Box(contentAlignment = Alignment.Center) { Text("↷", color = if (redoStack.isNotEmpty()) p.ink else p.mute.copy(0.3f), fontSize = 17.sp) } }
                    Button(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onDirtyChange(false)
                            val outBlocks = toWordBlocks()
                            val meta = buildExtraMeta()
                            if (onSaveWordWithMeta != null) onSaveWordWithMeta(outBlocks, meta) else onSaveWord(outBlocks)
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Icon(VseIcons.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.saveChanges, style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Active Ribbon Sub-bar
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                if (ribbonTab in listOf(2, 3, 5, 6)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(p.panel.copy(alpha = 0.6f))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            3 to strings.wordTabFind,
                            2 to strings.wordTabOutline,
                            5 to (if (isId) "Lacak Perubahan" else "Track Changes"),
                            6 to "Mail Merge"
                        ).forEach { (subIdx, subLbl) ->
                            val active = ribbonTab == subIdx
                            Surface(
                                color = if (active) p.accent else p.panel,
                                shape = RoundedCornerShape(7.dp),
                                border = BorderStroke(1.dp, if (active) p.accent else p.border),
                                modifier = Modifier.height(32.dp).clip(RoundedCornerShape(7.dp)).clickable { ribbonTab = subIdx }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Text(subLbl, style = MaterialTheme.typography.labelSmall, color = if (active) p.onAccent else p.ink, maxLines = 1)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = p.border.copy(alpha = 0.4f))
                }
                when (ribbonTab) {
                    0 -> {
                        // Home Ribbon: Styles Gallery + B / I / U / Size / Colors / Indent
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            fun applyStyle(kind: String) {
                                val cur = items.getOrNull(activeIdx) ?: return
                                pushUndo()
                                val text = when (cur) {
                                    is EditableWordItem.Heading -> cur.text
                                    is EditableWordItem.Paragraph -> cur.text
                                    else -> return
                                }
                                items[activeIdx] = when (kind) {
                                    "H1" -> EditableWordItem.Heading(1, text)
                                    "H2" -> EditableWordItem.Heading(2, text)
                                    "H3" -> EditableWordItem.Heading(3, text)
                                    "BULLET" -> EditableWordItem.Paragraph(1, text)
                                    "NUM" -> EditableWordItem.Paragraph(2, text)
                                    else -> EditableWordItem.Paragraph(0, text)
                                }
                            }
                            listOf("P" to strings.wordTextLabel, "H1" to "H1", "H2" to "H2", "H3" to "H3", "BULLET" to "•", "NUM" to "1.").forEach { (k, lbl) ->
                                val isCur = when (activeItem) {
                                    is EditableWordItem.Heading -> k == "H${activeItem.level}"
                                    is EditableWordItem.Paragraph -> (k == "P" && activeItem.style == 0) || (k == "BULLET" && activeItem.style == 1) || (k == "NUM" && activeItem.style == 2)
                                    else -> false
                                }
                                Surface(
                                    color = if (isCur) p.ink else p.panel,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, if (isCur) p.ink else p.border),
                                    modifier = Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(6.dp)).clickable { applyStyle(k) }
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                                        Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (isCur) p.bg else p.ink)
                                    }
                                }
                            }
                            Box(modifier = Modifier.width(1.dp).height(24.dp).background(p.border))
                            if (activeItem is EditableWordItem.Paragraph) {
                                // B / I / U (applies to selected substring range when text is highlighted!)
                                fun applyParagraphSpan(transform: (TextRun) -> TextRun) {
                                    pushUndo()
                                    val baseRuns = if (activeItem.originalRuns.isNotEmpty() && activeItem.text == activeItem.originalText) {
                                        activeItem.originalRuns
                                    } else {
                                        listOf(TextRun(activeItem.text, activeItem.bold, activeItem.italic, activeItem.underline, activeItem.fontSizeSp, activeItem.colorHex))
                                    }
                                    val updatedRuns = applyRichSpanFormat(baseRuns, activeSelection.min, activeSelection.max, transform)
                                    items[activeIdx] = activeItem.copy(
                                        bold = updatedRuns.all { it.bold },
                                        italic = updatedRuns.all { it.italic },
                                        underline = updatedRuns.all { it.underline },
                                        originalText = activeItem.text,
                                        originalRuns = updatedRuns
                                    )
                                }
                                Surface(
                                    color = if (activeItem.bold) p.ink else p.panel,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, p.border),
                                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).clickable {
                                        if (activeSelection.length > 0) applyParagraphSpan { it.copy(bold = !it.bold) }
                                        else { pushUndo(); items[activeIdx] = activeItem.copy(bold = !activeItem.bold) }
                                    }
                                ) { Box(contentAlignment = Alignment.Center) { Text("B", fontWeight = FontWeight.Bold, color = if (activeItem.bold) p.bg else p.ink) } }
                                Surface(
                                    color = if (activeItem.italic) p.ink else p.panel,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, p.border),
                                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).clickable {
                                        if (activeSelection.length > 0) applyParagraphSpan { it.copy(italic = !it.italic) }
                                        else { pushUndo(); items[activeIdx] = activeItem.copy(italic = !activeItem.italic) }
                                    }
                                ) { Box(contentAlignment = Alignment.Center) { Text("I", fontStyle = FontStyle.Italic, fontFamily = FontFamily.Serif, color = if (activeItem.italic) p.bg else p.ink) } }
                                Surface(
                                    color = if (activeItem.underline) p.ink else p.panel,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, p.border),
                                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).clickable {
                                        if (activeSelection.length > 0) applyParagraphSpan { it.copy(underline = !it.underline) }
                                        else { pushUndo(); items[activeIdx] = activeItem.copy(underline = !activeItem.underline) }
                                    }
                                ) { Box(contentAlignment = Alignment.Center) { Text("U", textDecoration = TextDecoration.Underline, color = if (activeItem.underline) p.bg else p.ink) } }
                                // Font size - / +
                                Surface(
                                    color = p.panel, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, p.border),
                                    modifier = Modifier.height(36.dp).clip(RoundedCornerShape(6.dp)).clickable {
                                        pushUndo(); val next = ((activeItem.fontSizeSp ?: 12f) - 1f).coerceIn(8f, 32f); items[activeIdx] = activeItem.copy(fontSizeSp = next)
                                    }
                                ) { Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) { Text("A−", style = MaterialTheme.typography.labelMedium, color = p.ink) } }
                                Surface(
                                    color = p.panel, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, p.border),
                                    modifier = Modifier.height(36.dp).clip(RoundedCornerShape(6.dp)).clickable {
                                        pushUndo(); val next = ((activeItem.fontSizeSp ?: 12f) + 1f).coerceIn(8f, 32f); items[activeIdx] = activeItem.copy(fontSizeSp = next)
                                    }
                                ) { Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) { Text("A+", style = MaterialTheme.typography.labelMedium, color = p.ink) } }
                                // Indent out / in
                                Surface(
                                    color = p.panel, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, p.border),
                                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).clickable {
                                        if (activeItem.indentLevel > 0) { pushUndo(); items[activeIdx] = activeItem.copy(indentLevel = activeItem.indentLevel - 1) }
                                    }
                                ) { Box(contentAlignment = Alignment.Center) { Text("⇤", color = p.ink) } }
                                Surface(
                                    color = p.panel, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, p.border),
                                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).clickable {
                                        if (activeItem.indentLevel < 4) { pushUndo(); items[activeIdx] = activeItem.copy(indentLevel = activeItem.indentLevel + 1) }
                                    }
                                ) { Box(contentAlignment = Alignment.Center) { Text("⇥", color = p.ink) } }
                            }
                            if (activeItem is EditableWordItem.Paragraph || activeItem is EditableWordItem.Heading) {
                                EDITOR_SWATCHES.forEach { (hex, col) ->
                                    val curHex = when (activeItem) {
                                        is EditableWordItem.Paragraph -> activeItem.colorHex
                                        is EditableWordItem.Heading -> activeItem.colorHex
                                        else -> null
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(col)
                                            .border(if (curHex.equals(hex, true)) 2.5.dp else 1.dp, if (curHex.equals(hex, true)) p.accent else p.border, CircleShape)
                                            .clickable {
                                                pushUndo()
                                                items[activeIdx] = when (activeItem) {
                                                    is EditableWordItem.Paragraph -> {
                                                        if (activeSelection.length > 0) {
                                                            val baseRuns = if (activeItem.originalRuns.isNotEmpty() && activeItem.text == activeItem.originalText) {
                                                                activeItem.originalRuns
                                                            } else {
                                                                listOf(TextRun(activeItem.text, activeItem.bold, activeItem.italic, activeItem.underline, activeItem.fontSizeSp, activeItem.colorHex))
                                                            }
                                                            val nextRuns = applyRichSpanFormat(baseRuns, activeSelection.min, activeSelection.max) { it.copy(colorHex = hex) }
                                                            activeItem.copy(originalText = activeItem.text, originalRuns = nextRuns)
                                                        } else {
                                                            activeItem.copy(colorHex = hex)
                                                        }
                                                    }
                                                    is EditableWordItem.Heading -> activeItem.copy(colorHex = hex)
                                                    else -> activeItem
                                                }
                                            }
                                    )
                                }
                            }
                        }
                    }
                    1 -> {
                        // Insert Ribbon
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                strings.addHeading to { items.add(EditableWordItem.Heading(2, "")) },
                                strings.addBlock to { items.add(EditableWordItem.Paragraph(0, "")) },
                                strings.wordBulletLabel to { items.add(EditableWordItem.Paragraph(1, "")) },
                                strings.wordListLabel to { items.add(EditableWordItem.Paragraph(2, "")) },
                                strings.addTable to { items.add(EditableWordItem.Table(listOf(listOf("${strings.colPrefix} A", "${strings.colPrefix} B"), listOf("", "")))) }
                            ).forEach { (label, action) ->
                                OutlinedButton(
                                    onClick = { pushUndo(); action(); activeIdx = items.lastIndex; scope.launch { listState.animateScrollToItem(items.lastIndex) } },
                                    shape = RoundedCornerShape(7.dp),
                                    border = BorderStroke(1.dp, p.border),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier.heightIn(min = 38.dp)
                                ) { Text(label, style = MaterialTheme.typography.labelMedium, color = p.ink, maxLines = 1) }
                            }
                        }
                    }
                    2 -> {
                        // Outline / Navigation Pane (jump to headings)
                        val headings = items.mapIndexedNotNull { i, it -> if (it is EditableWordItem.Heading && it.text.isNotBlank()) i to it else null }
                        if (headings.isEmpty()) {
                            Text(strings.wordNoHeadings, style = MaterialTheme.typography.labelSmall, color = p.mute, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                headings.forEach { (bIdx, hd) ->
                                    Surface(
                                        color = if (activeIdx == bIdx) p.accent else p.panel,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, p.border),
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                            activeIdx = bIdx
                                            scope.launch { listState.animateScrollToItem(bIdx) }
                                        }
                                    ) {
                                        Text(
                                            text = "H${hd.level} · ${hd.text.take(28)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (activeIdx == bIdx) p.onAccent else p.ink,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    3 -> {
                        // Find & Replace Ribbon
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.weight(1f).background(p.panel, RoundedCornerShape(6.dp)).border(1.dp, p.border, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 8.dp)) {
                                    if (findQuery.isEmpty()) Text(strings.wordFindHint, style = MaterialTheme.typography.bodySmall, color = p.mute)
                                    BasicTextField(value = findQuery, onValueChange = { findQuery = it; findFeedback = null }, singleLine = true, textStyle = MaterialTheme.typography.bodySmall.copy(color = p.ink), cursorBrush = SolidColor(p.accent), modifier = Modifier.fillMaxWidth())
                                }
                                Box(modifier = Modifier.weight(1f).background(p.panel, RoundedCornerShape(6.dp)).border(1.dp, p.border, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 8.dp)) {
                                    if (replaceQuery.isEmpty()) Text(strings.wordReplaceHint, style = MaterialTheme.typography.bodySmall, color = p.mute)
                                    BasicTextField(value = replaceQuery, onValueChange = { replaceQuery = it }, singleLine = true, textStyle = MaterialTheme.typography.bodySmall.copy(color = p.ink), cursorBrush = SolidColor(p.accent), modifier = Modifier.fillMaxWidth())
                                }
                                Button(
                                    onClick = {
                                        val q = findQuery
                                        if (q.isNotEmpty()) {
                                            pushUndo()
                                            var count = 0
                                            for (i in items.indices) {
                                                val it = items[i]
                                                when (it) {
                                                    is EditableWordItem.Heading -> {
                                                        val c = Regex.escape(q).toRegex(RegexOption.IGNORE_CASE).findAll(it.text).count()
                                                        if (c > 0) {
                                                            count += c
                                                            items[i] = it.copy(text = it.text.replace(q, replaceQuery, ignoreCase = true))
                                                        }
                                                    }
                                                    is EditableWordItem.Paragraph -> {
                                                        val c = Regex.escape(q).toRegex(RegexOption.IGNORE_CASE).findAll(it.text).count()
                                                        if (c > 0) {
                                                            count += c
                                                            items[i] = it.copy(text = it.text.replace(q, replaceQuery, ignoreCase = true))
                                                        }
                                                    }
                                                    is EditableWordItem.Table -> {
                                                        val newRows = it.rows.map { row ->
                                                            row.map { cell ->
                                                                val c = Regex.escape(q).toRegex(RegexOption.IGNORE_CASE).findAll(cell).count()
                                                                if (c > 0) { count += c; cell.replace(q, replaceQuery, ignoreCase = true) } else cell
                                                            }
                                                        }
                                                        items[i] = it.copy(rows = newRows)
                                                    }
                                                    is EditableWordItem.Picture -> Unit
                                                }
                                            }
                                            findFeedback = strings.wordReplacedMsg(count)
                                        }
                                    },
                                    enabled = findQuery.isNotEmpty(),
                                    shape = RoundedCornerShape(6.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier.heightIn(min = 38.dp)
                                ) { Text(strings.wordReplaceAll, style = MaterialTheme.typography.labelSmall) }
                            }
                            findFeedback?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = p.accentInk)
                            }
                        }
                    }
                    4 -> {
                        WordLayoutPanel(
                            headerText = headerText,
                            footerText = footerText,
                            showPageNumbers = showPageNumbers,
                            footnotes = footnotes.toList(),
                            isId = isId,
                            onHeaderChange = { headerText = it; onDirtyChange(true) },
                            onFooterChange = { footerText = it; onDirtyChange(true) },
                            onTogglePageNumbers = { showPageNumbers = it; onDirtyChange(true) },
                            onAddFootnote = { txt ->
                                val nextId = (footnotes.maxOfOrNull { it.id } ?: 0) + 1
                                footnotes.add(WordFootnote(nextId, txt))
                                onDirtyChange(true)
                            },
                            onUpdateFootnote = { id, txt ->
                                val i = footnotes.indexOfFirst { it.id == id }
                                if (i >= 0) { footnotes[i] = footnotes[i].copy(text = txt); onDirtyChange(true) }
                            },
                            onDeleteFootnote = { id ->
                                footnotes.removeAll { it.id == id }
                                onDirtyChange(true)
                            }
                        )
                    }
                    5 -> {
                        fun mutateRunChange(bIdx: Int, rIdx: Int, accept: Boolean) {
                            val cur = items.getOrNull(bIdx) ?: return
                            pushUndo()
                            val runs = when (cur) {
                                is EditableWordItem.Heading -> cur.originalRuns
                                is EditableWordItem.Paragraph -> cur.originalRuns
                                else -> return
                            }
                            val newRuns = runs.mapIndexedNotNull { i, r ->
                                if (i != rIdx) r
                                else when (r.changeType) {
                                    ChangeType.INSERT -> if (accept) r.copy(changeType = ChangeType.NONE) else null
                                    ChangeType.DELETE -> if (accept) null else r.copy(changeType = ChangeType.NONE)
                                    ChangeType.NONE -> r
                                }
                            }
                            val nextText = newRuns.joinToString("") { it.text }
                            items[bIdx] = when (cur) {
                                is EditableWordItem.Heading -> cur.copy(text = nextText, originalText = nextText, originalRuns = newRuns)
                                is EditableWordItem.Paragraph -> cur.copy(text = nextText, originalText = nextText, originalRuns = newRuns)
                                else -> cur
                            }
                        }
                        fun resolveAllChanges(accept: Boolean) {
                            pushUndo()
                            for (bIdx in items.indices) {
                                val cur = items[bIdx]
                                val runs = when (cur) {
                                    is EditableWordItem.Heading -> cur.originalRuns
                                    is EditableWordItem.Paragraph -> cur.originalRuns
                                    else -> continue
                                }
                                if (runs.none { it.changeType != ChangeType.NONE }) continue
                                val newRuns = runs.mapNotNull { r ->
                                    when (r.changeType) {
                                        ChangeType.INSERT -> if (accept) r.copy(changeType = ChangeType.NONE) else null
                                        ChangeType.DELETE -> if (accept) null else r.copy(changeType = ChangeType.NONE)
                                        ChangeType.NONE -> r
                                    }
                                }
                                val nextText = newRuns.joinToString("") { it.text }
                                items[bIdx] = when (cur) {
                                    is EditableWordItem.Heading -> cur.copy(text = nextText, originalText = nextText, originalRuns = newRuns)
                                    is EditableWordItem.Paragraph -> cur.copy(text = nextText, originalText = nextText, originalRuns = newRuns)
                                    else -> cur
                                }
                            }
                        }
                        WordTrackChangesPanel(
                            trackModeEnabled = trackChangesMode,
                            blocks = toWordBlocks(),
                            isId = isId,
                            onToggleTrackMode = { trackChangesMode = it },
                            onAcceptChange = { b, r -> mutateRunChange(b, r, true) },
                            onRejectChange = { b, r -> mutateRunChange(b, r, false) },
                            onAcceptAll = { resolveAllChanges(true) },
                            onRejectAll = { resolveAllChanges(false) }
                        )
                    }
                    6 -> {
                        WordMailMergePanel(
                            blocks = toWordBlocks(),
                            headerText = headerText,
                            footerText = footerText,
                            library = library,
                            isId = isId,
                            onRunMerge = { dataUri, dataName, asZip ->
                                onExportMailMerge(toWordBlocks(), buildExtraMeta(), dataUri, dataName, asZip)
                            }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = p.border)

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(items) { idx, item ->
                val isSelectedBlock = idx == activeIdx
                Surface(
                    color = p.panel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (isSelectedBlock) 1.5.dp else 1.dp, if (isSelectedBlock) p.accent.copy(alpha = 0.65f) else p.border),
                    modifier = Modifier.fillMaxWidth().clickable { activeIdx = idx }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val badgeLabel = when (item) {
                                is EditableWordItem.Heading -> "H${item.level}"
                                is EditableWordItem.Paragraph -> when (item.style) {
                                    1 -> strings.wordBulletLabel
                                    2 -> strings.wordListLabel
                                    else -> strings.wordTextLabel
                                }
                                is EditableWordItem.Table -> strings.wordTableLabel
                                is EditableWordItem.Picture -> item.name
                            }
                            Text(badgeLabel, style = MaterialTheme.typography.labelMedium, color = if (isSelectedBlock) p.accentInk else p.mute, maxLines = 1)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { pushUndo(); items.add(idx + 1, item); activeIdx = idx + 1 },
                                    modifier = Modifier.size(36.dp)
                                ) { Icon(VseIcons.ContentCopy, strings.pdfDuplicateLabel, tint = p.ink, modifier = Modifier.size(15.dp)) }
                                IconButton(
                                    onClick = { if (idx > 0) { pushUndo(); val m = items.removeAt(idx); items.add(idx - 1, m); activeIdx = idx - 1 } },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(36.dp)
                                ) { Icon(VseIcons.ArrowUp, strings.moveUpDesc, tint = if (idx > 0) p.ink else p.mute.copy(0.3f), modifier = Modifier.size(16.dp)) }
                                IconButton(
                                    onClick = { if (idx < items.lastIndex) { pushUndo(); val m = items.removeAt(idx); items.add(idx + 1, m); activeIdx = idx + 1 } },
                                    enabled = idx < items.lastIndex,
                                    modifier = Modifier.size(36.dp)
                                ) { Icon(VseIcons.ArrowDown, strings.moveDownDesc, tint = if (idx < items.lastIndex) p.ink else p.mute.copy(0.3f), modifier = Modifier.size(16.dp)) }
                                IconButton(
                                    onClick = { pushUndo(); items.removeAt(idx); if (activeIdx >= items.size) activeIdx = (items.size - 1).coerceAtLeast(0) },
                                    modifier = Modifier.size(36.dp)
                                ) { Icon(VseIcons.Delete, strings.delete, tint = p.accentInk, modifier = Modifier.size(16.dp)) }
                            }
                        }

                        when (item) {
                            is EditableWordItem.Heading -> {
                                val hColor = item.colorHex?.let { runCatching { Color(android.graphics.Color.parseColor("#${it.removePrefix("#")}")) }.getOrNull() } ?: p.ink
                                BasicTextField(
                                    value = item.text,
                                    onValueChange = { items[idx] = item.copy(text = it); onDirtyChange(true) },
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Serif,
                                        fontSize = when (item.level) { 1 -> 20.sp; 2 -> 17.sp; else -> 15.sp },
                                        color = hColor
                                    ),
                                    cursorBrush = SolidColor(p.accent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { if (it.isFocused) activeIdx = idx }
                                        .background(p.surfaceAlt, RoundedCornerShape(6.dp))
                                        .padding(10.dp)
                                )
                            }
                            is EditableWordItem.Paragraph -> {
                                val hasMixedInlineStyles = item.originalRuns.size > 1 && (
                                    item.originalRuns.any { it.bold } != item.originalRuns.all { it.bold } ||
                                        item.originalRuns.any { it.italic } != item.originalRuns.all { it.italic } ||
                                        item.originalRuns.any { it.underline } != item.originalRuns.all { it.underline } ||
                                        item.originalRuns.any { it.changeType != ChangeType.NONE } ||
                                        item.originalRuns.map { it.colorHex }.distinct().size > 1
                                    )
                                val pColor = item.colorHex?.let { runCatching { Color(android.graphics.Color.parseColor("#${it.removePrefix("#")}")) }.getOrNull() } ?: p.ink
                                var tfv by remember(idx, item.text) { mutableStateOf(TextFieldValue(item.text, if (idx == activeIdx) activeSelection else TextRange.Zero)) }
                                BasicTextField(
                                    value = tfv,
                                    onValueChange = { next ->
                                        val prevText = item.text
                                        tfv = next
                                        if (idx == activeIdx) activeSelection = next.selection
                                        if (next.text != prevText) {
                                            if (trackChangesMode && next.text.length > prevText.length) {
                                                val diffStart = next.text.commonPrefixWith(prevText).length
                                                val added = next.text.substring(diffStart, (diffStart + (next.text.length - prevText.length)).coerceAtMost(next.text.length))
                                                val before = next.text.substring(0, diffStart)
                                                val after = next.text.substring((diffStart + added.length).coerceAtMost(next.text.length))
                                                val trackedRuns = buildList {
                                                    if (before.isNotEmpty()) add(TextRun(before, item.bold, item.italic, item.underline, item.fontSizeSp, item.colorHex))
                                                    if (added.isNotEmpty()) add(TextRun(added, item.bold, item.italic, item.underline, item.fontSizeSp, item.colorHex, ChangeType.INSERT, "VSE User"))
                                                    if (after.isNotEmpty()) add(TextRun(after, item.bold, item.italic, item.underline, item.fontSizeSp, item.colorHex))
                                                }
                                                items[idx] = item.copy(text = next.text, originalText = next.text, originalRuns = trackedRuns)
                                            } else {
                                                items[idx] = item.copy(text = next.text)
                                            }
                                            onDirtyChange(true)
                                        }
                                    },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = pColor,
                                        fontWeight = if (item.bold) FontWeight.Bold else FontWeight.Normal,
                                        fontStyle = if (item.italic) FontStyle.Italic else FontStyle.Normal,
                                        textDecoration = if (item.underline) TextDecoration.Underline else TextDecoration.None,
                                        fontSize = (item.fontSizeSp ?: 14f).coerceIn(11f, 26f).sp
                                    ),
                                    cursorBrush = SolidColor(p.accent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = (item.indentLevel * 12).dp)
                                        .onFocusChanged { if (it.isFocused) activeIdx = idx }
                                        .background(p.surfaceAlt, RoundedCornerShape(6.dp))
                                        .padding(10.dp)
                                )
                                if (hasMixedInlineStyles) {
                                    Text(
                                        text = buildRichAnnotatedString(item.originalRuns, pColor),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                            .background(p.panel, RoundedCornerShape(6.dp))
                                            .border(0.5.dp, p.border, RoundedCornerShape(6.dp))
                                            .padding(8.dp)
                                    )
                                }
                            }
                            is EditableWordItem.Table -> {
                                val colCount = item.rows.maxOfOrNull { it.size } ?: 1
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    item.rows.forEachIndexed { rIdx, row ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            for (cIdx in 0 until colCount) {
                                                val valStr = row.getOrElse(cIdx) { "" }
                                                BasicTextField(
                                                    value = valStr,
                                                    onValueChange = { nextVal ->
                                                        val newRows = item.rows.mapIndexed { r2, rList ->
                                                            if (r2 != rIdx) rList
                                                            else List(colCount) { c2 -> if (c2 == cIdx) nextVal else rList.getOrElse(c2) { "" } }
                                                        }
                                                        items[idx] = item.copy(rows = newRows)
                                                        onDirtyChange(true)
                                                    },
                                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                                                    cursorBrush = SolidColor(p.accent),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .background(p.surfaceAlt, RoundedCornerShape(4.dp))
                                                        .border(0.5.dp, p.border, RoundedCornerShape(4.dp))
                                                        .padding(8.dp)
                                                )
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val newRow = List(colCount) { "" }
                                                items[idx] = item.copy(rows = item.rows + listOf(newRow))
                                                onDirtyChange(true)
                                            },
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, p.border),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(strings.addTableRow, style = MaterialTheme.typography.labelMedium, color = p.ink)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val grown = item.rows.map { r -> List(colCount + 1) { c -> r.getOrElse(c) { "" } } }
                                                items[idx] = item.copy(rows = grown)
                                                onDirtyChange(true)
                                            },
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, p.border),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(strings.addColumn, style = MaterialTheme.typography.labelMedium, color = p.ink)
                                        }
                                        if (item.rows.size > 1) {
                                            OutlinedButton(
                                                onClick = {
                                                    items[idx] = item.copy(rows = item.rows.dropLast(1))
                                                    onDirtyChange(true)
                                                },
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, p.border),
                                                contentPadding = PaddingValues(horizontal = 10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(strings.removeRow, style = MaterialTheme.typography.labelMedium, color = p.accentInk)
                                            }
                                        }
                                    }
                                }
                            }
                            is EditableWordItem.Picture -> {
                                val bmp = remember(item.name, item.bytes) {
                                    UniversalFileLoader.decodeSampledBitmap(bytes = item.bytes, maxEdgePx = 720)?.asImageBitmap()
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = item.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(6.dp))
                                        )
                                    }
                                    WordImageWrapControls(
                                        block = WordBlock.EmbeddedImage(item.name, item.bytes, item.wrapMode, item.align, item.widthPercent),
                                        isId = isId,
                                        onChange = { nextImg ->
                                            pushUndo()
                                            items[idx] = item.copy(
                                                wrapMode = nextImg.wrapMode,
                                                align = nextImg.align,
                                                widthPercent = nextImg.widthPercent
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // WordCraft-style Live Status Bar (word & character count)
        HorizontalDivider(color = p.border)
        Surface(color = p.surfaceAlt, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.wordStatsLabel(totalWords, totalChars), style = MaterialTheme.typography.labelSmall, color = p.mute)
                Text("${items.size} ${strings.entriesUnit}", style = MaterialTheme.typography.labelSmall, color = p.mute)
            }
        }
    }
}

@Composable
fun SpreadsheetEditorView(
    doc: ParsedDocument.SpreadsheetDoc,
    strings: AppStrings,
    onDirtyChange: (Boolean) -> Unit = {},
    onSaveSpreadsheet: (List<SheetData>) -> Unit
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    val isId = strings.pageLabel.equals("hal", ignoreCase = true)
    var editableSheets by remember(doc) {
        val base = doc.sheets.ifEmpty {
            listOf(SheetData("Sheet1", 1, 1, listOf(listOf(SheetCell(0, 0, "")))))
        }
        mutableStateOf(base)
    }
    var activeIdx by remember(doc) { mutableIntStateOf(0) }
    val activeSheet = editableSheets.getOrNull(activeIdx) ?: editableSheets.first()
    val hasRichWorkbookFormatting = remember(doc) {
        doc.sheets.any { s ->
            s.styles.any { st -> st.fillHex != null || st.borders != null } ||
                s.mergedCells.isNotEmpty() || s.hyperlinkCount > 0 ||
                s.freezeRows > 0 || s.freezeCols > 0
        }
    }
    val isSparseReadOnly = activeSheet.rows.isEmpty() && activeSheet.sparseCells.isNotEmpty()
    var selRow by remember(doc, activeIdx) { mutableIntStateOf(0) }
    var selCol by remember(doc, activeIdx) { mutableIntStateOf(0) }
    val selCell = activeSheet.cellAt(selRow, selCol)
    val initialCellExpr = if (selCell?.formula != null) "=${selCell.formula}" else selCell?.displayValue.orEmpty()
    var cellInput by remember(selRow, selCol, activeIdx, selCell) {
        mutableStateOf(initialCellExpr)
    }

    fun updateActiveCell(rawValue: String) {
        if (isSparseReadOnly || rawValue == initialCellExpr) return
        val trimmed = rawValue.trim()
        val updatedRows = activeSheet.rows.mapIndexed { r, row ->
            if (r != selRow) row
            else List(activeSheet.maxCol) { c ->
                val old = row.getOrNull(c) ?: SheetCell(r, c, "")
                if (c != selCol) old
                else if (trimmed.startsWith("=")) {
                    val fBody = trimmed.removePrefix("=")
                    old.copy(displayValue = "", formula = fBody, isNumeric = true)
                } else {
                    val isNum = trimmed.toDoubleOrNull() != null
                    old.copy(displayValue = rawValue, formula = null, isNumeric = isNum)
                }
            }
        }
        val nextSheet = activeSheet.copy(rows = updatedRows)
        val nextList = editableSheets.mapIndexed { i, s -> if (i == activeIdx) nextSheet else s }
        editableSheets = DocumentSerializer.recalculateSheets(nextList)
        onDirtyChange(true)
    }

    fun commitThenSwitchCell(targetRow: Int, targetCol: Int) {
        updateActiveCell(cellInput)
        selRow = targetRow
        selCol = targetCol
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (editableSheets.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().background(p.surfaceAlt).horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                editableSheets.forEachIndexed { idx, s ->
                    val chosen = idx == activeIdx
                    Surface(
                        color = if (chosen) p.ink else p.panel,
                        border = BorderStroke(1.dp, if (chosen) p.ink else p.border),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                updateActiveCell(cellInput)
                                activeIdx = idx
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(s.name, style = MaterialTheme.typography.labelMedium, color = if (chosen) p.bg else p.ink)
                        }
                    }
                }
            }
        }

        if (hasRichWorkbookFormatting) {
            Surface(
                color = if (p.isDark) Color(0xFF2B2418) else Color(0xFFFFF8E1),
                border = BorderStroke(1.dp, if (p.isDark) Color(0xFF785A1D) else Color(0xFFF59E0B).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(VseIcons.Warning, null, tint = if (p.isDark) Color(0xFFFBBF24) else Color(0xFFB45309), modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isId) {
                            "Menyimpan edit sel akan menulis ulang file XLSX polos (warna, garis border, sel gabungan, tautan & freeze pane belum dipertahankan)."
                        } else {
                            "Saving cell edits writes a plain XLSX (colors, borders, merges, hyperlinks & freeze panes are not preserved on save)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (p.isDark) Color(0xFFFDE68A) else Color(0xFF78350F)
                    )
                }
            }
        }

        if (isSparseReadOnly) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = p.panel,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, p.border)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(VseIcons.Warning, null, tint = p.accentInk, modifier = Modifier.size(28.dp))
                        Text(
                            text = if (isId) "Sheet terlalu besar untuk editor mobile" else "Sheet too large for mobile cell editor",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.ink
                        )
                        Text(
                            text = if (isId) {
                                "Sheet ini (${activeSheet.maxRow} × ${activeSheet.maxCol}) melebihi batas aman 25.000 sel padat untuk pengeditan di HP. Gunakan mode Baca untuk melihat, zoom, dan mencari teks."
                            } else {
                                "This sheet (${activeSheet.maxRow} × ${activeSheet.maxCol}) exceeds the 25,000-cell safe editing cap on mobile. Use Read mode to view, zoom, and search."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = p.mute
                        )
                    }
                }
            }
            return@Column
        }

        Surface(color = p.panel) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(color = p.accentInk.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                        Text(
                            "${SpreadsheetEngine.columnLabel(selCol)}${selRow + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = p.accentInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        )
                    }
                    Surface(
                        color = p.surfaceAlt,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (cellInput.isEmpty()) {
                                Text(strings.cellFormulaHint, style = MaterialTheme.typography.bodyMedium, color = p.mute, maxLines = 1)
                            }
                            BasicTextField(
                                value = cellInput,
                                onValueChange = {
                                    cellInput = it
                                    onDirtyChange(true)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { updateActiveCell(cellInput) }),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                                cursorBrush = SolidColor(p.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            updateActiveCell(cellInput)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(p.ink, RoundedCornerShape(8.dp))
                    ) {
                        Icon(VseIcons.Check, strings.applyCellLabel, tint = p.bg, modifier = Modifier.size(18.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                updateActiveCell(cellInput)
                                val rIdx = activeSheet.rows.size
                                val newRow = List(activeSheet.maxCol) { c -> SheetCell(rIdx, c, "") }
                                val next = activeSheet.copy(maxRow = rIdx + 1, rows = activeSheet.rows + listOf(newRow))
                                editableSheets = editableSheets.mapIndexed { i, s -> if (i == activeIdx) next else s }
                                onDirtyChange(true)
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, p.border),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.addTableRow, style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.SansSerif), color = p.ink)
                        }
                        OutlinedButton(
                            onClick = {
                                updateActiveCell(cellInput)
                                val newColCount = activeSheet.maxCol + 1
                                val grownRows = activeSheet.rows.mapIndexed { r, row ->
                                    List(newColCount) { c -> row.getOrNull(c) ?: SheetCell(r, c, "") }
                                }
                                val next = activeSheet.copy(maxCol = newColCount, rows = grownRows)
                                editableSheets = editableSheets.mapIndexed { i, s -> if (i == activeIdx) next else s }
                                onDirtyChange(true)
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, p.border),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.addColumn, style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.SansSerif), color = p.ink)
                        }
                        if (activeSheet.rows.size > 1) {
                            OutlinedButton(
                                onClick = {
                                    updateActiveCell(cellInput)
                                    val updatedSheet = editableSheets.getOrNull(activeIdx) ?: activeSheet
                                    val trimmedRows = updatedSheet.rows.dropLast(1)
                                    val next = updatedSheet.copy(maxRow = trimmedRows.size, rows = trimmedRows)
                                    if (selRow >= trimmedRows.size) selRow = trimmedRows.lastIndex
                                    editableSheets = DocumentSerializer.recalculateSheets(
                                        editableSheets.mapIndexed { i, s -> if (i == activeIdx) next else s }
                                    )
                                    onDirtyChange(true)
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, p.border),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(strings.removeRow, style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.SansSerif), color = p.accentInk)
                            }
                        }
                    }
                    Button(
                        onClick = {
                            updateActiveCell(cellInput)
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onDirtyChange(false)
                            onSaveSpreadsheet(editableSheets)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(VseIcons.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.saveChanges)
                    }
                }
            }
        }
        HorizontalDivider(color = p.border)

        val hScroll = rememberScrollState()
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val colWidth = maxOf(104.dp, (maxWidth - 40.dp) / activeSheet.maxCol.coerceAtLeast(1))
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(34.dp)
                            .background(p.surfaceAlt)
                            .border(0.5.dp, p.border)
                    )
                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                        for (cIdx in 0 until activeSheet.maxCol) {
                            Box(
                                modifier = Modifier
                                    .width(colWidth)
                                    .height(34.dp)
                                    .background(if (cIdx == selCol) p.accentInk.copy(alpha = 0.14f) else p.surfaceAlt)
                                    .border(0.5.dp, p.border),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = SpreadsheetEngine.columnLabel(cIdx),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (cIdx == selCol) p.accentInk else p.mute
                                )
                            }
                        }
                    }
                }
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(activeSheet.rows) { rIdx, row ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(48.dp)
                                    .background(if (rIdx == selRow) p.accentInk.copy(alpha = 0.14f) else p.surfaceAlt)
                                    .border(0.5.dp, p.border),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${rIdx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (rIdx == selRow) p.accentInk else p.mute
                                )
                            }
                            Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                for (cIdx in 0 until activeSheet.maxCol) {
                                    val cell = row.getOrNull(cIdx) ?: SheetCell(rIdx, cIdx, "")
                                    val isSel = rIdx == selRow && cIdx == selCol
                                    val cellDesc = "${SpreadsheetEngine.columnLabel(cIdx)}${rIdx + 1}: ${cell.displayValue.ifEmpty { strings.emptyCellText }}"
                                    Box(
                                        modifier = Modifier
                                            .width(colWidth)
                                            .height(48.dp)
                                            .semantics { contentDescription = cellDesc }
                                            .background(if (isSel) p.accentInk.copy(alpha = 0.14f) else p.panel)
                                            .border(if (isSel) 1.5.dp else 0.5.dp, if (isSel) p.accentInk else p.border)
                                            .clickable { commitThenSwitchCell(rIdx, cIdx) }
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = cell.displayValue,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = p.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PresentationEditorView(
    doc: ParsedDocument.PresentationDoc,
    strings: AppStrings,
    onDirtyChange: (Boolean) -> Unit = {},
    onSavePresentation: (List<PresentationSlide>, Float) -> Unit
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    val slides = remember(doc) { doc.slides.toMutableStateList() }
    val origSlides = remember(doc) { doc.slides }
    var activeIdx by remember(doc) { mutableIntStateOf(0) }
    val curSlide = slides.getOrNull(activeIdx) ?: slides.firstOrNull()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surfaceAlt)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slides.forEachIndexed { i, _ ->
                    val chosen = i == activeIdx
                    Surface(
                        color = if (chosen) p.ink else p.panel,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (chosen) p.ink else p.border),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { activeIdx = i }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(
                                "${strings.slidePrefix} ${i + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (chosen) p.bg else p.ink
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        val nextNum = slides.size + 1
                        slides.add(
                            PresentationSlide(
                                index = nextNum,
                                backgroundHex = "FFFFFF",
                                elements = listOf(
                                    SlideElement.TextShape(0.08f, 0.12f, 0.84f, 0.18f, null, listOf(SlideParagraph(listOf(TextRun("${strings.newSlideTitle} $nextNum", bold = true)))), isTitle = true),
                                    SlideElement.TextShape(0.08f, 0.34f, 0.84f, 0.48f, null, listOf(SlideParagraph(listOf(TextRun(strings.newSlideBullet)), isBullet = true)))
                                ),
                                notes = ""
                            )
                        )
                        activeIdx = slides.lastIndex
                        onDirtyChange(true)
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, p.border),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.addSlide, style = MaterialTheme.typography.labelMedium, color = p.ink)
                }
                if (slides.size > 1) {
                    OutlinedButton(
                        onClick = {
                            slides.removeAt(activeIdx)
                            if (activeIdx >= slides.size) activeIdx = slides.lastIndex
                            onDirtyChange(true)
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, p.border),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.deleteSlide, style = MaterialTheme.typography.labelMedium, color = p.accentInk)
                    }
                }
            }
            Button(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onDirtyChange(false)
                    onSavePresentation(slides.mapIndexed { idx, s -> s.copy(index = idx + 1) }, doc.aspectRatio)
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(VseIcons.Check, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.saveChanges)
            }
        }
        HorizontalDivider(color = p.border)

        if (curSlide != null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(curSlide.elements) { eIdx, elem ->
                    Surface(
                        color = p.panel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            when (elem) {
                                is SlideElement.TextShape -> {
                                    Text(
                                        if (elem.isTitle) "${strings.slidePrefix} ${activeIdx + 1} · ${strings.slideTitleSuffix}" else strings.slideTitleLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = p.accentInk
                                    )
                                    val combinedText = elem.paragraphs.joinToString("\n") { para ->
                                        para.runs.joinToString("") { it.text }
                                    }
                                    val origShape = origSlides.firstOrNull { it.index == curSlide.index }
                                        ?.elements?.getOrNull(eIdx) as? SlideElement.TextShape
                                    BasicTextField(
                                        value = combinedText,
                                        onValueChange = { updated ->
                                            val firstParaTemplate = elem.paragraphs.firstOrNull()
                                            val newParas = updated.lines().mapIndexed { lineIdx, line ->
                                                val origPara = origShape?.paragraphs?.getOrNull(lineIdx)
                                                val origLineText = origPara?.runs?.joinToString("") { it.text }
                                                if (origPara != null && line == origLineText) {
                                                    origPara
                                                } else {
                                                    val template = elem.paragraphs.getOrNull(lineIdx) ?: firstParaTemplate
                                                    val templateRun = template?.runs?.firstOrNull()
                                                    SlideParagraph(
                                                        runs = listOf(
                                                            TextRun(
                                                                text = line,
                                                                bold = elem.isTitle || (templateRun?.bold == true),
                                                                italic = templateRun?.italic == true,
                                                                underline = templateRun?.underline == true,
                                                                fontSizeSp = templateRun?.fontSizeSp,
                                                                colorHex = templateRun?.colorHex
                                                            )
                                                        ),
                                                        isBullet = template?.isBullet ?: false,
                                                        listIndex = if (template?.listIndex != null) lineIdx + 1 else null,
                                                        level = template?.level ?: 0,
                                                        alignCenter = template?.alignCenter ?: false
                                                    )
                                                }
                                            }.let { list ->
                                                var n = 0
                                                list.map { sp -> if (sp.listIndex != null) sp.copy(listIndex = ++n) else sp }
                                            }
                                            val nextElems = curSlide.elements.mapIndexed { k, el -> if (k == eIdx) elem.copy(paragraphs = newParas) else el }
                                            slides[activeIdx] = curSlide.copy(elements = nextElems)
                                            onDirtyChange(true)
                                        },
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                                        cursorBrush = SolidColor(p.accent),
                                        modifier = Modifier.fillMaxWidth().background(p.surfaceAlt, RoundedCornerShape(6.dp)).padding(10.dp)
                                    )
                                }
                                is SlideElement.Picture -> {
                                    Text(elem.name, style = MaterialTheme.typography.labelMedium, color = p.mute)
                                    val bmp = remember(elem.name, elem.bytes) {
                                        UniversalFileLoader.decodeSampledBitmap(bytes = elem.bytes, maxEdgePx = 720)?.asImageBitmap()
                                    }
                                    if (bmp != null) {
                                        Image(bitmap = bmp, contentDescription = elem.name, contentScale = ContentScale.Fit, modifier = Modifier.height(72.dp))
                                    }
                                }
                                is SlideElement.Table -> {
                                    Text(strings.wordTableLabel, style = MaterialTheme.typography.labelMedium, color = p.accentInk)
                                    Text(
                                        elem.rows.joinToString("\n") { it.joinToString("  |  ") },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = p.ink
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        color = p.panel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(strings.speakerNotes, style = MaterialTheme.typography.labelMedium, color = p.mute)
                            BasicTextField(
                                value = curSlide.notes,
                                onValueChange = {
                                    slides[activeIdx] = curSlide.copy(notes = it)
                                    onDirtyChange(true)
                                },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                                cursorBrush = SolidColor(p.accent),
                                modifier = Modifier.fillMaxWidth().background(p.surfaceAlt, RoundedCornerShape(6.dp)).padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TextCodeEditorView(
    doc: ParsedDocument.TextCodeDoc,
    strings: AppStrings,
    onDirtyChange: (Boolean) -> Unit = {},
    onSaveText: (String) -> Unit
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    var draft by remember(doc.meta.sourceUri, doc.text) {
        mutableStateOf(TextFieldValue(doc.text, TextRange(doc.text.length)))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surfaceAlt)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (doc.isMarkdown) {
                Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("# " to "# H1", "- " to "•", "**" to "B", "`" to "</>").forEach { (snippet, label) ->
                        Surface(
                            color = p.panel,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val selStart = draft.selection.min.coerceIn(0, draft.text.length)
                                    val selEnd = draft.selection.max.coerceIn(selStart, draft.text.length)
                                    val selectedText = draft.text.substring(selStart, selEnd)
                                    val insert = when {
                                        (snippet == "**" || snippet == "`") && selectedText.isNotEmpty() -> "$snippet$selectedText$snippet"
                                        snippet == "**" || snippet == "`" -> "$snippet$snippet"
                                        selStart > 0 && draft.text[selStart - 1] != '\n' -> "\n$snippet"
                                        else -> snippet
                                    }
                                    val updatedText = buildString {
                                        append(draft.text.substring(0, selStart))
                                        append(insert)
                                        append(draft.text.substring(selEnd))
                                    }
                                    val nextCursor = if ((snippet == "**" || snippet == "`") && selectedText.isEmpty()) {
                                        selStart + snippet.length
                                    } else {
                                        selStart + insert.length
                                    }
                                    draft = TextFieldValue(updatedText, TextRange(nextCursor))
                                    onDirtyChange(true)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = p.ink)
                            }
                        }
                    }
                }
            } else {
                Text("${doc.languageLabel} · ${strings.lineCountText(draft.text.lines().size)}", style = MaterialTheme.typography.labelMedium, color = p.mute, modifier = Modifier.weight(1f))
            }
            Button(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onDirtyChange(false)
                    onSaveText(draft.text)
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(VseIcons.Check, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.saveChanges)
            }
        }
        HorizontalDivider(color = p.border)

        Surface(
            color = p.panel,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(14.dp),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, p.border)
        ) {
            BasicTextField(
                value = draft,
                onValueChange = {
                    draft = it
                    onDirtyChange(true)
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (doc.isMarkdown) FontFamily.Default else FontFamily.Monospace,
                    color = p.ink
                ),
                cursorBrush = SolidColor(p.accent),
                modifier = Modifier.fillMaxSize().padding(14.dp)
            )
        }
    }
}
