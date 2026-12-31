package com.vse.files.ui.screens

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vse.files.domain.FileFormatCategory
import com.vse.files.domain.SpreadsheetViewportMath
import com.vse.files.domain.XlsxColorRules
import com.vse.files.parser.CellBorderKind
import com.vse.files.parser.MergedRange
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.SheetBorderEdge
import com.vse.files.parser.SheetCell
import com.vse.files.parser.SheetCellBorders
import com.vse.files.parser.SheetCellStyle
import com.vse.files.parser.SheetData
import com.vse.files.parser.SpreadsheetEngine
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.strings.AppStrings
import com.vse.files.ui.theme.LocalVsePalette
import com.vse.files.ui.theme.formatBadgeColor
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun cellKey(row: Int, col: Int): Long = (row.toLong() shl 32) or (col.toLong() and 0xFFFFFFFFL)

private fun parseAndroidColor(hex: String?, fallback: Int): Int {
    if (hex.isNullOrBlank()) return fallback
    val clean = XlsxColorRules.normalizeRgbHex(hex) ?: return fallback
    return runCatching { AndroidColor.parseColor("#$clean") }.getOrDefault(fallback)
}

private fun SheetData.cellOrEmpty(row: Int, col: Int): SheetCell {
    return cellAt(row, col) ?: SheetCell(row = row, col = col, displayValue = "", isHeader = row == 0)
}

private data class CellLayoutKey(
    val row: Int,
    val col: Int,
    val bucketIdx: Int,
    val availW: Int,
    val colorArgb: Int,
    val flags: Int
)

private data class LayoutBucket(val index: Int, val scale: Float)

private fun pickLayoutBucket(z: Float): LayoutBucket = when {
    z <= 0.35f -> LayoutBucket(0, 0.32f)
    z <= 0.65f -> LayoutBucket(1, 0.55f)
    z <= 1.25f -> LayoutBucket(2, 1.0f)
    z <= 2.30f -> LayoutBucket(3, 1.85f)
    else -> LayoutBucket(4, 3.0f)
}

private data class SheetLayoutCache(
    val colOffsets: FloatArray,
    val rowOffsets: FloatArray,
    val contentW: Float,
    val contentH: Float,
    val mergeByAnchor: Map<Long, MergedRange>,
    val mergeByCovered: Map<Long, MergedRange>,
    val largeMerges: List<MergedRange>,
    val hasRichStyles: Boolean
) {
    fun findMergeAt(row: Int, col: Int): MergedRange? {
        val k = cellKey(row, col)
        mergeByCovered[k]?.let { return it }
        mergeByAnchor[k]?.let { return it }
        return largeMerges.firstOrNull { row in it.startRow..it.endRow && col in it.startCol..it.endCol }
    }
}

