package com.vse.files.ui.screens

import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vse.files.MainUiState
import com.vse.files.domain.DocumentQuad
import com.vse.files.domain.FilterPreset
import com.vse.files.domain.Point2D
import com.vse.files.domain.QuadGeometry
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.strings.AppStrings
import com.vse.files.ui.theme.DarkStudioPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CropEnhanceScreen(
    state: MainUiState,
    strings: AppStrings,
    onUpdateQuad: (DocumentQuad) -> Unit,
    onAutoEdge: () -> Unit,
    onRotate90: () -> Unit,
    onSelectFilter: (FilterPreset) -> Unit,
    onAdjustTone: (Int, Int) -> Unit,
    onSelectPage: (Int) -> Unit,
    onMovePage: (Int) -> Unit,
    onDeletePage: () -> Unit,
    onAddPage: () -> Unit,
    onSavePdf: (String) -> Unit,
    onDiscard: () -> Unit
) {
    val view = LocalView.current
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val studioFillAccent = DarkStudioPalette.accent
    val studioAccentInk = DarkStudioPalette.accentInk
    val session = state.scanSession
    val activePage = session.pages.getOrNull(session.activePageIndex)
    var showCornersMode by rememberSaveable { mutableStateOf(true) }
    var showToneSliders by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDeletePage by remember { mutableStateOf(false) }

    var retainedSourceBmp by remember { mutableStateOf(state.activeSourceBitmap) }
    if (state.activeSourceBitmap != null) retainedSourceBmp = state.activeSourceBitmap
    var retainedPreviewBmp by remember { mutableStateOf(state.activePreviewBitmap) }
    if (state.activePreviewBitmap != null) retainedPreviewBmp = state.activePreviewBitmap

    val sessionKey = session.pages.firstOrNull()?.id ?: ""
    val defaultStamp = remember(sessionKey, state.userSettings.scanFilenamePrefix) {
        val prefix = state.userSettings.scanFilenamePrefix.ifBlank { "Scan" }
        "${prefix}_" + SimpleDateFormat("MMdd_HHmm", Locale.ROOT).format(Date())
    }
    var docTitle by rememberSaveable(sessionKey) { mutableStateOf(defaultStamp) }

    val isNarrowPortrait = !isLandscape && config.screenWidthDp < 400

    @Composable
    fun TopToolbar() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (session.pages.isNotEmpty()) confirmDiscard = true else onDiscard()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(VseIcons.ArrowBack, strings.back, tint = Color(0xFFF4F1EA))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.cropEnhanceTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Color(0xFFF4F1EA)
                    )
                    if (activePage != null) {
                        Text(
                            text = "${session.activePageIndex + 1} / ${session.pages.size} · ${strings.filterName(activePage.filter)}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = Color(0xFFB4B9C2)
                        )
                    }
                }

                if (!isNarrowPortrait) {
                    Surface(
                        color = Color(0xFF1E222A),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF333945))
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            StudioModeTab(
                                label = strings.cropModeLabel,
                                icon = VseIcons.Crop,
                                selected = showCornersMode,
                                fillColor = studioFillAccent,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    showCornersMode = true
                                }
                            )
                            StudioModeTab(
                                label = strings.previewModeLabel,
                                icon = VseIcons.AutoEdge,
                                selected = !showCornersMode,
                                fillColor = studioFillAccent,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    showCornersMode = false
                                }
                            )
                        }
                    }
                }
            }

            if (isNarrowPortrait) {
                Surface(
                    color = Color(0xFF1E222A),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF333945)),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        StudioModeTab(
                            label = strings.cropModeLabel,
                            icon = VseIcons.Crop,
                            selected = showCornersMode,
                            fillColor = studioFillAccent,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                showCornersMode = true
                            }
                        )
                        StudioModeTab(
                            label = strings.previewModeLabel,
                            icon = VseIcons.AutoEdge,
                            selected = !showCornersMode,
                            fillColor = studioFillAccent,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                showCornersMode = false
                            }
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun CanvasViewport(modifier: Modifier) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = showCornersMode,
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(140, easing = FastOutSlowInEasing))
                },
                label = "crop_preview_mode"
            ) { cropMode ->
                val srcBmp = state.activeSourceBitmap ?: retainedSourceBmp
                val prevBmp = state.activePreviewBitmap ?: retainedPreviewBmp
                if (cropMode && activePage != null && srcBmp != null) {
                    InteractiveQuadCropper(
                        bitmap = srcBmp,
                        quad = activePage.quad,
                        onQuadChange = onUpdateQuad
                    )
                } else if (prevBmp != null) {
                    Image(
                        bitmap = prevBmp.asImageBitmap(),
                        contentDescription = strings.cropEnhanceTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = studioAccentInk)
                    }
                }
            }
            if (state.isProcessingPreview && !showCornersMode) {
                Surface(
                    color = Color(0xFF101216).copy(alpha = 0.88f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF3A414E)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = studioAccentInk,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.applyingFilter,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFF4F1EA)
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun PageStripRow() {
        if (session.pages.isEmpty()) return
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF16191F))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            session.pages.forEachIndexed { idx, _ ->
                val selected = idx == session.activePageIndex
                val pageChipBg by animateColorAsState(
                    targetValue = if (selected) studioFillAccent else Color(0xFF232730),
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    label = "page_chip_bg"
                )
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onSelectPage(idx)
                        },
                    color = pageChipBg,
                    border = BorderStroke(1.dp, if (selected) Color.White else Color(0xFF353B47)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "P${idx + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (selected && session.pages.size > 1) {
                            Spacer(Modifier.width(4.dp))
                            if (idx > 0) {
                                IconButton(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onMovePage(-1)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = VseIcons.ArrowBack,
                                        contentDescription = strings.moveLeftDesc,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (idx < session.pages.lastIndex) {
                                IconButton(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onMovePage(1)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = VseIcons.ArrowForward,
                                        contentDescription = strings.moveRightDesc,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onAddPage()
                    },
                color = Color(0xFF232730),
                border = BorderStroke(1.dp, Color(0xFF424A58)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(VseIcons.AddAPhoto, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.addPage, style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
        }
    }

    @Composable
    fun FilterChip(preset: FilterPreset, modifier: Modifier) {
        val selected = activePage?.filter == preset
        val chipBg by animateColorAsState(
            targetValue = if (selected) studioFillAccent else Color(0xFF232730),
            animationSpec = tween(200, easing = FastOutSlowInEasing),
            label = "filter_bg"
        )
        val chipBorder by animateColorAsState(
            targetValue = if (selected) Color.White else Color(0xFF343A46),
            animationSpec = tween(200, easing = FastOutSlowInEasing),
            label = "filter_border"
        )
        Surface(
            modifier = modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelectFilter(preset)
                    showCornersMode = false
                },
            color = chipBg,
            border = BorderStroke(1.dp, chipBorder),
            shape = RoundedCornerShape(8.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.filterName(preset),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    @Composable
    fun ControlsDeck(twoByTwoFilters: Boolean) {
        Surface(color = Color(0xFF181B20)) {
            Column {
                if (!twoByTwoFilters) HorizontalDivider(color = Color(0xFF2B303A))
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (showToneSliders && activePage != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                strings.brightness,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFA0A5AE),
                                modifier = Modifier.width(64.dp)
                            )
                            Slider(
                                value = activePage.brightness.toFloat(),
                                onValueChange = { onAdjustTone(it.roundToInt(), activePage.contrast) },
                                valueRange = -50f..50f,
                                colors = SliderDefaults.colors(thumbColor = studioAccentInk, activeTrackColor = studioFillAccent),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                strings.contrast,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFA0A5AE),
                                modifier = Modifier.width(64.dp)
                            )
                            Slider(
                                value = activePage.contrast.toFloat(),
                                onValueChange = { onAdjustTone(activePage.brightness, it.roundToInt()) },
                                valueRange = 50f..150f,
                                colors = SliderDefaults.colors(thumbColor = studioAccentInk, activeTrackColor = studioFillAccent),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = Color(0xFF2B303A), modifier = Modifier.padding(vertical = 4.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onAutoEdge()
                                showCornersMode = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF3A414E)),
                            contentPadding = PaddingValues(horizontal = if (twoByTwoFilters) 8.dp else 12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(VseIcons.AutoEdge, null, tint = Color(0xFFF4F1EA), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                strings.autoDetect,
                                color = Color(0xFFF4F1EA),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onRotate90()
                                showCornersMode = false
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .border(1.dp, Color(0xFF3A414E), RoundedCornerShape(10.dp))
                        ) {
                            Icon(VseIcons.RotateRight, strings.rotate90, tint = Color(0xFFF4F1EA))
                        }

                        IconButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                showToneSliders = !showToneSliders
                                showCornersMode = false
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .border(
                                    1.dp,
                                    if (showToneSliders) studioAccentInk else Color(0xFF3A414E),
                                    RoundedCornerShape(10.dp)
                                )
                        ) {
                            Icon(
                                VseIcons.Tune,
                                strings.contrast,
                                tint = if (showToneSliders) studioAccentInk else Color(0xFFF4F1EA)
                            )
                        }

                        IconButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                confirmDeletePage = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .border(1.dp, Color(0xFF4F2B2B), RoundedCornerShape(10.dp))
                        ) {
                            Icon(VseIcons.Delete, strings.delete, tint = studioAccentInk)
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    if (twoByTwoFilters) {
                        val presets = FilterPreset.entries
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(presets[0], Modifier.weight(1f))
                                FilterChip(presets[1], Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(presets[2], Modifier.weight(1f))
                                FilterChip(presets[3], Modifier.weight(1f))
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterPreset.entries.forEach { preset ->
                                FilterChip(preset, Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (twoByTwoFilters || isNarrowPortrait) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = Color(0xFF232730),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFF3A414E)),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (docTitle.isEmpty()) {
                                        Text(
                                            text = strings.exportTitleHint,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFF8C929D),
                                            maxLines = 1
                                        )
                                    }
                                    BasicTextField(
                                        value = docTitle,
                                        onValueChange = { docTitle = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                                        cursorBrush = SolidColor(studioAccentInk),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                    onSavePdf(docTitle)
                                },
                                enabled = !state.isExportingPdf && session.pages.isNotEmpty(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = studioFillAccent,
                                    contentColor = Color.White,
                                    disabledContainerColor = Color(0xFF343A46),
                                    disabledContentColor = Color(0xFF8C929D)
                                ),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                if (state.isExportingPdf) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.savingPdf)
                                } else {
                                    Icon(VseIcons.Check, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.savePdf, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = Color(0xFF232730),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFF3A414E)),
                                modifier = Modifier.weight(1f).height(52.dp)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (docTitle.isEmpty()) {
                                        Text(
                                            text = strings.exportTitleHint,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFF8C929D),
                                            maxLines = 1
                                        )
                                    }
                                    BasicTextField(
                                        value = docTitle,
                                        onValueChange = { docTitle = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                                        cursorBrush = SolidColor(studioAccentInk),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                    onSavePdf(docTitle)
                                },
                                enabled = !state.isExportingPdf && session.pages.isNotEmpty(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = studioFillAccent,
                                    contentColor = Color.White,
                                    disabledContainerColor = Color(0xFF343A46),
                                    disabledContentColor = Color(0xFF8C929D)
                                ),
                                modifier = Modifier.height(52.dp)
                            ) {
                                if (state.isExportingPdf) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.savingPdf)
                                } else {
                                    Icon(VseIcons.Check, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.savePdf, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isLandscape) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF101216))
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                TopToolbar()
                CanvasViewport(modifier = Modifier.weight(1f))
            }
            VerticalDivider(color = Color(0xFF2B303A))
            Column(
                modifier = Modifier
                    .width(316.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF181B20))
                    .verticalScroll(rememberScrollState())
            ) {
                PageStripRow()
                HorizontalDivider(color = Color(0xFF2B303A))
                ControlsDeck(twoByTwoFilters = true)
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF101216))
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TopToolbar()
            CanvasViewport(modifier = Modifier.weight(1f))
            PageStripRow()
            ControlsDeck(twoByTwoFilters = false)
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            containerColor = Color(0xFF1B1E24),
            title = { Text(strings.discardScanTitle, color = Color(0xFFF4F1EA)) },
            text = { Text(strings.discardScanBody, color = Color(0xFFA0A5AE)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDiscard = false
                        onDiscard()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = studioFillAccent, contentColor = Color.White)
                ) {
                    Text(strings.discard)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(strings.keepEditing, color = Color(0xFFF4F1EA))
                }
            }
        )
    }

    if (confirmDeletePage) {
        AlertDialog(
            onDismissRequest = { confirmDeletePage = false },
            containerColor = Color(0xFF1B1E24),
            title = { Text(strings.deletePageTitle, color = Color(0xFFF4F1EA)) },
            text = { Text(strings.deletePageBody, color = Color(0xFFA0A5AE)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeletePage = false
                        onDeletePage()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = studioFillAccent, contentColor = Color.White)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletePage = false }) {
                    Text(strings.cancel, color = Color(0xFFF4F1EA))
                }
            }
        )
    }
}

