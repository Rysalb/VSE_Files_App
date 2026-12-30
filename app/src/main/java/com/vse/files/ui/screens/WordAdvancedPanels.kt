package com.vse.files.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vse.files.data.LibraryEntry
import com.vse.files.domain.DetectedFormat
import com.vse.files.parser.ChangeType
import com.vse.files.parser.ImageWrapMode
import com.vse.files.parser.TextRun
import com.vse.files.parser.WordBlock
import com.vse.files.parser.WordExtraMeta
import com.vse.files.parser.WordFootnote
import com.vse.files.parser.WordMailMergeEngine
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.theme.LocalVsePalette

/**
 * Splits `runs` at `[selStart, selEnd)` and applies `transform` only to the overlapping substring!
 */
fun applyRichSpanFormat(
    runs: List<TextRun>,
    selStart: Int,
    selEnd: Int,
    transform: (TextRun) -> TextRun
): List<TextRun> {
    val start = minOf(selStart, selEnd).coerceAtLeast(0)
    val end = maxOf(selStart, selEnd).coerceAtLeast(0)
    if (start == end) {
        return runs.map(transform)
    }
    val out = ArrayList<TextRun>()
    var cursor = 0
    for (r in runs) {
        val rStart = cursor
        val rEnd = cursor + r.text.length
        cursor = rEnd
        if (rEnd <= start || rStart >= end) {
            out.add(r)
        } else {
            if (rStart < start) {
                out.add(r.copy(text = r.text.substring(0, start - rStart)))
            }
            val midStart = (start - rStart).coerceIn(0, r.text.length)
            val midEnd = (end - rStart).coerceIn(0, r.text.length)
            if (midEnd > midStart) {
                out.add(transform(r.copy(text = r.text.substring(midStart, midEnd))))
            }
            if (rEnd > end) {
                out.add(r.copy(text = r.text.substring(end - rStart)))
            }
        }
    }
    return mergeAdjacentRuns(out)
}

private fun mergeAdjacentRuns(runs: List<TextRun>): List<TextRun> {
    val out = ArrayList<TextRun>()
    for (r in runs) {
        if (r.text.isEmpty()) continue
        val prev = out.lastOrNull()
        if (prev != null &&
            prev.bold == r.bold &&
            prev.italic == r.italic &&
            prev.underline == r.underline &&
            prev.fontSizeSp == r.fontSizeSp &&
            prev.colorHex == r.colorHex &&
            prev.changeType == r.changeType &&
            prev.changeAuthor == r.changeAuthor
        ) {
            out[out.lastIndex] = prev.copy(text = prev.text + r.text)
        } else {
            out.add(r)
        }
    }
    return if (out.isEmpty()) listOf(TextRun("")) else out
}

