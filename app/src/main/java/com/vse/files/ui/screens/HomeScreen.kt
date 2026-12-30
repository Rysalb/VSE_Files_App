package com.vse.files.ui.screens

import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vse.files.DeviceFolderFile
import com.vse.files.LibraryFilter
import com.vse.files.MainUiState
import com.vse.files.data.AppLanguage
import com.vse.files.data.AppThemeMode
import com.vse.files.data.LibraryEntry
import com.vse.files.domain.FileFormatCategory
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.ui.components.ArchivalScannerIllustration
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.components.VseLogoMark
import com.vse.files.ui.strings.AppStrings
import com.vse.files.ui.theme.LocalVsePalette
import com.vse.files.ui.theme.formatBadgeColor
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    state: MainUiState,
    strings: AppStrings,
    onScanClick: () -> Unit,
    onOpenFileClick: () -> Unit,
    onOpenToolsClick: () -> Unit = {},
    onConvertEntry: (LibraryEntry) -> Unit = {},
    onBrowseFolderClick: () -> Unit,
    onPickAnotherFolder: () -> Unit,
    onFolderFileClick: (DeviceFolderFile) -> Unit,
    onFolderUp: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterSelect: (LibraryFilter) -> Unit,
    onEntryClick: (LibraryEntry) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRenameEntry: (String, String) -> Unit,
    onShareEntry: (LibraryEntry) -> Unit,
    onShareMultiple: (List<LibraryEntry>) -> Unit = {},
    onDeleteEntry: (String) -> Unit,
    onDeleteMultiple: (Set<String>) -> Unit = {},
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || config.screenWidthDp >= 560
    val isWideHeaderCtas = config.screenWidthDp >= 640
    val isCompactWidth = config.screenWidthDp < 400
    var renameTarget by remember { mutableStateOf<LibraryEntry?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<LibraryEntry?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }

    // Keep selection clean when vault entries change (e.g. deletion)
    LaunchedEffect(state.library) {
        val valid = state.library.map { it.id }.toSet()
        val pruned = selectedIds.intersect(valid)
        if (pruned != selectedIds) selectedIds = pruned
        if (pruned.isEmpty() && isSelectionMode && state.library.isEmpty()) {
            isSelectionMode = false
        }
    }

    BackHandler(enabled = isSelectionMode) {
        isSelectionMode = false
        selectedIds = emptySet()
    }

    val toggleSelect: (String) -> Unit = { id ->
        val next = if (id in selectedIds) selectedIds - id else selectedIds + id
        selectedIds = next
        if (next.isEmpty()) isSelectionMode = false
    }

    val filters = remember(strings) {
        listOf(
            LibraryFilter.ALL to strings.filterAll,
            LibraryFilter.SCANS to strings.filterScans,
            LibraryFilter.STARRED to strings.filterFavorites,
            LibraryFilter.PDF to "PDF",
            LibraryFilter.WORD to "Word",
            LibraryFilter.EXCEL to "Excel",
            LibraryFilter.PPT to "PPT",
            LibraryFilter.OTHER to strings.filterOtherLabel
        )
    }

    @Composable
    fun SearchAndFilterControls(horizontalPad: Boolean) {
        val hPad = if (horizontalPad) 20.dp else 0.dp
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad),
                shape = RoundedCornerShape(10.dp),
                color = p.panel,
                border = BorderStroke(1.dp, p.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = VseIcons.Search,
                        contentDescription = null,
                        tint = p.mute,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.searchQuery.isEmpty()) {
                            Text(
                                text = strings.searchHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.mute,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = p.ink),
                            cursorBrush = SolidColor(p.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = strings.searchHint }
                        )
                    }
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = VseIcons.Close,
                                contentDescription = strings.clearFilter,
                                tint = p.mute,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            val folderBg by animateColorAsState(
                targetValue = if (state.showingFolderView) p.ink else p.panel,
                animationSpec = tween(200, easing = FastOutSlowInEasing),
                label = "folder_btn_bg"
            )
            val folderBorder by animateColorAsState(
                targetValue = if (state.showingFolderView) p.ink else p.border,
                animationSpec = tween(200, easing = FastOutSlowInEasing),
                label = "folder_btn_border"
            )
            val folderContent by animateColorAsState(
                targetValue = if (state.showingFolderView) p.bg else p.ink,
                animationSpec = tween(200, easing = FastOutSlowInEasing),
                label = "folder_btn_content"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max)
                    .padding(horizontal = hPad),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onOpenToolsClick()
                        },
                    color = p.accent.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, p.accentInk.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = VseIcons.SwapConvert,
                            contentDescription = null,
                            tint = p.accentInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isCompactWidth) strings.toolsLabelShort else strings.toolsLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = p.accentInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onBrowseFolderClick),
                    color = folderBg,
                    border = BorderStroke(1.dp, folderBorder),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = VseIcons.FolderOpen,
                            contentDescription = strings.browseFolder,
                            tint = folderContent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                state.showingFolderView -> strings.closeFolder
                                isCompactWidth -> strings.folderLabelShort
                                else -> strings.folderLabel
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = folderContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = hPad),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { (filter, label) ->
                    val selected = !state.showingFolderView && state.activeFilter == filter
                    val chipBg by animateColorAsState(
                        targetValue = if (selected) p.ink else p.panel,
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        label = "home_chip_bg"
                    )
                    val chipBorder by animateColorAsState(
                        targetValue = if (selected) p.ink else p.border,
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        label = "home_chip_border"
                    )
                    val chipContent by animateColorAsState(
                        targetValue = if (selected) p.bg else p.ink,
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        label = "home_chip_content"
                    )
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onFilterSelect(filter) },
                        color = chipBg,
                        border = BorderStroke(1.dp, chipBorder),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = chipContent,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = p.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (isSelectionMode && !state.showingFolderView) {
                val selectedEntries = state.library.filter { it.id in selectedIds }
                Surface(color = p.panel) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 1.dp, color = p.border)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    onShareMultiple(selectedEntries)
                                },
                                enabled = selectedEntries.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 50.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, p.ink),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = p.panel,
                                    contentColor = p.ink
                                )
                            ) {
                                Icon(VseIcons.Share, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${strings.share} (${selectedEntries.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    confirmDeleteSelected = true
                                },
                                enabled = selectedEntries.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 50.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = p.accent,
                                    contentColor = p.onAccent
                                )
                            ) {
                                Icon(VseIcons.Delete, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${strings.delete} (${selectedEntries.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else if (!isLandscape) {
                Surface(color = p.panel) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 1.dp, color = p.border)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    onScanClick()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 50.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = p.accent,
                                    contentColor = p.onAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = VseIcons.DocumentScanner,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isCompactWidth) strings.scanShortLabel else strings.scanDocument,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = onOpenFileClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 50.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, p.ink),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = p.panel,
                                    contentColor = p.ink
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = VseIcons.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = strings.openAnyFile,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .displayCutoutPadding()
                .statusBarsPadding()
                .then(if (isLandscape) Modifier.navigationBarsPadding() else Modifier)
        ) {
            // Swiss Editorial Header (uniform 48dp touch targets & 10dp radii)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = if (isLandscape) 8.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VseLogoMark(modifier = Modifier.size(if (isLandscape) 34.dp else 40.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.appTitle,
                        style = if (isLandscape) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                        color = p.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isLandscape) {
                        Text(
                            text = strings.appSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.mute,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isLandscape) {
                    Button(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onScanClick()
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(VseIcons.DocumentScanner, strings.scanDocument, modifier = Modifier.size(18.dp))
                        if (isWideHeaderCtas) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                strings.scanDocument,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onOpenFileClick,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, p.ink),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = p.panel, contentColor = p.ink),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(VseIcons.FolderOpen, strings.openAnyFile, tint = p.ink, modifier = Modifier.size(18.dp))
                        if (isWideHeaderCtas) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                strings.openAnyFile,
                                style = MaterialTheme.typography.labelLarge,
                                color = p.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                }

                Surface(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .semantics { contentDescription = strings.settingsLang }
                        .clickable(onClick = onToggleLanguage),
                    color = p.surfaceAlt,
                    border = BorderStroke(1.dp, p.border),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = if (isCompactWidth) 8.dp else 10.dp)
                    ) {
                        if (!isCompactWidth) {
                            Icon(
                                imageVector = VseIcons.LanguageGlobe,
                                contentDescription = null,
                                tint = p.mute,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = if (state.language == AppLanguage.ID) "ID" else "EN",
                            style = MaterialTheme.typography.labelLarge,
                            color = p.ink
                        )
                    }
                }

                Spacer(Modifier.width(if (isCompactWidth) 6.dp else 8.dp))

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, p.border, RoundedCornerShape(10.dp))
                        .background(p.surfaceAlt, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = if (state.themeMode == AppThemeMode.DARK) {
                            VseIcons.LightMode
                        } else {
                            VseIcons.DarkMode
                        },
                        contentDescription = strings.settingsTheme,
                        tint = p.ink,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(if (isCompactWidth) 6.dp else 8.dp))

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, p.border, RoundedCornerShape(10.dp))
                        .background(p.surfaceAlt, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = VseIcons.SettingsGear,
                        contentDescription = strings.settingsOpenDesc,
                        tint = p.ink,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (!isLandscape) {
                SearchAndFilterControls(horizontalPad = true)
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(thickness = 1.dp, color = p.border)
            } else {
                HorizontalDivider(thickness = 1.dp, color = p.border)
            }

            if (state.showingFolderView) {
                if (isLandscape) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Spacer(Modifier.height(8.dp))
                        SearchAndFilterControls(horizontalPad = true)
                        Spacer(Modifier.height(6.dp))
                        DeviceFolderListView(
                            state = state,
                            strings = strings,
                            onFolderUp = onFolderUp,
                            onPickAnotherFolder = onPickAnotherFolder,
                            onFileClick = onFolderFileClick
                        )
                    }
                } else {
                    DeviceFolderListView(
                        state = state,
                        strings = strings,
                        onFolderUp = onFolderUp,
                        onPickAnotherFolder = onPickAnotherFolder,
                        onFileClick = onFolderFileClick
                    )
                }
            } else {
                val filtered = state.filteredLibrary
                if (!state.isLibraryLoaded) {
                    VaultLoadingSkeleton(isLandscape = isLandscape)
                } else if (state.library.isEmpty()) {
                    EmptyVaultView(
                        strings = strings,
                        onScanClick = onScanClick,
                        onOpenFileClick = onOpenFileClick
                    )
                } else if (filtered.isEmpty()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (isLandscape) {
                            Spacer(Modifier.height(8.dp))
                            SearchAndFilterControls(horizontalPad = true)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (state.searchQuery.isNotBlank()) {
                                        strings.noSearchMatches(state.searchQuery.trim())
                                    } else {
                                        strings.noMatches
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = p.ink
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        onSearchChange("")
                                        onFilterSelect(LibraryFilter.ALL)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    border = BorderStroke(1.dp, p.border)
                                ) {
                                    Text(
                                        text = if (state.activeFilter == LibraryFilter.ALL && state.searchQuery.isNotBlank()) {
                                            strings.clearSearchLabel
                                        } else {
                                            strings.clearFilter
                                        },
                                        color = p.ink
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val cols = when {
                        config.screenWidthDp >= 960 -> 3
                        isLandscape -> 2
                        else -> 1
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = if (isLandscape) 20.dp else 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isLandscape) {
                            item(span = { GridItemSpan(cols) }) {
                                SearchAndFilterControls(horizontalPad = false)
                            }
                        }

                        item(span = { GridItemSpan(cols) }) {
                            val allFilteredSelected = filtered.isNotEmpty() && filtered.all { it.id in selectedIds }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSelectionMode) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = p.surfaceAlt,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, p.border),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    isSelectionMode = false
                                                    selectedIds = emptySet()
                                                }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Icon(VseIcons.Close, strings.clearSelectionLabel, tint = p.ink, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.selectedCountLabel(selectedIds.size), style = MaterialTheme.typography.labelMedium, color = p.ink)
                                            }
                                        }
                                    }
                                    Surface(
                                        color = if (allFilteredSelected) p.ink else p.panel,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (allFilteredSelected) p.ink else p.border),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                selectedIds = if (allFilteredSelected) {
                                                    emptySet()
                                                } else {
                                                    filtered.map { it.id }.toSet()
                                                }
                                                if (selectedIds.isEmpty()) isSelectionMode = false
                                            }
                                    ) {
                                        Text(
                                            text = if (allFilteredSelected) strings.clearSelectionLabel else strings.selectAllLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (allFilteredSelected) p.bg else p.ink,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = strings.recentDocuments.uppercase(Locale.ROOT),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = p.mute
                                        )
                                        Text(
                                            text = "${filtered.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = p.mute
                                        )
                                    }
                                    if (filtered.isNotEmpty()) {
                                        Surface(
                                            color = p.surfaceAlt,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, p.border),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    isSelectionMode = true
                                                    selectedIds = emptySet()
                                                }
                                        ) {
                                            Text(
                                                text = strings.selectAction,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = p.ink,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        items(filtered, key = { it.id }) { entry ->
                            DocumentLedgerCard(
                                entry = entry,
                                language = state.language,
                                strings = strings,
                                compactMode = isCompactWidth,
                                uniformTwoLineTitle = cols > 1,
                                selectionMode = isSelectionMode,
                                isSelected = entry.id in selectedIds,
                                onClick = {
                                    if (isSelectionMode) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        toggleSelect(entry.id)
                                    } else {
                                        onEntryClick(entry)
                                    }
                                },
                                onLongClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    if (!isSelectionMode) {
                                        isSelectionMode = true
                                        selectedIds = setOf(entry.id)
                                    } else {
                                        toggleSelect(entry.id)
                                    }
                                },
                                onToggleFavorite = { onToggleFavorite(entry.id) },
                                onRename = {
                                    renameDraft = entry.title
                                    renameTarget = entry
                                },
                                onShare = { onShareEntry(entry) },
                                onConvert = { onConvertEntry(entry) },
                                onDelete = { deleteTarget = entry }
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = p.panel,
            title = { Text(strings.rename, color = p.ink) },
            text = {
                Surface(
                    color = p.surfaceAlt,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = renameDraft,
                            onValueChange = { renameDraft = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = p.ink),
                            cursorBrush = SolidColor(p.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameEntry(target.id, renameDraft)
                        renameTarget = null
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
                ) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(strings.cancel, color = p.mute)
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = p.panel,
            title = { Text(strings.deleteFileTitle, color = p.ink) },
            text = { Text("${strings.deleteFileConfirm}\n${target.title}", color = p.mute) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(target.id)
                        deleteTarget = null
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(strings.cancel, color = p.mute)
                }
            }
        )
    }

    if (confirmDeleteSelected && selectedIds.isNotEmpty()) {
        val count = selectedIds.size
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            containerColor = p.panel,
            title = { Text(strings.deleteSelectedTitle(count), color = p.ink) },
            text = { Text(strings.deleteSelectedConfirm, color = p.mute) },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = selectedIds.toSet()
                        confirmDeleteSelected = false
                        isSelectionMode = false
                        selectedIds = emptySet()
                        onDeleteMultiple(toDelete)
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSelected = false }) {
                    Text(strings.cancel, color = p.mute)
                }
            }
        )
    }
}

