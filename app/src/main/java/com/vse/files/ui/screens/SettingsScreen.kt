package com.vse.files.ui.screens

import android.view.HapticFeedbackConstants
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vse.files.MainUiState
import com.vse.files.data.AppLanguage
import com.vse.files.data.AppThemeMode
import com.vse.files.data.ExportDpi
import com.vse.files.data.PdfPageSize
import com.vse.files.data.ScannerEngine
import com.vse.files.data.UserSettings
import com.vse.files.domain.FilterPreset
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.components.VseLogoMark
import com.vse.files.ui.strings.AppStrings
import com.vse.files.ui.theme.LocalVsePalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState,
    strings: AppStrings,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onUpdateSettings: (UserSettings) -> Unit,
    onClearCache: () -> Unit,
    onResetDefaults: () -> Unit
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    val settings = state.userSettings
    var prefixDraft by remember(settings.scanFilenamePrefix) {
        mutableStateOf(settings.scanFilenamePrefix)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Editorial top bar matching Home / Tools chrome
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(VseIcons.ArrowBack, strings.back, tint = p.ink)
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = p.ink
                )
                Text(
                    text = strings.settingsSubtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = p.mute
                )
            }
        }
        HorizontalDivider(color = p.border)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Appearance & Language
            SettingsSection(title = strings.settingsSectionGeneral) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.settingsTheme, style = MaterialTheme.typography.bodyMedium, color = p.ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(AppThemeMode.LIGHT to strings.lightMode, AppThemeMode.DARK to strings.darkMode).forEach { (mode, label) ->
                            OptionChip(
                                label = label,
                                selected = state.themeMode == mode,
                                onClick = {
                                    if (state.themeMode != mode) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onToggleTheme()
                                    }
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.settingsLang, style = MaterialTheme.typography.bodyMedium, color = p.ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(AppLanguage.EN to "English", AppLanguage.ID to "Indonesia").forEach { (lang, label) ->
                            OptionChip(
                                label = label,
                                selected = state.language == lang,
                                onClick = {
                                    if (state.language != lang) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onToggleLanguage()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 2. Scanner preferences
            SettingsSection(title = strings.settingsSectionScanner) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.settingsScannerEngine, style = MaterialTheme.typography.bodyMedium, color = p.ink)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OptionChip(
                            label = strings.scannerEngineAiLabel,
                            selected = settings.scannerEngine == ScannerEngine.ML_KIT_AI,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onUpdateSettings(settings.copy(scannerEngine = ScannerEngine.ML_KIT_AI))
                            }
                        )
                        OptionChip(
                            label = strings.scannerEngineClassicLabel,
                            selected = settings.scannerEngine == ScannerEngine.CLASSIC_OFFLINE,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onUpdateSettings(settings.copy(scannerEngine = ScannerEngine.CLASSIC_OFFLINE))
                            }
                        )
                    }
                    Text(strings.scannerEngineAiDesc, style = MaterialTheme.typography.labelSmall, color = p.mute)
                }
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.settingsDefaultFilter, style = MaterialTheme.typography.bodyMedium, color = p.ink)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterPreset.entries.forEach { preset ->
                            OptionChip(
                                label = strings.filterName(preset),
                                selected = settings.defaultScanFilter == preset,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onUpdateSettings(settings.copy(defaultScanFilter = preset))
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                SettingsToggleRow(
                    title = strings.settingsAutoEdge,
                    subtitle = strings.settingsAutoEdgeDesc,
                    checked = settings.autoEdgeDefault,
                    onCheckedChange = { onUpdateSettings(settings.copy(autoEdgeDefault = it)) }
                )
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                SettingsToggleRow(
                    title = strings.settingsAutoCapture,
                    subtitle = strings.settingsAutoCaptureDesc,
                    checked = settings.autoCaptureOnLock,
                    onCheckedChange = { onUpdateSettings(settings.copy(autoCaptureOnLock = it)) }
                )
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                SettingsToggleRow(
                    title = strings.settingsGridDefault,
                    subtitle = strings.settingsGridDefaultDesc,
                    checked = settings.showGridDefault,
                    onCheckedChange = { onUpdateSettings(settings.copy(showGridDefault = it)) }
                )
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.settingsScanPrefix, style = MaterialTheme.typography.bodyMedium, color = p.ink)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(p.surfaceAlt, RoundedCornerShape(8.dp))
                                .border(1.dp, p.border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            BasicTextField(
                                value = prefixDraft,
                                onValueChange = {
                                    val clean = it.replace(Regex("[\\\\/:*?\"<>|]"), "").take(24)
                                    prefixDraft = clean
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                                cursorBrush = SolidColor(p.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Surface(
                            color = p.accent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    val saved = prefixDraft.trim().ifBlank { "Scan" }
                                    prefixDraft = saved
                                    onUpdateSettings(settings.copy(scanFilenamePrefix = saved))
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(strings.confirm, style = MaterialTheme.typography.labelLarge, color = p.onAccent)
                            }
                        }
                    }
                }
            }

            // 3. PDF & Convert preferences
            SettingsSection(title = strings.settingsSectionPdfTools) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.settingsPdfPageSize, style = MaterialTheme.typography.bodyMedium, color = p.ink)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PdfPageSize.entries.forEach { sizeOpt ->
                            OptionChip(
                                label = sizeOpt.label,
                                selected = settings.defaultPdfPageSize == sizeOpt,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onUpdateSettings(settings.copy(defaultPdfPageSize = sizeOpt))
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.settingsCompressQuality, style = MaterialTheme.typography.bodyMedium, color = p.ink)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            55 to "${strings.compressSmallHint} (55%)",
                            72 to "${strings.compressBalancedHint} (72%)",
                            85 to "${strings.compressSharpHint} (85%)"
                        ).forEach { (q, label) ->
                            OptionChip(
                                label = label,
                                selected = settings.defaultCompressQuality == q,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onUpdateSettings(settings.copy(defaultCompressQuality = q))
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.settingsExportDpi, style = MaterialTheme.typography.bodyMedium, color = p.ink)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExportDpi.entries.forEach { dpiOpt ->
                            OptionChip(
                                label = dpiOpt.label,
                                selected = settings.exportDpi == dpiOpt,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onUpdateSettings(settings.copy(exportDpi = dpiOpt))
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                SettingsToggleRow(
                    title = strings.settingsAutoOpenOutput,
                    subtitle = strings.settingsAutoOpenOutputDesc,
                    checked = settings.autoOpenToolOutput,
                    onCheckedChange = { onUpdateSettings(settings.copy(autoOpenToolOutput = it)) }
                )
            }

            // 4. Viewer Preferences
            SettingsSection(title = strings.settingsSectionReader) {
                SettingsToggleRow(
                    title = strings.settingsShowPptxNotes,
                    subtitle = strings.settingsShowPptxNotesDesc,
                    checked = settings.showPptxNotes,
                    onCheckedChange = { onUpdateSettings(settings.copy(showPptxNotes = it)) }
                )
            }

            // 5. Storage & Reset
            SettingsSection(title = strings.settingsSectionStorage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(strings.settingsClearCache, style = MaterialTheme.typography.bodyMedium, color = p.ink)
                        Text(strings.settingsClearCacheDesc, style = MaterialTheme.typography.labelSmall, color = p.mute)
                    }
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onClearCache()
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, p.border),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.delete, style = MaterialTheme.typography.labelLarge, color = p.ink)
                    }
                }
                HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                OutlinedButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onResetDefaults()
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, p.accentInk.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(strings.settingsResetDefaults, style = MaterialTheme.typography.labelLarge, color = p.accentInk)
                }
            }

            // 6. About
            SettingsSection(title = strings.settingsSectionAbout) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VseLogoMark(modifier = Modifier.size(40.dp))
                    Column {
                        Text(strings.appTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = p.ink)
                        Text(strings.settingsVersionLabel, style = MaterialTheme.typography.labelMedium, color = p.accentInk)
                        Text(strings.settingsOfflineNote, style = MaterialTheme.typography.labelSmall, color = p.mute)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    val p = LocalVsePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = p.mute,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            color = p.panel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val p = LocalVsePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = p.ink)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = p.mute)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.onAccent,
                checkedTrackColor = p.accent,
                uncheckedThumbColor = p.mute,
                uncheckedTrackColor = p.surfaceAlt
            )
        )
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val p = LocalVsePalette.current
    Surface(
        color = if (selected) p.ink else p.surfaceAlt,
        border = BorderStroke(1.dp, if (selected) p.ink else p.border),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) p.bg else p.ink
            )
        }
    }
}