fun buildRichAnnotatedString(runs: List<TextRun>, defaultColor: Color): AnnotatedString = buildAnnotatedString {
    runs.forEach { run ->
        val hexColor = run.colorHex?.takeIf { it.isNotBlank() }?.let {
            runCatching { Color(android.graphics.Color.parseColor("#${it.removePrefix("#")}")) }.getOrNull()
        }
        val color = when (run.changeType) {
            ChangeType.INSERT -> Color(0xFF15803D)
            ChangeType.DELETE -> Color(0xFFB93122)
            ChangeType.NONE -> hexColor ?: defaultColor
        }
        val bg = when (run.changeType) {
            ChangeType.INSERT -> Color(0xFFDCFCE7)
            ChangeType.DELETE -> Color(0xFFFEE2E2)
            ChangeType.NONE -> Color.Unspecified
        }
        val dec = when {
            run.changeType == ChangeType.DELETE -> TextDecoration.LineThrough
            run.changeType == ChangeType.INSERT -> TextDecoration.Underline
            run.underline -> TextDecoration.Underline
            else -> TextDecoration.None
        }
        withStyle(
            SpanStyle(
                fontWeight = if (run.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (run.italic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = dec,
                color = color,
                background = bg
            )
        ) { append(run.text) }
    }
}

@Composable
fun WordLayoutPanel(
    headerText: String,
    footerText: String,
    showPageNumbers: Boolean,
    footnotes: List<WordFootnote>,
    isId: Boolean,
    onHeaderChange: (String) -> Unit,
    onFooterChange: (String) -> Unit,
    onTogglePageNumbers: (Boolean) -> Unit,
    onAddFootnote: (String) -> Unit,
    onUpdateFootnote: (Int, String) -> Unit,
    onDeleteFootnote: (Int) -> Unit
) {
    val palette = LocalVsePalette.current
    var newFnText by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Surface(color = palette.panel, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, palette.border)) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (isId) "Header & Footer Dokumen" else "Document Header & Footer", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.ink)
                Text(if (isId) "Header" else "Header", style = MaterialTheme.typography.labelSmall, color = palette.mute)
                BasicTextField(
                    value = headerText,
                    onValueChange = onHeaderChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                    cursorBrush = SolidColor(palette.accent),
                    decorationBox = { inner ->
                        if (headerText.isEmpty()) Text(if (isId) "Misal: Laporan Internal 2026" else "e.g. Internal Report 2026", color = palette.mute, fontSize = 13.sp)
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(palette.surfaceAlt).padding(10.dp)
                )
                Text(if (isId) "Footer" else "Footer", style = MaterialTheme.typography.labelSmall, color = palette.mute)
                BasicTextField(
                    value = footerText,
                    onValueChange = onFooterChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                    cursorBrush = SolidColor(palette.accent),
                    decorationBox = { inner ->
                        if (footerText.isEmpty()) Text(if (isId) "Misal: Rahasia — Divisi Operasional" else "e.g. Confidential — Operations", color = palette.mute, fontSize = 13.sp)
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(palette.surfaceAlt).padding(10.dp)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isId) "Tampilkan nomor halaman di Footer" else "Show page numbers in Footer", style = MaterialTheme.typography.bodySmall, color = palette.ink)
                    Switch(checked = showPageNumbers, onCheckedChange = onTogglePageNumbers)
                }
            }
        }

        Surface(color = palette.panel, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, palette.border)) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (isId) "Catatan Kaki (Footnotes)" else "Footnotes", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.ink)
                footnotes.forEach { fn ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("${fn.id}.", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = palette.accent)
                        BasicTextField(
                            value = fn.text,
                            onValueChange = { onUpdateFootnote(fn.id, it) },
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.ink),
                            cursorBrush = SolidColor(palette.accent),
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(palette.surfaceAlt).padding(8.dp)
                        )
                        IconButton(onClick = { onDeleteFootnote(fn.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(VseIcons.Delete, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BasicTextField(
                        value = newFnText,
                        onValueChange = { newFnText = it },
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.ink),
                        cursorBrush = SolidColor(palette.accent),
                        decorationBox = { inner ->
                            if (newFnText.isEmpty()) Text(if (isId) "Isi catatan kaki baru…" else "New footnote text…", color = palette.mute, fontSize = 12.sp)
                            inner()
                        },
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(palette.surfaceAlt).padding(8.dp)
                    )
                    Button(
                        onClick = {
                            if (newFnText.isNotBlank()) {
                                onAddFootnote(newFnText.trim())
                                newFnText = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.ink, contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(34.dp)
                    ) { Text(if (isId) "+ Tambah" else "+ Add", fontSize = 11.sp) }
                }
            }
        }
    }
}