/**
 * Interactive 60 FPS native-Canvas Spreadsheet Viewer supporting:
 * - Authentic Excel styling (fills, theme/indexed colors, fonts, bold/italic/underline/strike,
 *   alignment, wrapText, 2-pass borders, hyperlinks, merged cells, exact col widths & row heights)
 * - Freeze pane rendering (pinned top rows / left cols with clipped passes and dividers)
 * - Sparse >25,000 cell backing storage with O(log N) binary-search viewport culling
 * - Focal-point 2-finger pinch-to-zoom (20%-400%) + simultaneous 2D panning with touchSlop gating
 * - Double-tap Fit-to-Width <-> 100%/200% zoom toggle
 * - Sticky column (A..Z) & row (1..N) headers with adaptive font scaling at low zoom
 * - Search highlighting, jump-to-match, formula bar, cell/URL & row detail sheets
 * - Bottom sheet tab bar + rich Actions Sheet menu
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpreadsheetCanvasViewer(
    doc: ParsedDocument.SpreadsheetDoc,
    strings: AppStrings,
    showActionsSheet: Boolean = false,
    onDismissActionsSheet: () -> Unit = {},
    externalSearchOpen: Boolean = false,
    onExternalSearchChange: (Boolean) -> Unit = {},
    onEditSheet: () -> Unit = {},
    onSaveCopy: () -> Unit = {},
    onShare: () -> Unit = {},
    onOpenTools: () -> Unit = {}
) {
    val p = LocalVsePalette.current
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val density = LocalDensity.current
    val isId = strings.pageLabel.equals("hal", ignoreCase = true)

    var activeSheetIdx by rememberSaveable(doc.meta.sourceUri) { mutableIntStateOf(0) }
    var sheetDarkTheme by rememberSaveable(doc.meta.sourceUri) { mutableStateOf(p.isDark) }
    var gridlinesOverride by rememberSaveable(activeSheetIdx, doc.meta.sourceUri) { mutableStateOf<Boolean?>(null) }
    var searchQuery by rememberSaveable(doc.meta.sourceUri) { mutableStateOf("") }
    var showSearchBar by rememberSaveable(doc.meta.sourceUri) { mutableStateOf(false) }
    var selectedCell by remember(activeSheetIdx, doc.meta.sourceUri) { mutableStateOf<SheetCell?>(null) }
    var cellModalTarget by remember { mutableStateOf<SheetCell?>(null) }
    var rowModalTargetIdx by remember { mutableStateOf<Int?>(null) }
    var showSheetSwitcher by remember { mutableStateOf(false) }
    var showDetailsDialog by remember { mutableStateOf(false) }

    val sheet = doc.sheets.getOrNull(activeSheetIdx.coerceIn(0, (doc.sheets.size - 1).coerceAtLeast(0)))
    val gridlinesEnabled = gridlinesOverride ?: (sheet?.showGridlines ?: true)

    LaunchedEffect(externalSearchOpen) {
        showSearchBar = externalSearchOpen
        if (!externalSearchOpen) searchQuery = ""
    }

    val qLower = searchQuery.trim().lowercase(Locale.ROOT)
    val searchResult = remember(sheet, qLower) {
        if (qLower.isEmpty() || sheet == null) Pair(emptyList<SheetCell>(), false)
        else {
            val found = ArrayList<SheetCell>()
            var hitCap = false
            val seq: Sequence<SheetCell> = if (sheet.sparseCells.isNotEmpty()) {
                sheet.sparseCells.values.asSequence()
                    .filter { it.displayValue.isNotEmpty() && it.displayValue.lowercase(Locale.ROOT).contains(qLower) }
                    .sortedWith(compareBy({ it.row }, { it.col }))
            } else {
                sheet.rows.asSequence().flatten()
                    .filter { it.displayValue.isNotEmpty() && it.displayValue.lowercase(Locale.ROOT).contains(qLower) }
            }
            for (c in seq) {
                if (found.size >= 500) {
                    hitCap = true
                    break
                }
                found.add(c)
            }
            Pair(found, hitCap)
        }
    }
    val matchingCells = searchResult.first
    val searchHitCap = searchResult.second
    val matchKeySet = remember(matchingCells) {
        HashSet<Long>(matchingCells.size * 2).apply {
            matchingCells.forEach { add(cellKey(it.row, it.col)) }
        }
    }
    var matchCursor by remember(sheet, qLower) { mutableIntStateOf(0) }
    var scrollRequestNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(qLower, matchingCells) {
        if (qLower.isNotEmpty() && matchingCells.isNotEmpty()) {
            selectedCell = matchingCells.first()
            scrollRequestNonce++
        }
    }

    val layoutModel = remember(sheet, density.density) {
        if (sheet == null || sheet.maxRow <= 0 || sheet.maxCol <= 0) null
        else {
            val pxPerDp = density.density
            val hasRichStyles = sheet.styles.any { it.fillHex != null || it.borders != null }
            val sampleRows = min(sheet.maxRow, 80)
            val sampleCols = min(sheet.maxCol, 150)
            val colWidthsPx = FloatArray(sheet.maxCol) { c ->
                val explicitDp = sheet.columnWidths.getOrNull(c) ?: -1f
                if (explicitDp >= 0f) {
                    explicitDp * pxPerDp
                } else {
                    var maxLen = 4
                    for (r in 0 until sampleRows) {
                        val txt = sheet.cellAt(r, c)?.displayValue ?: continue
                        val lineLen = txt.substringBefore('\n').length
                        if (lineLen > maxLen) maxLen = lineLen
                    }
                    val dpGuess = if (hasRichStyles) {
                        (maxLen * 6.8f + 16f).coerceIn(48f, 260f)
                    } else {
                        (maxLen * 7.8f + 24f).coerceIn(82f, 230f)
                    }
                    dpGuess * pxPerDp
                }
            }
            val rowHeightsPx = FloatArray(sheet.maxRow) { r ->
                val explicitDp = sheet.rowHeights.getOrNull(r) ?: -1f
                if (explicitDp >= 0f) {
                    explicitDp * pxPerDp
                } else {
                    var hasMulti = false
                    for (c in 0 until sampleCols) {
                        val txt = sheet.cellAt(r, c)?.displayValue ?: continue
                        if (txt.contains('\n')) {
                            hasMulti = true
                            break
                        }
                    }
                    val dpGuess = when {
                        hasMulti -> 36f
                        hasRichStyles -> 22f
                        else -> 34f
                    }
                    dpGuess * pxPerDp
                }
            }
            val colOffsets = SpreadsheetViewportMath.buildCumulativeOffsets(colWidthsPx)
            val rowOffsets = SpreadsheetViewportMath.buildCumulativeOffsets(rowHeightsPx)
            val mergeByAnchor = HashMap<Long, MergedRange>(sheet.mergedCells.size * 2)
            val mergeByCovered = HashMap<Long, MergedRange>(sheet.mergedCells.size * 8)
            val largeMerges = ArrayList<MergedRange>()
            for (m in sheet.mergedCells) {
                mergeByAnchor[cellKey(m.startRow, m.startCol)] = m
                val span = (m.endRow - m.startRow + 1).toLong() * (m.endCol - m.startCol + 1).toLong()
                if (span <= 2500L) {
                    for (mr in m.startRow..m.endRow) {
                        for (mc in m.startCol..m.endCol) {
                            if (mr != m.startRow || mc != m.startCol) {
                                mergeByCovered[cellKey(mr, mc)] = m
                            }
                        }
                    }
                } else {
                    largeMerges.add(m)
                }
            }
            SheetLayoutCache(
                colOffsets = colOffsets,
                rowOffsets = rowOffsets,
                contentW = colOffsets.last(),
                contentH = rowOffsets.last(),
                mergeByAnchor = mergeByAnchor,
                mergeByCovered = mergeByCovered,
                largeMerges = largeMerges,
                hasRichStyles = hasRichStyles || sheet.mergedCells.isNotEmpty()
            )
        }
    }

    var zoom by remember(activeSheetIdx, doc.meta.sourceUri) { mutableFloatStateOf(1f) }
    var panX by remember(activeSheetIdx, doc.meta.sourceUri) { mutableFloatStateOf(0f) }
    var panY by remember(activeSheetIdx, doc.meta.sourceUri) { mutableFloatStateOf(0f) }
    var initializedFitForKey by remember(activeSheetIdx, doc.meta.sourceUri) { mutableStateOf(false) }
    var lastViewW by remember { mutableFloatStateOf(0f) }
    var lastViewH by remember { mutableFloatStateOf(0f) }

    val staticLayoutCache = remember(sheet, sheetDarkTheme) {
        LruCache<CellLayoutKey, StaticLayout>(450)
    }

    val colHeaderH = with(density) { 24.dp.toPx() }
    val rowHeaderW = with(density) {
        val digits = (sheet?.maxRow ?: 1).toString().length.coerceAtLeast(2)
        (digits * 8f + 16f).coerceIn(32f, 54f).dp.toPx()
    }

    LaunchedEffect(scrollRequestNonce) {
        val lm = layoutModel ?: return@LaunchedEffect
        val target = selectedCell ?: return@LaunchedEffect
        if (lastViewW <= 1f || lastViewH <= 1f) return@LaunchedEffect
        val merge = lm.findMergeAt(target.row, target.col)
        val r0 = merge?.startRow ?: target.row
        val r1 = (merge?.endRow ?: target.row) + 1
        val c0 = merge?.startCol ?: target.col
        val c1 = (merge?.endCol ?: target.col) + 1
        val left = lm.colOffsets.getOrElse(c0) { 0f } * zoom
        val right = lm.colOffsets.getOrElse(c1.coerceAtMost(lm.colOffsets.lastIndex)) { left + 80f } * zoom
        val top = lm.rowOffsets.getOrElse(r0) { 0f } * zoom
        val bottom = lm.rowOffsets.getOrElse(r1.coerceAtMost(lm.rowOffsets.lastIndex)) { top + 30f } * zoom
        val w = right - left
        val h = bottom - top
        panX = SpreadsheetViewportMath.clampPan(left - (lastViewW - w) * 0.5f, lm.contentW, zoom, lastViewW)
        panY = SpreadsheetViewportMath.clampPan(top - (lastViewH - h) * 0.5f, lm.contentH, zoom, lastViewH)
    }

    fun altZoomForFit(fit: Float): Float = if (fit >= 0.95f) 2.0f else 1.0f

    fun jumpToFitOrAlt() {
        val lm = layoutModel ?: return
        val vw = lastViewW.coerceAtLeast(1f)
        val fit = SpreadsheetViewportMath.fitZoomForWidth(lm.contentW, vw)
        val target = if (abs(zoom - fit) < 0.08f) altZoomForFit(fit) else fit
        zoom = target
        panX = SpreadsheetViewportMath.clampPan(0f, lm.contentW, target, vw)
        panY = SpreadsheetViewportMath.clampPan(0f, lm.contentH, target, lastViewH.coerceAtLeast(1f))
    }

    val canvasBg = if (sheetDarkTheme) Color(0xFF17191C) else Color.White
    val headerTextCol = if (sheetDarkTheme) AndroidColor.parseColor("#CBD5E1") else AndroidColor.parseColor("#475569")
    val barBg = if (sheetDarkTheme) Color(0xFF1D2026) else Color(0xFFF5F6F8)
    val barBorder = if (sheetDarkTheme) Color(0xFF313640) else Color(0xFFD8DEE6)
    val sheetAccent = Color(0xFF1E6B42)
    val modalAccent = if (p.isDark) Color(0xFF4ADE80) else Color(0xFF1E6B42)
    val modalLink = if (p.isDark) Color(0xFF60A5FA) else Color(0xFF1A73E8)

    Column(modifier = Modifier.fillMaxSize().background(canvasBg)) {
        doc.notice?.let { msg ->
            Surface(
                color = if (sheetDarkTheme) Color(0xFF2B2418) else p.surfaceAlt,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = strings.localizeSystemMsg(msg),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sheetDarkTheme) Color(0xFFFDE68A) else p.ink,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        AnimatedVisibility(visible = showSearchBar) {
            Surface(color = if (sheetDarkTheme) Color(0xFF22262E) else p.panel) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = if (sheetDarkTheme) Color(0xFF17191C) else p.surfaceAlt.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (sheetDarkTheme) Color(0xFF3A414C) else p.border),
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(VseIcons.Search, null, tint = if (sheetDarkTheme) Color(0xFF94A3B8) else p.mute, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text(strings.searchInSheet, style = MaterialTheme.typography.bodySmall, color = if (sheetDarkTheme) Color(0xFF94A3B8) else p.mute, maxLines = 1)
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = {
                                        searchQuery = it
                                        matchCursor = 0
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            if (matchingCells.isNotEmpty()) {
                                                selectedCell = matchingCells[matchCursor % matchingCells.size]
                                                scrollRequestNonce++
                                            }
                                        }
                                    ),
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = if (sheetDarkTheme) Color(0xFFF1F5F9) else p.ink),
                                    cursorBrush = SolidColor(sheetAccent),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                val count = matchingCells.size
                                val suffix = if (searchHitCap) "+" else ""
                                Text(
                                    text = if (count > 0) "${(matchCursor % count) + 1}/$count$suffix" else "0",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = if (count > 0) Color(0xFF22C55E) else p.mute,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                if (count > 0) {
                                    IconButton(
                                        onClick = {
                                            matchCursor = if (matchCursor - 1 < 0) count - 1 else matchCursor - 1
                                            selectedCell = matchingCells[matchCursor]
                                            scrollRequestNonce++
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(VseIcons.ChevronLeft, strings.previousPageDesc, tint = Color(0xFF22C55E), modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            matchCursor = (matchCursor + 1) % count
                                            selectedCell = matchingCells[matchCursor]
                                            scrollRequestNonce++
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(VseIcons.ChevronRight, strings.nextPageDesc, tint = Color(0xFF22C55E), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            searchQuery = ""
                            showSearchBar = false
                            onExternalSearchChange(false)
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(VseIcons.Close, strings.clearFilter, tint = if (sheetDarkTheme) Color(0xFFCBD5E1) else p.ink, modifier = Modifier.size(18.dp))
                    }
                }
            }
            HorizontalDivider(color = barBorder)
        }

        selectedCell?.let { sc ->
            val coord = "${SpreadsheetEngine.columnLabel(sc.col)}${sc.row + 1}"
            Surface(
                color = if (sheetDarkTheme) Color(0xFF22262E) else Color(0xFFF6F8FA),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { cellModalTarget = sc }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(color = sheetAccent, shape = RoundedCornerShape(4.dp)) {
                        Text(
                            coord,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = when {
                            sc.formula != null -> "=${sc.formula} → ${sc.displayValue}"
                            sc.displayValue.isNotEmpty() -> sc.displayValue.replace('\n', ' ')
                            else -> strings.emptyCellText
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (sc.hyperlink != null) (if (sheetDarkTheme) Color(0xFF60A5FA) else Color(0xFF1A73E8))
                        else (if (sheetDarkTheme) Color(0xFFE2E8F0) else Color(0xFF1E293B)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (isId) "Detail" else "Inspect",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (sheetDarkTheme) Color(0xFF4ADE80) else sheetAccent
                    )
                }
            }
            HorizontalDivider(color = barBorder)
        }

        if (sheet == null || layoutModel == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(VseIcons.FileDoc, null, tint = p.mute, modifier = Modifier.size(36.dp))
                    Text(strings.sheetEmptyText, style = MaterialTheme.typography.bodyMedium, color = p.mute)
                }
            }
        } else {
            val lm = layoutModel
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                val totalW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val totalH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val viewW = (totalW - rowHeaderW).coerceAtLeast(1f)
                val viewH = (totalH - colHeaderH).coerceAtLeast(1f)

                LaunchedEffect(lm, viewW, viewH) {
                    lastViewW = viewW
                    lastViewH = viewH
                    if (!initializedFitForKey && viewW > 1f) {
                        val fit = SpreadsheetViewportMath.fitZoomForWidth(lm.contentW, viewW)
                        zoom = if (lm.hasRichStyles && sheet.maxCol >= 6) {
                            fit.coerceIn(SpreadsheetViewportMath.MIN_ZOOM, 1.0f)
                        } else if (lm.contentW > viewW && sheet.maxCol >= 5) {
                            fit.coerceIn(0.65f, 1.0f)
                        } else {
                            1.0f
                        }
                        panX = 0f
                        panY = 0f
                        initializedFitForKey = true
                    } else {
                        panX = SpreadsheetViewportMath.clampPan(panX, lm.contentW, zoom, viewW)
                        panY = SpreadsheetViewportMath.clampPan(panY, lm.contentH, zoom, viewH)
                    }
                }

                val fillPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
                val borderPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
                val dashEffect = remember { DashPathEffect(floatArrayOf(8f, 5f), 0f) }
                val dotEffect = remember { DashPathEffect(floatArrayOf(3f, 4f), 0f) }
                val textPaint = remember { TextPaint(Paint.ANTI_ALIAS_FLAG).apply { isSubpixelText = true } }
                val headerPaint = remember {
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.DEFAULT_BOLD
                    }
                }
                val tfNormal = remember { Typeface.create(Typeface.DEFAULT, Typeface.NORMAL) }
                val tfBold = remember { Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                val tfItalic = remember { Typeface.create(Typeface.DEFAULT, Typeface.ITALIC) }
                val tfBoldItalic = remember { Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC) }
                val drawnMergeAnchors = remember { HashSet<Long>(64) }
                val visibleMergesToDraw = remember { ArrayList<MergedRange>(64) }
                val borderQueue = remember { ArrayList<DeferredBorder>(256) }

                val defaultGridColor = if (sheetDarkTheme) AndroidColor.parseColor("#2E343D") else AndroidColor.parseColor("#D9DFE6")
                val defaultTextColor = if (sheetDarkTheme) AndroidColor.parseColor("#E6E8EC") else AndroidColor.parseColor("#141518")
                val selHeaderTint = if (sheetDarkTheme) AndroidColor.parseColor("#253D30") else AndroidColor.parseColor("#DCECE2")
                val headerBgInt = if (sheetDarkTheme) AndroidColor.parseColor("#20242B") else AndroidColor.parseColor("#F1F3F5")
                val headerBorderInt = if (sheetDarkTheme) AndroidColor.parseColor("#3A414C") else AndroidColor.parseColor("#C8CFD8")
                val freezeDividerInt = if (sheetDarkTheme) AndroidColor.parseColor("#64748B") else AndroidColor.parseColor("#475569")
                val searchFillInt = if (sheetDarkTheme) AndroidColor.parseColor("#5C4B12") else AndroidColor.parseColor("#FEF08A")
                val selStrokeInt = AndroidColor.parseColor("#1E6B42")
                val activeMatchStrokeInt = AndroidColor.parseColor("#C2410C")

                fun computeFreezeCounts(curZoom: Float): Pair<Int, Int> {
                    val rawFr = sheet.freezeRows.coerceIn(0, (sheet.maxRow - 1).coerceAtLeast(0))
                    val rawFc = sheet.freezeCols.coerceIn(0, (sheet.maxCol - 1).coerceAtLeast(0))
                    val effFr = if (rawFr > 0 && lm.rowOffsets[rawFr] * curZoom < viewH * 0.45f) rawFr else 0
                    val effFc = if (rawFc > 0 && lm.colOffsets[rawFc] * curZoom < viewW * 0.45f) rawFc else 0
                    return effFr to effFc
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(lm, viewW, viewH, rowHeaderW, colHeaderH) {
                            detectTapGestures(
                                onDoubleTap = { pos ->
                                    if (pos.x <= rowHeaderW || pos.y <= colHeaderH) return@detectTapGestures
                                    val fit = SpreadsheetViewportMath.fitZoomForWidth(lm.contentW, viewW)
                                    val targetZ = if (abs(zoom - fit) < 0.08f) altZoomForFit(fit) else fit
                                    val next = SpreadsheetViewportMath.zoomAtFocalPoint(
                                        curZoom = zoom,
                                        zoomFactor = targetZ / zoom,
                                        curPanX = panX,
                                        curPanY = panY,
                                        focalX = pos.x - rowHeaderW,
                                        focalY = pos.y - colHeaderH,
                                        panDeltaX = 0f,
                                        panDeltaY = 0f,
                                        contentW = lm.contentW,
                                        contentH = lm.contentH,
                                        viewW = viewW,
                                        viewH = viewH
                                    )
                                    zoom = next.zoom
                                    panX = next.panX
                                    panY = next.panY
                                },
                                onTap = { pos ->
                                    val (effFr, effFc) = computeFreezeCounts(zoom)
                                    val frozenW = if (effFc > 0) lm.colOffsets[effFc] * zoom else 0f
                                    val frozenH = if (effFr > 0) lm.rowOffsets[effFr] * zoom else 0f
                                    if (pos.x <= rowHeaderW && pos.y <= colHeaderH) {
                                        jumpToFitOrAlt()
                                        return@detectTapGestures
                                    }
                                    if (pos.x <= rowHeaderW && pos.y > colHeaderH) {
                                        val dy = pos.y - colHeaderH
                                        val worldY = if (dy < frozenH) dy / zoom else (panY + dy) / zoom
                                        val r = SpreadsheetViewportMath.findIndexAtOffset(lm.rowOffsets, worldY)
                                        if (r in 0 until sheet.maxRow) {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            rowModalTargetIdx = r
                                        }
                                        return@detectTapGestures
                                    }
                                    if (pos.x > rowHeaderW && pos.y > colHeaderH) {
                                        val dx = pos.x - rowHeaderW
                                        val dy = pos.y - colHeaderH
                                        val worldX = if (dx < frozenW) dx / zoom else (panX + dx) / zoom
                                        val worldY = if (dy < frozenH) dy / zoom else (panY + dy) / zoom
                                        val r = SpreadsheetViewportMath.findIndexAtOffset(lm.rowOffsets, worldY)
                                        val c = SpreadsheetViewportMath.findIndexAtOffset(lm.colOffsets, worldX)
                                        val merge = lm.findMergeAt(r, c)
                                        val ar = merge?.startRow ?: r
                                        val ac = merge?.startCol ?: c
                                        val cell = sheet.cellOrEmpty(ar, ac)
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        if (selectedCell?.row == cell.row && selectedCell?.col == cell.col) {
                                            cellModalTarget = cell
                                        } else {
                                            selectedCell = cell
                                            if (cell.hyperlink != null) cellModalTarget = cell
                                        }
                                    }
                                }
                            )
                        }
                        .pointerInput(lm, viewW, viewH, rowHeaderW, colHeaderH) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                var didPinch = false
                                var isPanning = false
                                var accumX = 0f
                                var accumY = 0f
                                do {
                                    val ev = awaitPointerEvent()
                                    val pressed = ev.changes.filter { it.pressed }
                                    if (pressed.size >= 2) {
                                        didPinch = true
                                        isPanning = false
                                        val zFactor = ev.calculateZoom()
                                        val panD = ev.calculatePan()
                                        val prevCentroid = ev.calculateCentroid(useCurrent = false)
                                        if (prevCentroid != Offset.Unspecified && zFactor.isFinite() && zFactor > 0f) {
                                            val next = SpreadsheetViewportMath.zoomAtFocalPoint(
                                                curZoom = zoom,
                                                zoomFactor = zFactor,
                                                curPanX = panX,
                                                curPanY = panY,
                                                focalX = prevCentroid.x - rowHeaderW,
                                                focalY = prevCentroid.y - colHeaderH,
                                                panDeltaX = panD.x,
                                                panDeltaY = panD.y,
                                                contentW = lm.contentW,
                                                contentH = lm.contentH,
                                                viewW = viewW,
                                                viewH = viewH
                                            )
                                            zoom = next.zoom
                                            panX = next.panX
                                            panY = next.panY
                                        }
                                        ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                    } else if (pressed.size == 1 && !didPinch) {
                                        val panD = ev.calculatePan()
                                        if (!isPanning) {
                                            accumX += panD.x
                                            accumY += panD.y
                                            if (hypot(accumX, accumY) > touchSlop) {
                                                isPanning = true
                                                panX = SpreadsheetViewportMath.clampPan(panX - accumX, lm.contentW, zoom, viewW)
                                                panY = SpreadsheetViewportMath.clampPan(panY - accumY, lm.contentH, zoom, viewH)
                                                ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                            }
                                        } else {
                                            panX = SpreadsheetViewportMath.clampPan(panX - panD.x, lm.contentW, zoom, viewW)
                                            panY = SpreadsheetViewportMath.clampPan(panY - panD.y, lm.contentH, zoom, viewH)
                                            ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                        }
                                    } else if (didPinch) {
                                        ev.changes.forEach { it.consume() }
                                    }
                                } while (ev.changes.any { it.pressed })
                            }
                        }
                ) {
                    drawIntoCanvas { composeCanvas ->
                        val nc = composeCanvas.nativeCanvas
                        val z = zoom
                        val (effFr, effFc) = computeFreezeCounts(z)
                        val frozenW = if (effFc > 0) lm.colOffsets[effFc] * z else 0f
                        val frozenH = if (effFr > 0) lm.rowOffsets[effFr] * z else 0f

                        val worldLeft = (panX + frozenW) / z
                        val worldTop = (panY + frozenH) / z
                        val worldRight = (panX + viewW) / z
                        val worldBottom = (panY + viewH) / z

                        val firstRow = SpreadsheetViewportMath.findIndexAtOffset(lm.rowOffsets, worldTop).coerceAtLeast(effFr)
                        val lastRow = SpreadsheetViewportMath.findIndexAtOffset(lm.rowOffsets, worldBottom)
                        val firstCol = SpreadsheetViewportMath.findIndexAtOffset(lm.colOffsets, worldLeft).coerceAtLeast(effFc)
                        val lastCol = SpreadsheetViewportMath.findIndexAtOffset(lm.colOffsets, worldRight)

                        val scaledDen = density.density * density.fontScale
                        val pxPerPt = scaledDen * 1.12f
                        val stylesList = sheet.styles
                        val selMerge = selectedCell?.let { lm.findMergeAt(it.row, it.col) }
                        val selR0 = selMerge?.startRow ?: selectedCell?.row ?: -1
                        val selR1 = selMerge?.endRow ?: selectedCell?.row ?: -1
                        val selC0 = selMerge?.startCol ?: selectedCell?.col ?: -1
                        val selC1 = selMerge?.endCol ?: selectedCell?.col ?: -1
                        val bucket = pickLayoutBucket(z)

                        fun drawEdge(edge: SheetBorderEdge, x1: Float, y1: Float, x2: Float, y2: Float, bgHex: String) {
                            if (edge.kind == CellBorderKind.NONE) return
                            val rawBorderHex = edge.colorHex ?: if (sheetDarkTheme) "64748B" else "1E293B"
                            val bgLum = XlsxColorRules.luminance(bgHex)
                            val bLum = XlsxColorRules.luminance(rawBorderHex)
                            val resolvedHex = when {
                                bgLum < 0.25f && bLum < 0.20f -> "94A3B8"
                                bgLum > 0.70f && bLum > 0.85f -> "475569"
                                else -> rawBorderHex
                            }
                            borderPaint.color = parseAndroidColor(resolvedHex, defaultGridColor)
                            val baseStroke = when (edge.kind) {
                                CellBorderKind.HAIR -> max(0.6f, 0.5f * z)
                                CellBorderKind.THIN, CellBorderKind.DASHED, CellBorderKind.DOTTED -> max(0.9f, 1.0f * z)
                                CellBorderKind.MEDIUM -> max(1.6f, 1.9f * z)
                                CellBorderKind.THICK -> max(2.4f, 2.8f * z)
                                CellBorderKind.DOUBLE -> max(0.9f, 0.9f * z)
                                CellBorderKind.NONE -> 0f
                            }
                            borderPaint.strokeWidth = baseStroke
                            borderPaint.pathEffect = when (edge.kind) {
                                CellBorderKind.DASHED -> dashEffect
                                CellBorderKind.DOTTED -> dotEffect
                                else -> null
                            }
                            if (edge.kind == CellBorderKind.DOUBLE) {
                                val off = max(1.8f, 1.6f * z)
                                if (abs(x1 - x2) < 0.5f) {
                                    nc.drawLine(x1 - off * 0.5f, y1, x2 - off * 0.5f, y2, borderPaint)
                                    nc.drawLine(x1 + off * 0.5f, y1, x2 + off * 0.5f, y2, borderPaint)
                                } else {
                                    nc.drawLine(x1, y1 - off * 0.5f, x2, y2 - off * 0.5f, borderPaint)
                                    nc.drawLine(x1, y1 + off * 0.5f, x2, y2 + off * 0.5f, borderPaint)
                                }
                            } else {
                                nc.drawLine(x1, y1, x2, y2, borderPaint)
                            }
                        }

                        fun drawCellFillAndText(
                            cell: SheetCell,
                            style: SheetCellStyle?,
                            left: Float,
                            top: Float,
                            right: Float,
                            bottom: Float,
                            isSearchHit: Boolean
                        ) {
                            if (right <= left + 0.5f || bottom <= top + 0.5f) return

                            val rawFill = style?.fillHex
                            val effectiveFillHex = when {
                                isSearchHit -> if (sheetDarkTheme) "5C4B12" else "FEF08A"
                                rawFill != null && sheetDarkTheme -> XlsxColorRules.adaptFillForDarkSheet(rawFill)
                                rawFill != null -> rawFill
                                else -> if (sheetDarkTheme) "17191C" else "FFFFFF"
                            }
                            if (isSearchHit) {
                                fillPaint.color = searchFillInt
                                nc.drawRect(left, top, right, bottom, fillPaint)
                            } else if (rawFill != null) {
                                fillPaint.color = parseAndroidColor(effectiveFillHex, defaultTextColor)
                                nc.drawRect(left, top, right, bottom, fillPaint)
                            }

                            if (gridlinesEnabled && rawFill == null && !isSearchHit) {
                                borderPaint.pathEffect = null
                                borderPaint.strokeWidth = max(0.8f, 0.7f * z)
                                borderPaint.color = defaultGridColor
                                nc.drawLine(right, top, right, bottom, borderPaint)
                                nc.drawLine(left, bottom, right, bottom, borderPaint)
                            }

                            style?.borders?.let { b ->
                                borderQueue.add(DeferredBorder(b, left, top, right, bottom, effectiveFillHex))
                            }

                            val txt = cell.displayValue
                            val cellW = right - left
                            val cellH = bottom - top
                            if (txt.isEmpty() || cellW < 3f || cellH < 2.5f) return

                            val baseFontPt = style?.fontSizePt ?: 10f
                            val fontPx = (baseFontPt * pxPerPt * z).coerceIn(1.8f, 96f)
                            if (fontPx < 2.0f) return

                            val isLink = !cell.hyperlink.isNullOrBlank()
                            val fgHex = when {
                                isSearchHit -> if (sheetDarkTheme) "FEF9C3" else "141518"
                                isLink -> XlsxColorRules.ensureReadableInk(
                                    fgHex = if (sheetDarkTheme) "60A5FA" else "1A73E8",
                                    bgHex = effectiveFillHex,
                                    fallbackDarkBg = sheetDarkTheme
                                )
                                else -> XlsxColorRules.ensureReadableInk(
                                    fgHex = style?.fontColorHex,
                                    bgHex = effectiveFillHex,
                                    fallbackDarkBg = sheetDarkTheme
                                )
                            }
                            val textArgb = parseAndroidColor(fgHex, defaultTextColor)
                            textPaint.color = textArgb
                            textPaint.textSize = fontPx
                            val bold = style?.bold == true
                            val italic = style?.italic == true
                            val underline = style?.underline == true || isLink
                            val strike = style?.strike == true
                            textPaint.typeface = when {
                                bold && italic -> tfBoldItalic
                                bold -> tfBold
                                italic -> tfItalic
                                else -> tfNormal
                            }
                            textPaint.isUnderlineText = underline
                            textPaint.isStrikeThruText = strike

                            val padH = (4f * density.density * z).coerceIn(1f, 16f)
                            val padV = (2f * density.density * z).coerceIn(0.5f, 10f)
                            val availW = (cellW - padH * 2f).toInt().coerceAtLeast(1)

                            val hAlign = style?.hAlign?.takeIf { it.isNotBlank() }
                                ?: if (cell.isNumeric) "right" else "left"
                            val vAlign = style?.vAlign ?: "bottom"
                            val wantsWrap = (style?.wrapText == true || txt.contains('\n')) && availW >= 8

                            nc.save()
                            nc.clipRect(left + 0.5f, top + 0.5f, right - 0.5f, bottom - 0.5f)
                            if (wantsWrap && fontPx >= 4.0f) {
                                val scaleRatio = z / bucket.scale
                                val layoutAvailW = ((cellW - padH * 2f) / scaleRatio).roundToInt().coerceAtLeast(1)
                                val flags = (if (bold) 1 else 0) or (if (italic) 2 else 0) or
                                    (if (underline) 4 else 0) or (if (strike) 8 else 0)
                                val lKey = CellLayoutKey(cell.row, cell.col, bucket.index, layoutAvailW, textArgb, flags)
                                val layout = staticLayoutCache.get(lKey) ?: run {
                                    val lp = TextPaint(textPaint).apply {
                                        textSize = (baseFontPt * pxPerPt * bucket.scale).coerceIn(1.8f, 96f)
                                    }
                                    StaticLayout.Builder
                                        .obtain(txt, 0, txt.length, lp, layoutAvailW)
                                        .setAlignment(
                                            when (hAlign) {
                                                "center" -> Layout.Alignment.ALIGN_CENTER
                                                "right" -> Layout.Alignment.ALIGN_OPPOSITE
                                                else -> Layout.Alignment.ALIGN_NORMAL
                                            }
                                        )
                                        .setIncludePad(false)
                                        .build()
                                        .also { staticLayoutCache.put(lKey, it) }
                                }
                                val lH = layout.height.toFloat() * scaleRatio
                                val yStart = when (vAlign) {
                                    "top" -> top + padV
                                    "bottom" -> (bottom - padV - lH).coerceAtLeast(top + padV)
                                    else -> top + ((cellH - lH) * 0.5f)
                                }
                                nc.translate(left + padH, yStart)
                                nc.scale(scaleRatio, scaleRatio)
                                layout.draw(nc)
                            } else {
                                val single = if (txt.contains('\n')) txt.substringBefore('\n') else txt
                                val fm = textPaint.fontMetrics
                                val textH = fm.descent - fm.ascent
                                val baseLine = when (vAlign) {
                                    "top" -> top + padV - fm.ascent
                                    "bottom" -> bottom - padV - fm.descent
                                    else -> top + (cellH - textH) * 0.5f - fm.ascent
                                }
                                when (hAlign) {
                                    "center" -> {
                                        textPaint.textAlign = Paint.Align.CENTER
                                        nc.drawText(single, (left + right) * 0.5f, baseLine, textPaint)
                                    }
                                    "right" -> {
                                        textPaint.textAlign = Paint.Align.RIGHT
                                        nc.drawText(single, right - padH, baseLine, textPaint)
                                    }
                                    else -> {
                                        textPaint.textAlign = Paint.Align.LEFT
                                        nc.drawText(single, left + padH, baseLine, textPaint)
                                    }
                                }
                            }
                            nc.restore()
                        }

                        fun drawPaneRegion(
                            rStart: Int,
                            rEnd: Int,
                            cStart: Int,
                            cEnd: Int,
                            offsetX: Float,
                            offsetY: Float,
                            clipL: Float,
                            clipT: Float,
                            clipR: Float,
                            clipB: Float
                        ) {
                            if (rStart > rEnd || cStart > cEnd || clipR <= clipL || clipB <= clipT) return
                            nc.save()
                            nc.clipRect(clipL, clipT, clipR, clipB)
                            drawnMergeAnchors.clear()
                            visibleMergesToDraw.clear()
                            borderQueue.clear()

                            for (r in rStart..rEnd) {
                                val y0 = colHeaderH + (lm.rowOffsets[r] * z - offsetY)
                                val y1 = colHeaderH + (lm.rowOffsets[r + 1] * z - offsetY)
                                if (y1 <= y0) continue
                                for (c in cStart..cEnd) {
                                    val merge = lm.findMergeAt(r, c)
                                    if (merge != null) {
                                        if (drawnMergeAnchors.add(cellKey(merge.startRow, merge.startCol))) {
                                            visibleMergesToDraw.add(merge)
                                        }
                                        continue
                                    }
                                    val k = cellKey(r, c)
                                    val cell = sheet.cellOrEmpty(r, c)
                                    val st = if (cell.styleIndex in stylesList.indices) stylesList[cell.styleIndex] else null
                                    val x0 = rowHeaderW + (lm.colOffsets[c] * z - offsetX)
                                    val x1 = rowHeaderW + (lm.colOffsets[c + 1] * z - offsetX)
                                    drawCellFillAndText(cell, st, x0, y0, x1, y1, k in matchKeySet)
                                }
                            }

                            for (m in visibleMergesToDraw) {
                                val ak = cellKey(m.startRow, m.startCol)
                                val anchor = sheet.cellOrEmpty(m.startRow, m.startCol)
                                val st = if (anchor.styleIndex in stylesList.indices) stylesList[anchor.styleIndex] else null
                                val x0 = rowHeaderW + (lm.colOffsets[m.startCol] * z - offsetX)
                                val y0 = colHeaderH + (lm.rowOffsets[m.startRow] * z - offsetY)
                                val x1 = rowHeaderW + (lm.colOffsets[m.endCol + 1] * z - offsetX)
                                val y1 = colHeaderH + (lm.rowOffsets[m.endRow + 1] * z - offsetY)
                                drawCellFillAndText(anchor, st, x0, y0, x1, y1, ak in matchKeySet)
                            }

                            for (i in 0 until borderQueue.size) {
                                val db = borderQueue[i]
                                drawEdge(db.borders.left, db.left, db.top, db.left, db.bottom, db.bgHex)
                                drawEdge(db.borders.top, db.left, db.top, db.right, db.top, db.bgHex)
                                drawEdge(db.borders.right, db.right, db.top, db.right, db.bottom, db.bgHex)
                                drawEdge(db.borders.bottom, db.left, db.bottom, db.right, db.bottom, db.bgHex)
                            }
                            borderPaint.pathEffect = null

                            selectedCell?.let { sel ->
                                if (selR0 in 0 until lm.rowOffsets.size && selC0 in 0 until lm.colOffsets.size) {
                                    val sx0 = rowHeaderW + (lm.colOffsets[selC0] * z - offsetX)
                                    val sy0 = colHeaderH + (lm.rowOffsets[selR0] * z - offsetY)
                                    val sx1 = rowHeaderW + (lm.colOffsets[(selC1 + 1).coerceAtMost(lm.colOffsets.lastIndex)] * z - offsetX)
                                    val sy1 = colHeaderH + (lm.rowOffsets[(selR1 + 1).coerceAtMost(lm.rowOffsets.lastIndex)] * z - offsetY)
                                    if (sx1 > clipL && sx0 < clipR && sy1 > clipT && sy0 < clipB) {
                                        borderPaint.pathEffect = null
                                        val k = cellKey(sel.row, sel.col)
                                        borderPaint.color = if (matchingCells.isNotEmpty() && k in matchKeySet) activeMatchStrokeInt else selStrokeInt
                                        borderPaint.strokeWidth = max(3f, 2.2f * density.density)
                                        nc.drawRect(sx0, sy0, sx1, sy1, borderPaint)
                                    }
                                }
                            }
                            nc.restore()
                        }

                        drawPaneRegion(
                            rStart = firstRow, rEnd = lastRow,
                            cStart = firstCol, cEnd = lastCol,
                            offsetX = panX, offsetY = panY,
                            clipL = rowHeaderW + frozenW, clipT = colHeaderH + frozenH,
                            clipR = totalW, clipB = totalH
                        )
                        if (effFr > 0) {
                            drawPaneRegion(
                                rStart = 0, rEnd = effFr - 1,
                                cStart = firstCol, cEnd = lastCol,
                                offsetX = panX, offsetY = 0f,
                                clipL = rowHeaderW + frozenW, clipT = colHeaderH,
                                clipR = totalW, clipB = colHeaderH + frozenH
                            )
                        }
                        if (effFc > 0) {
                            drawPaneRegion(
                                rStart = firstRow, rEnd = lastRow,
                                cStart = 0, cEnd = effFc - 1,
                                offsetX = 0f, offsetY = panY,
                                clipL = rowHeaderW, clipT = colHeaderH + frozenH,
                                clipR = rowHeaderW + frozenW, clipB = totalH
                            )
                        }
                        if (effFr > 0 && effFc > 0) {
                            drawPaneRegion(
                                rStart = 0, rEnd = effFr - 1,
                                cStart = 0, cEnd = effFc - 1,
                                offsetX = 0f, offsetY = 0f,
                                clipL = rowHeaderW, clipT = colHeaderH,
                                clipR = rowHeaderW + frozenW, clipB = colHeaderH + frozenH
                            )
                        }

                        if (effFr > 0 || effFc > 0) {
                            borderPaint.pathEffect = null
                            borderPaint.color = freezeDividerInt
                            borderPaint.strokeWidth = max(2f, 1.5f * density.density)
                            if (effFr > 0) nc.drawLine(rowHeaderW, colHeaderH + frozenH, totalW, colHeaderH + frozenH, borderPaint)
                            if (effFc > 0) nc.drawLine(rowHeaderW + frozenW, colHeaderH, rowHeaderW + frozenW, totalH, borderPaint)
                        }

                        fillPaint.color = headerBgInt
                        nc.drawRect(rowHeaderW, 0f, totalW, colHeaderH, fillPaint)
                        val baseColTextPx = (11f * scaledDen).coerceIn(18f, 34f)
                        borderPaint.pathEffect = null
                        borderPaint.strokeWidth = 1f
                        borderPaint.color = headerBorderInt

                        fun drawColHeaders(cStart: Int, cEnd: Int, offsetX: Float, clipL: Float, clipR: Float) {
                            if (cStart > cEnd || clipR <= clipL) return
                            nc.save()
                            nc.clipRect(clipL, 0f, clipR, colHeaderH)
                            for (c in cStart..cEnd) {
                                val x0 = rowHeaderW + (lm.colOffsets[c] * z - offsetX)
                                val x1 = rowHeaderW + (lm.colOffsets[c + 1] * z - offsetX)
                                val colW = x1 - x0
                                if (colW <= 0f) continue
                                if (c in selC0..selC1) {
                                    fillPaint.color = selHeaderTint
                                    nc.drawRect(x0, 0f, x1, colHeaderH, fillPaint)
                                }
                                if (colW >= 12f) {
                                    val fitColPx = min(baseColTextPx, max(8f, colW * 0.58f))
                                    headerPaint.textSize = fitColPx
                                    val cFm = headerPaint.fontMetrics
                                    val cBase = (colHeaderH - (cFm.descent - cFm.ascent)) * 0.5f - cFm.ascent
                                    headerPaint.color = headerTextCol
                                    nc.drawText(SpreadsheetEngine.columnLabel(c), (x0 + x1) * 0.5f, cBase, headerPaint)
                                }
                                nc.drawLine(x1, 0f, x1, colHeaderH, borderPaint)
                            }
                            nc.restore()
                        }
                        drawColHeaders(firstCol, lastCol, panX, rowHeaderW + frozenW, totalW)
                        if (effFc > 0) drawColHeaders(0, effFc - 1, 0f, rowHeaderW, rowHeaderW + frozenW)
                        nc.drawLine(rowHeaderW, colHeaderH, totalW, colHeaderH, borderPaint)

                        fillPaint.color = headerBgInt
                        nc.drawRect(0f, colHeaderH, rowHeaderW, totalH, fillPaint)
                        val baseRowTextPx = (10f * scaledDen).coerceIn(16f, 30f)

                        fun drawRowHeaders(rStart: Int, rEnd: Int, offsetY: Float, clipT: Float, clipB: Float) {
                            if (rStart > rEnd || clipB <= clipT) return
                            nc.save()
                            nc.clipRect(0f, clipT, rowHeaderW, clipB)
                            for (r in rStart..rEnd) {
                                val y0 = colHeaderH + (lm.rowOffsets[r] * z - offsetY)
                                val y1 = colHeaderH + (lm.rowOffsets[r + 1] * z - offsetY)
                                val rowH = y1 - y0
                                if (rowH <= 0f) continue
                                if (r in selR0..selR1) {
                                    fillPaint.color = selHeaderTint
                                    nc.drawRect(0f, y0, rowHeaderW, y1, fillPaint)
                                }
                                if (rowH >= 11f) {
                                    val fitRowPx = min(baseRowTextPx, rowH * 0.68f).coerceAtLeast(8f)
                                    headerPaint.textSize = fitRowPx
                                    val rFm = headerPaint.fontMetrics
                                    val rb = y0 + (rowH - (rFm.descent - rFm.ascent)) * 0.5f - rFm.ascent
                                    headerPaint.color = headerTextCol
                                    nc.drawText("${r + 1}", rowHeaderW * 0.5f, rb, headerPaint)
                                }
                                nc.drawLine(0f, y1, rowHeaderW, y1, borderPaint)
                            }
                            nc.restore()
                        }
                        drawRowHeaders(firstRow, lastRow, panY, colHeaderH + frozenH, totalH)
                        if (effFr > 0) drawRowHeaders(0, effFr - 1, 0f, colHeaderH, colHeaderH + frozenH)
                        nc.drawLine(rowHeaderW, colHeaderH, rowHeaderW, totalH, borderPaint)

                        fillPaint.color = headerBgInt
                        nc.drawRect(0f, 0f, rowHeaderW, colHeaderH, fillPaint)
                        nc.drawLine(rowHeaderW, 0f, rowHeaderW, colHeaderH, borderPaint)
                        nc.drawLine(0f, colHeaderH, rowHeaderW, colHeaderH, borderPaint)
                    }
                }

                Surface(
                    color = if (sheetDarkTheme) Color(0xCC262B35) else Color(0xD91E242B),
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { jumpToFitOrAlt() }
                ) {
                    Text(
                        text = "${(zoom * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Surface(color = barBg, shadowElevation = 4.dp) {
            Column {
                HorizontalDivider(color = barBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { showSheetSwitcher = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            VseIcons.ViewList,
                            contentDescription = if (isId) "Daftar sheet" else "Sheet list",
                            tint = if (sheetDarkTheme) Color(0xFFE2E8F0) else Color(0xFF1E293B),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        doc.sheets.forEachIndexed { idx, s ->
                            val active = idx == activeSheetIdx
                            Surface(
                                color = if (active) {
                                    if (sheetDarkTheme) Color(0xFF2B3445) else Color.White
                                } else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                border = if (active) BorderStroke(1.dp, if (sheetDarkTheme) Color(0xFF4B5C78) else Color(0xFFB6C2CF)) else null,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        activeSheetIdx = idx
                                        selectedCell = null
                                    }
                            ) {
                                Text(
                                    text = s.name,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (active) {
                                        if (sheetDarkTheme) Color(0xFF93C5FD) else sheetAccent
                                    } else {
                                        if (sheetDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showActionsSheet && sheet != null) {
        val accent = formatBadgeColor(FileFormatCategory.EXCEL, p.isDark)
        ModalBottomSheet(
            onDismissRequest = onDismissActionsSheet,
            containerColor = p.panel
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = ".${doc.meta.format.shortStamp}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(doc.meta.fileName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${if (isId) "Format Spreadsheet" else "Spreadsheet Format"} · ${doc.sheets.size} sheet · ${sheet.maxRow}×${sheet.maxCol}",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.mute
                        )
                    }
                }
                HorizontalDivider(color = p.border)
                SheetMenuToggleRow(
                    icon = if (sheetDarkTheme) VseIcons.LightMode else VseIcons.DarkMode,
                    label = if (isId) "Lihat dalam tema gelap" else "View in dark theme",
                    checked = sheetDarkTheme,
                    onToggle = { sheetDarkTheme = it }
                )
                SheetMenuActionRow(VseIcons.Search, if (isId) "Cari di sheet" else "Find in sheet") {
                    onDismissActionsSheet()
                    showSearchBar = true
                    onExternalSearchChange(true)
                }
                SheetMenuActionRow(VseIcons.Crop, if (isId) "Pas ke lebar layar" else "Fit to width") {
                    onDismissActionsSheet()
                    layoutModel?.let { lm ->
                        zoom = SpreadsheetViewportMath.fitZoomForWidth(lm.contentW, lastViewW.coerceAtLeast(1f))
                        panX = 0f; panY = 0f
                    }
                }
                SheetMenuActionRow(VseIcons.RotateRight, if (isId) "Reset Zoom 100%" else "Reset zoom 100%") {
                    onDismissActionsSheet()
                    zoom = 1f
                    panX = 0f; panY = 0f
                }
                SheetMenuToggleRow(
                    icon = if (gridlinesEnabled) VseIcons.GridOn else VseIcons.GridOff,
                    label = if (isId) "Garis grid" else "Gridlines",
                    checked = gridlinesEnabled,
                    onToggle = { gridlinesOverride = it }
                )
                HorizontalDivider(color = p.border)
                SheetMenuActionRow(VseIcons.PenDraw, if (isId) "Edit sel & rumus" else "Edit cells & formulas") {
                    onDismissActionsSheet(); onEditSheet()
                }
                SheetMenuActionRow(VseIcons.DownloadSave, if (isId) "Buat salinan" else "Save copy") {
                    onDismissActionsSheet(); onSaveCopy()
                }
                SheetMenuActionRow(VseIcons.Share, if (isId) "Bagikan" else "Share") {
                    onDismissActionsSheet(); onShare()
                }
                SheetMenuActionRow(VseIcons.SwapConvert, if (isId) "Konversi ke PDF / CSV" else "Convert to PDF / CSV") {
                    onDismissActionsSheet(); onOpenTools()
                }
                SheetMenuActionRow(VseIcons.FileDoc, if (isId) "Detail" else "Details") {
                    onDismissActionsSheet(); showDetailsDialog = true
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showSheetSwitcher) {
        ModalBottomSheet(onDismissRequest = { showSheetSwitcher = false }, containerColor = p.panel) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(if (isId) "Pilih Sheet" else "Sheets", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.ink)
                doc.sheets.forEachIndexed { idx, s ->
                    val active = idx == activeSheetIdx
                    Surface(
                        color = if (active) modalAccent.copy(alpha = 0.14f) else p.surfaceAlt,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                            activeSheetIdx = idx
                            selectedCell = null
                            showSheetSwitcher = false
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.name, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) modalAccent else p.ink)
                            Text("${s.maxRow} × ${s.maxCol}", style = MaterialTheme.typography.labelSmall, color = p.mute)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    val detailCell = cellModalTarget
    if (detailCell != null && sheet != null) {
        val coord = "${SpreadsheetEngine.columnLabel(detailCell.col)}${detailCell.row + 1}"
        ModalBottomSheet(onDismissRequest = { cellModalTarget = null }, containerColor = p.panel) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = sheetAccent, shape = RoundedCornerShape(6.dp)) {
                        Text(coord, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        detailCell.hyperlink?.let { url ->
                            TextButton(onClick = {
                                val res = runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                                if (res.isFailure) {
                                    Toast.makeText(
                                        ctx,
                                        if (isId) "Tidak dapat membuka tautan" else "Could not open link",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                cellModalTarget = null
                            }) {
                                Text(if (isId) "Buka Tautan" else "Open Link", color = modalLink, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(detailCell.displayValue))
                            cellModalTarget = null
                        }) {
                            Text(strings.copyPageLabel, color = modalAccent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (!detailCell.formula.isNullOrBlank()) {
                    Surface(color = p.surfaceAlt, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "=${detailCell.formula}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = modalAccent,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                SelectionContainer {
                    Text(
                        text = detailCell.displayValue.ifEmpty { strings.emptyCellText },
                        style = MaterialTheme.typography.bodyLarge,
                        color = p.ink,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp)
                    )
                }
            }
        }
    }

    val rowIdxTarget = rowModalTargetIdx
    if (rowIdxTarget != null && sheet != null && rowIdxTarget in 0 until sheet.maxRow) {
        ModalBottomSheet(onDismissRequest = { rowModalTargetIdx = null }, containerColor = p.panel) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isId) "Baris ${rowIdxTarget + 1}" else "Row ${rowIdxTarget + 1}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.ink)
                    TextButton(onClick = {
                        val rowText = (0 until sheet.maxCol).joinToString(" | ") { c -> sheet.cellAt(rowIdxTarget, c)?.displayValue.orEmpty() }
                        clipboard.setText(AnnotatedString(rowText))
                        rowModalTargetIdx = null
                    }) {
                        Text(if (isId) "Salin Baris" else "Copy row", color = modalAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
                HorizontalDivider(color = p.border)
                for (c in 0 until sheet.maxCol) {
                    val colTitle = sheet.cellAt(0, c)?.displayValue?.takeIf { rowIdxTarget > 0 && it.isNotBlank() }
                        ?: SpreadsheetEngine.columnLabel(c)
                    val v = sheet.cellAt(rowIdxTarget, c)?.displayValue.orEmpty().ifEmpty { "—" }
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(colTitle, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = modalAccent, modifier = Modifier.width(108.dp))
                        Text(v, style = MaterialTheme.typography.bodyMedium, color = p.ink, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider(color = p.border.copy(alpha = 0.45f))
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showDetailsDialog && sheet != null) {
        AlertDialog(
            onDismissRequest = { showDetailsDialog = false },
            containerColor = p.panel,
            title = { Text(if (isId) "Detail Spreadsheet" else "Spreadsheet Details", color = p.ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${if (isId) "Nama" else "Name"}: ${doc.meta.fileName}", color = p.ink, style = MaterialTheme.typography.bodySmall)
                    Text("${if (isId) "Ukuran" else "Size"}: ${UniversalFileLoader.formatBytes(doc.meta.sizeBytes)}", color = p.ink, style = MaterialTheme.typography.bodySmall)
                    Text("${if (isId) "Jumlah Sheet" else "Sheets"}: ${doc.sheets.size}", color = p.ink, style = MaterialTheme.typography.bodySmall)
                    Text("${if (isId) "Dimensi Sheet" else "Sheet size"}: ${sheet.maxRow} × ${sheet.maxCol}", color = p.ink, style = MaterialTheme.typography.bodySmall)
                    Text("${if (isId) "Sel Gabungan (Merged)" else "Merged cells"}: ${sheet.mergedCells.size}", color = p.ink, style = MaterialTheme.typography.bodySmall)
                    Text("${if (isId) "Gaya Sel (Styles)" else "Cell styles"}: ${sheet.styles.size}", color = p.ink, style = MaterialTheme.typography.bodySmall)
                    Text("${if (isId) "Tautan" else "Hyperlinks"}: ${sheet.hyperlinkCount}", color = p.ink, style = MaterialTheme.typography.bodySmall)
                    Text("${if (isId) "Panel Beku (Freeze)" else "Freeze panes"}: ${sheet.freezeRows} ${if (isId) "baris" else "rows"}, ${sheet.freezeCols} ${if (isId) "kolom" else "cols"}", color = p.ink, style = MaterialTheme.typography.bodySmall)
                    if (sheet.rows.isEmpty() && sheet.sparseCells.isNotEmpty()) {
                        Text(if (isId) "Mode Memori: Sparse (hemat RAM)" else "Memory mode: Sparse", color = modalAccent, style = MaterialTheme.typography.bodySmall)
                    }
                    if (sheet.truncated) {
                        Text(if (isId) "Status: Dipangkas pada batas aman (4000×150)" else "Status: Truncated at safe limit (4000×150)", color = Color(0xFFF59E0B), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDetailsDialog = false }) { Text(if (isId) "Tutup" else "Close", color = modalAccent) }
            }
        )
    }
}

private data class DeferredBorder(
    val borders: SheetCellBorders,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val bgHex: String
)

@Composable
private fun SheetMenuActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val p = LocalVsePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = p.ink, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = p.ink)
    }
}

@Composable
private fun SheetMenuToggleRow(icon: ImageVector, label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    val p = LocalVsePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onToggle(!checked) }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = p.ink, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = p.ink, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}