@Composable
private fun DeviceFolderListView(
    state: MainUiState,
    strings: AppStrings,
    onFolderUp: () -> Unit,
    onPickAnotherFolder: () -> Unit,
    onFileClick: (DeviceFolderFile) -> Unit
) {
    val p = LocalVsePalette.current
    val pathLabel = state.folderPathStack.joinToString(" / ") { it.second }.ifBlank { strings.folderLabel }
    val q = state.searchQuery.trim().lowercase(Locale.ROOT)
    val visibleFiles = state.folderFiles.filter {
        q.isEmpty() || it.name.lowercase(Locale.ROOT).contains(q)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surfaceAlt)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onFolderUp, modifier = Modifier.size(48.dp)) {
                Icon(VseIcons.ArrowBack, strings.back, tint = p.ink)
            }
            Text(
                text = pathLabel,
                style = MaterialTheme.typography.labelMedium,
                color = p.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onPickAnotherFolder,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, p.border),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(strings.browseFolder, style = MaterialTheme.typography.bodyMedium, color = p.ink)
            }
        }

        if (visibleFiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(strings.folderEmpty, style = MaterialTheme.typography.bodyMedium, color = p.mute)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleFiles, key = { it.documentId }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onFileClick(item) },
                        color = p.panel,
                        border = BorderStroke(1.dp, p.border),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.isDirectory) {
                                Icon(VseIcons.FolderOpen, null, tint = p.accent, modifier = Modifier.size(22.dp))
                            } else {
                                FormatStampBadge(
                                    label = item.format.shortStamp,
                                    color = formatBadgeColor(item.format.category, p.isDark)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = p.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!item.isDirectory) {
                                    Text(
                                        text = "${item.format.shortStamp} · ${UniversalFileLoader.formatBytes(item.sizeBytes)}",
                                        style = MaterialTheme.typography.labelMedium,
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
}

@Composable
private fun VaultLoadingSkeleton(isLandscape: Boolean) {
    val p = LocalVsePalette.current
    val cols = if (isLandscape) 2 else 1
    val pulseTransition = rememberInfiniteTransition(label = "vault_skeleton_pulse")
    val barAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    LazyVerticalGrid(
        columns = GridCells.Fixed(cols),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(if (isLandscape) 4 else 5) {
            Surface(
                modifier = Modifier.fillMaxWidth().alpha(barAlpha),
                shape = RoundedCornerShape(12.dp),
                color = p.panel,
                border = BorderStroke(1.dp, p.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 54.dp, height = 58.dp)
                            .background(p.surfaceAlt, RoundedCornerShape(6.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.62f)
                                .height(14.dp)
                                .background(p.surfaceAlt, RoundedCornerShape(4.dp))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.40f)
                                .height(10.dp)
                                .background(p.surfaceAlt, RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultView(
    strings: AppStrings,
    onScanClick: () -> Unit,
    onOpenFileClick: () -> Unit
) {
    val p = LocalVsePalette.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onScanClick)
                    .padding(6.dp)
            ) {
                ArchivalScannerIllustration()
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = strings.emptyTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = p.ink
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.emptySubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = p.mute
            )
            Spacer(Modifier.height(18.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = p.panel,
                border = BorderStroke(1.dp, p.border)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.quickFormatsTitle.uppercase(Locale.ROOT),
                        style = MaterialTheme.typography.labelMedium,
                        color = p.mute
                    )
                    Spacer(Modifier.height(10.dp))
                    val rows = listOf(
                        FileFormatCategory.PDF to strings.formatSummaryPdf,
                        FileFormatCategory.WORD to strings.formatSummaryWord,
                        FileFormatCategory.EXCEL to strings.formatSummaryExcel,
                        FileFormatCategory.POWERPOINT to strings.formatSummaryPpt,
                        FileFormatCategory.ARCHIVE to strings.formatSummaryArchive,
                        FileFormatCategory.BINARY to strings.formatSummaryBinary
                    )
                    rows.forEachIndexed { idx, (cat, desc) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenFileClick)
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FormatStampBadge(label = cat.badgeLabel, color = formatBadgeColor(cat, p.isDark))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (idx < rows.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp, color = p.border)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun DocumentLedgerCard(
    entry: LibraryEntry,
    language: AppLanguage,
    strings: AppStrings,
    compactMode: Boolean = false,
    uniformTwoLineTitle: Boolean = false,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onConvert: () -> Unit,
    onDelete: () -> Unit
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    var menuExpanded by remember { mutableStateOf(false) }
    val thumbBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, entry.thumbnailPath) {
        value = entry.thumbnailPath?.let { path ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.vse.files.parser.UniversalFileLoader.decodeSampledBitmap(filePath = path, maxEdgePx = 280)?.asImageBitmap()
            }
        }
    }
    val dateLocale = if (language == AppLanguage.ID) Locale("id", "ID") else Locale.ENGLISH
    val dateLabel = remember(entry.updatedAtMs, language) {
        SimpleDateFormat("dd\u00A0MMM\u00A0HH:mm", dateLocale).format(Date(entry.updatedAtMs))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) p.accent.copy(alpha = if (p.isDark) 0.18f else 0.08f) else p.panel,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = when {
                isSelected -> p.accent
                entry.hasParseError -> p.accentInk.copy(alpha = 0.55f)
                else -> p.border
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(if (isSelected) p.accent else p.surfaceAlt, RoundedCornerShape(7.dp))
                        .border(1.5.dp, if (isSelected) p.accent else p.mute, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(VseIcons.Check, null, tint = p.onAccent, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
            }
            val loadedThumb = thumbBitmap
            val thumbW = if (compactMode) 46.dp else 54.dp
            val thumbH = if (compactMode) 52.dp else 58.dp
            if (loadedThumb != null) {
                Image(
                    bitmap = loadedThumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = thumbW, height = thumbH)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, p.border, RoundedCornerShape(6.dp))
                )
            } else {
                val badgeColor = if (entry.hasParseError) p.accentInk else formatBadgeColor(entry.format.category, p.isDark)
                val badgeText = if (entry.hasParseError) "ERR" else entry.format.shortStamp
                Box(
                    modifier = Modifier
                        .size(width = thumbW, height = thumbH)
                        .clip(RoundedCornerShape(6.dp))
                        .background(p.surfaceAlt)
                        .border(1.dp, if (entry.hasParseError) p.accentInk.copy(alpha = 0.45f) else p.border, RoundedCornerShape(6.dp))
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        softWrap = false,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.width(if (compactMode) 10.dp else 12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = p.ink,
                    minLines = if (uniformTwoLineTitle) 2 else 1,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                val pagePart = if (entry.format.category == FileFormatCategory.PDF && !entry.hasParseError) {
                    " · ${strings.pageCountText(entry.pageCount)}"
                } else ""
                val kindSizeLabel = "${entry.format.shortStamp} · ${UniversalFileLoader.formatBytes(entry.sizeBytes)}$pagePart"
                val metaColor = if (entry.hasParseError) p.accentInk else p.mute
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (entry.isScanned) {
                        Surface(
                            color = p.accentInk.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = strings.scanBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = p.accentInk,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = kindSizeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = metaColor,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = metaColor,
                    maxLines = 1
                )
            }

            if (!selectionMode && !compactMode) {
                IconButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onToggleFavorite()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (entry.isFavorite) VseIcons.StarFilled else VseIcons.StarOutline,
                        contentDescription = strings.favorite,
                        tint = if (entry.isFavorite) p.accentInk else p.mute,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (!selectionMode) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = VseIcons.MoreVert,
                        contentDescription = strings.moreOptionsDesc,
                        tint = p.mute,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(p.panel)
                ) {
                    if (compactMode) {
                        DropdownMenuItem(
                            text = { Text(strings.favorite, color = p.ink) },
                            leadingIcon = {
                                Icon(
                                    if (entry.isFavorite) VseIcons.StarFilled else VseIcons.StarOutline,
                                    null,
                                    tint = if (entry.isFavorite) p.accentInk else p.ink
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleFavorite()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (entry.format == com.vse.files.domain.DetectedFormat.PDF) {
                                    strings.pdfToolsMenuLabel
                                } else {
                                    strings.convertTab
                                },
                                color = p.ink
                            )
                        },
                        leadingIcon = { Icon(VseIcons.SwapConvert, null, tint = p.ink) },
                        onClick = {
                            menuExpanded = false
                            onConvert()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.share, color = p.ink) },
                        leadingIcon = { Icon(VseIcons.Share, null, tint = p.ink) },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.rename, color = p.ink) },
                        leadingIcon = { Icon(VseIcons.Rename, null, tint = p.ink) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.delete, color = p.accentInk) },
                        leadingIcon = { Icon(VseIcons.Delete, null, tint = p.accentInk) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
            }
        }
    }
}

@Composable
fun FormatStampBadge(label: String, color: androidx.compose.ui.graphics.Color) {
    Surface(
        color = color.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            softWrap = false,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}
