package com.vse.files.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vse.files.MainUiState
import com.vse.files.ToolTab
import com.vse.files.converter.PdfAndConvertEngine
import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.FileTypeClassifier
import com.vse.files.domain.PdfToolsMath
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.strings.AppStrings
import com.vse.files.ui.theme.LocalVsePalette
import com.vse.files.ui.theme.formatBadgeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class MergeQueueItem(
    val uriString: String,
    val title: String,
    val pageCount: Int
)

private data class ConvertSourcePick(
    val uriString: String,
    val title: String,
    val format: DetectedFormat,
    val sizeBytes: Long
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConvertMergeScreen(
    state: MainUiState,
    initialTab: ToolTab,
    preselectedUri: String?,
    strings: AppStrings,
    onBack: () -> Unit,
    onConvert: (sourceUri: String, title: String, target: DetectedFormat) -> Unit,
    onMergePdfs: (uris: List<String>, outputTitle: String) -> Unit,
    onSplitPdf: (sourceUri: String, title: String, pageSpec: String) -> Unit,
    onCompressPdf: (sourceUri: String, title: String, quality: Int) -> Unit
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by rememberSaveable { mutableStateOf(initialTab) }

    // --- Convert Tab State ---
    val convertibleVaultEntries = remember(state.library) {
        state.library.filter { !it.hasParseError && PdfToolsMath.supportedConversionTargets(it.format).isNotEmpty() }
    }
    var selectedConvertSource by remember(preselectedUri, convertibleVaultEntries) {
        val pre = preselectedUri?.let { u ->
            state.library.firstOrNull { !it.hasParseError && it.uriString == u }
                ?.let { ConvertSourcePick(it.uriString, it.title, it.format, it.sizeBytes) }
                ?: state.currentDoc?.takeIf { it !is com.vse.files.parser.ParsedDocument.ErrorDoc }
                    ?.let { ConvertSourcePick(u, it.meta.fileName, it.meta.format, it.meta.sizeBytes) }
        }
        val firstVault = convertibleVaultEntries.firstOrNull()
            ?.let { ConvertSourcePick(it.uriString, it.title, it.format, it.sizeBytes) }
        mutableStateOf(pre ?: firstVault)
    }
    var selectedTarget by remember(selectedConvertSource) {
        val targets = selectedConvertSource?.let { PdfToolsMath.supportedConversionTargets(it.format) }.orEmpty()
        mutableStateOf(targets.firstOrNull())
    }

    val pickConvertFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val picked = withContext(Dispatchers.IO) {
                    var loadedName = uri.lastPathSegment?.substringAfterLast('/') ?: "document"
                    var loadedSize = 0L
                    runCatching {
                        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                            if (c.moveToFirst()) {
                                val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                val si = c.getColumnIndex(OpenableColumns.SIZE)
                                if (ni >= 0 && !c.isNull(ni)) loadedName = c.getString(ni).ifBlank { loadedName }
                                if (si >= 0 && !c.isNull(si)) loadedSize = c.getLong(si).coerceAtLeast(0L)
                            }
                        }
                    }
                    val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                    val hdr = runCatching {
                        context.contentResolver.openInputStream(uri)?.use { ins ->
                            val b = ByteArray(1024)
                            val n = ins.read(b)
                            if (n <= 0) ByteArray(0) else b.copyOf(n)
                        } ?: ByteArray(0)
                    }.getOrDefault(ByteArray(0))
                    val fmt = FileTypeClassifier.classify(loadedName, hdr, mimeType = mime)
                    ConvertSourcePick(uri.toString(), loadedName, fmt, loadedSize)
                }
                selectedConvertSource = picked
            }
        }
    }

    // --- Merge Tab State ---
    val vaultPdfs = remember(state.library) {
        state.library.filter { it.format == DetectedFormat.PDF && !it.hasParseError }
    }
    val mergeQueue = rememberSaveable(
        saver = listSaver(
            save = { list -> list.flatMap { listOf(it.uriString, it.title, it.pageCount.toString()) } },
            restore = { flat ->
                flat.chunked(3).mapNotNull { chunk ->
                    if (chunk.size == 3) MergeQueueItem(chunk[0], chunk[1], chunk[2].toIntOrNull() ?: 1) else null
                }.toMutableStateList()
            }
        )
    ) { mutableStateListOf<MergeQueueItem>() }
    LaunchedEffect(preselectedUri, vaultPdfs) {
        if (mergeQueue.isEmpty()) {
            val preItem = preselectedUri?.let { u -> vaultPdfs.firstOrNull { it.uriString == u } }
            if (preItem != null) {
                mergeQueue.add(MergeQueueItem(preItem.uriString, preItem.title, preItem.pageCount.coerceAtLeast(1)))
            } else if (vaultPdfs.size >= 2) {
                vaultPdfs.take(2).forEach {
                    mergeQueue.add(MergeQueueItem(it.uriString, it.title, it.pageCount.coerceAtLeast(1)))
                }
            }
        }
    }
    val defaultMergeTitle = remember {
        "Merged_${SimpleDateFormat("MMdd_HHmm", Locale.ROOT).format(Date())}"
    }
    var mergeTitleDraft by rememberSaveable { mutableStateOf(defaultMergeTitle) }

    val addMergePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val added = withContext(Dispatchers.IO) {
                    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
                    runCatching {
                        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) {
                                val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni).ifBlank { name }
                            }
                        }
                    }
                    var cnt = -1
                    val tmp = File(context.cacheDir, "probe_merge_${System.currentTimeMillis()}.pdf")
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { ins ->
                            FileOutputStream(tmp).use { out ->
                                UniversalFileLoader.copyStreamBounded(ins, out)
                            }
                        }
                        cnt = PdfAndConvertEngine.getPdfPageCount(tmp)
                    }
                    tmp.delete()
                    if (cnt > 0) MergeQueueItem(uri.toString(), name, cnt) else null
                }
                if (added != null) {
                    mergeQueue.add(added)
                } else {
                    android.widget.Toast.makeText(context, strings.invalidPdfMsg, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // --- Split & Compress Tab State ---
    var splitSource by remember(preselectedUri, vaultPdfs) {
        val pre = preselectedUri?.let { u -> vaultPdfs.firstOrNull { it.uriString == u } }
            ?: vaultPdfs.firstOrNull()
        mutableStateOf(pre?.let { MergeQueueItem(it.uriString, it.title, it.pageCount.coerceAtLeast(1)) })
    }
    var actualSplitPages by remember(splitSource) { mutableIntStateOf(splitSource?.pageCount ?: 1) }
    LaunchedEffect(splitSource) {
        val s = splitSource ?: return@LaunchedEffect
        val u = Uri.parse(s.uriString)
        if (u.scheme == "file" && u.path != null) {
            val cnt = PdfAndConvertEngine.getPdfPageCount(File(u.path!!))
            if (cnt > 0) actualSplitPages = cnt
        }
    }
    var splitSpecDraft by rememberSaveable { mutableStateOf("1") }
    var compressQuality by rememberSaveable { mutableIntStateOf(state.userSettings.defaultCompressQuality) }

    val isNarrowScreen = LocalConfiguration.current.screenWidthDp < 400

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
    ) {
        Surface(color = p.panel) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(VseIcons.ArrowBack, strings.back, tint = p.ink)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = strings.toolsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = p.ink,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.isRunningTool) {
                        CircularProgressIndicator(
                            color = p.accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp).padding(end = 4.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ToolTab.CONVERT to (if (isNarrowScreen) strings.convertTabShort else strings.convertTab),
                        ToolTab.MERGE_PDF to (if (isNarrowScreen) strings.mergeTabShort else strings.mergePdfTab),
                        ToolTab.SPLIT_COMPRESS to (if (isNarrowScreen) strings.pdfSplitTabShort else strings.pdfSplitTab)
                    ).forEach { (tab, label) ->
                        val active = activeTab == tab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    activeTab = tab
                                },
                            color = if (active) p.ink else p.surfaceAlt,
                            border = BorderStroke(1.dp, if (active) p.ink else p.border),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) p.bg else p.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = p.border)
            }
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
        Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
        when (activeTab) {
            ToolTab.CONVERT -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.convertFromLabel.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelMedium, color = p.mute)
                            OutlinedButton(
                                onClick = { pickConvertFileLauncher.launch(arrayOf("*/*")) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, p.border),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(VseIcons.FolderOpen, null, tint = p.ink, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.pickSourceFile, color = p.ink, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    if (convertibleVaultEntries.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                convertibleVaultEntries.take(10).forEach { entry ->
                                    val chosen = selectedConvertSource?.uriString == entry.uriString
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                selectedConvertSource = ConvertSourcePick(entry.uriString, entry.title, entry.format, entry.sizeBytes)
                                            },
                                        color = if (chosen) p.accent.copy(alpha = 0.12f) else p.panel,
                                        border = BorderStroke(1.dp, if (chosen) p.accentInk else p.border),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            FormatStampBadge(entry.format.shortStamp, formatBadgeColor(entry.format.category, p.isDark))
                                            Column {
                                                Text(
                                                    entry.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = p.ink,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (entry.sizeBytes > 0L) {
                                                    Text(
                                                        UniversalFileLoader.formatBytes(entry.sizeBytes),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = p.mute
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val src = selectedConvertSource
                    if (src == null) {
                        item {
                            Surface(
                                color = p.panel,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, p.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    strings.noConvertTargets,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = p.mute,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        val isFromVaultCarousel = convertibleVaultEntries.any { it.uriString == src.uriString }
                        if (!isFromVaultCarousel) {
                            item {
                                Surface(
                                    color = p.panel,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, p.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        FormatStampBadge(src.format.shortStamp, formatBadgeColor(src.format.category, p.isDark))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(src.title, style = MaterialTheme.typography.titleMedium, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (src.sizeBytes > 0L) {
                                                Text(UniversalFileLoader.formatBytes(src.sizeBytes), style = MaterialTheme.typography.labelMedium, color = p.mute)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val targets = PdfToolsMath.supportedConversionTargets(src.format)
                        item {
                            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                Text(strings.convertToLabel.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelMedium, color = p.mute)
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    targets.forEach { tgt ->
                                        val active = selectedTarget == tgt
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    selectedTarget = tgt
                                                },
                                            color = if (active) p.accent else p.panel,
                                            border = BorderStroke(1.dp, if (active) p.accent else p.border),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(VseIcons.SwapConvert, null, tint = if (active) p.onAccent else p.accentInk, modifier = Modifier.size(16.dp))
                                                Text(
                                                    text = tgt.shortStamp,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (active) p.onAccent else p.ink
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            val chosenTarget = selectedTarget
                            Button(
                                onClick = {
                                    if (chosenTarget != null) {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onConvert(src.uriString, src.title, chosenTarget)
                                    }
                                },
                                enabled = chosenTarget != null && !state.isRunningTool,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .heightIn(min = 52.dp)
                            ) {
                                Text(if (state.isRunningTool) strings.processingTool else strings.convertAction)
                            }
                        }
                    }
                }
            }

            ToolTab.MERGE_PDF -> {
                val totalPages = mergeQueue.sumOf { it.pageCount.coerceAtLeast(1) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${mergeQueue.size} PDF · $totalPages ${strings.totalPagesUnit}",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.mute,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            OutlinedButton(
                                onClick = { addMergePdfLauncher.launch(arrayOf("application/pdf")) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, p.border),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(VseIcons.AddPlus, null, tint = p.ink, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.addPdfFromPhone, color = p.ink, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    if (vaultPdfs.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                vaultPdfs.forEach { pdfEntry ->
                                    val alreadyIn = mergeQueue.any { it.uriString == pdfEntry.uriString }
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (alreadyIn) {
                                                    mergeQueue.removeAll { it.uriString == pdfEntry.uriString }
                                                } else {
                                                    mergeQueue.add(
                                                        MergeQueueItem(
                                                            pdfEntry.uriString,
                                                            pdfEntry.title,
                                                            pdfEntry.pageCount.coerceAtLeast(1)
                                                        )
                                                    )
                                                }
                                            },
                                        color = if (alreadyIn) p.surfaceAlt else p.panel,
                                        border = BorderStroke(1.dp, p.border),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                if (alreadyIn) VseIcons.Check else VseIcons.AddPlus,
                                                null,
                                                tint = if (alreadyIn) p.ink else p.accentInk,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(pdfEntry.title, style = MaterialTheme.typography.labelMedium, color = p.ink, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (mergeQueue.isEmpty()) {
                        item {
                            Surface(
                                color = p.panel,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, p.border),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                            ) {
                                Text(strings.mergeNeedTwo, color = p.mute, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(18.dp))
                            }
                        }
                    } else {
                        itemsIndexed(mergeQueue) { idx, item ->
                            Surface(
                                color = p.panel,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, p.border),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(color = p.accent, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            "${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = p.onAccent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.bodyMedium, color = p.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(strings.pageCountText(item.pageCount), style = MaterialTheme.typography.labelMedium, color = p.mute)
                                    }
                                    IconButton(
                                        onClick = {
                                            if (idx > 0) {
                                                val moved = mergeQueue.removeAt(idx)
                                                mergeQueue.add(idx - 1, moved)
                                            }
                                        },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(VseIcons.ArrowUp, strings.moveUpDesc, tint = if (idx > 0) p.ink else p.mute.copy(alpha = 0.35f), modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (idx < mergeQueue.lastIndex) {
                                                val moved = mergeQueue.removeAt(idx)
                                                mergeQueue.add(idx + 1, moved)
                                            }
                                        },
                                        enabled = idx < mergeQueue.lastIndex,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(VseIcons.ArrowDown, strings.moveDownDesc, tint = if (idx < mergeQueue.lastIndex) p.ink else p.mute.copy(alpha = 0.35f), modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { mergeQueue.removeAt(idx) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(VseIcons.Close, strings.delete, tint = p.mute, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(strings.mergedFilenameLabel, style = MaterialTheme.typography.labelMedium, color = p.mute)
                            Surface(
                                color = p.panel,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, p.border),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (mergeTitleDraft.isEmpty()) {
                                        Text(strings.exportTitleHint, style = MaterialTheme.typography.bodyMedium, color = p.mute)
                                    }
                                    BasicTextField(
                                        value = mergeTitleDraft,
                                        onValueChange = { mergeTitleDraft = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                                        cursorBrush = SolidColor(p.accent),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onMergePdfs(mergeQueue.map { it.uriString }, mergeTitleDraft)
                            },
                            enabled = mergeQueue.size >= 2 && !state.isRunningTool,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 52.dp)
                        ) {
                            Icon(VseIcons.MergeLayers, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (state.isRunningTool) strings.processingTool else strings.mergeAction)
                        }
                    }
                }
            }

            ToolTab.SPLIT_COMPRESS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (vaultPdfs.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                vaultPdfs.forEach { pdfEntry ->
                                    val chosen = splitSource?.uriString == pdfEntry.uriString
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                splitSource = MergeQueueItem(pdfEntry.uriString, pdfEntry.title, pdfEntry.pageCount.coerceAtLeast(1))
                                            },
                                        color = if (chosen) p.accent.copy(alpha = 0.12f) else p.panel,
                                        border = BorderStroke(1.dp, if (chosen) p.accentInk else p.border),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = pdfEntry.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = p.ink,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val targetPdf = splitSource
                    if (targetPdf == null) {
                        item {
                            Surface(color = p.panel, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, p.border), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                Text(strings.noConvertTargets, color = p.mute, modifier = Modifier.padding(18.dp))
                            }
                        }
                    } else {
                        item {
                            Surface(color = p.panel, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, p.border), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("${strings.extractPagesAction} (${targetPdf.title} · ${strings.pageCountText(actualSplitPages)})", style = MaterialTheme.typography.titleMedium, color = p.ink)
                                    Text(strings.splitPagesInputLabel, style = MaterialTheme.typography.labelMedium, color = p.mute)
                                    Surface(
                                        color = p.surfaceAlt,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, p.border),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (splitSpecDraft.isEmpty()) {
                                                Text(strings.splitRangeHint, style = MaterialTheme.typography.bodyMedium, color = p.mute)
                                            }
                                            BasicTextField(
                                                value = splitSpecDraft,
                                                onValueChange = { splitSpecDraft = it },
                                                enabled = actualSplitPages > 1,
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = if (actualSplitPages > 1) p.ink else p.mute),
                                                cursorBrush = SolidColor(p.accent),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                    val parsedPreview = PdfToolsMath.parsePageSpec(splitSpecDraft, actualSplitPages)
                                    val canSplit = actualSplitPages > 1 && parsedPreview.isSuccess
                                    Text(
                                        text = when {
                                            actualSplitPages <= 1 -> strings.splitNeedMultiPage
                                            parsedPreview.isSuccess -> strings.pageCountText(parsedPreview.getOrNull()?.size ?: 0)
                                            else -> parsedPreview.exceptionOrNull()?.message ?: "Invalid range"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (canSplit || actualSplitPages <= 1) p.mute else p.accentInk
                                    )
                                    Button(
                                        onClick = { onSplitPdf(targetPdf.uriString, targetPdf.title, splitSpecDraft) },
                                        enabled = canSplit && !state.isRunningTool,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Text(strings.extractPagesAction)
                                    }
                                }
                            }
                        }

                        item {
                            Surface(color = p.panel, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, p.border), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(strings.compressPdfAction, style = MaterialTheme.typography.titleMedium, color = p.ink)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(
                                            Triple(55, "55%", strings.compressSmallHint),
                                            Triple(72, "72%", strings.compressBalancedHint),
                                            Triple(85, "85%", strings.compressSharpHint)
                                        ).forEach { (q, lbl, sub) ->
                                            val active = compressQuality == q
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { compressQuality = q },
                                                color = if (active) p.ink else p.surfaceAlt,
                                                border = BorderStroke(1.dp, if (active) p.ink else p.border),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center,
                                                    modifier = Modifier.padding(vertical = 8.dp)
                                                ) {
                                                    Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (active) p.bg else p.ink)
                                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = if (active) p.bg.copy(alpha = 0.78f) else p.mute)
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = strings.compressRasterNote,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = p.mute
                                    )
                                    val matchingSummary = state.lastCompressSummary?.takeIf { it.first == targetPdf.uriString }?.second
                                    if (matchingSummary != null) {
                                        Surface(
                                            color = p.surfaceAlt,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, p.border),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = matchingSummary,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = p.ink,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onCompressPdf(targetPdf.uriString, targetPdf.title, compressQuality) },
                                        enabled = !state.isRunningTool,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, p.ink),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Text(strings.compressPdfAction, color = p.ink)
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
    }
}
