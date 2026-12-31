package com.vse.files.ui.screens

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vse.files.DeviceFolderFile
import com.vse.files.LibraryFilter
import com.vse.files.MainUiState
import com.vse.files.ToolTab
import com.vse.files.data.AppLanguage
import com.vse.files.data.LibraryEntry
import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.FileFormatCategory
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.ui.components.ArchivalScannerIllustration
import com.vse.files.ui.components.ToolIcons
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.components.VseLogoMark
import com.vse.files.ui.strings.AppStrings
import com.vse.files.ui.theme.LocalVsePalette
import com.vse.files.ui.theme.formatBadgeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HubSort { NEWEST, NAME, SIZE }

private data class HubToolItem(
    val titleId: String,
    val titleEn: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit
)

private data class ToolPickerMeta(
    val titleId: String,
    val titleEn: String,
    val subId: String,
    val subEn: String,
    val mimes: Array<String>,
    val btnId: String,
    val btnEn: String,
    val formatFilter: (DetectedFormat) -> Boolean
)

/**
 * Clean-room editorial VSE Files Hub combining:
 * - Warm Paper / Obsidian archival visual identity (distinct VSE Files brand)
 * - 4-tab Bottom Navigation (Files, Recent, Tools, Settings) + elevated center Scan action
 * - Sort (Newest/Name/Size), Grid/List toggle, Multi-select, and per-file Action Bottom Sheet
 * - Categorized Tools Hub with bespoke tailored vector icons
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeHubScreen(
    state: MainUiState,
    strings: AppStrings,
    onScanClick: () -> Unit,
    onOpenFileClick: () -> Unit,
    onOpenToolTab: (ToolTab, String?) -> Unit,
    onOpenToolSourceForEdit: (uriString: String, fileName: String, initialEditTab: Int) -> Unit = { _, _, _ -> },
    onBrowseFolderClick: () -> Unit,
    onGrantAllDocsAccess: () -> Unit = {},
    onRefreshDeviceDocs: () -> Unit = {},
    onPickAnotherFolder: () -> Unit,
    onFolderFileClick: (DeviceFolderFile) -> Unit,
    onFolderUp: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterSelect: (LibraryFilter) -> Unit,
    onEntryClick: (LibraryEntry) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRenameEntry: (String, String) -> Unit,
    onShareEntry: (LibraryEntry) -> Unit,
    onShareMultiple: (List<LibraryEntry>) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onDeleteMultiple: (Set<String>) -> Unit,
    onRestoreTrash: (String) -> Unit = {},
    onDeleteTrashPermanent: (String) -> Unit = {},
    onEmptyTrash: () -> Unit = {},
    onCreateBlankPdf: (title: String, pages: Int, paperSize: String, landscape: Boolean) -> Unit = { _, _, _, _ -> },
    onRunOcrExtractText: (uriString: String, fileName: String, isPdf: Boolean) -> Unit = { _, _, _ -> },
    onRunSearchablePdf: (uriString: String, fileName: String, isPdf: Boolean) -> Unit = { _, _, _ -> },
    onComposeIdCardPdf: (frontUri: String, backUri: String?, title: String) -> Unit = { _, _, _ -> },
    onBatchScanClick: () -> Unit = onScanClick,
    onOpenOcrTxtResult: (uriString: String, fileName: String) -> Unit = { _, _ -> },
    onDismissOcrResult: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    val isId = state.language == AppLanguage.ID
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || config.screenWidthDp >= 600

    var activeNavTab by rememberSaveable { mutableIntStateOf(0) } // 0=Files, 1=Recent, 2=Tools
    var isGridView by rememberSaveable { mutableStateOf(false) }
    var sortMode by rememberSaveable { mutableStateOf(HubSort.NEWEST) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var showBlankPdfDialog by remember { mutableStateOf(false) }
    var blankTitle by remember { mutableStateOf("Dokumen Baru") }
    var blankPages by remember { mutableStateOf("1") }
    var blankSize by remember { mutableStateOf("A4") }
    var blankLandscape by remember { mutableStateOf(false) }
    var pendingToolAction by remember { mutableStateOf<DirectToolAction?>(null) }
    var showIdCardDialog by remember { mutableStateOf(false) }
    var ocrPickerMode by remember { mutableStateOf<String?>(null) } // "extract" | "searchable"
    var qrScannedValue by remember { mutableStateOf<String?>(null) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var recentStarredOnly by rememberSaveable { mutableStateOf(false) }
    var dismissAccessBanner by rememberSaveable { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<LibraryEntry?>(null) }
    var renameTarget by remember { mutableStateOf<LibraryEntry?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<LibraryEntry?>(null) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }

    val allDocs = remember(state.library, state.deviceDocs) { state.allDocuments }
    val vaultSelectedIds = remember(selectedIds) { selectedIds.filter { !it.startsWith("dev_") }.toSet() }

    LaunchedEffect(allDocs) {
        val valid = allDocs.map { it.id }.toSet()
        selectedIds = selectedIds.intersect(valid)
        if (selectedIds.isEmpty() && isSelectionMode && allDocs.isEmpty()) isSelectionMode = false
    }

    BackHandler(enabled = isSelectionMode || state.showingFolderView || activeNavTab != 0) {
        when {
            isSelectionMode -> { isSelectionMode = false; selectedIds = emptySet() }
            state.showingFolderView -> onFolderUp()
            else -> activeNavTab = 0
        }
    }

    // Filtered & sorted documents across BOTH Vault & auto-detected device storage
    val sourceDocs = remember(state.library, allDocs, activeNavTab) {
        if (activeNavTab == 1) state.library else allDocs
    }
    val visibleEntries = remember(sourceDocs, state.searchQuery, state.activeFilter, sortMode, activeNavTab, recentStarredOnly) {
        val q = state.searchQuery.trim().lowercase(Locale.ROOT)
        val filtered = sourceDocs.filter { entry ->
            val matchQ = q.isEmpty() || entry.title.lowercase(Locale.ROOT).contains(q)
            val matchTab = if (activeNavTab == 1) {
                !recentStarredOnly || entry.isFavorite
            } else {
                when (state.activeFilter) {
                    LibraryFilter.ALL -> true
                    LibraryFilter.SCANS -> entry.isScanned
                    LibraryFilter.STARRED -> entry.isFavorite
                    LibraryFilter.PDF -> entry.format.category == FileFormatCategory.PDF
                    LibraryFilter.WORD -> entry.format.category == FileFormatCategory.WORD
                    LibraryFilter.EXCEL -> entry.format.category == FileFormatCategory.EXCEL
                    LibraryFilter.PPT -> entry.format.category == FileFormatCategory.POWERPOINT
                    LibraryFilter.OTHER -> entry.format.category !in setOf(
                        FileFormatCategory.PDF, FileFormatCategory.WORD, FileFormatCategory.EXCEL, FileFormatCategory.POWERPOINT
                    )
                }
            }
            matchQ && matchTab
        }
        when (if (activeNavTab == 1) HubSort.NEWEST else sortMode) {
            HubSort.NEWEST -> filtered.sortedByDescending { it.updatedAtMs }
            HubSort.NAME -> filtered.sortedBy { it.title.lowercase(Locale.ROOT) }
            HubSort.SIZE -> filtered.sortedByDescending { it.sizeBytes }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .displayCutoutPadding()
    ) {
        // Editorial Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VseLogoMark(modifier = Modifier.size(34.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (activeNavTab) {
                        1 -> if (isId) "Terbaru" else "Recent"
                        2 -> if (isId) "Semua Alat" else "All Tools"
                        else -> strings.appTitle
                    },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold
                    ),
                    color = p.ink,
                    maxLines = 1
                )
                Text(
                    text = when (activeNavTab) {
                        1 -> if (isId) "Akses cepat & favorit" else "Quick access & starred"
                        2 -> if (isId) "OCR, konversi & keamanan lokal" else "Local OCR, convert & security"
                        else -> strings.appSubtitle
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = p.mute,
                    maxLines = 1
                )
            }
            Surface(
                color = p.panel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier.height(36.dp).clip(RoundedCornerShape(10.dp)).clickable { onToggleLanguage() }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(VseIcons.LanguageGlobe, null, tint = p.ink, modifier = Modifier.size(15.dp))
                    Text(if (isId) "ID" else "EN", style = MaterialTheme.typography.labelMedium, color = p.ink)
                }
            }
            Surface(
                color = p.panel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).clickable { onToggleTheme() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(if (p.isDark) VseIcons.LightMode else VseIcons.DarkMode, null, tint = p.ink, modifier = Modifier.size(17.dp))
                }
            }
        }

        // Main Tab Content
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = activeNavTab,
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                label = "hub_tab_switch"
            ) { tab ->
                when (tab) {
                    2 -> AllToolsCatalogView(
                        isId = isId,
                        isLandscape = isLandscape,
                        trashCount = state.trashEntries.size,
                        onScanDocument = onScanClick,
                        onBatchScan = onBatchScanClick,
                        onIdCardScan = { showIdCardDialog = true },
                        onQrScanner = {
                            runCatching {
                                val scanner = com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(ctx)
                                scanner.startScan()
                                    .addOnSuccessListener { barcode ->
                                        val v = barcode.rawValue.orEmpty().trim()
                                        if (v.isNotEmpty()) qrScannedValue = v
                                    }
                                    .addOnFailureListener {
                                        onShowMessage(
                                            if (isId) "Pemindai QR membutuhkan Google Play Services"
                                            else "QR scanner requires Google Play Services"
                                        )
                                    }
                            }.onFailure {
                                onShowMessage(
                                    if (isId) "Pemindai QR tidak tersedia di perangkat ini"
                                    else "QR scanner unavailable on this device"
                                )
                            }
                        },
                        onOpenToolTab = onOpenToolTab,
                        onPickToolSource = { action -> pendingToolAction = action },
                        onOpenBlankPdf = {
                            blankTitle = if (isId) "Dokumen Baru" else "Blank Document"
                            blankPages = "1"
                            showBlankPdfDialog = true
                        },
                        onOpenTrash = { showTrashSheet = true },
                        onOpenExtractTextOcr = { ocrPickerMode = "extract" },
                        onOpenSearchablePdfOcr = { ocrPickerMode = "searchable" }
                    )
                    else -> {
                        // Files (0) or Recent (1)
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (isSelectionMode) {
                                SelectionHeaderBar(
                                    count = selectedIds.size,
                                    totalCount = visibleEntries.size,
                                    isId = isId,
                                    onCancel = { isSelectionMode = false; selectedIds = emptySet() },
                                    onSelectAll = {
                                        selectedIds = if (selectedIds.size == visibleEntries.size) emptySet()
                                        else visibleEntries.map { it.id }.toSet()
                                    }
                                )
                            } else {
                                // Search + Action Icons Row
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(p.panel)
                                            .border(1.dp, p.border, RoundedCornerShape(12.dp))
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(VseIcons.Search, null, tint = p.mute, modifier = Modifier.size(18.dp))
                                        BasicTextField(
                                            value = state.searchQuery,
                                            onValueChange = onSearchChange,
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                                            cursorBrush = SolidColor(p.accent),
                                            decorationBox = { inner ->
                                                if (state.searchQuery.isEmpty()) Text(strings.searchHint, color = p.mute, fontSize = 14.sp)
                                                inner()
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (state.searchQuery.isNotEmpty()) {
                                            Icon(
                                                VseIcons.Close, null, tint = p.mute,
                                                modifier = Modifier.size(17.dp).clickable { onSearchChange("") }
                                            )
                                        }
                                    }
                                    if (tab == 0) {
                                        Surface(
                                            color = p.panel,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, p.border),
                                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable { onBrowseFolderClick() }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(VseIcons.FolderOpen, null, tint = p.ink, modifier = Modifier.size(19.dp))
                                            }
                                        }
                                    }
                                }

                                // Format Filter Strip (Files) or Starred Chip (Recent) + View/Sort Controls
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(rememberScrollState())
                                            .padding(start = 16.dp, end = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (tab == 0) {
                                            val filters = listOf(
                                                LibraryFilter.ALL to strings.filterAll,
                                                LibraryFilter.PDF to "PDF",
                                                LibraryFilter.WORD to "Word",
                                                LibraryFilter.EXCEL to "Excel",
                                                LibraryFilter.PPT to "PPT",
                                                LibraryFilter.SCANS to strings.filterScans,
                                                LibraryFilter.STARRED to strings.filterFavorites
                                            )
                                            filters.forEach { (flt, lbl) ->
                                                val active = state.activeFilter == flt
                                                val dotColor = when (flt) {
                                                    LibraryFilter.PDF -> formatBadgeColor(FileFormatCategory.PDF, p.isDark)
                                                    LibraryFilter.WORD -> formatBadgeColor(FileFormatCategory.WORD, p.isDark)
                                                    LibraryFilter.EXCEL -> formatBadgeColor(FileFormatCategory.EXCEL, p.isDark)
                                                    LibraryFilter.PPT -> formatBadgeColor(FileFormatCategory.POWERPOINT, p.isDark)
                                                    else -> null
                                                }
                                                Surface(
                                                    color = if (active) p.ink else p.panel,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, if (active) p.ink else p.border),
                                                    modifier = Modifier.height(34.dp).clip(RoundedCornerShape(10.dp)).clickable { onFilterSelect(flt) }
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 9.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        if (dotColor != null && !active) {
                                                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                                                        }
                                                        Text(
                                                            lbl,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (active) p.bg else p.ink,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            listOf(false to (if (isId) "Semua Terbaru" else "All Recent"), true to (if (isId) "Favorit" else "Starred")).forEach { (starOnly, lbl) ->
                                                val active = recentStarredOnly == starOnly
                                                Surface(
                                                    color = if (active) p.ink else p.panel,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, if (active) p.ink else p.border),
                                                    modifier = Modifier.height(34.dp).clip(RoundedCornerShape(10.dp)).clickable { recentStarredOnly = starOnly }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                                        Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (active) p.bg else p.ink)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    // Sort + Grid/List Controls
                                    if (tab == 0) {
                                        IconButton(onClick = { showSortSheet = true }, modifier = Modifier.size(36.dp)) {
                                            Icon(VseIcons.SortLines, null, tint = p.ink, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = { isGridView = !isGridView },
                                        modifier = Modifier.padding(end = 8.dp).size(36.dp)
                                    ) {
                                        Icon(if (isGridView) VseIcons.ViewList else VseIcons.ViewGrid, null, tint = p.ink, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            // Auto-detect banner when All Files Access isn't granted yet + All Documents count header
                            if (tab == 0 && !state.showingFolderView && !isSelectionMode) {
                                if (!state.hasAllDocsPermission && !dismissAccessBanner) {
                                    Surface(
                                        color = p.panel,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, p.accent.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(VseIcons.FolderOpen, null, tint = p.accentInk, modifier = Modifier.size(22.dp))
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    if (isId) "Deteksi semua dokumen di HP" else "Auto-detect device documents",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = p.ink
                                                )
                                                Text(
                                                    if (isId) "Tampilkan PDF, Word, Excel & PPT langsung tanpa buka folder."
                                                    else "Show PDF, Word, Excel & PPT right here without opening folders.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = p.mute
                                                )
                                            }
                                            Surface(
                                                color = p.accent,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onGrantAllDocsAccess() }
                                            ) {
                                                Text(
                                                    if (isId) "Izinkan" else "Allow",
                                                    color = p.onAccent,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                                )
                                            }
                                            Icon(
                                                VseIcons.Close,
                                                contentDescription = strings.cancel,
                                                tint = p.mute,
                                                modifier = Modifier.size(18.dp).clickable { dismissAccessBanner = true }
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            if (isId) "Semua Dokumen" else "All Documents",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = p.ink
                                        )
                                        if (state.isScanningDeviceDocs) {
                                            Text(if (isId) "memindai…" else "scanning…", style = MaterialTheme.typography.labelSmall, color = p.mute)
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            if (isId) "Segarkan" else "Refresh",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = p.accentInk,
                                            modifier = Modifier.clickable { onRefreshDeviceDocs() }
                                        )
                                        Surface(
                                            color = p.accent.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "${visibleEntries.size}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                                                color = p.accentInk,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Content Body: Folder View or Vault List/Grid or Empty State
                            when {
                                state.showingFolderView && tab == 0 -> {
                                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = state.folderPathStack.lastOrNull()?.second ?: strings.folderLabel,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = p.ink
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    if (isId) "Ganti Folder" else "Change",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = p.accentInk,
                                                    modifier = Modifier.clickable { onPickAnotherFolder() }
                                                )
                                                Text(
                                                    strings.closeFolder,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = p.mute,
                                                    modifier = Modifier.clickable { onFolderUp() }
                                                )
                                            }
                                        }
                                        if (state.folderFiles.isEmpty()) {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Text(strings.folderEmpty, color = p.mute, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        } else {
                                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                                                items(state.folderFiles, key = { it.uriString }) { file ->
                                                    Surface(
                                                        color = p.panel,
                                                        shape = RoundedCornerShape(12.dp),
                                                        border = BorderStroke(1.dp, p.border),
                                                        modifier = Modifier.fillMaxWidth().clickable { onFolderFileClick(file) }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(12.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                        ) {
                                                            if (file.isDirectory) {
                                                                Icon(VseIcons.FolderOpen, null, tint = p.accentInk, modifier = Modifier.size(22.dp))
                                                            } else {
                                                                FormatStampBadge(file.format.shortStamp, formatBadgeColor(file.format.category, p.isDark))
                                                            }
                                                            Column(Modifier.weight(1f)) {
                                                                Text(file.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                if (!file.isDirectory) {
                                                                    Text(UniversalFileLoader.formatBytes(file.sizeBytes), style = MaterialTheme.typography.labelSmall, color = p.mute)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                visibleEntries.isEmpty() -> {
                                    HubEmptyState(
                                        isId = isId,
                                        hasSearch = state.searchQuery.isNotBlank(),
                                        onScanClick = onScanClick,
                                        onOpenFileClick = onOpenFileClick
                                    )
                                }
                                isGridView -> {
                                    val cols = if (isLandscape) 3 else 2
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(cols),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        items(visibleEntries, key = { it.id }) { entry ->
                                            val isSelected = selectedIds.contains(entry.id)
                                            HubDocumentGridCard(
                                                entry = entry,
                                                isSelected = isSelected,
                                                selectionMode = isSelectionMode,
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        selectedIds = if (isSelected) selectedIds - entry.id else selectedIds + entry.id
                                                    } else onEntryClick(entry)
                                                },
                                                onLongClick = {
                                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                    isSelectionMode = true
                                                    selectedIds = selectedIds + entry.id
                                                },
                                                onMoreClick = { actionTarget = entry }
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    LazyColumn(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        item {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (tab == 1) (if (isId) "DOKUMEN TERBARU" else "RECENT DOCUMENTS")
                                                    else (if (isId) "DAFTAR FILE" else "FILES"),
                                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold),
                                                    color = p.mute
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Text(
                                                        if (isId) "Buka File" else "Import",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = p.accentInk,
                                                        modifier = Modifier.clickable { onOpenFileClick() }
                                                    )
                                                    if (tab == 1) {
                                                        Text("${visibleEntries.size}", style = MaterialTheme.typography.labelSmall, color = p.mute)
                                                    }
                                                }
                                            }
                                        }
                                        items(visibleEntries, key = { it.id }) { entry ->
                                            val isSelected = selectedIds.contains(entry.id)
                                            HubDocumentRowCard(
                                                entry = entry,
                                                isId = isId,
                                                isSelected = isSelected,
                                                selectionMode = isSelectionMode,
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        selectedIds = if (isSelected) selectedIds - entry.id else selectedIds + entry.id
                                                    } else onEntryClick(entry)
                                                },
                                                onLongClick = {
                                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                    isSelectionMode = true
                                                    selectedIds = selectedIds + entry.id
                                                },
                                                onToggleFavorite = { onToggleFavorite(entry.id) },
                                                onMoreClick = { actionTarget = entry }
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

        // Bottom Multi-Select Action Bar OR Main 4-Tab Bottom Nav + Elevated Center Scan FAB
        if (isSelectionMode) {
            Surface(color = p.panel, shadowElevation = 6.dp) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                    HorizontalDivider(color = p.border)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val list = allDocs.filter { it.id in selectedIds }
                                if (list.isNotEmpty()) onShareMultiple(list)
                            },
                            enabled = selectedIds.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = p.ink, contentColor = p.bg),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) { Text(if (isId) "Bagikan (${selectedIds.size})" else "Share (${selectedIds.size})") }
                        Button(
                            onClick = { confirmDeleteSelected = true },
                            enabled = vaultSelectedIds.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) { Text(if (isId) "Hapus (${vaultSelectedIds.size})" else "Delete (${vaultSelectedIds.size})") }
                    }
                }
            }
        } else {
            HubBottomBar(
                activeTab = activeNavTab,
                isId = isId,
                onSelectTab = { activeNavTab = it },
                onScanClick = onScanClick,
                onOpenSettings = onOpenSettings
            )
        }
    }

    // Per-file Three-Dot Bottom Sheet
    actionTarget?.let { entry ->
        ModalBottomSheet(
            onDismissRequest = { actionTarget = null },
            containerColor = p.panel,
            dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(38.dp, 4.dp).clip(CircleShape).background(p.border)) }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FormatStampBadge(entry.format.shortStamp, formatBadgeColor(entry.format.category, p.isDark))
                    Column(Modifier.weight(1f)) {
                        Text(entry.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = p.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${UniversalFileLoader.formatBytes(entry.sizeBytes)} · ${formatShortDate(entry.updatedAtMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.mute
                        )
                    }
                }
                HorizontalDivider(color = p.border)
                val isDeviceOnly = entry.id.startsWith("dev_")
                SheetActionRow(VseIcons.Rename, if (isId) "Buka & Edit" else "Open & Edit") {
                    actionTarget = null; onEntryClick(entry)
                }
                if (!isDeviceOnly) {
                    SheetActionRow(
                        if (entry.isFavorite) VseIcons.StarFilled else VseIcons.StarOutline,
                        if (entry.isFavorite) (if (isId) "Hapus dari Favorit" else "Remove Star") else (if (isId) "Tandai Favorit" else "Add to Starred")
                    ) {
                        actionTarget = null; onToggleFavorite(entry.id)
                    }
                    SheetActionRow(VseIcons.Rename, if (isId) "Ubah Nama" else "Rename") {
                        actionTarget = null; renameTarget = entry; renameDraft = entry.title
                    }
                }
                SheetActionRow(VseIcons.SwapConvert, if (isId) "Konversi / Alat PDF" else "Convert / PDF Tools") {
                    actionTarget = null
                    val targetTab = if (entry.format == DetectedFormat.PDF) ToolTab.MERGE_PDF else ToolTab.CONVERT
                    onOpenToolTab(targetTab, entry.uriString)
                }
                SheetActionRow(VseIcons.Share, if (isId) "Bagikan" else "Share") {
                    actionTarget = null; onShareEntry(entry)
                }
                if (!isDeviceOnly) {
                    SheetActionRow(VseIcons.Delete, if (isId) "Hapus Dokumen" else "Delete", tint = p.accentInk) {
                        actionTarget = null; deleteTarget = entry
                    }
                } else {
                    Text(
                        text = if (isId) "File penyimpanan perangkat. Buka sekali untuk menyimpan ke brankas agar bisa ditandai bintang, diganti nama, atau dipindah ke Sampah."
                        else "Device storage file. Open once to save to your vault for starring, renaming, or moving to Trash.",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.mute,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Sort Bottom Sheet
    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            containerColor = p.panel
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).navigationBarsPadding()) {
                Text(if (isId) "Urutkan File" else "Sort Files", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = p.ink)
                Spacer(Modifier.height(8.dp))
                listOf(
                    HubSort.NEWEST to (if (isId) "Terbaru Diubah" else "Last Modified"),
                    HubSort.NAME to (if (isId) "Nama (A–Z)" else "Name (A–Z)"),
                    HubSort.SIZE to (if (isId) "Ukuran Terbesar" else "Largest Size")
                ).forEach { (m, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { sortMode = m; showSortSheet = false }.padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (sortMode == m) p.accentInk else p.ink, fontWeight = if (sortMode == m) FontWeight.SemiBold else FontWeight.Normal)
                        if (sortMode == m) Icon(VseIcons.Check, null, tint = p.accentInk, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = p.panel,
            title = { Text(strings.rename, color = p.ink) },
            text = {
                BasicTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                    cursorBrush = SolidColor(p.accent),
                    modifier = Modifier.fillMaxWidth().background(p.surfaceAlt, RoundedCornerShape(8.dp)).border(1.dp, p.border, RoundedCornerShape(8.dp)).padding(12.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameDraft.isNotBlank()) onRenameEntry(target.id, renameDraft.trim())
                    renameTarget = null
                }) { Text(strings.saveChanges, color = p.accentInk) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(strings.cancel, color = p.mute) } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = p.panel,
            title = { Text(strings.delete, color = p.ink) },
            text = { Text(target.title, color = p.mute) },
            confirmButton = {
                TextButton(onClick = { onDeleteEntry(target.id); deleteTarget = null }) {
                    Text(strings.delete, color = p.accentInk)
                }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(strings.cancel, color = p.mute) } }
        )
    }

    if (confirmDeleteSelected) {
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            containerColor = p.panel,
            title = { Text(strings.deleteSelectedTitle(vaultSelectedIds.size), color = p.ink) },
            confirmButton = {
                TextButton(onClick = {
                    if (vaultSelectedIds.isNotEmpty()) onDeleteMultiple(vaultSelectedIds)
                    selectedIds = emptySet()
                    isSelectionMode = false
                    confirmDeleteSelected = false
                }) { Text(strings.delete, color = p.accentInk) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteSelected = false }) { Text(strings.cancel, color = p.mute) } }
        )
    }

    // Recycle Bin Bottom Sheet (30-day retention)
    if (showTrashSheet) {
        ModalBottomSheet(onDismissRequest = { showTrashSheet = false }, containerColor = p.panel) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(if (isId) "Tempat Sampah" else "Recycle Bin", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.ink)
                        Text(if (isId) "Disimpan 30 hari sebelum dihapus permanen" else "Kept for 30 days before auto-deletion", style = MaterialTheme.typography.labelSmall, color = p.mute)
                    }
                    if (state.trashEntries.isNotEmpty()) {
                        TextButton(onClick = onEmptyTrash) { Text(if (isId) "Kosongkan" else "Empty", color = p.accentInk) }
                    }
                }
                HorizontalDivider(color = p.border)
                if (state.trashEntries.isEmpty()) {
                    Text(if (isId) "Tempat sampah kosong." else "Recycle Bin is empty.", color = p.mute, modifier = Modifier.padding(vertical = 18.dp))
                } else {
                    state.trashEntries.take(12).forEach { t ->
                        Surface(color = p.surfaceAlt, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, p.border)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.entry.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (isId) "${t.daysRemaining()} hari lagi · ${UniversalFileLoader.formatBytes(t.entry.sizeBytes)}"
                                        else "${t.daysRemaining()}d left · ${UniversalFileLoader.formatBytes(t.entry.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = p.mute
                                    )
                                }
                                TextButton(onClick = { onRestoreTrash(t.entry.id) }) { Text(if (isId) "Pulihkan" else "Restore", color = Color(0xFF15803D), fontSize = 12.sp) }
                                IconButton(onClick = { onDeleteTrashPermanent(t.entry.id) }, modifier = Modifier.size(30.dp)) {
                                    Icon(VseIcons.Delete, null, tint = p.accentInk, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Create Blank PDF Dialog
    if (showBlankPdfDialog) {
        AlertDialog(
            onDismissRequest = { showBlankPdfDialog = false },
            containerColor = p.panel,
            title = { Text(if (isId) "Buat PDF Kosong" else "Create Blank PDF", color = p.ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BasicTextField(
                        value = blankTitle,
                        onValueChange = { blankTitle = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                        cursorBrush = SolidColor(p.accent),
                        modifier = Modifier.fillMaxWidth().background(p.surfaceAlt, RoundedCornerShape(8.dp)).border(1.dp, p.border, RoundedCornerShape(8.dp)).padding(10.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isId) "Jumlah Hal:" else "Pages:", style = MaterialTheme.typography.labelMedium, color = p.ink)
                        BasicTextField(
                            value = blankPages,
                            onValueChange = { v -> blankPages = v.filter { it.isDigit() }.take(2) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                            cursorBrush = SolidColor(p.accent),
                            modifier = Modifier.width(64.dp).background(p.surfaceAlt, RoundedCornerShape(8.dp)).border(1.dp, p.border, RoundedCornerShape(8.dp)).padding(8.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("A4", "LETTER", "LEGAL").forEach { sz ->
                            Surface(
                                color = if (blankSize == sz) p.ink else p.surfaceAlt,
                                shape = RoundedCornerShape(7.dp),
                                modifier = Modifier.clickable { blankSize = sz }
                            ) {
                                Text(sz, fontSize = 11.sp, color = if (blankSize == sz) p.bg else p.ink, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(false to (if (isId) "Potret" else "Portrait"), true to (if (isId) "Lanskap" else "Landscape")).forEach { (land, lbl) ->
                            Surface(
                                color = if (blankLandscape == land) p.accent else p.surfaceAlt,
                                shape = RoundedCornerShape(7.dp),
                                modifier = Modifier.clickable { blankLandscape = land }
                            ) {
                                Text(lbl, fontSize = 11.sp, color = if (blankLandscape == land) p.onAccent else p.ink, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val pages = (blankPages.toIntOrNull() ?: 1).coerceIn(1, 50)
                    showBlankPdfDialog = false
                    onCreateBlankPdf(blankTitle, pages, blankSize, blankLandscape)
                }) { Text(if (isId) "Buat" else "Create", color = p.accentInk) }
            },
            dismissButton = { TextButton(onClick = { showBlankPdfDialog = false }) { Text(strings.cancel, color = p.mute) } }
        )
    }

    // Direct source picker for all Convert / Organize / Edit / Sign / Security / Mail Merge cards
    pendingToolAction?.let { action ->
        val pdfOnlyFilter: (DetectedFormat) -> Boolean = { it == DetectedFormat.PDF }
        val wordFilter: (DetectedFormat) -> Boolean = {
            it == DetectedFormat.DOCX || it == DetectedFormat.DOC_LEGACY || it == DetectedFormat.RTF
        }
        val sheetFilter: (DetectedFormat) -> Boolean = {
            it == DetectedFormat.XLSX || it == DetectedFormat.XLS_LEGACY || it == DetectedFormat.CSV || it == DetectedFormat.TSV
        }
        val pptFilter: (DetectedFormat) -> Boolean = {
            it == DetectedFormat.PPTX || it == DetectedFormat.PPT_LEGACY
        }
        val textFilter: (DetectedFormat) -> Boolean = {
            it == DetectedFormat.MARKDOWN || it == DetectedFormat.HTML || it == DetectedFormat.CODE_TEXT
        }
        val imgFilter: (DetectedFormat) -> Boolean = { it == DetectedFormat.IMAGE }

        val (titleId, titleEn, subId, subEn, mimes, btnId, btnEn, fmtFilter) = when (action) {
            DirectToolAction.IMG_TO_PDF -> ToolPickerMeta("Gambar ke PDF", "Image to PDF", "Pilih gambar untuk dikonversi ke PDF.", "Pick an image to convert to PDF.", arrayOf("image/*"), "Pilih Gambar dari Perangkat", "Pick Image from Device", imgFilter)
            DirectToolAction.WORD_TO_PDF -> ToolPickerMeta("Word ke PDF", "Word to PDF", "Pilih dokumen Word/RTF untuk dikonversi ke PDF.", "Pick a Word/RTF file to convert to PDF.", arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/msword", "application/rtf", "text/rtf"), "Pilih Word dari Perangkat", "Pick Word from Device", wordFilter)
            DirectToolAction.EXCEL_TO_PDF -> ToolPickerMeta("Excel ke PDF", "Excel to PDF", "Pilih file Excel/CSV untuk dikonversi ke PDF.", "Pick an Excel/CSV file to convert to PDF.", arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-excel", "text/csv", "text/tab-separated-values"), "Pilih Spreadsheet dari Perangkat", "Pick Spreadsheet from Device", sheetFilter)
            DirectToolAction.PPT_TO_PDF -> ToolPickerMeta("PPT ke PDF", "PPT to PDF", "Pilih presentasi PowerPoint untuk dikonversi ke PDF.", "Pick a PowerPoint file to convert to PDF.", arrayOf("application/vnd.openxmlformats-officedocument.presentationml.presentation", "application/vnd.ms-powerpoint"), "Pilih PPT dari Perangkat", "Pick PPT from Device", pptFilter)
            DirectToolAction.TEXT_TO_PDF -> ToolPickerMeta("Teks ke PDF", "Text to PDF", "Pilih file Markdown, HTML, atau TXT untuk dikonversi ke PDF.", "Pick a Markdown, HTML, or TXT file to convert to PDF.", arrayOf("text/*"), "Pilih Teks dari Perangkat", "Pick Text File from Device", textFilter)
            DirectToolAction.PDF_TO_WORD -> ToolPickerMeta("PDF ke Word", "PDF to Word", "Pilih file PDF yang ingin diekspor ke DOCX.", "Pick a PDF to export to editable DOCX.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.PDF_TO_EXCEL -> ToolPickerMeta("PDF ke Excel", "PDF to Excel", "Pilih file PDF yang ingin diekspor ke XLSX.", "Pick a PDF to export to XLSX.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.PDF_TO_IMAGE -> ToolPickerMeta("PDF ke Gambar", "PDF to Image", "Pilih file PDF untuk diekspor menjadi gambar PNG.", "Pick a PDF to export pages as PNG images.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.SPLIT_PDF -> ToolPickerMeta("Pisah PDF", "Split PDF", "Pilih file PDF untuk diekspor sebagian halaman.", "Pick a PDF to extract specific pages.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.COMPRESS_PDF -> ToolPickerMeta("Kompres PDF", "Compress PDF", "Pilih file PDF yang ingin diperkecil ukurannya.", "Pick a PDF to shrink file size.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.ORGANIZE_PAGES -> ToolPickerMeta("Atur Halaman PDF", "Organize PDF Pages", "Buka langsung di tab Halaman (putar, urut, hapus).", "Opens directly in the Pages editor tab.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.CROP_PDF -> ToolPickerMeta("Potong Margin PDF", "Crop PDF Margins", "Buka langsung di tab Potong Margin (CropBox).", "Opens directly in the Crop PDF tab.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.EDIT_PDF -> ToolPickerMeta("Edit PDF", "Edit PDF", "Buka langsung di tab Coret & Stabilo.", "Opens directly in the Draw & Highlight editor.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.SIGN_PDF -> ToolPickerMeta("Tanda Tangan PDF", "Sign PDF", "Buka langsung di tab Tanda Tangan.", "Opens directly in the Sign PDF tab.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.WATERMARK_PDF -> ToolPickerMeta("Watermark PDF", "Watermark PDF", "Buka langsung di tab Stempel & Watermark.", "Opens directly in the Stamp & Watermark tab.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.PAGE_NUMBERS_PDF -> ToolPickerMeta("Nomor Halaman PDF", "Page Numbers", "Buka langsung di tab Stempel & Nomor Halaman.", "Opens directly in the Stamp & Page Numbers tab.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.REDACT_PDF -> ToolPickerMeta("Redaksi Permanen", "Redact PDF", "Buka langsung di tab Redaksi (outline TOC dipertahankan).", "Opens directly in the Redact tab (preserves TOC outline).", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.FILL_FORMS_PDF -> ToolPickerMeta("Isi Formulir AcroForm", "Fill AcroForm PDF", "Buka langsung di tab Formulir.", "Opens directly in the Forms tab.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.PROTECT_PDF -> ToolPickerMeta("Kunci PDF (AES-128)", "Protect PDF (AES-128)", "Buka langsung di tab Kunci & Dekripsi.", "Opens directly in the Password Lock tab.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.UNLOCK_PDF -> ToolPickerMeta("Buka Kunci PDF", "Unlock PDF", "Buka langsung di tab Kunci & Dekripsi.", "Opens directly in the Password Lock tab.", arrayOf("application/pdf"), "Pilih PDF dari Perangkat", "Pick PDF from Device", pdfOnlyFilter)
            DirectToolAction.MAIL_MERGE -> ToolPickerMeta("Mail Merge Word", "Word Mail Merge", "Buka langsung di tab Mail Merge (DOCX dengan page break XML).", "Opens directly in the Mail Merge tab (XML page breaks).", arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/msword", "application/rtf", "text/rtf"), "Pilih Word dari Perangkat", "Pick Word from Device", wordFilter)
        }

        ToolSourcePickerSheet(
            title = if (isId) titleId else titleEn,
            subtitle = if (isId) subId else subEn,
            library = state.library,
            isId = isId,
            deviceMimeTypes = mimes,
            pickButtonLabelId = btnId,
            pickButtonLabelEn = btnEn,
            formatFilter = fmtFilter,
            onDismiss = { pendingToolAction = null },
            onPickedSource = { uriStr, fileName ->
                when (action) {
                    DirectToolAction.IMG_TO_PDF,
                    DirectToolAction.WORD_TO_PDF,
                    DirectToolAction.EXCEL_TO_PDF,
                    DirectToolAction.PPT_TO_PDF,
                    DirectToolAction.TEXT_TO_PDF,
                    DirectToolAction.PDF_TO_WORD,
                    DirectToolAction.PDF_TO_EXCEL,
                    DirectToolAction.PDF_TO_IMAGE -> onOpenToolTab(ToolTab.CONVERT, uriStr)
                    DirectToolAction.SPLIT_PDF,
                    DirectToolAction.COMPRESS_PDF -> onOpenToolTab(ToolTab.SPLIT_COMPRESS, uriStr)
                    DirectToolAction.ORGANIZE_PAGES -> onOpenToolSourceForEdit(uriStr, fileName, 0)
                    DirectToolAction.WATERMARK_PDF,
                    DirectToolAction.PAGE_NUMBERS_PDF -> onOpenToolSourceForEdit(uriStr, fileName, 1)
                    DirectToolAction.SIGN_PDF -> onOpenToolSourceForEdit(uriStr, fileName, 2)
                    DirectToolAction.REDACT_PDF -> onOpenToolSourceForEdit(uriStr, fileName, 4)
                    DirectToolAction.FILL_FORMS_PDF -> onOpenToolSourceForEdit(uriStr, fileName, 5)
                    DirectToolAction.PROTECT_PDF,
                    DirectToolAction.UNLOCK_PDF -> onOpenToolSourceForEdit(uriStr, fileName, 7)
                    DirectToolAction.EDIT_PDF -> onOpenToolSourceForEdit(uriStr, fileName, 8)
                    DirectToolAction.CROP_PDF -> onOpenToolSourceForEdit(uriStr, fileName, 10)
                    DirectToolAction.MAIL_MERGE -> onOpenToolSourceForEdit(uriStr, fileName, 6)
                }
            }
        )
    }

    // OCR Source Picker Sheet (Extract Text or Searchable PDF)
    ocrPickerMode?.let { mode ->
        val isSearchable = mode == "searchable"
        OcrSourcePickerSheet(
            title = if (isSearchable) {
                if (isId) "Buat Searchable PDF (OCR)" else "Make Searchable PDF (OCR)"
            } else {
                if (isId) "Ekstrak Teks (OCR)" else "Extract Text (OCR)"
            },
            subtitle = if (isSearchable) {
                if (isId) "Tambahkan lapisan teks tersembunyi agar PDF scan bisa dicari & disalin."
                else "Embed an invisible text layer so scanned PDFs & photos become searchable & copyable."
            } else {
                if (isId) "Kenali teks dari gambar atau PDF scan lalu salin / simpan sebagai TXT."
                else "Recognize text from any image or scanned PDF, then copy or open as TXT."
            },
            library = state.library,
            isId = isId,
            onDismiss = { ocrPickerMode = null },
            onPickedSource = { uriStr, fileName, isPdf ->
                if (isSearchable) onRunSearchablePdf(uriStr, fileName, isPdf)
                else onRunOcrExtractText(uriStr, fileName, isPdf)
            }
        )
    }

    // OCR Progress Dialog
    state.ocrProgressLabel?.let { label ->
        OcrProgressDialog(label = label, isId = isId)
    }

    // OCR Result Dialog
    if (state.ocrResultText != null && state.ocrResultTitle != null) {
        OcrResultDialog(
            title = state.ocrResultTitle,
            text = state.ocrResultText,
            savedUri = state.ocrResultUri,
            isId = isId,
            onOpenTxt = onOpenOcrTxtResult,
            onDismiss = onDismissOcrResult
        )
    }

    // ID Card / KTP 2-Sided Composer
    if (showIdCardDialog) {
        IdCardComposerDialog(
            isId = isId,
            onDismiss = { showIdCardDialog = false },
            onCreate = onComposeIdCardPdf
        )
    }

    // QR / Barcode Result Dialog
    qrScannedValue?.let { v ->
        QrResultDialog(
            value = v,
            isId = isId,
            onDismiss = { qrScannedValue = null }
        )
    }
}

@Composable
private fun HubBottomBar(
    activeTab: Int,
    isId: Boolean,
    onSelectTab: (Int) -> Unit,
    onScanClick: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalVsePalette.current
    Surface(color = p.panel, shadowElevation = 4.dp) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            HorizontalDivider(color = p.border)
            Row(
                modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                BottomNavItem(VseIcons.HomeFiles, if (isId) "File" else "Files", activeTab == 0) { onSelectTab(0) }
                BottomNavItem(VseIcons.ClockRecent, if (isId) "Terbaru" else "Recent", activeTab == 1) { onSelectTab(1) }

                // Elevated Center VSE Scanner Button
                Surface(
                    color = p.accent,
                    shape = CircleShape,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .offset(y = (-6).dp)
                        .size(52.dp)
                        .clip(CircleShape)
                        .clickable { onScanClick() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(VseIcons.DocumentScanner, contentDescription = "Scan", tint = p.onAccent, modifier = Modifier.size(25.dp))
                    }
                }

                BottomNavItem(VseIcons.GridTools, if (isId) "Alat" else "Tools", activeTab == 2) { onSelectTab(2) }
                BottomNavItem(VseIcons.SettingsGear, if (isId) "Setelan" else "Settings", false) { onOpenSettings() }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val p = LocalVsePalette.current
    val tint = if (active) p.accentInk else p.mute
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.sp
            ),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun ToolsHubBody(
    isId: Boolean,
    isLandscape: Boolean,
    firstPdfUri: String?,
    firstDocUri: String?,
    onScanClick: () -> Unit,
    onOpenFileClick: () -> Unit,
    onOpenBlankPdf: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    trashCount: Int = 0,
    onOpenToolTab: (ToolTab, String?) -> Unit,
    onOpenFirstDocForEdit: ((DetectedFormat) -> Boolean) -> Unit
) {
    val p = LocalVsePalette.current
    val cols = if (isLandscape) 4 else 3

    val pdfColor = formatBadgeColor(FileFormatCategory.PDF, p.isDark)
    val wordColor = formatBadgeColor(FileFormatCategory.WORD, p.isDark)
    val excelColor = formatBadgeColor(FileFormatCategory.EXCEL, p.isDark)
    val pptColor = formatBadgeColor(FileFormatCategory.POWERPOINT, p.isDark)
    val imgColor = formatBadgeColor(FileFormatCategory.IMAGE, p.isDark)
    val neutralInk = if (p.isDark) Color(0xFFE2E8F0) else Color(0xFF334155)

    val scanAndCreate = listOf(
        HubToolItem("Pindai ke PDF", "Scan to PDF", VseIcons.DocumentScanner, p.accentInk) { onScanClick() },
        HubToolItem("PDF Kosong", "Blank PDF", ToolIcons.OfficeToPdf, wordColor) { onOpenBlankPdf() },
        HubToolItem("Gambar ke PDF", "Image to PDF", ToolIcons.ImageToPdf, imgColor) { onOpenToolTab(ToolTab.CONVERT, null) },
        HubToolItem("Buka File", "Open Any File", VseIcons.FolderOpen, neutralInk) { onOpenFileClick() },
        HubToolItem(
            if (trashCount > 0) "Sampah ($trashCount)" else "Sampah",
            if (trashCount > 0) "Trash ($trashCount)" else "Trash",
            VseIcons.Delete,
            p.accentInk
        ) { onOpenTrash() },
        HubToolItem("PDF ke Excel", "PDF to Excel", ToolIcons.ExcelGrid, excelColor) { onOpenToolTab(ToolTab.CONVERT, firstPdfUri) }
    )
    val convertTools = listOf(
        HubToolItem("PDF ke Word", "PDF to Word", ToolIcons.PdfToWord, wordColor) { onOpenToolTab(ToolTab.CONVERT, firstPdfUri) },
        HubToolItem("Word ke PDF", "Word to PDF", ToolIcons.OfficeToPdf, wordColor) { onOpenToolTab(ToolTab.CONVERT, firstDocUri) },
        HubToolItem("Excel ke PDF", "Excel to PDF", ToolIcons.ExcelGrid, excelColor) { onOpenToolTab(ToolTab.CONVERT, null) },
        HubToolItem("PPT ke PDF", "PPT to PDF", ToolIcons.SlidesDeck, pptColor) { onOpenToolTab(ToolTab.CONVERT, null) },
        HubToolItem("PDF ke Gambar", "PDF to Image", ToolIcons.PdfToImage, imgColor) { onOpenToolTab(ToolTab.CONVERT, firstPdfUri) },
        HubToolItem("PDF ke Teks", "PDF to Text", ToolIcons.PdfToText, neutralInk) { onOpenToolTab(ToolTab.CONVERT, firstPdfUri) }
    )
    val pageTools = listOf(
        HubToolItem("Gabung PDF", "Merge PDF", VseIcons.MergeLayers, pdfColor) { onOpenToolTab(ToolTab.MERGE_PDF, null) },
        HubToolItem("Pisah Halaman", "Split PDF", ToolIcons.SplitPages, pdfColor) { onOpenToolTab(ToolTab.SPLIT_COMPRESS, firstPdfUri) },
        HubToolItem("Kompres PDF", "Compress PDF", ToolIcons.CompressBox, excelColor) { onOpenToolTab(ToolTab.SPLIT_COMPRESS, firstPdfUri) },
        HubToolItem("Putar & Urut", "Organize", ToolIcons.RotatePage, pptColor) { onOpenFirstDocForEdit { it == DetectedFormat.PDF } },
        HubToolItem("Watermark", "Watermark", ToolIcons.OfficeToPdf, wordColor) { onOpenFirstDocForEdit { it == DetectedFormat.PDF } },
        HubToolItem("Nomor Hal", "Page #", ToolIcons.PdfToText, neutralInk) { onOpenFirstDocForEdit { it == DetectedFormat.PDF } }
    )
    val editSecurity = listOf(
        HubToolItem("Coret & Sorot", "Draw & Mark", VseIcons.Highlighter, Color(0xFFD97706)) { onOpenFirstDocForEdit { it == DetectedFormat.PDF } },
        HubToolItem("Tanda Tangan", "Sign PDF", ToolIcons.SignNib, p.accentInk) { onOpenFirstDocForEdit { it == DetectedFormat.PDF } },
        HubToolItem("Redaksi", "Redact PDF", ToolIcons.RedactBar, p.ink) { onOpenFirstDocForEdit { it == DetectedFormat.PDF } },
        HubToolItem("Isi Formulir", "AcroForm", ToolIcons.FormCheck, wordColor) { onOpenFirstDocForEdit { it == DetectedFormat.PDF } },
        HubToolItem("Kunci AES-128", "Lock / Unlock", VseIcons.Lock, pdfColor) { onOpenFirstDocForEdit { it == DetectedFormat.PDF } },
        HubToolItem("Mail Merge", "Mail Merge", ToolIcons.MailMergeIcon, wordColor) { onOpenFirstDocForEdit { it == DetectedFormat.DOCX || it == DetectedFormat.RTF } }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Spotlight Scan Hero Strip (Distinct VSE Identity)
        Surface(
            color = p.ink,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onScanClick() }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(color = p.accent, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(VseIcons.DocumentScanner, null, tint = p.onAccent, modifier = Modifier.size(23.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (isId) "Pemindai Dokumen AI & Offline" else "AI & Offline Document Scanner",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.bg
                    )
                    Text(
                        if (isId) "Deteksi tepi otomatis · hapus bayangan · PDF" else "Auto edge lock · shadow cleanup · PDF",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.bg.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(VseIcons.ChevronRight, null, tint = p.bg.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
            }
        }

        ToolSectionGrid(if (isId) "PINDAI & BUAT" else "SCAN & CREATE", scanAndCreate, cols, isId)
        ToolSectionGrid(if (isId) "KONVERSI DOKUMEN" else "CONVERT FORMATS", convertTools, cols, isId)
        ToolSectionGrid(if (isId) "KELOLA HALAMAN PDF" else "ORGANIZE PDF", pageTools, cols, isId)
        ToolSectionGrid(if (isId) "EDIT & KEAMANAN" else "EDIT & SECURITY", editSecurity, cols, isId)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ToolSectionGrid(
    title: String,
    tools: List<HubToolItem>,
    columns: Int,
    isId: Boolean
) {
    val p = LocalVsePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp, fontWeight = FontWeight.SemiBold),
            color = p.mute
        )
        val rows = tools.chunked(columns)
        rows.forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                rowItems.forEach { item ->
                    Surface(
                        color = p.panel,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 90.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { item.onClick() }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(item.tint.copy(alpha = if (p.isDark) 0.18f else 0.11f))
                            ) {
                                Icon(item.icon, contentDescription = null, tint = item.tint, modifier = Modifier.size(21.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isId) item.titleId else item.titleEn,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, lineHeight = 14.sp),
                                color = p.ink,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HubDocumentRowCard(
    entry: LibraryEntry,
    isId: Boolean,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit
) {
    val p = LocalVsePalette.current
    val thumb by produceState<android.graphics.Bitmap?>(null, entry.thumbnailPath) {
        value = entry.thumbnailPath?.let { path ->
            withContext(Dispatchers.IO) {
                if (File(path).exists()) UniversalFileLoader.decodeSampledBitmap(filePath = path, maxEdgePx = 160) else null
            }
        }
    }
    Surface(
        color = if (isSelected) p.accent.copy(alpha = if (p.isDark) 0.16f else 0.08f) else p.panel,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) p.accent else p.border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp, 54.dp).clip(RoundedCornerShape(6.dp)).border(0.5.dp, p.border, RoundedCornerShape(6.dp))
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp, 54.dp).clip(RoundedCornerShape(6.dp)).background(p.surfaceAlt)
                ) {
                    FormatStampBadge(entry.format.shortStamp, formatBadgeColor(entry.format.category, p.isDark))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    entry.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = p.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val pagesStr = if (entry.pageCount > 0) " · ${entry.pageCount} ${if (isId) "hal" else "p"}" else ""
                Text(
                    "${entry.format.label} · ${UniversalFileLoader.formatBytes(entry.sizeBytes)}$pagesStr · ${formatShortDate(entry.updatedAtMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.mute,
                    maxLines = 1
                )
            }
            if (selectionMode) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) p.accent else Color.Transparent)
                        .border(1.5.dp, if (isSelected) p.accent else p.mute, CircleShape)
                ) {
                    if (isSelected) Icon(VseIcons.Check, null, tint = p.onAccent, modifier = Modifier.size(14.dp))
                }
            } else {
                if (!entry.id.startsWith("dev_")) {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                        Icon(
                            if (entry.isFavorite) VseIcons.StarFilled else VseIcons.StarOutline,
                            null,
                            tint = if (entry.isFavorite) p.accentInk else p.mute,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                IconButton(onClick = onMoreClick, modifier = Modifier.size(34.dp)) {
                    Icon(VseIcons.MoreDots, null, tint = p.mute, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HubDocumentGridCard(
    entry: LibraryEntry,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val p = LocalVsePalette.current
    val thumb by produceState<android.graphics.Bitmap?>(null, entry.thumbnailPath) {
        value = entry.thumbnailPath?.let { path ->
            withContext(Dispatchers.IO) {
                if (File(path).exists()) UniversalFileLoader.decodeSampledBitmap(filePath = path, maxEdgePx = 240) else null
            }
        }
    }
    Surface(
        color = if (isSelected) p.accent.copy(alpha = if (p.isDark) 0.16f else 0.08f) else p.panel,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) p.accent else p.border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(8.dp)).background(p.surfaceAlt)
            ) {
                if (thumb != null) {
                    Image(bitmap = thumb!!.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    FormatStampBadge(entry.format.shortStamp, formatBadgeColor(entry.format.category, p.isDark))
                }
                if (selectionMode) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape)
                            .background(if (isSelected) p.accent else p.panel)
                            .border(1.5.dp, if (isSelected) p.accent else p.mute, CircleShape)
                    ) { if (isSelected) Icon(VseIcons.Check, null, tint = p.onAccent, modifier = Modifier.size(13.dp)) }
                }
            }
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(entry.title, style = MaterialTheme.typography.labelLarge, color = p.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(UniversalFileLoader.formatBytes(entry.sizeBytes), style = MaterialTheme.typography.labelSmall, color = p.mute)
                }
                if (!selectionMode) {
                    IconButton(onClick = onMoreClick, modifier = Modifier.size(26.dp)) {
                        Icon(VseIcons.MoreDots, null, tint = p.mute, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionHeaderBar(
    count: Int,
    totalCount: Int,
    isId: Boolean,
    onCancel: () -> Unit,
    onSelectAll: () -> Unit
) {
    val p = LocalVsePalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onCancel, modifier = Modifier.size(34.dp)) {
                Icon(VseIcons.Close, null, tint = p.ink, modifier = Modifier.size(19.dp))
            }
            Text(
                if (isId) "$count dipilih" else "$count selected",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = p.ink
            )
        }
        TextButton(onClick = onSelectAll) {
            Text(
                if (count == totalCount && totalCount > 0) (if (isId) "Kosongkan" else "Clear")
                else (if (isId) "Pilih Semua" else "Select All"),
                color = p.accentInk
            )
        }
    }
}

@Composable
private fun HubEmptyState(
    isId: Boolean,
    hasSearch: Boolean,
    onScanClick: () -> Unit,
    onOpenFileClick: () -> Unit
) {
    val p = LocalVsePalette.current
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ArchivalScannerIllustration(modifier = Modifier.size(120.dp))
        Spacer(Modifier.height(14.dp))
        Text(
            if (hasSearch) (if (isId) "Tidak ada dokumen cocok" else "No matching documents")
            else (if (isId) "Brankas siap digunakan" else "Ready for documents & scans"),
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif),
            color = p.ink,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (hasSearch) (if (isId) "Coba kata kunci atau tab lain." else "Try another keyword or tab.")
            else (if (isId) "Pindai kertas ke PDF atau buka file PDF, Word, Excel, PPT, maupun arsip secara offline." else "Scan paper to PDF or open PDF, Word, Excel, PPT, and archives offline."),
            style = MaterialTheme.typography.bodyMedium,
            color = p.mute,
            textAlign = TextAlign.Center
        )
        if (!hasSearch) {
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onScanClick,
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(VseIcons.DocumentScanner, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isId) "Pindai" else "Scan")
                }
                OutlinedButton(
                    onClick = onOpenFileClick,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(VseIcons.FolderOpen, null, tint = p.ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isId) "Buka File" else "Open File", color = p.ink)
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val p = LocalVsePalette.current
    val col = tint ?: p.ink
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, null, tint = col, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = col)
    }
}

private fun formatShortDate(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(millis))
}