@Composable
fun WordTrackChangesPanel(
    trackModeEnabled: Boolean,
    blocks: List<WordBlock>,
    isId: Boolean,
    onToggleTrackMode: (Boolean) -> Unit,
    onAcceptChange: (blockIdx: Int, runIdx: Int) -> Unit,
    onRejectChange: (blockIdx: Int, runIdx: Int) -> Unit,
    onAcceptAll: () -> Unit,
    onRejectAll: () -> Unit
) {
    val palette = LocalVsePalette.current
    val pendingChanges = remember(blocks) {
        buildList {
            blocks.forEachIndexed { bIdx, b ->
                val runs = when (b) {
                    is WordBlock.Heading -> b.runs
                    is WordBlock.Paragraph -> b.runs
                    else -> emptyList()
                }
                runs.forEachIndexed { rIdx, r ->
                    if (r.changeType != ChangeType.NONE) {
                        add(Triple(bIdx, rIdx, r))
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Surface(color = palette.panel, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, palette.border)) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (isId) "Mode Lacak Perubahan" else "Track Changes Mode", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.ink)
                        Text(
                            if (isId) "Edit baru otomatis ditandai hijau (<w:ins>) dan bisa diterima/ditolak." else "New edits are marked green (<w:ins>) and can be accepted/rejected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mute
                        )
                    }
                    Switch(checked = trackModeEnabled, onCheckedChange = onToggleTrackMode)
                }
                if (pendingChanges.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onAcceptAll,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D), contentColor = Color.White),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(34.dp)
                        ) { Text(if (isId) "Terima Semua" else "Accept All", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = onRejectAll,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(34.dp)
                        ) { Text(if (isId) "Tolak Semua" else "Reject All", fontSize = 12.sp, color = palette.accent) }
                    }
                }
            }
        }

        if (pendingChanges.isEmpty()) {
            Text(
                if (isId) "Belum ada revisi yang tertunda." else "No pending tracked revisions.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mute,
                modifier = Modifier.padding(4.dp)
            )
        } else {
            pendingChanges.forEach { (bIdx, rIdx, run) ->
                val isIns = run.changeType == ChangeType.INSERT
                Surface(color = palette.panel, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, palette.border)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = (if (isIns) "+ INSERT" else "− DELETE") + if (run.changeAuthor.isNotBlank()) " · ${run.changeAuthor}" else "",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isIns) Color(0xFF15803D) else palette.accent
                            )
                            Text(
                                text = run.text,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDecoration = if (isIns) TextDecoration.None else TextDecoration.LineThrough
                                ),
                                color = palette.ink
                            )
                        }
                        OutlinedButton(onClick = { onAcceptChange(bIdx, rIdx) }, modifier = Modifier.height(30.dp)) {
                            Text(if (isId) "✓" else "✓", color = Color(0xFF15803D), fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = { onRejectChange(bIdx, rIdx) }, modifier = Modifier.height(30.dp)) {
                            Text("✕", color = palette.accent, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WordMailMergePanel(
    blocks: List<WordBlock>,
    headerText: String,
    footerText: String,
    library: List<LibraryEntry>,
    isId: Boolean,
    onRunMerge: (dataUri: String, dataName: String, asBatchZip: Boolean) -> Unit
) {
    val palette = LocalVsePalette.current
    val placeholders = remember(blocks, headerText, footerText) {
        WordMailMergeEngine.extractPlaceholders(blocks, headerText, footerText)
    }
    val dataFiles = remember(library) {
        library.filter { it.format == DetectedFormat.CSV || it.format == DetectedFormat.TSV || it.format == DetectedFormat.XLSX }
    }
    var selectedUri by remember(dataFiles) { mutableStateOf(dataFiles.firstOrNull()?.uriString.orEmpty()) }
    val selectedEntry = dataFiles.firstOrNull { it.uriString == selectedUri }

    Surface(
        color = palette.panel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (isId) "Mail Merge (CSV / XLSX → DOCX)" else "Mail Merge (CSV / XLSX → DOCX)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.ink)
            Text(
                text = if (placeholders.isEmpty()) {
                    if (isId) "Tulis placeholder seperti {{Nama}} atau {{Tanggal}} di dalam dokumen."
                    else "Add placeholders like {{Name}} or {{Date}} inside your document."
                } else {
                    (if (isId) "Placeholder terdeteksi: " else "Detected placeholders: ") + placeholders.joinToString(", ") { "{{$it}}" }
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (placeholders.isEmpty()) palette.mute else palette.accent
            )
            HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
            if (dataFiles.isEmpty()) {
                Text(
                    if (isId) "Belum ada file CSV/TSV/XLSX di brankas dokumen. Impor file data terlebih dahulu."
                    else "No CSV/TSV/XLSX data files in your vault yet. Import a data file first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mute
                )
            } else {
                Text(if (isId) "Pilih sumber data:" else "Select data source:", style = MaterialTheme.typography.labelSmall, color = palette.mute)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dataFiles.forEach { entry ->
                        val active = entry.uriString == selectedUri
                        Surface(
                            color = if (active) palette.ink else palette.surfaceAlt,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable { selectedUri = entry.uriString }
                        ) {
                            Text(
                                entry.title,
                                fontSize = 12.sp,
                                color = if (active) Color.White else palette.ink,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { selectedEntry?.let { onRunMerge(it.uriString, it.title, false) } },
                        enabled = selectedEntry != null && placeholders.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) { Text(if (isId) "1 DOCX Gabung" else "Single DOCX", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { selectedEntry?.let { onRunMerge(it.uriString, it.title, true) } },
                        enabled = selectedEntry != null && placeholders.isNotEmpty(),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) { Text(if (isId) "ZIP Banyak File" else "Batch ZIP", fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
fun WordImageWrapControls(
    block: WordBlock.EmbeddedImage,
    isId: Boolean,
    onChange: (WordBlock.EmbeddedImage) -> Unit
) {
    val palette = LocalVsePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (isId) "Wrap:" else "Wrap:", style = MaterialTheme.typography.labelSmall, color = palette.mute)
            ImageWrapMode.values().forEach { mode ->
                val label = when (mode) {
                    ImageWrapMode.INLINE -> "Inline"
                    ImageWrapMode.SQUARE -> "Square"
                    ImageWrapMode.TOP_BOTTOM -> "Top/Bot"
                }
                val active = block.wrapMode == mode
                Surface(
                    color = if (active) palette.ink else palette.surfaceAlt,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.clickable { onChange(block.copy(wrapMode = mode)) }
                ) {
                    Text(label, fontSize = 11.sp, color = if (active) Color.White else palette.ink, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            Text(if (isId) "Posisi:" else "Align:", style = MaterialTheme.typography.labelSmall, color = palette.mute)
            listOf("left" to "L", "center" to "C", "right" to "R").forEach { (k, lbl) ->
                val active = block.align == k
                Surface(
                    color = if (active) palette.accent else palette.surfaceAlt,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.clickable { onChange(block.copy(align = k)) }
                ) {
                    Text(lbl, fontSize = 11.sp, color = if (active) Color.White else palette.ink, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            listOf(50f, 75f, 100f).forEach { pct ->
                val active = kotlin.math.abs(block.widthPercent - pct) < 1f
                Surface(
                    color = if (active) palette.ink else palette.surfaceAlt,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.clickable { onChange(block.copy(widthPercent = pct)) }
                ) {
                    Text("${pct.toInt()}%", fontSize = 11.sp, color = if (active) Color.White else palette.ink, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                }
            }
        }
    }
}