@Composable
private fun StudioModeTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    fillColor: Color,
    onClick: () -> Unit
) {
    val tabBg by animateColorAsState(
        targetValue = if (selected) fillColor else Color.Transparent,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "studio_tab_bg"
    )
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = tabBg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}

@Composable
private fun InteractiveQuadCropper(
    bitmap: Bitmap,
    quad: DocumentQuad,
    onQuadChange: (DocumentQuad) -> Unit
) {
    val accent = DarkStudioPalette.accentInk
    val view = LocalView.current
    val density = LocalDensity.current
    val touchRadiusPx = with(density) { 42.dp.toPx() }
    val imgBmp = remember(bitmap) { bitmap.asImageBitmap() }
    var activeHandle by remember { mutableIntStateOf(-1) }
    var localQuad by remember(quad) { mutableStateOf(quad) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val scale = min(boxW / bitmap.width.toFloat(), boxH / bitmap.height.toFloat())
        val imgW = bitmap.width * scale
        val imgH = bitmap.height * scale
        val leftOffset = (boxW - imgW) * 0.5f
        val topOffset = (boxH - imgH) * 0.5f

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(bitmap, imgW, imgH, leftOffset, topOffset) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            val pts = localQuad.asList().map {
                                Offset(leftOffset + it.x * imgW, topOffset + it.y * imgH)
                            }
                            var closestIdx = -1
                            var closestDist = Float.MAX_VALUE
                            pts.forEachIndexed { idx, pt ->
                                val d = hypot(pos.x - pt.x, pos.y - pt.y)
                                if (d < touchRadiusPx && d < closestDist) {
                                    closestDist = d
                                    closestIdx = idx
                                }
                            }
                            activeHandle = closestIdx
                            if (closestIdx in 0..3) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        },
                        onDrag = { change, _ ->
                            if (activeHandle in 0..3) {
                                change.consume()
                                val nx = ((change.position.x - leftOffset) / imgW).coerceIn(0f, 1f)
                                val ny = ((change.position.y - topOffset) / imgH).coerceIn(0f, 1f)
                                val nextPts = localQuad.asList().toMutableList()
                                nextPts[activeHandle] = Point2D(nx, ny)
                                val candidate = DocumentQuad(nextPts[0], nextPts[1], nextPts[2], nextPts[3])
                                if (QuadGeometry.isValidQuad(candidate)) {
                                    localQuad = candidate
                                }
                            }
                        },
                        onDragEnd = {
                            if (activeHandle in 0..3) {
                                onQuadChange(localQuad)
                            }
                            activeHandle = -1
                        },
                        onDragCancel = { activeHandle = -1 }
                    )
                }
        ) {
            drawImage(
                image = imgBmp,
                dstOffset = IntOffset(leftOffset.roundToInt(), topOffset.roundToInt()),
                dstSize = IntSize(imgW.roundToInt().coerceAtLeast(1), imgH.roundToInt().coerceAtLeast(1))
            )

            val pts = localQuad.asList().map {
                Offset(leftOffset + it.x * imgW, topOffset + it.y * imgH)
            }
            val quadPath = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                lineTo(pts[1].x, pts[1].y)
                lineTo(pts[2].x, pts[2].y)
                lineTo(pts[3].x, pts[3].y)
                close()
            }
            drawPath(quadPath, color = accent.copy(alpha = 0.14f))
            drawPath(quadPath, color = accent, style = Stroke(width = 1.6.dp.toPx()))

            val rActiveOuter = 10.dp.toPx()
            val rRestOuter = 7.dp.toPx()
            val rActiveInner = 7.dp.toPx()
            val rRestInner = 4.5.dp.toPx()
            pts.forEachIndexed { idx, pt ->
                val active = idx == activeHandle
                drawCircle(
                    color = if (active) Color.White else accent,
                    radius = if (active) rActiveOuter else rRestOuter,
                    center = pt
                )
                drawCircle(
                    color = if (active) accent else Color.White,
                    radius = if (active) rActiveInner else rRestInner,
                    center = pt
                )
            }
        }

        if (activeHandle in 0..3) {
            val activePt = localQuad.asList()[activeHandle]
            val alignRight = activePt.x < 0.5f
            val loupeAlign = if (alignRight) Alignment.TopEnd else Alignment.TopStart
            val cropSize = (min(bitmap.width, bitmap.height) * 0.22f).roundToInt().coerceIn(64, 300)
            val cx = (activePt.x * bitmap.width).roundToInt().coerceIn(cropSize / 2, (bitmap.width - cropSize / 2).coerceAtLeast(cropSize / 2))
            val cy = (activePt.y * bitmap.height).roundToInt().coerceIn(cropSize / 2, (bitmap.height - cropSize / 2).coerceAtLeast(cropSize / 2))
            val sx = (cx - cropSize / 2).coerceIn(0, (bitmap.width - cropSize).coerceAtLeast(0))
            val sy = (cy - cropSize / 2).coerceIn(0, (bitmap.height - cropSize).coerceAtLeast(0))
            val sw = cropSize.coerceAtMost(bitmap.width - sx).coerceAtLeast(1)
            val sh = cropSize.coerceAtMost(bitmap.height - sy).coerceAtLeast(1)
            Box(
                modifier = Modifier
                    .align(loupeAlign)
                    .padding(12.dp)
                    .size(98.dp)
                    .clip(CircleShape)
                    .border(2.5.dp, accent, CircleShape)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawImage(
                        image = imgBmp,
                        srcOffset = IntOffset(sx, sy),
                        srcSize = IntSize(sw, sh),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
                    )
                    val lineStroke = 1.dp.toPx()
                    drawLine(accent, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), lineStroke)
                    drawLine(accent, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), lineStroke)
                }
                val cornerTag = listOf("TL", "TR", "BR", "BL").getOrElse(activeHandle) { "" }
                Surface(
                    color = Color(0xFF101216).copy(alpha = 0.84f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                ) {
                    Text(
                        text = cornerTag,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}
