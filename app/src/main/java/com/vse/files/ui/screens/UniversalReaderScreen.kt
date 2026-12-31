package com.vse.files.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Typeface
import android.text.Html
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import com.vse.files.MainUiState
import com.vse.files.converter.PdfCommentItem
import com.vse.files.converter.PdfEncryptionOptions
import com.vse.files.converter.PdfInkStroke
import com.vse.files.converter.PdfOutlineEntry
import com.vse.files.converter.PdfPageOp
import com.vse.files.converter.PdfRedactionBox
import com.vse.files.converter.PdfShapeItem
import com.vse.files.converter.PdfTextOverlayBox
import com.vse.files.converter.PdfAdvancedEngine
import android.speech.tts.TextToSpeech
import com.vse.files.data.AppLanguage
import com.vse.files.data.BookmarksStore
import com.vse.files.parser.WordExtraMeta
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.FileTypeClassifier
import com.vse.files.domain.PdfToolsMath
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.PdfBoxTextEngine
import com.vse.files.parser.PdfTextExtractor
import com.vse.files.parser.PresentationSlide
import com.vse.files.parser.SheetCell
import com.vse.files.parser.SheetData
import com.vse.files.parser.SlideElement
import com.vse.files.parser.SpreadsheetEngine
import com.vse.files.parser.TextRun
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.parser.WordBlock
import com.vse.files.ui.components.ToolIcons
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.strings.AppStrings
import com.vse.files.ui.theme.LocalVsePalette
import com.vse.files.ui.theme.formatBadgeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private val HTML_STRIP_REGEX = Regex("(?is)<(script|style)[^>]*>.*?</\\1>")

private val slideBmpCache = object : android.util.LruCache<String, Bitmap>(24 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
}

private fun isDarkColor(c: Color): Boolean =
    (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue) < 0.45f

@Composable
fun UniversalReaderScreen(
    state: MainUiState,
    strings: AppStrings,
    onBack: () -> Unit,
    onShare: (String, String) -> Unit,
    onRenameCurrentDoc: (String, String) -> Unit = { _, _ -> },
    onSaveCopy: (String) -> Unit,
    onOpenArchiveEntry: (String, String) -> Unit,
    onInspectHexFallback: () -> Unit,
    onOpenAnotherFile: () -> Unit,
    onOpenToolsForDoc: (String) -> Unit = {},
    onEditImageInStudio: (String) -> Unit = {},
    onSaveTextDoc: (String, String, DetectedFormat, String) -> Unit = { _, _, _, _ -> },
    onSaveWordDoc: (String, String, DetectedFormat, List<WordBlock>) -> Unit = { _, _, _, _ -> },
    onSaveWordDocWithMeta: (String, String, DetectedFormat, List<WordBlock>, WordExtraMeta) -> Unit = { _, _, _, _, _ -> },
    onExportMailMerge: (String, List<WordBlock>, WordExtraMeta, String, String, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onSaveSpreadsheetDoc: (String, String, DetectedFormat, List<SheetData>) -> Unit = { _, _, _, _ -> },
    onSavePresentationDoc: (String, String, List<PresentationSlide>, Float) -> Unit = { _, _, _, _ -> },
    onSavePdfDoc: (String, String, List<PdfPageOp>, Boolean) -> Unit = { _, _, _, _ -> },
    onApplyPdfRedactions: (String, String, List<PdfRedactionBox>) -> Unit = { _, _, _ -> },
    onApplyPdfOverlays: (String, String, List<PdfTextOverlayBox>) -> Unit = { _, _, _ -> },
    onApplyPdfInk: (String, String, List<PdfInkStroke>) -> Unit = { _, _, _ -> },
    onApplyPdfShapes: (String, String, List<PdfShapeItem>) -> Unit = { _, _, _ -> },
    onApplyPdfImage: (String, String, Int, ByteArray) -> Unit = { _, _, _, _ -> },
    onCropPdf: (String, String, Float, Float, Float, Float, Int?) -> Unit = { _, _, _, _, _, _, _ -> },
    onSavePdfForms: (String, String, Map<String, String>) -> Unit = { _, _, _ -> },
    onSavePdfComments: (String, String, List<PdfCommentItem>) -> Unit = { _, _, _ -> },
    onEncryptPdf: (String, String, PdfEncryptionOptions) -> Unit = { _, _, _ -> },
    onDecryptPdf: (String, String, String) -> Unit = { _, _, _ -> },
    onUnlockLockedPdf: (String, String, String, String) -> Unit = { _, _, _, _ -> }
) {
    val p = LocalVsePalette.current
    var retainedDoc by remember { mutableStateOf(state.currentDoc) }
    if (state.currentDoc != null) retainedDoc = state.currentDoc
    val doc = state.currentDoc ?: retainedDoc
    val readerDest = state.destination as? com.vse.files.AppDestination.Reader
    val title = doc?.meta?.fileName ?: readerDest?.title ?: strings.documentFallbackTitle
    var isEditMode by rememberSaveable(doc?.meta?.sourceUri, doc?.meta?.fileName, readerDest?.startInEditMode) {
        mutableStateOf(readerDest?.startInEditMode == true)
    }
    var pdfEditTabOverride by remember(doc?.meta?.sourceUri, readerDest?.initialEditTab) {
        mutableIntStateOf(readerDest?.initialEditTab ?: 0)
    }
    var showPdfActionsSheet by remember { mutableStateOf(false) }
    var readerFullscreen by rememberSaveable(doc?.meta?.sourceUri) { mutableStateOf(false) }
    var hasUnsavedEdits by rememberSaveable(doc?.meta?.sourceUri, isEditMode) { mutableStateOf(false) }
    var pendingExitAction by remember { mutableIntStateOf(0) } // 1 = exit edit mode, 2 = navigate back
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var isDocSearchOpen by rememberSaveable(doc?.meta?.sourceUri, doc?.meta?.fileName) { mutableStateOf(false) }
    var docSearchQuery by rememberSaveable(doc?.meta?.sourceUri, doc?.meta?.fileName) { mutableStateOf("") }
    var docSearchCursor by remember { mutableIntStateOf(0) }
    var docSearchMatchCount by remember { mutableIntStateOf(0) }
    var docSearchStatusOverride by remember { mutableStateOf<String?>(null) }
    val activity = LocalContext.current as? Activity
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var dismissLandscapeTip by rememberSaveable(doc?.meta?.sourceUri, isEditMode) { mutableStateOf(false) }
    var forcedLandscape by remember { mutableStateOf(false) }

    // Always restore automatic orientation when leaving edit mode or reader screen
    DisposableEffect(isEditMode) {
        onDispose {
            if (forcedLandscape) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                forcedLandscape = false
            }
        }
    }

    LaunchedEffect(isEditMode) {
        if (isEditMode) {
            isDocSearchOpen = false
            docSearchQuery = ""
        }
    }

    LaunchedEffect(docSearchQuery, doc?.meta?.sourceUri) {
        docSearchCursor = 0
        docSearchStatusOverride = null
    }

    val supportsHeaderSearch = !isEditMode && (
        doc is ParsedDocument.PdfDoc ||
            doc is ParsedDocument.WordDoc ||
            doc is ParsedDocument.PresentationDoc ||
            doc is ParsedDocument.TextCodeDoc
        )

    val requestExitEdit: (Int) -> Unit = { mode ->
        if (isEditMode && hasUnsavedEdits) {
            pendingExitAction = mode
        } else if (mode == 1) {
            isEditMode = false
        } else {
            onBack()
        }
    }

    BackHandler(enabled = isEditMode) {
        requestExitEdit(1)
    }
    BackHandler(enabled = !isEditMode && readerFullscreen) {
        readerFullscreen = false
    }

    val supportsInlineEdit = doc is ParsedDocument.PdfDoc ||
        doc is ParsedDocument.WordDoc ||
        doc is ParsedDocument.SpreadsheetDoc ||
        doc is ParsedDocument.PresentationDoc ||
        doc is ParsedDocument.TextCodeDoc
    val isReadableDoc = doc != null && doc !is ParsedDocument.ErrorDoc && doc !is ParsedDocument.LockedDoc
    val isHardUnreadableError = doc is ParsedDocument.ErrorDoc && (
        doc.meta.sizeBytes == 0L ||
            doc.message.contains("Unable to read", ignoreCase = true) ||
            doc.message.contains("permission", ignoreCase = true) ||
            doc.message.contains("EACCES", ignoreCase = true)
        )
    val canConvert = isReadableDoc && doc != null && PdfToolsMath.supportedConversionTargets(doc.meta.format).isNotEmpty()
    val canExportOrShare = doc != null && doc.meta.sourceUri.isNotBlank() && !isHardUnreadableError && doc !is ParsedDocument.LockedDoc

    if (pendingExitAction != 0) {
        AlertDialog(
            onDismissRequest = { pendingExitAction = 0 },
            containerColor = p.panel,
            title = { Text(strings.unsavedEditsTitle, color = p.ink) },
            text = { Text(strings.unsavedEditsBody, color = p.mute) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val action = pendingExitAction
                        pendingExitAction = 0
                        hasUnsavedEdits = false
                        isEditMode = false
                        if (action == 2) onBack()
                    }
                ) {
                    Text(strings.discard, color = p.accentInk)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExitAction = 0 }) {
                    Text(strings.keepEditing, color = p.ink)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
    ) {
        if (!readerFullscreen || isEditMode) Surface(color = p.panel) {
            Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (isEditMode) requestExitEdit(1) else onBack()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(VseIcons.ArrowBack, strings.back, tint = p.ink)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = p.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (doc != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FormatStampBadge(
                                label = doc.meta.format.shortStamp,
                                color = formatBadgeColor(doc.meta.format.category, p.isDark)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = UniversalFileLoader.formatBytes(doc.meta.sizeBytes),
                                style = MaterialTheme.typography.labelMedium,
                                color = p.mute
                            )
                        }
                    }
                }

                if (doc != null && doc.meta.sourceUri.isNotBlank()) {
                    if (supportsHeaderSearch) {
                        IconButton(
                            onClick = {
                                isDocSearchOpen = !isDocSearchOpen
                                if (!isDocSearchOpen) {
                                    docSearchQuery = ""
                                    docSearchCursor = 0
                                    docSearchMatchCount = 0
                                    docSearchStatusOverride = null
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .then(
                                    if (isDocSearchOpen) {
                                        Modifier
                                            .background(p.accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                            .border(1.dp, p.accentInk.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    } else Modifier
                                )
                        ) {
                            Icon(
                                imageVector = VseIcons.Search,
                                contentDescription = strings.searchDocDesc,
                                tint = if (isDocSearchOpen) p.accentInk else p.ink
                            )
                        }
                    }

                    if (supportsInlineEdit) {
                        IconButton(
                            onClick = {
                                if (isEditMode) requestExitEdit(1) else isEditMode = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .then(
                                    if (isEditMode) {
                                        Modifier
                                            .background(p.accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                            .border(1.dp, p.accentInk.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    } else Modifier
                                )
                        ) {
                            Icon(
                                imageVector = if (isEditMode) VseIcons.Check else VseIcons.Rename,
                                contentDescription = if (isEditMode) strings.doneEditing else strings.editDoc,
                                tint = if (isEditMode) p.accentInk else p.ink
                            )
                        }
                    } else if (doc is ParsedDocument.ImageDoc) {
                        IconButton(
                            onClick = { onEditImageInStudio(doc.meta.sourceUri) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(VseIcons.Rename, strings.editImageInStudio, tint = p.ink)
                        }
                    }

                    if (canConvert) {
                        IconButton(
                            onClick = { onOpenToolsForDoc(doc.meta.sourceUri) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(VseIcons.SwapConvert, strings.convertTab, tint = p.ink)
                        }
                    }

                    if (canExportOrShare && (supportsInlineEdit || canConvert || doc is ParsedDocument.ImageDoc)) {
                        Box {
                            IconButton(
                                onClick = {
                                    if (doc is ParsedDocument.PdfDoc && !isEditMode) {
                                        showPdfActionsSheet = true
                                    } else {
                                        moreMenuExpanded = true
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(VseIcons.MoreVert, strings.moreOptionsDesc, tint = p.ink)
                            }
                            DropdownMenu(
                                expanded = moreMenuExpanded,
                                onDismissRequest = { moreMenuExpanded = false },
                                modifier = Modifier.background(p.panel)
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.saveCopy, color = p.ink) },
                                    leadingIcon = { Icon(VseIcons.DownloadSave, null, tint = p.ink) },
                                    onClick = {
                                        moreMenuExpanded = false
                                        onSaveCopy(doc.meta.fileName)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.share, color = p.ink) },
                                    leadingIcon = { Icon(VseIcons.Share, null, tint = p.ink) },
                                    onClick = {
                                        moreMenuExpanded = false
                                        onShare(doc.meta.sourceUri, doc.meta.fileName)
                                    }
                                )
                            }
                        }
                    } else if (canExportOrShare) {
                        IconButton(
                            onClick = { onSaveCopy(doc.meta.fileName) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(VseIcons.DownloadSave, strings.saveCopy, tint = p.ink)
                        }
                        IconButton(
                            onClick = { onShare(doc.meta.sourceUri, doc.meta.fileName) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(VseIcons.Share, strings.share, tint = p.ink)
                        }
                    }
                }
            }
            HorizontalDivider(color = p.border)
            if (isEditMode && supportsInlineEdit && !isLandscape && !dismissLandscapeTip) {
                Surface(
                    color = p.accent.copy(alpha = if (p.isDark) 0.16f else 0.08f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(VseIcons.RotateRight, null, tint = p.accentInk, modifier = Modifier.size(16.dp))
                        Text(
                            text = strings.landscapeTipMsg,
                            style = MaterialTheme.typography.labelMedium,
                            color = p.ink,
                            modifier = Modifier.weight(1f),
                            maxLines = 2
                        )
                        Surface(
                            color = p.accent,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    forcedLandscape = true
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                        ) {
                            Text(
                                text = strings.landscapeRotateAction,
                                style = MaterialTheme.typography.labelSmall,
                                color = p.onAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        IconButton(
                            onClick = { dismissLandscapeTip = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(VseIcons.Close, strings.clearFilter, tint = p.mute, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                HorizontalDivider(color = p.border)
            } else if (isEditMode && forcedLandscape && isLandscape) {
                Surface(color = p.surfaceAlt, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = p.panel,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    forcedLandscape = false
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                }
                        ) {
                            Text(
                                text = strings.portraitRotateAction,
                                style = MaterialTheme.typography.labelSmall,
                                color = p.ink,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = p.border)
            }
            if (isDocSearchOpen && supportsHeaderSearch) {
                DocumentSearchBar(
                    query = docSearchQuery,
                    onQueryChange = { docSearchQuery = it },
                    matchCount = docSearchMatchCount,
                    matchCursor = docSearchCursor,
                    statusOverride = docSearchStatusOverride,
                    strings = strings,
                    onPrev = {
                        if (docSearchMatchCount > 0) {
                            docSearchCursor = if (docSearchCursor - 1 < 0) docSearchMatchCount - 1 else docSearchCursor - 1
                        }
                    },
                    onNext = {
                        if (docSearchMatchCount > 0) {
                            docSearchCursor = (docSearchCursor + 1) % docSearchMatchCount
                        }
                    },
                    onClose = {
                        isDocSearchOpen = false
                        docSearchQuery = ""
                        docSearchCursor = 0
                        docSearchMatchCount = 0
                        docSearchStatusOverride = null
                    }
                )
                HorizontalDivider(color = p.border)
            }
            }
        }

        if (state.isLoadingDoc || doc == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = p.accentInk)
            }
        } else {
            AnimatedContent(
                targetState = Triple(doc, isEditMode, "${doc.meta.sourceUri}|${doc.meta.fileName}|${doc::class.simpleName}|$isEditMode"),
                contentKey = { it.third },
                transitionSpec = {
                    fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(140, easing = FastOutSlowInEasing))
                },
                label = "reader_doc_content"
            ) { (activeDoc, editActive, _) ->
                when (activeDoc) {
                    is ParsedDocument.PdfDoc -> if (editActive) {
                        val isIdLang = state.language == AppLanguage.ID
                        PdfEditorView(
                            doc = activeDoc,
                            strings = strings,
                            isId = isIdLang,
                            initialTab = pdfEditTabOverride,
                            onDirtyChange = { hasUnsavedEdits = it },
                            onApplyRedactions = { boxes ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onApplyPdfRedactions(activeDoc.meta.sourceUri, activeDoc.meta.fileName, boxes)
                            },
                            onApplyOverlays = { overlays ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onApplyPdfOverlays(activeDoc.meta.sourceUri, activeDoc.meta.fileName, overlays)
                            },
                            onApplyInk = { strokes ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onApplyPdfInk(activeDoc.meta.sourceUri, activeDoc.meta.fileName, strokes)
                            },
                            onApplyShapes = { shapes ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onApplyPdfShapes(activeDoc.meta.sourceUri, activeDoc.meta.fileName, shapes)
                            },
                            onApplyDateOverlay = { box ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onApplyPdfOverlays(activeDoc.meta.sourceUri, activeDoc.meta.fileName, listOf(box))
                            },
                            onApplyImageOverlay = { pIdx, bytes ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onApplyPdfImage(activeDoc.meta.sourceUri, activeDoc.meta.fileName, pIdx, bytes)
                            },
                            onCropPdf = { l, t, r, b, singlePage ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onCropPdf(activeDoc.meta.sourceUri, activeDoc.meta.fileName, l, t, r, b, singlePage)
                            },
                            onSaveForms = { values ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onSavePdfForms(activeDoc.meta.sourceUri, activeDoc.meta.fileName, values)
                            },
                            onSaveComments = { comments ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onSavePdfComments(activeDoc.meta.sourceUri, activeDoc.meta.fileName, comments)
                            },
                            onEncryptPdf = { opts ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onEncryptPdf(activeDoc.meta.sourceUri, activeDoc.meta.fileName, opts)
                            },
                            onDecryptPdf = { pw ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onDecryptPdf(activeDoc.meta.sourceUri, activeDoc.meta.fileName, pw)
                            }
                        ) { ops, addPageNumbers ->
                            hasUnsavedEdits = false
                            isEditMode = false
                            onSavePdfDoc(activeDoc.meta.sourceUri, activeDoc.meta.fileName, ops, addPageNumbers)
                        }
                    } else {
                        PdfReaderView(
                            doc = activeDoc,
                            strings = strings,
                            searchQuery = if (isDocSearchOpen) docSearchQuery else "",
                            searchCursor = docSearchCursor,
                            showActionsSheet = showPdfActionsSheet,
                            onDismissActionsSheet = { showPdfActionsSheet = false },
                            isFullscreen = readerFullscreen,
                            onToggleFullscreen = { readerFullscreen = !readerFullscreen },
                            onShareDoc = { onShare(activeDoc.meta.sourceUri, activeDoc.meta.fileName) },
                            onSaveCopyDoc = { onSaveCopy(activeDoc.meta.fileName) },
                            onRenameDoc = { newName -> onRenameCurrentDoc(activeDoc.meta.sourceUri, newName) },
                            onOpenTools = { onOpenToolsForDoc(activeDoc.meta.sourceUri) },
                            onOpenEditAtTab = { tab ->
                                readerFullscreen = false
                                pdfEditTabOverride = tab
                                isEditMode = true
                            },
                            onSearchMetaUpdate = { count, status ->
                                docSearchMatchCount = count
                                docSearchStatusOverride = status
                            }
                        )
                    }
                    is ParsedDocument.WordDoc -> if (editActive) {
                        val isIdLang = state.language == AppLanguage.ID
                        WordEditorView(
                            doc = activeDoc,
                            strings = strings,
                            isId = isIdLang,
                            initialRibbonTab = readerDest?.initialEditTab ?: 0,
                            library = state.library,
                            onDirtyChange = { hasUnsavedEdits = it },
                            onExportMailMerge = { blocks, meta, dataUri, dataName, asZip ->
                                onExportMailMerge(activeDoc.meta.fileName, blocks, meta, dataUri, dataName, asZip)
                            },
                            onSaveWordWithMeta = { blocks, meta ->
                                hasUnsavedEdits = false
                                isEditMode = false
                                onSaveWordDocWithMeta(activeDoc.meta.sourceUri, activeDoc.meta.fileName, activeDoc.meta.format, blocks, meta)
                            }
                        ) { blocks ->
                            hasUnsavedEdits = false
                            isEditMode = false
                            onSaveWordDoc(activeDoc.meta.sourceUri, activeDoc.meta.fileName, activeDoc.meta.format, blocks)
                        }
                    } else {
                        WordReaderView(
                            doc = activeDoc,
                            strings = strings,
                            searchQuery = if (isDocSearchOpen) docSearchQuery else "",
                            searchCursor = docSearchCursor,
                            onSearchCount = { count -> docSearchMatchCount = count }
                        )
                    }
                    is ParsedDocument.SpreadsheetDoc -> if (editActive) {
                        SpreadsheetEditorView(
                            doc = activeDoc,
                            strings = strings,
                            onDirtyChange = { hasUnsavedEdits = it }
                        ) { sheets ->
                            hasUnsavedEdits = false
                            isEditMode = false
                            onSaveSpreadsheetDoc(activeDoc.meta.sourceUri, activeDoc.meta.fileName, activeDoc.meta.format, sheets)
                        }
                    } else {
                        SpreadsheetReaderView(doc = activeDoc, strings = strings)
                    }
                    is ParsedDocument.PresentationDoc -> if (editActive) {
                        PresentationEditorView(
                            doc = activeDoc,
                            strings = strings,
                            onDirtyChange = { hasUnsavedEdits = it }
                        ) { slides, ratio ->
                            hasUnsavedEdits = false
                            isEditMode = false
                            onSavePresentationDoc(activeDoc.meta.sourceUri, activeDoc.meta.fileName, slides, ratio)
                        }
                    } else {
                        PresentationReaderView(
                            doc = activeDoc,
                            strings = strings,
                            showNotesDefault = state.userSettings.showPptxNotes,
                            isFullscreen = readerFullscreen,
                            onToggleFullscreen = { readerFullscreen = !readerFullscreen },
                            searchQuery = if (isDocSearchOpen) docSearchQuery else "",
                            searchCursor = docSearchCursor,
                            onSearchCount = { count -> docSearchMatchCount = count }
                        )
                    }
                    is ParsedDocument.ImageDoc -> ImageReaderView(doc = activeDoc, strings = strings)
                    is ParsedDocument.TextCodeDoc -> if (editActive) {
                        TextCodeEditorView(
                            doc = activeDoc,
                            strings = strings,
                            onDirtyChange = { hasUnsavedEdits = it }
                        ) { updated ->
                            hasUnsavedEdits = false
                            isEditMode = false
                            onSaveTextDoc(activeDoc.meta.sourceUri, activeDoc.meta.fileName, activeDoc.meta.format, updated)
                        }
                    } else {
                        TextCodeReaderView(
                            doc = activeDoc,
                            strings = strings,
                            searchQuery = if (isDocSearchOpen) docSearchQuery else "",
                            searchCursor = docSearchCursor,
                            onSearchCount = { count -> docSearchMatchCount = count }
                        )
                    }
                    is ParsedDocument.ArchiveDoc -> ArchiveReaderView(
                        doc = activeDoc,
                        strings = strings,
                        onOpenEntry = { path -> onOpenArchiveEntry(activeDoc.meta.sourceUri, path) }
                    )
                    is ParsedDocument.BinaryFallbackDoc -> BinaryHexReaderView(doc = activeDoc, strings = strings)
                    is ParsedDocument.LockedDoc -> LockedDocView(
                        doc = activeDoc,
                        strings = strings,
                        isId = state.language == AppLanguage.ID,
                        onUnlock = { pw -> onUnlockLockedPdf(activeDoc.meta.sourceUri, activeDoc.localFilePath, activeDoc.meta.fileName, pw) },
                        onOpenAnotherFile = onOpenAnotherFile
                    )
                    is ParsedDocument.ErrorDoc -> ErrorDocView(
                        doc = activeDoc,
                        strings = strings,
                        onInspectHex = onInspectHexFallback,
                        onOpenAnotherFile = onOpenAnotherFile
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PdfReaderView(
    doc: ParsedDocument.PdfDoc,
    strings: AppStrings,
    searchQuery: String = "",
    searchCursor: Int = 0,
    showActionsSheet: Boolean = false,
    onDismissActionsSheet: () -> Unit = {},
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onShareDoc: () -> Unit = {},
    onSaveCopyDoc: () -> Unit = {},
    onRenameDoc: (String) -> Unit = {},
    onOpenTools: () -> Unit = {},
    onOpenEditAtTab: (Int) -> Unit = {},
    onSearchMetaUpdate: (Int, String?) -> Unit = { _, _ -> }
) {
    val p = LocalVsePalette.current
    val ctx = LocalContext.current
    val isIdLang = strings.pageLabel.equals("hal", ignoreCase = true)
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { doc.pageCount.coerceAtLeast(1) })
    val scope = rememberCoroutineScope()
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var showChrome by remember { mutableStateOf(true) }
    var showPageNumberPill by rememberSaveable(doc.localFilePath) { mutableStateOf(true) }
    var showViewSettingsSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    var indexedPages by remember(doc.localFilePath) { mutableStateOf<List<String>?>(null) }
    var isIndexing by remember(doc.localFilePath) { mutableStateOf(false) }
    var colorMode by remember { mutableIntStateOf(BookmarksStore.getColorMode(ctx)) } // 0=Light, 1=Sepia, 2=EyeCare, 3=Grey, 4=Night
    var horizontalPaging by remember { mutableStateOf(BookmarksStore.isHorizontalPaging(ctx)) }
    val docBmKey = doc.meta.fileName + "_" + doc.meta.sizeBytes
    var bookmarks by remember(docBmKey) { mutableStateOf(BookmarksStore.getBookmarks(ctx, docBmKey)) }
    var showGoToDialog by remember { mutableStateOf(false) }
    var goToDraft by remember { mutableStateOf("") }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showTocDialog by remember { mutableStateOf(false) }
    var tocEntries by remember(doc.localFilePath) { mutableStateOf<List<PdfOutlineEntry>>(emptyList()) }
    LaunchedEffect(doc.localFilePath) {
        tocEntries = PdfAdvancedEngine.readPdfOutline(File(doc.localFilePath))
    }

    // Native offline Android Text-to-Speech (Read Aloud) — 0 KB extra APK size
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val tts = remember {
        var inst: TextToSpeech? = null
        inst = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val targetLocale = if (isIdLang) Locale("id", "ID") else Locale.US
                inst?.language = targetLocale
                inst?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { mainHandler.post { isSpeaking = false } }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { mainHandler.post { isSpeaking = false } }
                    override fun onError(utteranceId: String?, errorCode: Int) { mainHandler.post { isSpeaking = false } }
                })
                mainHandler.post { ttsReady = true }
            }
        }
        inst
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { tts.stop(); tts.shutdown() }
        }
    }

    val currentPage = if (horizontalPaging) pagerState.currentPage + 1 else listState.firstVisibleItemIndex + 1
    var showTextSelectMode by rememberSaveable(doc.localFilePath) { mutableStateOf(false) }

    val pageColorFilter = remember(colorMode) {
        when (colorMode) {
            1 -> ColorFilter.colorMatrix( // Sepia
                ColorMatrix(floatArrayOf(
                    0.96f, 0f, 0f, 0f, 0f,
                    0f, 0.90f, 0f, 0f, 0f,
                    0f, 0f, 0.78f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                ))
            )
            2 -> ColorFilter.colorMatrix( // Eye Care (soft sage-cream)
                ColorMatrix(floatArrayOf(
                    0.90f, 0f, 0f, 0f, 0f,
                    0f, 0.96f, 0f, 0f, 0f,
                    0f, 0f, 0.86f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                ))
            )
            3 -> ColorFilter.colorMatrix( // Grey (grayscale)
                ColorMatrix().apply { setToSaturation(0f) }
            )
            4 -> ColorFilter.colorMatrix( // Night (inverted dark)
                ColorMatrix(floatArrayOf(
                    -0.92f, 0f, 0f, 0f, 238f,
                    0f, -0.92f, 0f, 0f, 235f,
                    0f, 0f, -0.90f, 0f, 228f,
                    0f, 0f, 0f, 1f, 0f
                ))
            )
            else -> null
        }
    }
    fun jumpToPage(zeroBased: Int) {
        val safe = zeroBased.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
        scope.launch {
            if (horizontalPaging) pagerState.animateScrollToPage(safe)
            else listState.animateScrollToItem(safe)
        }
    }
    fun toggleReadAloud() {
        if (!ttsReady) return
        if (isSpeaking) {
            tts.stop()
            isSpeaking = false
        } else {
            scope.launch {
                val pages = indexedPages ?: withContext(Dispatchers.IO) {
                    runCatching { PdfBoxTextEngine.extractPagesText(File(doc.localFilePath)) }.getOrDefault(emptyList())
                }.also { indexedPages = it }
                val txt = pages.getOrNull((currentPage - 1).coerceAtLeast(0)).orEmpty().trim()
                if (txt.isNotEmpty()) {
                    isSpeaking = true
                    tts.speak(txt.take(3800), TextToSpeech.QUEUE_FLUSH, null, "vse_tts_p$currentPage")
                }
            }
        }
    }
    var copyAllPages by rememberSaveable(doc.localFilePath) { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf(false) }
    LaunchedEffect(copiedNotice) {
        if (copiedNotice) { delay(1600L); copiedNotice = false }
    }

    // Lazily extract real Unicode per-page text via Apache PDFBox (/ToUnicode CMaps + Identity-H)
    val qTrim = searchQuery.trim()

    LaunchedEffect(doc.localFilePath, qTrim.isNotEmpty() || showTextSelectMode) {
        if ((qTrim.isNotEmpty() || showTextSelectMode) && indexedPages == null && !isIndexing) {
            isIndexing = true
            if (qTrim.isNotEmpty()) onSearchMetaUpdate(0, strings.searchingDocText)
            val extracted = withContext(Dispatchers.IO) {
                runCatching {
                    PdfBoxTextEngine.extractPagesText(File(doc.localFilePath))
                }.getOrElse {
                    runCatching { PdfTextExtractor.extractPagesText(File(doc.localFilePath).readBytes()) }.getOrDefault(emptyList())
                }
            }
            indexedPages = extracted
            isIndexing = false
        }
    }

    val pdfMatches = remember(indexedPages, qTrim) {
        val pages = indexedPages ?: return@remember emptyList<Pair<Int, String>>()
        if (qTrim.isEmpty()) return@remember emptyList()
        val qLower = qTrim.lowercase(Locale.ROOT)
        buildList {
            pages.forEachIndexed { pageIdx, text ->
                val lower = text.lowercase(Locale.ROOT)
                var pos = lower.indexOf(qLower)
                while (pos >= 0) {
                    val snipStart = (pos - 28).coerceAtLeast(0)
                    val snipEnd = (pos + qTrim.length + 36).coerceAtMost(text.length)
                    val snippet = text.substring(snipStart, snipEnd).replace('\n', ' ').trim()
                    add(pageIdx to snippet)
                    pos = lower.indexOf(qLower, pos + qLower.length.coerceAtLeast(1))
                    if (size >= 200) return@buildList
                }
            }
        }
    }

    val hasAnyPdfText = remember(indexedPages) { indexedPages?.any { it.isNotBlank() } == true }

    LaunchedEffect(qTrim, indexedPages, isIndexing, pdfMatches) {
        when {
            qTrim.isEmpty() -> onSearchMetaUpdate(0, null)
            isIndexing -> onSearchMetaUpdate(0, strings.searchingDocText)
            indexedPages != null && !hasAnyPdfText -> onSearchMetaUpdate(0, strings.pdfNoEmbeddedText)
            else -> onSearchMetaUpdate(pdfMatches.size, null)
        }
    }

    LaunchedEffect(searchCursor, pdfMatches, qTrim, horizontalPaging) {
        if (qTrim.isNotEmpty() && pdfMatches.isNotEmpty()) {
            val targetPage = pdfMatches[searchCursor % pdfMatches.size].first
            jumpToPage(targetPage)
        }
    }

    val activeMatch = if (qTrim.isNotEmpty() && pdfMatches.isNotEmpty()) pdfMatches[searchCursor % pdfMatches.size] else null

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Enhanced Reader Control Strip: Page, Color Mode (Normal/Sepia/Night), Swipe/Scroll, Bookmark, Select Text
            AnimatedVisibility(visible = (showChrome && !isFullscreen) || showTextSelectMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.surfaceAlt.copy(alpha = 0.85f))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = p.panel,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                            goToDraft = currentPage.toString()
                            showGoToDialog = true
                        }
                    ) {
                        Text(
                            text = "$currentPage / ${doc.pageCount}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                            color = p.ink,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    // Reading mode chip: Light -> Sepia -> Eye Care -> Grey -> Night
                    val modeLabel = when (colorMode) {
                        1 -> "Sepia"
                        2 -> if (isIdLang) "Nyaman" else "Eye Care"
                        3 -> if (isIdLang) "Abu" else "Grey"
                        4 -> if (isIdLang) "Malam" else "Night"
                        else -> if (isIdLang) "Terang" else "Paper"
                    }
                    Surface(
                        color = when (colorMode) {
                            1 -> Color(0xFFF3E8D2)
                            2 -> Color(0xFFE5F0DC)
                            3 -> Color(0xFFE2E2E2)
                            4 -> Color(0xFF181B20)
                            else -> p.panel
                        },
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                            colorMode = (colorMode + 1) % 5
                            BookmarksStore.setColorMode(ctx, colorMode)
                        }
                    ) {
                        Text(
                            text = modeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (colorMode == 4) Color(0xFFF4F1EA) else Color(0xFF141518),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    // Table of Contents (TOC) button
                    if (tocEntries.isNotEmpty()) {
                        Surface(
                            color = p.panel,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { showTocDialog = true }
                        ) {
                            Text(
                                text = if (isIdLang) "Daftar Isi" else "TOC",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.ink,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                    // Read Aloud (TTS) button
                    Surface(
                        color = if (isSpeaking) p.accent else p.panel,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (isSpeaking) p.accent else p.border),
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(enabled = ttsReady) {
                            toggleReadAloud()
                        }
                    ) {
                        Text(
                            text = if (isSpeaking) (if (isIdLang) "■ Berhenti" else "■ Stop") else (if (isIdLang) "▶ Baca" else "▶ Read"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSpeaking) p.onAccent else p.ink,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    // Horizontal vs Vertical Paging Toggle
                    if (doc.pageCount > 1 && !showTextSelectMode) {
                        Surface(
                            color = if (horizontalPaging) p.ink else p.panel,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (horizontalPaging) p.ink else p.border),
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                horizontalPaging = !horizontalPaging
                                BookmarksStore.setHorizontalPaging(ctx, horizontalPaging)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)) {
                                Icon(VseIcons.SwipePages, null, tint = if (horizontalPaging) p.bg else p.ink, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    if (horizontalPaging) (if (isIdLang) "Geser" else "Swipe") else (if (isIdLang) "Gulir" else "Scroll"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (horizontalPaging) p.bg else p.ink
                                )
                            }
                        }
                    }
                    // Bookmark toggle + separate bookmarks list chip (no nested clickables)
                    val isCurBookmarked = bookmarks.contains(currentPage - 1)
                    Surface(
                        color = if (isCurBookmarked) p.accent.copy(alpha = 0.14f) else p.panel,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (isCurBookmarked) p.accent else p.border),
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                            bookmarks = BookmarksStore.toggleBookmark(ctx, docBmKey, currentPage - 1)
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                if (isCurBookmarked) VseIcons.BookmarkFilled else VseIcons.BookmarkOutline,
                                contentDescription = if (isIdLang) "Tandai halaman" else "Bookmark page",
                                tint = if (isCurBookmarked) p.accentInk else p.ink,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (bookmarks.isNotEmpty()) {
                        Surface(
                            color = p.panel,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { showBookmarksDialog = true }
                        ) {
                            Text(
                                "${bookmarks.size}★",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.accentInk,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                            )
                        }
                    }
                    if (showTextSelectMode && !isIndexing) {
                        Surface(
                            color = if (copyAllPages) p.ink else p.panel,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (copyAllPages) p.ink else p.border),
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { copyAllPages = !copyAllPages }
                        ) {
                            Text(
                                text = strings.allPagesLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (copyAllPages) p.bg else p.ink,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        val displayCopyText = remember(indexedPages, copyAllPages, currentPage) {
                            val pages = indexedPages.orEmpty()
                            if (copyAllPages) {
                                pages.mapIndexedNotNull { idx, t ->
                                    val c = t.trim()
                                    if (c.isEmpty()) null else "— ${if (isIdLang) "Hal" else "Page"} ${idx + 1} —\n$c"
                                }.joinToString("\n\n")
                            } else {
                                pages.getOrNull((currentPage - 1).coerceAtLeast(0)).orEmpty().trim()
                            }
                        }
                        Surface(
                            color = if (copiedNotice) p.accent else p.panel,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (copiedNotice) p.accent else p.border),
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(enabled = displayCopyText.isNotEmpty()) {
                                clipboard.setText(AnnotatedString(displayCopyText))
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                copiedNotice = true
                            }
                        ) {
                            Text(
                                text = if (copiedNotice) strings.copiedMsg else strings.copyPageLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (copiedNotice) p.onAccent else p.ink,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Surface(
                        color = if (showTextSelectMode) p.accent else p.panel,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (showTextSelectMode) p.accent else p.border),
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { showTextSelectMode = !showTextSelectMode }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (showTextSelectMode) VseIcons.FileDoc else VseIcons.ContentCopy,
                                contentDescription = null,
                                tint = if (showTextSelectMode) p.onAccent else p.ink,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (showTextSelectMode) strings.closeTextSheet else strings.copyTextAction,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showTextSelectMode) p.onAccent else p.ink
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(visible = (showChrome && !isFullscreen) || showTextSelectMode) {
                HorizontalDivider(color = p.border)
            }

            if (activeMatch != null) {
                Surface(color = p.surfaceAlt, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = p.accent,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "${if (isIdLang) "Hal" else "Page"} ${activeMatch.first + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.onAccent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = applySearchHighlight(AnnotatedString("…${activeMatch.second}…"), qTrim, highlightActive = true),
                            style = MaterialTheme.typography.bodySmall,
                            color = p.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                HorizontalDivider(color = p.border)
            }

            if (showTextSelectMode) {
                val pages = indexedPages
                if (isIndexing || pages == null) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(color = p.accentInk, modifier = Modifier.size(28.dp))
                            Text(strings.searchingDocText, style = MaterialTheme.typography.bodyMedium, color = p.mute)
                        }
                    }
                } else {
                    val textBody = if (copyAllPages) {
                        pages.mapIndexedNotNull { idx, t ->
                            val c = t.trim()
                            if (c.isEmpty()) null else "— ${if (isIdLang) "Halaman" else "Page"} ${idx + 1} —\n$c"
                        }.joinToString("\n\n")
                    } else {
                        pages.getOrNull((currentPage - 1).coerceAtLeast(0)).orEmpty().trim()
                    }
                    if (textBody.isBlank()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(strings.pdfNoEmbeddedText, style = MaterialTheme.typography.bodyMedium, color = p.mute)
                        }
                    } else {
                        SelectionContainer(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(p.panel)
                                    .verticalScroll(rememberScrollState())
                                    .padding(18.dp)
                            ) {
                                Text(
                                    text = applySearchHighlight(AnnotatedString(textBody), qTrim, highlightActive = false),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = p.ink,
                                    lineHeight = 24.sp
                                )
                            }
                        }
                    }
                }
            } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(when (colorMode) { 1 -> Color(0xFFEDE2CC); 2 -> Color(0xFFDBE6D2); 3 -> Color(0xFFDADADA); 4 -> Color(0xFF0E1013); else -> p.bg })
            ) {
                if (horizontalPaging && doc.pageCount > 1) {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = zoomScale <= 1.02f,
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .clickable { showChrome = !showChrome }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    var multiTouch = false
                                    do {
                                        val event = awaitPointerEvent()
                                        val pressedCount = event.changes.count { it.pressed }
                                        if (pressedCount >= 2) {
                                            multiTouch = true
                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()
                                            val nextScale = (zoomScale * zoomChange).coerceIn(1f, 3.2f)
                                            zoomScale = nextScale
                                            if (nextScale <= 1.02f) {
                                                panOffset = Offset.Zero
                                            } else {
                                                val maxX = size.width * (nextScale - 1f) * 0.5f
                                                val maxY = size.height * (nextScale - 1f) * 0.5f
                                                panOffset = Offset(
                                                    (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                                    (panOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                                )
                                            }
                                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                                        } else if (pressedCount == 1 && (zoomScale > 1.02f || multiTouch)) {
                                            val panChange = event.calculatePan()
                                            if (zoomScale > 1.02f) {
                                                val maxX = size.width * (zoomScale - 1f) * 0.5f
                                                val maxY = size.height * (zoomScale - 1f) * 0.5f
                                                panOffset = Offset(
                                                    (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                                    (panOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                                )
                                            }
                                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                            .graphicsLayer(
                                scaleX = zoomScale,
                                scaleY = zoomScale,
                                translationX = panOffset.x,
                                translationY = panOffset.y
                            )
                    ) { pageIndex ->
                        var pageBmp by remember(doc.localFilePath, pageIndex) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(doc.localFilePath, pageIndex) {
                            pageBmp = UniversalFileLoader.renderPdfPage(doc.localFilePath, pageIndex, targetWidthPx = 1440)
                        }
                        DisposableEffect(doc.localFilePath, pageIndex) {
                            onDispose { pageBmp?.recycle(); pageBmp = null }
                        }
                        Box(modifier = Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                            Surface(
                                color = if (colorMode == 4) Color(0xFF181B20) else Color.White,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, p.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val bmp = pageBmp
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "${strings.pageLabel} ${pageIndex + 1}",
                                        contentScale = ContentScale.FillWidth,
                                        colorFilter = pageColorFilter,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    Box(Modifier.fillMaxWidth().height(420.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = p.accent, modifier = Modifier.size(28.dp))
                                    }
                                }
                            }
                        }
                    }
                } else {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .clickable { showChrome = !showChrome }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val nextScale = (zoomScale * zoomChange).coerceIn(1f, 3.2f)
                                zoomScale = nextScale
                                if (nextScale <= 1.02f) {
                                    panOffset = Offset.Zero
                                } else {
                                    val maxX = size.width * (nextScale - 1f) * 0.5f
                                    val maxY = size.height * (nextScale - 1f) * 0.35f
                                    panOffset = Offset(
                                        (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                        (panOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                    )
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else if (pressedCount == 1 && zoomScale > 1.02f) {
                                val panChange = event.calculatePan()
                                if (kotlin.math.abs(panChange.x) > kotlin.math.abs(panChange.y) * 1.15f) {
                                    val maxX = size.width * (zoomScale - 1f) * 0.5f
                                    val maxY = size.height * (zoomScale - 1f) * 0.35f
                                    panOffset = Offset(
                                        (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                        (panOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                    )
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .graphicsLayer(
                    scaleX = zoomScale,
                    scaleY = zoomScale,
                    translationX = panOffset.x,
                    translationY = panOffset.y
                ),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(doc.pageCount) { pageIndex ->
                var pageBmp by remember(doc.localFilePath, pageIndex) { mutableStateOf<Bitmap?>(null) }
                val renderWidth = if (doc.pageCount == 1) 1680 else 1440
                LaunchedEffect(doc.localFilePath, pageIndex, renderWidth) {
                    pageBmp = UniversalFileLoader.renderPdfPage(doc.localFilePath, pageIndex, targetWidthPx = renderWidth)
                }
                DisposableEffect(doc.localFilePath, pageIndex) {
                    onDispose {
                        pageBmp?.recycle()
                        pageBmp = null
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = if (colorMode == 4) Color(0xFF181B20) else Color.White,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, p.border)
                ) {
                    val bmp = pageBmp
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "${strings.pageLabel} ${pageIndex + 1}",
                            contentScale = ContentScale.FillWidth,
                            colorFilter = pageColorFilter,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = p.accent, modifier = Modifier.size(28.dp))
                        }
                    }
                }
            }
        }
                }

        if (doc.pageCount > 1 && showChrome && !isFullscreen && showPageNumberPill) {
            val pillBg = if (p.isDark) p.surfaceAlt.copy(alpha = 0.96f) else p.panel.copy(alpha = 0.96f)
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                color = pillBg,
                border = BorderStroke(1.dp, p.border),
                shadowElevation = 4.dp,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { jumpToPage(currentPage - 2) },
                        enabled = currentPage > 1,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(VseIcons.ChevronLeft, strings.previousPageDesc, tint = if (currentPage > 1) p.ink else p.mute.copy(0.35f))
                    }
                    Slider(
                        value = (currentPage - 1).toFloat(),
                        onValueChange = { target ->
                            val idx = target.roundToInt().coerceIn(0, doc.pageCount - 1)
                            if (idx != currentPage - 1) {
                                scope.launch {
                                    if (horizontalPaging) pagerState.scrollToPage(idx)
                                    else listState.scrollToItem(idx)
                                }
                            }
                        },
                        valueRange = 0f..(doc.pageCount - 1).toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent),
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                    )
                    Text(
                        text = "$currentPage/${doc.pageCount}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                        color = p.ink,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                            goToDraft = currentPage.toString()
                            showGoToDialog = true
                        }.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    IconButton(
                        onClick = { jumpToPage(currentPage) },
                        enabled = currentPage < doc.pageCount,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(VseIcons.ChevronRight, strings.nextPageDesc, tint = if (currentPage < doc.pageCount) p.ink else p.mute.copy(0.35f))
                    }
                }
            }
        }
            }
            }
        }

        if (isFullscreen) {
            Surface(
                color = Color(0xCC111520),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onToggleFullscreen() }
            ) {
                Text(
                    text = if (isIdLang) "Keluar Layar Penuh" else "Exit Fullscreen",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }

        if (showActionsSheet) {
            PdfReaderActionsSheet(
                fileName = doc.meta.fileName,
                sizeBytes = doc.meta.sizeBytes,
                pageCount = doc.pageCount,
                hasToc = tocEntries.isNotEmpty(),
                isBookmarked = bookmarks.contains(currentPage - 1),
                bookmarkCount = bookmarks.size,
                isFullscreen = isFullscreen,
                isZoomed = zoomScale > 1.03f,
                showPageNumberPill = showPageNumberPill,
                isSpeaking = isSpeaking,
                isId = isIdLang,
                onDismiss = onDismissActionsSheet,
                onEdit = { onOpenEditAtTab(11) },
                onSign = { onOpenEditAtTab(2) },
                onShare = onShareDoc,
                onPrint = { printPdfFile(ctx, File(doc.localFilePath), doc.meta.fileName, pageCount = doc.pageCount, isId = isIdLang) },
                onPages = { onOpenEditAtTab(0) },
                onContents = { showTocDialog = true },
                onReadAloud = { toggleReadAloud() },
                onViewSettings = { showViewSettingsSheet = true },
                onToggleBookmark = {
                    bookmarks = BookmarksStore.toggleBookmark(ctx, docBmKey, currentPage - 1)
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                },
                onShowBookmarks = { showBookmarksDialog = true },
                onToggleFullscreen = onToggleFullscreen,
                onResetZoom = { zoomScale = 1f; panOffset = Offset.Zero },
                onTogglePageNumberPill = { showPageNumberPill = !showPageNumberPill },
                onOpenWith = { openPdfWithSystemChooser(ctx, File(doc.localFilePath), isId = isIdLang) },
                onRename = {
                    renameDraft = doc.meta.fileName.substringBeforeLast('.')
                    showRenameDialog = true
                },
                onSaveCopy = onSaveCopyDoc,
                onConvertTools = onOpenTools
            )
        }

        if (showViewSettingsSheet) {
            ModalBottomSheet(
                onDismissRequest = { showViewSettingsSheet = false },
                containerColor = p.panel
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (isIdLang) "Pengaturan Tampilan" else "View settings",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = p.ink
                    )
                    Text(
                        text = if (isIdLang) "Warna Halaman" else "Page Theme",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.mute
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0 to (if (isIdLang) "Terang" else "Paper") to Color.White,
                            1 to "Sepia" to Color(0xFFF3E8D2),
                            2 to (if (isIdLang) "Nyaman" else "Eye Care") to Color(0xFFE5F0DC),
                            3 to (if (isIdLang) "Abu" else "Grey") to Color(0xFFE2E2E2),
                            4 to (if (isIdLang) "Malam" else "Night") to Color(0xFF181B20)
                        ).forEach { (pair, bg) ->
                            val (idx, label) = pair
                            val active = colorMode == idx
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(if (active) 2.5.dp else 1.dp, if (active) p.accent else p.border),
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                    colorMode = idx
                                    BookmarksStore.setColorMode(ctx, idx)
                                }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (idx == 4) Color(0xFFF4F1EA) else Color(0xFF141518),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = p.border)
                    Text(
                        text = if (isIdLang) "Mode Gulir" else "Page Navigation",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.mute
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(false to (if (isIdLang) "Gulir Vertikal" else "Vertical Scroll"), true to (if (isIdLang) "Geser Halaman" else "Horizontal Swipe")).forEach { (horiz, lbl) ->
                            val active = horizontalPaging == horiz
                            Surface(
                                color = if (active) p.ink else p.surfaceAlt,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (active) p.ink else p.border),
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable {
                                    horizontalPaging = horiz
                                    BookmarksStore.setHorizontalPaging(ctx, horiz)
                                }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
                                    Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (active) p.bg else p.ink)
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showPageNumberPill = !showPageNumberPill },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                if (showPageNumberPill) (if (isIdLang) "Sembunyikan # Hal" else "Hide Page #")
                                else (if (isIdLang) "Tampilkan # Hal" else "Show Page #"),
                                color = p.ink
                            )
                        }
                        if (zoomScale > 1.03f) {
                            TextButton(onClick = { zoomScale = 1f; panOffset = Offset.Zero }) {
                                Text(if (isIdLang) "Reset Zoom" else "Reset zoom", color = p.accentInk)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        if (showRenameDialog) {
            AlertDialog(
                onDismissRequest = { showRenameDialog = false },
                containerColor = p.panel,
                title = { Text(if (isIdLang) "Ganti Nama Dokumen" else "Rename Document", color = p.ink) },
                text = {
                    BasicTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = p.ink),
                        cursorBrush = SolidColor(p.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(p.surfaceAlt, RoundedCornerShape(8.dp))
                            .border(1.dp, p.border, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val clean = renameDraft.trim()
                            if (clean.isNotEmpty()) {
                                val finalName = if (clean.endsWith(".pdf", true)) clean else "$clean.pdf"
                                onRenameDoc(finalName)
                            }
                            showRenameDialog = false
                        }
                    ) { Text(if (isIdLang) "Simpan" else "Save", color = p.accentInk) }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameDialog = false }) { Text(strings.cancel, color = p.mute) }
                }
            )
        }

        if (showGoToDialog) {
            AlertDialog(
                onDismissRequest = { showGoToDialog = false },
                containerColor = p.panel,
                title = { Text(if (isIdLang) "Lompat ke Halaman" else "Go to Page", color = p.ink) },
                text = {
                    BasicTextField(
                        value = goToDraft,
                        onValueChange = { v -> goToDraft = v.filter { it.isDigit() } },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(color = p.ink),
                        cursorBrush = SolidColor(p.accent),
                        modifier = Modifier.fillMaxWidth().background(p.surfaceAlt, RoundedCornerShape(8.dp)).border(1.dp, p.border, RoundedCornerShape(8.dp)).padding(12.dp)
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val n = goToDraft.toIntOrNull()
                        if (n != null && n in 1..doc.pageCount) jumpToPage(n - 1)
                        showGoToDialog = false
                    }) { Text(if (isIdLang) "Buka" else "Go", color = p.accentInk) }
                },
                dismissButton = { TextButton(onClick = { showGoToDialog = false }) { Text(strings.cancel, color = p.mute) } }
            )
        }

        if (showBookmarksDialog) {
            AlertDialog(
                onDismissRequest = { showBookmarksDialog = false },
                containerColor = p.panel,
                title = { Text(if (isIdLang) "Penanda Halaman" else "Bookmarks", color = p.ink) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (bookmarks.isEmpty()) {
                            Text(if (isIdLang) "Belum ada halaman ditandai." else "No bookmarked pages yet.", color = p.mute)
                        } else {
                            bookmarks.forEach { pg ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(p.surfaceAlt).clickable {
                                        jumpToPage(pg); showBookmarksDialog = false
                                    }.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${if (isIdLang) "Halaman" else "Page"} ${pg + 1}", color = p.ink, fontWeight = FontWeight.Medium)
                                    Icon(VseIcons.BookmarkFilled, null, tint = p.accentInk, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showBookmarksDialog = false }) { Text(if (isIdLang) "Tutup" else "Close", color = p.accentInk) } }
            )
        }

        if (showTocDialog) {
            AlertDialog(
                onDismissRequest = { showTocDialog = false },
                containerColor = p.panel,
                title = { Text(if (isIdLang) "Daftar Isi PDF" else "Table of Contents", color = p.ink) },
                text = {
                    Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        tocEntries.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        jumpToPage(entry.pageIndex)
                                        showTocDialog = false
                                    }
                                    .padding(start = (entry.level * 12).dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(entry.title, style = MaterialTheme.typography.bodySmall, color = p.ink, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${entry.pageIndex + 1}", style = MaterialTheme.typography.labelSmall, color = p.accentInk)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showTocDialog = false }) { Text(if (isIdLang) "Tutup" else "Close", color = p.accentInk) } }
            )
        }
    }
}

@Composable
private fun WordReaderView(
    doc: ParsedDocument.WordDoc,
    strings: AppStrings,
    searchQuery: String = "",
    searchCursor: Int = 0,
    onSearchCount: (Int) -> Unit = {}
) {
    val p = LocalVsePalette.current
    val listState = rememberLazyListState()
    val qTrim = searchQuery.trim()
    val qLower = qTrim.lowercase(Locale.ROOT)

    val matchingBlockIndices = remember(doc.blocks, qLower) {
        if (qLower.isEmpty()) emptyList<Int>()
        else buildList {
            doc.blocks.forEachIndexed { bIdx, block ->
                val text = when (block) {
                    is WordBlock.Heading -> block.runs.joinToString("") { it.text }
                    is WordBlock.Paragraph -> block.runs.joinToString("") { it.text }
                    is WordBlock.Table -> block.rows.flatten().joinToString(" ")
                    is WordBlock.EmbeddedImage -> ""
                }
                val lower = text.lowercase(Locale.ROOT)
                var pos = lower.indexOf(qLower)
                while (pos >= 0) {
                    add(bIdx)
                    pos = lower.indexOf(qLower, pos + qLower.length.coerceAtLeast(1))
                }
            }
        }
    }

    LaunchedEffect(matchingBlockIndices, qLower) {
        onSearchCount(if (qLower.isEmpty()) 0 else matchingBlockIndices.size)
    }

    val activeBlockIdx = if (matchingBlockIndices.isNotEmpty()) {
        matchingBlockIndices[searchCursor % matchingBlockIndices.size]
    } else -1

    LaunchedEffect(searchCursor, matchingBlockIndices, qLower) {
        if (activeBlockIdx >= 0) {
            val offsetItem = if (doc.notice != null) activeBlockIdx + 1 else activeBlockIdx
            listState.animateScrollToItem(offsetItem)
        }
    }

    SelectionContainer {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(p.panel),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            doc.notice?.let { note ->
                item { NoticeBanner(text = strings.localizeSystemMsg(note)) }
            }

            if (doc.headerText.isNotBlank()) {
                item {
                    Text(
                        text = doc.headerText,
                        style = MaterialTheme.typography.labelSmall,
                        color = p.mute,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                    )
                    HorizontalDivider(color = p.border.copy(alpha = 0.55f))
                }
            }

            if (doc.blocks.isEmpty()) {
                item {
                    ArchivalEmptyStateCard(icon = VseIcons.FileDoc, message = strings.docEmptyText)
                }
            } else {
                itemsIndexed(doc.blocks) { bIdx, block ->
                    val isActiveBlock = bIdx == activeBlockIdx
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isActiveBlock) {
                                    Modifier
                                        .background(p.accent.copy(alpha = if (p.isDark) 0.14f else 0.06f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                } else Modifier
                            )
                    ) {
                        when (block) {
                            is WordBlock.Heading -> {
                                val size = when (block.level) {
                                    1 -> 22.sp
                                    2 -> 19.sp
                                    3 -> 17.sp
                                    else -> 16.sp
                                }
                                Text(
                                    text = applySearchHighlight(buildStyledText(block.runs, forceBold = true), qTrim, isActiveBlock),
                                    fontFamily = FontFamily.Serif,
                                    fontSize = size,
                                    lineHeight = size * 1.25f,
                                    color = p.ink,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            is WordBlock.Paragraph -> {
                                if (block.pageBreakBefore) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HorizontalDivider(modifier = Modifier.weight(1f), color = p.border)
                                        Text(
                                            text = if (strings.pageLabel.equals("hal", true)) "Ganti halaman" else "Page break",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = p.mute
                                        )
                                        HorizontalDivider(modifier = Modifier.weight(1f), color = p.border)
                                    }
                                }
                                if (block.runs.isNotEmpty()) {
                                    val prefix = when {
                                        block.isBullet -> "•  "
                                        block.listIndex != null -> "${block.listIndex}.  "
                                        else -> ""
                                    }
                                    val startPad = (block.indentLevel * 14).dp
                                    Row(modifier = Modifier.padding(start = startPad)) {
                                        if (prefix.isNotEmpty()) {
                                            Text(prefix, color = p.accentInk, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            text = applySearchHighlight(buildRichAnnotatedString(block.runs, p.ink), qTrim, isActiveBlock),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = p.ink
                                        )
                                    }
                                }
                            }
                            is WordBlock.Table -> {
                                val colCount = block.rows.maxOfOrNull { it.size } ?: 1
                                val fitsCompactly = colCount <= 4
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (fitsCompactly) Modifier else Modifier.horizontalScroll(rememberScrollState()))
                                        .border(1.dp, p.border, RoundedCornerShape(6.dp))
                                        .clip(RoundedCornerShape(6.dp))
                                ) {
                                    Column(modifier = if (fitsCompactly) Modifier.fillMaxWidth() else Modifier) {
                                        block.rows.forEachIndexed { rIdx, row ->
                                            Row(
                                                modifier = Modifier
                                                    .then(if (fitsCompactly) Modifier.fillMaxWidth() else Modifier)
                                                    .height(IntrinsicSize.Min)
                                                    .background(if (rIdx == 0) p.surfaceAlt else p.panel)
                                            ) {
                                                for (c in 0 until colCount) {
                                                    val cell = row.getOrElse(c) { "" }
                                                    Text(
                                                        text = applySearchHighlight(AnnotatedString(cell), qTrim, isActiveBlock),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (rIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = p.ink,
                                                        modifier = Modifier
                                                            .then(if (fitsCompactly) Modifier.weight(1f) else Modifier.width(132.dp))
                                                            .fillMaxHeight()
                                                            .border(0.5.dp, p.border)
                                                            .padding(horizontal = 8.dp, vertical = 7.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            is WordBlock.EmbeddedImage -> {
                                val bmp = remember(block.name, block.bytes) {
                                    UniversalFileLoader.decodeSampledBitmap(bytes = block.bytes, maxEdgePx = 1200)?.asImageBitmap()
                                }
                                if (bmp != null) {
                                    val isSmallThumb = bmp.width <= 128 && bmp.height <= 128
                                    val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.25f, 4f)
                                    val cappedThumbW = minOf(maxOf(bmp.width * 2, 48), 96).dp
                                    val alignMod = when (block.align.lowercase(Locale.ROOT)) {
                                        "center" -> Alignment.Center
                                        "right" -> Alignment.CenterEnd
                                        else -> Alignment.CenterStart
                                    }
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignMod) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = block.name,
                                            contentScale = if (isSmallThumb) ContentScale.Fit else ContentScale.FillWidth,
                                            modifier = Modifier
                                                .then(
                                                    if (isSmallThumb) {
                                                        Modifier.width(cappedThumbW).aspectRatio(aspect)
                                                    } else {
                                                        Modifier.fillMaxWidth((block.widthPercent.coerceIn(25f, 100f) / 100f)).heightIn(max = 280.dp)
                                                    }
                                                )
                                                .clip(RoundedCornerShape(6.dp))
                                                .border(1.dp, p.border, RoundedCornerShape(6.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (doc.footnotes.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = p.border, modifier = Modifier.fillMaxWidth(0.4f))
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        doc.footnotes.forEach { fn ->
                            Text(
                                text = "${fn.id}. ${fn.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = p.mute
                            )
                        }
                    }
                }
            }

            if (doc.footerText.isNotBlank() || doc.showPageNumberInFooter) {
                item {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = p.border.copy(alpha = 0.55f))
                    val ftr = buildList {
                        if (doc.footerText.isNotBlank()) add(doc.footerText)
                        if (doc.showPageNumberInFooter) add("Page 1")
                    }.joinToString(" · ")
                    Text(
                        text = ftr,
                        style = MaterialTheme.typography.labelSmall,
                        color = p.mute,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpreadsheetReaderView(doc: ParsedDocument.SpreadsheetDoc, strings: AppStrings) {
    val p = LocalVsePalette.current
    val isIdLang = strings.pageLabel.equals("hal", ignoreCase = true)
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val sheetGreen = if (p.isDark) Color(0xFF247D4E) else Color(0xFF1E6B42)
    val sheetGreenSoft = if (p.isDark) Color(0xFF163826) else Color(0xFFECF7F0)
    var activeSheetIdx by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCell by remember { mutableStateOf<SheetCell?>(null) }
    var cellSheetTarget by remember { mutableStateOf<SheetCell?>(null) }
    var rowSheetTargetIdx by remember { mutableStateOf<Int?>(null) }
    var zoomScale by rememberSaveable { mutableFloatStateOf(1f) }
    val sheet = doc.sheets.getOrNull(activeSheetIdx)
    val qLower = searchQuery.trim().lowercase(Locale.ROOT)
    val matchingCells = remember(sheet, qLower) {
        if (qLower.isEmpty() || sheet == null) emptyList()
        else sheet.rows.flatten().filter { it.displayValue.lowercase(Locale.ROOT).contains(qLower) }
    }
    var matchCursor by remember(sheet, qLower) { mutableIntStateOf(0) }
    val matchCount = matchingCells.size

    LaunchedEffect(sheet, qLower) {
        matchCursor = 0
        selectedCell = if (qLower.isEmpty()) null else matchingCells.firstOrNull()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        doc.notice?.let {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                NoticeBanner(text = strings.localizeSystemMsg(it))
            }
        }

        if (doc.sheets.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.surfaceAlt)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                doc.sheets.forEachIndexed { idx, s ->
                    val active = idx == activeSheetIdx
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                activeSheetIdx = idx
                                selectedCell = null
                                cellSheetTarget = null
                                rowSheetTargetIdx = null
                            },
                        color = if (active) sheetGreen else p.panel,
                        border = BorderStroke(1.dp, if (active) sheetGreen else p.border),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${s.name} (${s.maxRow}×${s.maxCol})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) Color.White else p.ink,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Compact mobile spreadsheet toolbar: Search + Zoom (− 100% +)
        Surface(color = p.panel) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = p.surfaceAlt.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(VseIcons.Search, null, tint = p.mute, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = strings.searchInSheet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.mute,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        if (matchCount > 0) {
                                            selectedCell = matchingCells[matchCursor % matchCount]
                                        }
                                    }
                                ),
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = p.ink),
                                cursorBrush = SolidColor(sheetGreen),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Text(
                                text = if (matchCount > 0) "${(matchCursor % matchCount) + 1}/$matchCount" else "0",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (matchCount > 0) sheetGreen else p.mute,
                                modifier = Modifier.padding(horizontal = 3.dp)
                            )
                            if (matchCount > 0) {
                                IconButton(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        val prevIdx = if (matchCursor - 1 < 0) matchCount - 1 else matchCursor - 1
                                        matchCursor = prevIdx
                                        selectedCell = matchingCells[prevIdx]
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(VseIcons.ChevronLeft, strings.previousPageDesc, tint = sheetGreen, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        val nextIdx = (matchCursor + 1) % matchCount
                                        matchCursor = nextIdx
                                        selectedCell = matchingCells[nextIdx]
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(VseIcons.ChevronRight, strings.nextPageDesc, tint = sheetGreen, modifier = Modifier.size(16.dp))
                                }
                            }
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(VseIcons.Close, strings.clearFilter, tint = p.mute, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }

                // Zoom control (− 100% +)
                Surface(
                    color = sheetGreenSoft,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, sheetGreen.copy(alpha = 0.25f))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(42.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clickable(enabled = zoomScale > 0.51f) {
                                    zoomScale = ((zoomScale - 0.25f).coerceIn(0.5f, 2f))
                                }
                        ) { Text("−", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (zoomScale > 0.51f) sheetGreen else p.mute.copy(0.4f)) }
                        Text(
                            text = "${(zoomScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                            color = sheetGreen,
                            modifier = Modifier
                                .clickable { zoomScale = 1f }
                                .padding(horizontal = 2.dp)
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clickable(enabled = zoomScale < 1.99f) {
                                    zoomScale = ((zoomScale + 0.25f).coerceIn(0.5f, 2f))
                                }
                        ) { Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (zoomScale < 1.99f) sheetGreen else p.mute.copy(0.4f)) }
                    }
                }
            }
        }

        // Hint pill matching mobile spreadsheet reader UX
        Surface(
            color = sheetGreenSoft,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = if (isIdLang) "Ketuk sel untuk melihat teks penuh · ketuk nomor baris untuk detail satu baris"
                else "Tap a cell to see all of its text · tap a row number to see the whole row",
                style = MaterialTheme.typography.labelSmall,
                color = sheetGreen,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        if (sheet == null || sheet.rows.isEmpty()) {
            ArchivalEmptyStateCard(icon = VseIcons.FileDoc, message = strings.sheetEmptyText)
        } else {
            val numericCols = remember(sheet) {
                BooleanArray(sheet.maxCol) { c ->
                    sheet.rows.drop(1).any { row -> row.getOrNull(c)?.isNumeric == true }
                }
            }
            val baseColWidthsDp = remember(sheet) {
                FloatArray(sheet.maxCol) { c ->
                    val maxLen = sheet.rows.take(60).maxOfOrNull { row ->
                        row.getOrNull(c)?.displayValue?.length ?: 0
                    } ?: 4
                    (maxLen * 7.8f + 24f).coerceIn(82f, 220f)
                }
            }
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val hScroll = rememberScrollState()
                val vScroll = rememberScrollState()
                val largeListState = rememberLazyListState()
                val density = LocalDensity.current
                val rowNumWidth = (44f * zoomScale).coerceIn(30f, 68f).dp
                val headerHeight = (34f * zoomScale).coerceIn(24f, 50f).dp
                val rowHeight = (40f * zoomScale).coerceIn(27f, 66f).dp
                val scaledColWidths = remember(sheet, zoomScale) {
                    List(sheet.maxCol) { c -> (baseColWidthsDp[c] * zoomScale).coerceIn(50f, 380f).dp }
                }
                val cellHeightPx = with(density) { rowHeight.toPx() }
                val viewportW = with(density) { (maxWidth - rowNumWidth).toPx().coerceAtLeast(1f) }
                val viewportH = with(density) { (maxHeight - headerHeight).toPx().coerceAtLeast(1f) }
                val colOffsetsPx = remember(scaledColWidths, density) {
                    val out = FloatArray(scaledColWidths.size + 1)
                    var acc = 0f
                    scaledColWidths.forEachIndexed { idx, dpVal ->
                        out[idx] = acc
                        acc += with(density) { dpVal.toPx() }
                    }
                    out[scaledColWidths.size] = acc
                    out
                }

                val useLazyRows = sheet.rows.size > 300 || (sheet.rows.size * sheet.maxCol) > 1500
                LaunchedEffect(selectedCell, sheet.rows.size) {
                    val sc = selectedCell ?: return@LaunchedEffect
                    val left = colOffsetsPx.getOrElse(sc.col) { 0f }
                    val w = colOffsetsPx.getOrElse(sc.col + 1) { left + 90f } - left
                    val targetX = (left - (viewportW - w) * 0.5f).roundToInt().coerceIn(0, hScroll.maxValue)
                    hScroll.animateScrollTo(targetX)
                    if (!useLazyRows) {
                        val targetY = ((sc.row * cellHeightPx) - (viewportH - cellHeightPx) * 0.5f)
                            .roundToInt()
                            .coerceIn(0, vScroll.maxValue)
                        vScroll.animateScrollTo(targetY)
                    } else {
                        largeListState.animateScrollToItem(sc.row.coerceIn(0, (sheet.rows.size - 1).coerceAtLeast(0)))
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                var didPinch = false
                                do {
                                    val ev = awaitPointerEvent()
                                    if (ev.changes.count { it.pressed } >= 2) {
                                        didPinch = true
                                        val z = ev.calculateZoom()
                                        if (kotlin.math.abs(z - 1f) > 0.01f) {
                                            zoomScale = (zoomScale * z).coerceIn(0.5f, 2f)
                                        }
                                        ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                    } else if (didPinch) {
                                        ev.changes.forEach { it.consume() }
                                    }
                                } while (ev.changes.any { it.pressed })
                            }
                        }
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Forest-green sticky column headers (# | A | B | C ...)
                        Row(modifier = Modifier.fillMaxWidth().background(sheetGreen)) {
                            Box(
                                modifier = Modifier
                                    .width(rowNumWidth)
                                    .height(headerHeight)
                                    .border(0.5.dp, Color.White.copy(alpha = 0.28f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "#",
                                    fontSize = (11f * zoomScale).coerceIn(8f, 15f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                for (c in 0 until sheet.maxCol) {
                                    Box(
                                        modifier = Modifier
                                            .width(scaledColWidths[c])
                                            .height(headerHeight)
                                            .border(0.5.dp, Color.White.copy(alpha = 0.24f))
                                            .padding(horizontal = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = SpreadsheetEngine.columnLabel(c),
                                            fontSize = (11.5f * zoomScale).coerceIn(8.5f, 15f).sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        if (!useLazyRows) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Column(
                                    modifier = Modifier
                                        .width(rowNumWidth)
                                        .verticalScroll(vScroll)
                                        .padding(bottom = 76.dp)
                                ) {
                                    for (rIdx in sheet.rows.indices) {
                                        Box(
                                            modifier = Modifier
                                                .width(rowNumWidth)
                                                .height(rowHeight)
                                                .background(sheetGreen)
                                                .border(0.5.dp, Color.White.copy(alpha = 0.22f))
                                                .clickable { rowSheetTargetIdx = rIdx },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${rIdx + 1}",
                                                fontSize = (11f * zoomScale).coerceIn(8f, 14f).sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(hScroll)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .verticalScroll(vScroll)
                                            .padding(bottom = 76.dp)
                                    ) {
                                        sheet.rows.forEachIndexed { rIdx, rowCells ->
                                            Row {
                                                for (c in 0 until sheet.maxCol) {
                                                    val cell = rowCells.getOrNull(c) ?: SheetCell(rIdx, c, "", null, false, false)
                                                    SpreadsheetGridCell(
                                                        cell = cell,
                                                        rIdx = rIdx,
                                                        isNumericColumn = numericCols.getOrNull(c) == true,
                                                        colWidth = scaledColWidths[c],
                                                        rowHeight = rowHeight,
                                                        zoomScale = zoomScale,
                                                        accentColor = sheetGreen,
                                                        qLower = qLower,
                                                        isSelected = selectedCell?.row == cell.row && selectedCell?.col == cell.col,
                                                        onClick = {
                                                            selectedCell = cell
                                                            cellSheetTarget = cell
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = largeListState,
                                contentPadding = PaddingValues(bottom = 76.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(sheet.rows) { rIdx, rowCells ->
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Box(
                                            modifier = Modifier
                                                .width(rowNumWidth)
                                                .height(rowHeight)
                                                .background(sheetGreen)
                                                .border(0.5.dp, Color.White.copy(alpha = 0.22f))
                                                .clickable { rowSheetTargetIdx = rIdx },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${rIdx + 1}",
                                                fontSize = (11f * zoomScale).coerceIn(8f, 14f).sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                        Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                            for (c in 0 until sheet.maxCol) {
                                                val cell = rowCells.getOrNull(c) ?: SheetCell(rIdx, c, "", null, false, false)
                                                SpreadsheetGridCell(
                                                    cell = cell,
                                                    rIdx = rIdx,
                                                    isNumericColumn = numericCols.getOrNull(c) == true,
                                                    colWidth = scaledColWidths[c],
                                                    rowHeight = rowHeight,
                                                    zoomScale = zoomScale,
                                                    accentColor = sheetGreen,
                                                    qLower = qLower,
                                                    isSelected = selectedCell?.row == cell.row && selectedCell?.col == cell.col,
                                                    onClick = {
                                                        selectedCell = cell
                                                        cellSheetTarget = cell
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Floating bottom emerald stats pill (centered) + zoom pill (end)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Surface(
                            color = sheetGreen,
                            shape = RoundedCornerShape(24.dp),
                            shadowElevation = 6.dp,
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Text(
                                text = if (isIdLang) "${sheet.maxRow} baris  ·  ${sheet.maxCol} kolom"
                                else "${sheet.maxRow} rows  ·  ${sheet.maxCol} columns",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                            )
                        }
                        Surface(
                            color = Color(0xFF1F2429),
                            shape = RoundedCornerShape(20.dp),
                            shadowElevation = 5.dp,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { zoomScale = 1f }
                        ) {
                            Text(
                                text = "${(zoomScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // Full-text Cell Detail Modal
            val detailCell = cellSheetTarget
            if (detailCell != null) {
                val coord = "${SpreadsheetEngine.columnLabel(detailCell.col)}${detailCell.row + 1}"
                ModalBottomSheet(
                    onDismissRequest = { cellSheetTarget = null },
                    containerColor = p.panel
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(color = sheetGreen, shape = RoundedCornerShape(6.dp)) {
                                Text(coord, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(detailCell.displayValue))
                                    cellSheetTarget = null
                                }
                            ) {
                                Text(strings.copyPageLabel, color = sheetGreen, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (!detailCell.formula.isNullOrBlank()) {
                            Surface(color = sheetGreenSoft, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "=${detailCell.formula}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = sheetGreen,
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

            // Whole-Row Detail Modal
            val rowIdxTarget = rowSheetTargetIdx
            if (rowIdxTarget != null && rowIdxTarget in sheet.rows.indices) {
                val targetRow = sheet.rows[rowIdxTarget]
                val headerRow = sheet.rows.firstOrNull().orEmpty()
                ModalBottomSheet(
                    onDismissRequest = { rowSheetTargetIdx = null },
                    containerColor = p.panel
                ) {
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
                            Text(
                                text = if (isIdLang) "Baris ${rowIdxTarget + 1}" else "Row ${rowIdxTarget + 1}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = p.ink
                            )
                            TextButton(
                                onClick = {
                                    val rowText = (0 until sheet.maxCol).joinToString(" | ") { c ->
                                        targetRow.getOrNull(c)?.displayValue.orEmpty()
                                    }
                                    clipboard.setText(AnnotatedString(rowText))
                                    rowSheetTargetIdx = null
                                }
                            ) {
                                Text(if (isIdLang) "Salin Baris" else "Copy row", color = sheetGreen, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        HorizontalDivider(color = p.border)
                        for (c in 0 until sheet.maxCol) {
                            val colTitle = if (rowIdxTarget > 0) {
                                headerRow.getOrNull(c)?.displayValue?.takeIf { it.isNotBlank() } ?: SpreadsheetEngine.columnLabel(c)
                            } else {
                                SpreadsheetEngine.columnLabel(c)
                            }
                            val v = targetRow.getOrNull(c)?.displayValue.orEmpty().ifEmpty { "—" }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = colTitle,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = sheetGreen,
                                    modifier = Modifier.width(108.dp)
                                )
                                Text(text = v, style = MaterialTheme.typography.bodyMedium, color = p.ink, modifier = Modifier.weight(1f))
                            }
                            HorizontalDivider(color = p.border.copy(alpha = 0.45f))
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SpreadsheetGridCell(
    cell: SheetCell,
    rIdx: Int,
    isNumericColumn: Boolean,
    colWidth: Dp,
    rowHeight: Dp,
    zoomScale: Float,
    accentColor: Color,
    qLower: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val p = LocalVsePalette.current
    val matches = qLower.isNotEmpty() && cell.displayValue.lowercase(Locale.ROOT).contains(qLower)
    val bg = when {
        isSelected -> accentColor.copy(alpha = 0.16f)
        matches -> Color(0xFFFDE68A).copy(alpha = if (p.isDark) 0.30f else 0.78f)
        rIdx == 0 -> p.surfaceAlt.copy(alpha = 0.75f)
        rIdx % 2 == 1 -> p.surfaceAlt.copy(alpha = 0.28f)
        else -> p.panel
    }
    val alignRight = cell.isNumeric || (rIdx == 0 && isNumericColumn)
    val fontSize = (12.5f * zoomScale).coerceIn(8.5f, 17f).sp
    Box(
        modifier = Modifier
            .width(colWidth)
            .height(rowHeight)
            .background(bg)
            .border(if (isSelected) 1.5.dp else 0.5.dp, if (isSelected) accentColor else p.border)
            .clickable(onClick = onClick)
            .padding(horizontal = (8f * zoomScale).coerceIn(4f, 12f).dp),
        contentAlignment = if (alignRight) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Text(
            text = cell.displayValue,
            style = if (cell.isNumeric) {
                MaterialTheme.typography.labelMedium.copy(fontSize = fontSize, fontFeatureSettings = "tnum")
            } else {
                MaterialTheme.typography.bodyMedium.copy(fontSize = fontSize)
            },
            fontWeight = if (rIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
            color = p.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = fontSize * 1.15f
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PresentationReaderView(
    doc: ParsedDocument.PresentationDoc,
    strings: AppStrings,
    showNotesDefault: Boolean = true,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    searchQuery: String = "",
    searchCursor: Int = 0,
    onSearchCount: (Int) -> Unit = {}
) {
    val isIdLang = strings.pageLabel.equals("hal", ignoreCase = true)
    val scope = rememberCoroutineScope()
    val slideCount = doc.slides.size
    val stageBg = Color(0xFF111520)
    val stageChrome = Color(0xFF161B28)
    val pillAccent = Color(0xFFC2410C)
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var showNotes by rememberSaveable(showNotesDefault) { mutableStateOf(showNotesDefault) }
    val qTrim = searchQuery.trim()
    val qLower = qTrim.lowercase(Locale.ROOT)

    val slideMatches = remember(doc.slides, qLower) {
        if (qLower.isEmpty()) emptyList<Pair<Int, Boolean>>()
        else buildList {
            doc.slides.forEachIndexed { sIdx, slide ->
                val shapeText = slide.elements.joinToString("\n") { el ->
                    when (el) {
                        is SlideElement.TextShape -> el.paragraphs.joinToString("\n") { pr -> pr.runs.joinToString("") { it.text } }
                        is SlideElement.Table -> el.rows.flatten().joinToString(" ")
                        is SlideElement.Picture -> ""
                    }
                }.lowercase(Locale.ROOT)
                var pos = shapeText.indexOf(qLower)
                while (pos >= 0) {
                    add(sIdx to false)
                    pos = shapeText.indexOf(qLower, pos + qLower.length.coerceAtLeast(1))
                }
                val notesLower = slide.notes.lowercase(Locale.ROOT)
                var nPos = notesLower.indexOf(qLower)
                while (nPos >= 0) {
                    add(sIdx to true)
                    nPos = notesLower.indexOf(qLower, nPos + qLower.length.coerceAtLeast(1))
                }
            }
        }
    }

    LaunchedEffect(slideMatches, qLower) {
        onSearchCount(if (qLower.isEmpty()) 0 else slideMatches.size)
    }

    Column(modifier = Modifier.fillMaxSize().background(stageBg)) {
        doc.notice?.let {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                NoticeBanner(text = strings.localizeSystemMsg(it))
            }
        }

        if (slideCount == 0) {
            ArchivalEmptyStateCard(icon = VseIcons.FileDoc, message = strings.slidesEmptyText)
        } else {
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { slideCount })
            val thumbListState = rememberLazyListState()
            val currentSlideIdx = pagerState.currentPage

            LaunchedEffect(currentSlideIdx) {
                zoom = 1f
                pan = Offset.Zero
                runCatching { thumbListState.animateScrollToItem(currentSlideIdx) }
            }

            LaunchedEffect(searchCursor, slideMatches, qLower) {
                if (qLower.isNotEmpty() && slideMatches.isNotEmpty()) {
                    val (targetSlide, inNotes) = slideMatches[searchCursor % slideMatches.size]
                    if (inNotes) showNotes = true
                    pagerState.animateScrollToPage(targetSlide.coerceIn(0, slideCount - 1))
                }
            }

            // Sleek dark stage top strip
            if (!isFullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(stageChrome)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isIdLang) "Slide ${currentSlideIdx + 1} dari $slideCount"
                        else "Slide ${currentSlideIdx + 1} of $slideCount",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                        color = Color(0xFFE2E8F0)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (zoom > 1.05f) {
                            Surface(
                                color = Color(0xFF283044),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { zoom = 1f; pan = Offset.Zero }
                            ) {
                                Text(
                                    text = "${(zoom * 100).roundToInt()}% · ${if (isIdLang) "Atur ulang" else "Reset"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Surface(
                            color = if (showNotes) pillAccent else Color(0xFF283044),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showNotes = !showNotes }
                        ) {
                            Text(
                                text = strings.speakerNotes,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            color = Color(0xFF283044),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).clickable { onToggleFullscreen() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(ToolIcons.CropFrame, if (isIdLang) "Layar Penuh" else "Fullscreen", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = zoom <= 1.02f,
                    modifier = Modifier.fillMaxSize()
                ) { pageIdx ->
                    val currentSlide = doc.slides[pageIdx]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = if (isFullscreen) 10.dp else 14.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clipToBounds()
                                .pointerInput(pageIdx) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        var didPinch = false
                                        do {
                                            val ev = awaitPointerEvent()
                                            val pressedCount = ev.changes.count { it.pressed }
                                            if (pressedCount >= 2) {
                                                didPinch = true
                                                val zChange = ev.calculateZoom()
                                                val pChange = ev.calculatePan()
                                                val next = (zoom * zChange).coerceIn(1f, 4f)
                                                zoom = next
                                                if (next <= 1.02f) {
                                                    pan = Offset.Zero
                                                } else {
                                                    val maxX = size.width * (next - 1f) * 0.5f
                                                    val maxY = size.height * (next - 1f) * 0.5f
                                                    pan = Offset(
                                                        (pan.x + pChange.x).coerceIn(-maxX, maxX),
                                                        (pan.y + pChange.y).coerceIn(-maxY, maxY)
                                                    )
                                                }
                                                ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                            } else if (pressedCount == 1 && (zoom > 1.02f || didPinch)) {
                                                if (zoom > 1.02f) {
                                                    val pChange = ev.calculatePan()
                                                    val maxX = size.width * (zoom - 1f) * 0.5f
                                                    val maxY = size.height * (zoom - 1f) * 0.5f
                                                    pan = Offset(
                                                        (pan.x + pChange.x).coerceIn(-maxX, maxX),
                                                        (pan.y + pChange.y).coerceIn(-maxY, maxY)
                                                    )
                                                }
                                                ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                            }
                                        } while (ev.changes.any { it.pressed })
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer(
                                        scaleX = zoom,
                                        scaleY = zoom,
                                        translationX = pan.x,
                                        translationY = pan.y
                                    )
                            ) {
                                SlideCanvasCard(
                                    slide = currentSlide,
                                    aspectRatio = doc.aspectRatio,
                                    slideWidthPt = doc.slideWidthPt,
                                    searchQuery = qTrim,
                                    isThumbnail = false
                                )
                            }
                        }

                        if (!isFullscreen && showNotes && currentSlide.notes.isNotBlank()) {
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                color = stageChrome,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                                    Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(pillAccent))
                                    Column(modifier = Modifier.padding(14.dp).weight(1f)) {
                                        Text(
                                            text = "${strings.speakerNotes.uppercase(Locale.ROOT)} · ${currentSlide.index}/${doc.slides.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF94A3B8)
                                        )
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = applySearchHighlight(AnnotatedString(currentSlide.notes), qTrim),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFFF1F5F9)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isFullscreen) {
                    Surface(
                        color = Color(0xCC1E293B),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onToggleFullscreen() }
                    ) {
                        Text(
                            text = if (isIdLang) "Keluar Layar Penuh" else "Exit Fullscreen",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Bottom presentation deck: < Previous | X / Y | Next >  +  Live Thumbnail Filmstrip
            if (!isFullscreen) {
                Surface(color = stageChrome) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = if (currentSlideIdx > 0) Color(0xFF283044) else Color(0xFF1C2233),
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable(enabled = currentSlideIdx > 0) {
                                        scope.launch { pagerState.animateScrollToPage((currentSlideIdx - 1).coerceAtLeast(0)) }
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Icon(
                                        VseIcons.ChevronLeft,
                                        null,
                                        tint = if (currentSlideIdx > 0) Color.White else Color.White.copy(0.32f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (isIdLang) "Sebelum" else "Previous",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (currentSlideIdx > 0) Color.White else Color.White.copy(0.32f)
                                    )
                                }
                            }

                            Surface(color = pillAccent, shape = RoundedCornerShape(22.dp)) {
                                Text(
                                    text = "${currentSlideIdx + 1} / $slideCount",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }

                            Surface(
                                color = if (currentSlideIdx < doc.slides.lastIndex) pillAccent else Color(0xFF1C2233),
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable(enabled = currentSlideIdx < doc.slides.lastIndex) {
                                        scope.launch { pagerState.animateScrollToPage((currentSlideIdx + 1).coerceAtMost(doc.slides.lastIndex)) }
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        if (isIdLang) "Lanjut" else "Next",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (currentSlideIdx < doc.slides.lastIndex) Color.White else Color.White.copy(0.32f)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        VseIcons.ChevronRight,
                                        null,
                                        tint = if (currentSlideIdx < doc.slides.lastIndex) Color.White else Color.White.copy(0.32f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // Live horizontal mini-slide thumbnail filmstrip
                        LazyRow(
                            state = thumbListState,
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(doc.slides, key = { idx, s -> "${idx}_${s.index}" }) { idx, s ->
                                val active = idx == currentSlideIdx
                                Box(
                                    modifier = Modifier
                                        .width(108.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (active) 2.5.dp else 1.dp,
                                            color = if (active) pillAccent else Color.White.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                                ) {
                                    SlideCanvasCard(
                                        slide = s,
                                        aspectRatio = doc.aspectRatio,
                                        slideWidthPt = doc.slideWidthPt,
                                        searchQuery = "",
                                        isThumbnail = true
                                    )
                                    Surface(
                                        color = if (active) pillAccent else Color(0xCC111520),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.align(Alignment.BottomStart).padding(5.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
private fun SlideCanvasCard(
    slide: PresentationSlide,
    aspectRatio: Float,
    slideWidthPt: Float = 960f,
    searchQuery: String = "",
    isThumbnail: Boolean = false
) {
    val slideBg = parseHexColor(slide.backgroundHex) ?: Color.White
    val density = LocalDensity.current
    val maxImgPx = if (isThumbnail) 360 else 1400

    val bgBmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, slide.index, slide.backgroundImageBytes, maxImgPx) {
        val bytes = slide.backgroundImageBytes
        value = if (bytes == null || bytes.isEmpty()) {
            null
        } else {
            val cacheKey = "bg_${slide.index}_${maxImgPx}_${bytes.size}_${bytes.contentHashCode()}"
            val cached = slideBmpCache.get(cacheKey)?.takeIf { !it.isRecycled }
            if (cached != null) cached.asImageBitmap()
            else withContext(Dispatchers.IO) {
                UniversalFileLoader.decodeSampledBitmap(bytes = bytes, maxEdgePx = maxImgPx)?.also {
                    slideBmpCache.put(cacheKey, it)
                }?.asImageBitmap()
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio),
        color = slideBg,
        shape = RoundedCornerShape(if (isThumbnail) 6.dp else 12.dp),
        shadowElevation = if (isThumbnail) 0.dp else 8.dp,
        border = BorderStroke(if (isThumbnail) 0.5.dp else 1.dp, if (isThumbnail) Color.Transparent else Color.White.copy(alpha = 0.14f))
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().clipToBounds()) {
            if (bgBmp != null) {
                Image(
                    bitmap = bgBmp!!,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            // Exact physical slide scaling: pixels per PowerPoint point
            val pxPerPt = canvasW / slideWidthPt.coerceAtLeast(320f)
            // Do not blindly treat every slide background image as dark (light corporate templates exist!)
            val slideIsDark = isDarkColor(slideBg)

            fun ptToSp(pt: Float) = with(density) { (pt.coerceIn(4f, 120f) * pxPerPt).toSp() }

            slide.elements.forEach { elem ->
                val xPx = (elem.normX * canvasW).roundToInt()
                val yPx = (elem.normY * canvasH).roundToInt()
                val wDp = with(density) { (elem.normW * canvasW).toDp() }
                val hDp = with(density) { (elem.normH * canvasH).toDp() }
                val rotDeg = when (elem) {
                    is SlideElement.TextShape -> elem.rotationDeg
                    is SlideElement.Picture -> elem.rotationDeg
                    is SlideElement.Table -> 0f
                }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(xPx, yPx) }
                        .size(width = wDp, height = hDp)
                        .graphicsLayer(rotationZ = rotDeg)
                ) {
                    when (elem) {
                        is SlideElement.Picture -> {
                            val picMax = if (isThumbnail) 360 else 1200
                            val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, elem.name, elem.bytes, picMax) {
                                val bytes = elem.bytes
                                if (bytes.isEmpty()) {
                                    value = null
                                } else {
                                    val cacheKey = "pic_${elem.name}_${picMax}_${bytes.size}_${bytes.contentHashCode()}"
                                    val cached = slideBmpCache.get(cacheKey)?.takeIf { !it.isRecycled }
                                    value = if (cached != null) cached.asImageBitmap()
                                    else withContext(Dispatchers.IO) {
                                        UniversalFileLoader.decodeSampledBitmap(bytes = bytes, maxEdgePx = picMax)?.also {
                                            slideBmpCache.put(cacheKey, it)
                                        }?.asImageBitmap()
                                    }
                                }
                            }
                            bmp?.let { img ->
                                Image(
                                    bitmap = img,
                                    contentDescription = elem.name,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        is SlideElement.Table -> {
                            val rows = elem.rows
                            val colCount = rows.maxOfOrNull { it.size } ?: 0
                            if (rows.isNotEmpty() && colCount > 0) {
                                val hdrColor = parseHexColor(elem.headerFillHex) ?: Color(0xFF1E293B)
                                val cellSp = ptToSp(elem.fontSizePt)
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .border(0.5.dp, Color(0xFFCBD5E1))
                                ) {
                                    rows.forEachIndexed { rIdx, row ->
                                        val rowFallbackBg = if (rIdx == 0) hdrColor else if (rIdx % 2 == 1) Color.White else Color(0xFFF1F5F9)
                                        val rowCellFills = elem.cellFills.getOrNull(rIdx)
                                        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                                            for (cIdx in 0 until colCount) {
                                                val colW = elem.colWidths.getOrNull(cIdx)?.coerceAtLeast(0.02f) ?: (1f / colCount.coerceAtLeast(1))
                                                val cellBg = rowCellFills?.getOrNull(cIdx)?.let { parseHexColor(it) } ?: rowFallbackBg
                                                val cellInk = if (isDarkColor(cellBg)) Color.White else Color(0xFF141518)
                                                Box(
                                                    modifier = Modifier
                                                        .weight(colW)
                                                        .fillMaxHeight()
                                                        .background(cellBg)
                                                        .border(0.4.dp, Color(0xFFCBD5E1))
                                                        .padding(horizontal = 3.dp, vertical = 1.dp),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    Text(
                                                        text = applySearchHighlight(AnnotatedString(row.getOrElse(cIdx) { "" }), searchQuery),
                                                        color = cellInk,
                                                        fontWeight = if (rIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        style = TextStyle(
                                                            fontSize = cellSp,
                                                            lineHeight = cellSp * 1.1f,
                                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        is SlideElement.TextShape -> {
                            val shapeBg = parseHexColor(elem.fillColorHex)
                            val borderColor = parseHexColor(elem.borderColorHex)
                            val borderWidthDp = with(density) { (elem.borderWidthPt * pxPerPt).coerceAtLeast(0.5f).toDp() }
                            val fallbackInk = if (shapeBg != null) {
                                if (isDarkColor(shapeBg)) Color(0xFFF8FAFC) else Color(0xFF141518)
                            } else if (slideIsDark) {
                                Color(0xFFF8FAFC)
                            } else {
                                Color(0xFF141518)
                            }

                            val vArrange = when (elem.verticalAnchor) {
                                "ctr" -> Arrangement.Center
                                "b" -> Arrangement.Bottom
                                else -> Arrangement.Top
                            }

                            Column(
                                verticalArrangement = vArrange,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (shapeBg != null) Modifier.background(shapeBg) else Modifier)
                                    .then(
                                        if (borderColor != null && elem.borderWidthPt > 0f) {
                                            Modifier.border(borderWidthDp, borderColor)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(
                                        horizontal = with(density) { (4f * pxPerPt).coerceIn(1f, 8f).toDp() },
                                        vertical = with(density) { (2f * pxPerPt).coerceIn(0.5f, 4f).toDp() }
                                    )
                            ) {
                                elem.paragraphs.forEach { para ->
                                    val prefix = when {
                                        para.listIndex != null -> "${para.listIndex}."
                                        para.isBullet -> "•"
                                        else -> ""
                                    }
                                    val textAlign = when (para.align) {
                                        "ctr" -> TextAlign.Center
                                        "r" -> TextAlign.End
                                        "just" -> TextAlign.Justify
                                        else -> if (para.alignCenter) TextAlign.Center else TextAlign.Start
                                    }
                                    val hArrange = when (textAlign) {
                                        TextAlign.Center -> Arrangement.Center
                                        TextAlign.End -> Arrangement.End
                                        else -> Arrangement.Start
                                    }
                                    val indentDp = with(density) { (para.level * 12f * pxPerPt).toDp() }
                                    val maxRunPt = para.runs.maxOfOrNull { it.fontSizeSp ?: if (elem.isTitle) 28f else 16f }
                                        ?: if (elem.isTitle) 28f else 16f
                                    val paraLineHeight = ptToSp(maxRunPt * para.lineSpacingMult)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = indentDp),
                                        horizontalArrangement = hArrange,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (prefix.isNotEmpty()) {
                                            val firstPt = para.runs.firstOrNull()?.fontSizeSp ?: if (elem.isTitle) 28f else 16f
                                            val firstSp = ptToSp(firstPt)
                                            val firstInk = parseHexColor(para.runs.firstOrNull()?.colorHex) ?: fallbackInk
                                            Text(
                                                text = prefix,
                                                fontWeight = FontWeight.SemiBold,
                                                color = firstInk,
                                                style = TextStyle(
                                                    fontSize = firstSp,
                                                    lineHeight = paraLineHeight,
                                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                                ),
                                                modifier = Modifier.padding(end = with(density) { (4f * pxPerPt).coerceAtLeast(1.5f).toDp() })
                                            )
                                        }
                                        Text(
                                            text = applySearchHighlight(
                                                buildAnnotatedString {
                                                    para.runs.forEach { run ->
                                                        val rawPt = run.fontSizeSp ?: if (elem.isTitle) 28f else 16f
                                                        withStyle(
                                                            SpanStyle(
                                                                fontWeight = if (run.bold) FontWeight.Bold else FontWeight.Normal,
                                                                fontStyle = if (run.italic) FontStyle.Italic else FontStyle.Normal,
                                                                textDecoration = if (run.underline) TextDecoration.Underline else TextDecoration.None,
                                                                fontSize = ptToSp(rawPt),
                                                                color = parseHexColor(run.colorHex) ?: fallbackInk
                                                            )
                                                        ) {
                                                            append(run.text)
                                                        }
                                                    }
                                                },
                                                searchQuery
                                            ),
                                            textAlign = textAlign,
                                            style = TextStyle(
                                                lineHeight = paraLineHeight,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                                            ),
                                            modifier = Modifier.weight(1f, fill = textAlign != TextAlign.Center && textAlign != TextAlign.End)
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
private fun ImageReaderView(doc: ParsedDocument.ImageDoc, strings: AppStrings) {
    val p = LocalVsePalette.current
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val bmp = remember(doc.localFilePath) {
        UniversalFileLoader.decodeSampledBitmap(filePath = doc.localFilePath, maxEdgePx = 2048)?.asImageBitmap()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF101216))
                .clipToBounds()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, scaleChange, _ ->
                        val next = (zoom * scaleChange).coerceIn(1f, 4f)
                        zoom = next
                        if (next <= 1.02f) {
                            offset = Offset.Zero
                        } else {
                            val maxX = size.width * (next - 1f) * 0.5f
                            val maxY = size.height * (next - 1f) * 0.5f
                            offset = Offset(
                                (offset.x + pan.x).coerceIn(-maxX, maxX),
                                (offset.y + pan.y).coerceIn(-maxY, maxY)
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = doc.meta.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = zoom,
                            scaleY = zoom,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }
        }
        Surface(color = p.panel) {
            Column {
            HorizontalDivider(color = p.border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                doc.exifSummary.forEach { (k, v) ->
                    Column {
                        Text(strings.exifLabel(k).uppercase(Locale.ROOT), style = MaterialTheme.typography.labelMedium, color = p.mute)
                        Text(v, style = MaterialTheme.typography.bodyMedium, color = p.ink)
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun TextCodeReaderView(
    doc: ParsedDocument.TextCodeDoc,
    strings: AppStrings,
    searchQuery: String = "",
    searchCursor: Int = 0,
    onSearchCount: (Int) -> Unit = {}
) {
    val p = LocalVsePalette.current
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current
    val supportsFormatted = doc.isMarkdown || doc.isHtml
    var showRendered by rememberSaveable(supportsFormatted) { mutableStateOf(supportsFormatted) }
    val qTrim = searchQuery.trim()
    val qLower = qTrim.lowercase(Locale.ROOT)
    val lines = remember(doc.text) { doc.text.lines() }
    val matchingLineIndices = remember(lines, qLower) {
        if (qLower.isEmpty()) emptyList<Int>()
        else buildList {
            lines.forEachIndexed { idx, line ->
                val lower = line.lowercase(Locale.ROOT)
                var pos = lower.indexOf(qLower)
                while (pos >= 0) {
                    add(idx)
                    pos = lower.indexOf(qLower, pos + qLower.length.coerceAtLeast(1))
                }
            }
        }
    }
    LaunchedEffect(matchingLineIndices, qLower) {
        onSearchCount(if (qLower.isEmpty()) 0 else matchingLineIndices.size)
        if (qLower.isNotEmpty() && showRendered) showRendered = false
    }
    val sourceListState = rememberLazyListState()
    val activeLineIdx = if (matchingLineIndices.isNotEmpty()) {
        matchingLineIndices[searchCursor % matchingLineIndices.size]
    } else -1
    LaunchedEffect(searchCursor, matchingLineIndices, showRendered) {
        if (!showRendered && activeLineIdx >= 0) {
            sourceListState.animateScrollToItem(activeLineIdx)
        }
    }
    var copiedRecently by remember { mutableStateOf(false) }
    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(1500L)
            copiedRecently = false
        }
    }
    val mdBlocks = remember(doc.text, doc.isMarkdown) {
        if (doc.isMarkdown) parseMarkdownBlocks(lines) else emptyList()
    }
    val renderedHtmlParagraphs = remember(doc.text, doc.isHtml, p.surfaceAlt) {
        if (doc.isHtml) {
            val cleaned = doc.text.replace(HTML_STRIP_REGEX, "")
            val spanned = Html.fromHtml(cleaned, Html.FROM_HTML_MODE_COMPACT)
            spannedToParagraphs(spanned, p.surfaceAlt)
        } else {
            emptyList()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surfaceAlt)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${doc.languageLabel} · ${strings.lineCountText(doc.lineCount)}${if (doc.truncated) " (${strings.previewTag})" else ""}",
                style = MaterialTheme.typography.labelMedium,
                color = p.mute
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (supportsFormatted) {
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            showRendered = !showRendered
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, p.border),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(VseIcons.Code, null, modifier = Modifier.size(16.dp), tint = p.ink)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (showRendered) strings.sourceView else strings.renderedView,
                            style = MaterialTheme.typography.labelMedium,
                            color = p.ink
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(doc.text))
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        copiedRecently = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (copiedRecently) p.accentInk else p.border),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = if (copiedRecently) VseIcons.Check else VseIcons.ContentCopy,
                        contentDescription = strings.copiedMsg,
                        modifier = Modifier.size(16.dp),
                        tint = if (copiedRecently) p.accentInk else p.ink
                    )
                    if (copiedRecently) {
                        Spacer(Modifier.width(4.dp))
                        Text(strings.copiedMsg, style = MaterialTheme.typography.labelMedium, color = p.accentInk)
                    }
                }
            }
        }

        SelectionContainer {
            AnimatedContent(
                targetState = showRendered,
                transitionSpec = {
                    fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(140, easing = FastOutSlowInEasing))
                },
                label = "text_code_mode"
            ) { renderedMode ->
                if (renderedMode && doc.isHtml) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(p.panel),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(renderedHtmlParagraphs) { para ->
                            Text(para, style = MaterialTheme.typography.bodyLarge, color = p.ink)
                        }
                    }
                } else if (renderedMode && doc.isMarkdown) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(p.panel),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(mdBlocks) { block ->
                            when (block) {
                                is MdBlock.Heading -> when (block.level) {
                                    1 -> Text(
                                        text = formatInlineMarkdown(block.text, p.surfaceAlt),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = p.ink
                                    )
                                    2 -> Text(
                                        text = formatInlineMarkdown(block.text, p.surfaceAlt),
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = p.ink,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                    else -> Text(
                                        text = formatInlineMarkdown(block.text, p.surfaceAlt),
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp,
                                        color = p.ink,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                is MdBlock.Bullet -> Row(modifier = Modifier.fillMaxWidth()) {
                                    Text("•  ", color = p.accentInk, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = formatInlineMarkdown(block.text, p.surfaceAlt),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = p.ink,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                is MdBlock.Ordered -> Row(modifier = Modifier.fillMaxWidth()) {
                                    Text("${block.num}  ", color = p.accentInk, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = formatInlineMarkdown(block.text, p.surfaceAlt),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = p.ink,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                is MdBlock.Quote -> Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(p.surfaceAlt)
                                        .border(1.dp, p.border, RoundedCornerShape(6.dp))
                                        .drawBehind {
                                            drawRect(
                                                color = p.accentInk,
                                                size = Size(3.dp.toPx(), size.height)
                                            )
                                        }
                                        .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
                                ) {
                                    Text(
                                        text = formatInlineMarkdown(block.text, p.panel),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontStyle = FontStyle.Italic,
                                        color = p.mute
                                    )
                                }
                                is MdBlock.CodeBlock -> Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(p.surfaceAlt)
                                        .border(1.dp, p.border, RoundedCornerShape(6.dp))
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = block.code,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = p.ink
                                    )
                                }
                                is MdBlock.Gap -> Spacer(Modifier.height(4.dp))
                                is MdBlock.Paragraph -> Text(
                                    text = formatInlineMarkdown(block.text, p.surfaceAlt),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = p.ink
                                )
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(p.panel)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        LazyColumn(
                            state = sourceListState,
                            modifier = Modifier
                                .widthIn(min = maxWidth)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            itemsIndexed(lines) { idx, line ->
                                val isActiveLine = idx == activeLineIdx
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isActiveLine) p.accent.copy(alpha = 0.08f) else Color.Transparent)
                                        .padding(vertical = 2.dp)
                                ) {
                                    Text(
                                        text = String.format(Locale.ROOT, "%4d  ", idx + 1),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = p.mute
                                    )
                                    Text(
                                        text = applySearchHighlight(AnnotatedString(line), qTrim, isActiveLine),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        color = p.ink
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

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Bullet(val text: String) : MdBlock
    data class Ordered(val num: String, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class CodeBlock(val code: String) : MdBlock
    data object Gap : MdBlock
    data class Paragraph(val text: String) : MdBlock
}

private fun parseMarkdownBlocks(lines: List<String>): List<MdBlock> {
    val out = mutableListOf<MdBlock>()
    var i = 0
    while (i < lines.size) {
        val raw = lines[i]
        val trimmed = raw.trimStart()
        when {
            trimmed.startsWith("```") -> {
                i++
                val buf = StringBuilder()
                while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                    if (buf.isNotEmpty()) buf.append('\n')
                    buf.append(lines[i])
                    i++
                }
                if (i < lines.size) i++
                out += MdBlock.CodeBlock(buf.toString())
            }
            raw.startsWith("### ") -> {
                out += MdBlock.Heading(3, raw.removePrefix("### "))
                i++
            }
            raw.startsWith("## ") -> {
                out += MdBlock.Heading(2, raw.removePrefix("## "))
                i++
            }
            raw.startsWith("# ") -> {
                out += MdBlock.Heading(1, raw.removePrefix("# "))
                i++
            }
            raw.startsWith("- ") || raw.startsWith("* ") -> {
                out += MdBlock.Bullet(raw.drop(2))
                i++
            }
            Regex("^\\d+\\.\\s+.*").matches(raw) -> {
                val dot = raw.indexOf('.')
                val num = raw.substring(0, dot + 1)
                val body = raw.substring(dot + 1).trimStart()
                out += MdBlock.Ordered(num, body)
                i++
            }
            raw.startsWith("> ") -> {
                out += MdBlock.Quote(raw.drop(2))
                i++
            }
            raw.isBlank() -> {
                if (out.lastOrNull() != MdBlock.Gap) out += MdBlock.Gap
                i++
            }
            else -> {
                out += MdBlock.Paragraph(raw)
                i++
            }
        }
    }
    return out
}

private fun spannedToParagraphs(spanned: Spanned, codeBg: Color): List<AnnotatedString> {
    val raw = spanned.toString()
    val out = mutableListOf<AnnotatedString>()
    var idx = 0
    while (idx < raw.length) {
        var nextNl = raw.indexOf('\n', idx)
        if (nextNl < 0) nextNl = raw.length
        val sliceRaw = raw.substring(idx, nextNl)
        val trimmedStart = sliceRaw.indexOfFirst { !it.isWhitespace() }
        if (trimmedStart >= 0) {
            val trimmedEnd = sliceRaw.indexOfLast { !it.isWhitespace() } + 1
            val s = idx + trimmedStart
            val e = idx + trimmedEnd
            out += buildAnnotatedString {
                append(raw.substring(s, e))
                spanned.getSpans(s, e, StyleSpan::class.java).forEach { span ->
                    val spanS = (spanned.getSpanStart(span) - s).coerceIn(0, e - s)
                    val spanE = (spanned.getSpanEnd(span) - s).coerceIn(spanS, e - s)
                    if (spanE > spanS) {
                        val st = when (span.style) {
                            Typeface.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
                            Typeface.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                            Typeface.BOLD_ITALIC -> SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
                            else -> null
                        }
                        if (st != null) addStyle(st, spanS, spanE)
                    }
                }
                spanned.getSpans(s, e, UnderlineSpan::class.java).forEach { span ->
                    val spanS = (spanned.getSpanStart(span) - s).coerceIn(0, e - s)
                    val spanE = (spanned.getSpanEnd(span) - s).coerceIn(spanS, e - s)
                    if (spanE > spanS) addStyle(SpanStyle(textDecoration = TextDecoration.Underline), spanS, spanE)
                }
                spanned.getSpans(s, e, RelativeSizeSpan::class.java).forEach { span ->
                    val spanS = (spanned.getSpanStart(span) - s).coerceIn(0, e - s)
                    val spanE = (spanned.getSpanEnd(span) - s).coerceIn(spanS, e - s)
                    if (spanE > spanS) {
                        val sz = (15f * span.sizeChange).coerceIn(12f, 24f).sp
                        addStyle(SpanStyle(fontSize = sz), spanS, spanE)
                    }
                }
                spanned.getSpans(s, e, TypefaceSpan::class.java).forEach { span ->
                    if (span.family == "monospace") {
                        val spanS = (spanned.getSpanStart(span) - s).coerceIn(0, e - s)
                        val spanE = (spanned.getSpanEnd(span) - s).coerceIn(spanS, e - s)
                        if (spanE > spanS) addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg), spanS, spanE)
                    }
                }
            }
        }
        idx = nextNl + 1
    }
    return out
}

private fun formatInlineMarkdown(text: String, codeBg: Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            if (text.startsWith("**", i)) {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                    continue
                }
            }
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                    continue
                }
            }
            append(text[i])
            i++
        }
    }
}

@Composable
private fun ArchiveReaderView(
    doc: ParsedDocument.ArchiveDoc,
    strings: AppStrings,
    onOpenEntry: (String) -> Unit
) {
    val p = LocalVsePalette.current
    val view = LocalView.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        doc.warning?.let { w ->
            item { NoticeBanner(text = strings.localizeSystemMsg(w)) }
        }
        item {
            Surface(
                color = p.panel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(strings.archiveEntries.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelMedium, color = p.mute)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${doc.entries.size} ${strings.entriesUnit} · ${UniversalFileLoader.formatBytes(doc.totalUncompressedBytes)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = p.ink
                    )
                }
            }
        }
        if (doc.entries.isEmpty()) {
            item {
                Box(modifier = Modifier.fillParentMaxHeight(0.6f)) {
                    ArchivalEmptyStateCard(icon = VseIcons.FolderOpen, message = strings.folderEmpty)
                }
            }
        } else {
            items(doc.entries) { entry ->
                val entryCategory = if (!entry.isDirectory) {
                    FileTypeClassifier.classify(entry.path, ByteArray(0)).category
                } else null
                val entryTint = if (entryCategory != null) {
                    formatBadgeColor(entryCategory, p.isDark)
                } else {
                    p.mute
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !entry.isDirectory) {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onOpenEntry(entry.path)
                        },
                    color = p.panel,
                    border = BorderStroke(1.dp, p.border),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (entry.isDirectory) VseIcons.FolderOpen else VseIcons.FileDoc,
                            contentDescription = null,
                            tint = entryTint,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = entry.path,
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.ink,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!entry.isDirectory) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = UniversalFileLoader.formatBytes(entry.uncompressedSize),
                                style = MaterialTheme.typography.labelMedium,
                                color = p.mute
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = VseIcons.ChevronRight,
                                contentDescription = null,
                                tint = p.mute,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BinaryHexReaderView(doc: ParsedDocument.BinaryFallbackDoc, strings: AppStrings) {
    val p = LocalVsePalette.current
    val hexScroll = rememberScrollState()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = p.panel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(strings.formatSignatureTitle.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelMedium, color = p.mute)
                    Spacer(Modifier.height(4.dp))
                    Text(doc.magicDescription, style = MaterialTheme.typography.titleMedium, color = p.ink)
                }
            }
        }

        if (doc.readableStrings.isNotEmpty()) {
            item {
                Text(strings.binaryStrings.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelMedium, color = p.mute)
            }
            item {
                Surface(
                    color = p.panel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        doc.readableStrings.take(30).forEach { s ->
                            Text(
                                text = s,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                color = p.ink
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                "${strings.hexInspector.uppercase(Locale.ROOT)} (${doc.totalPreviewedBytes} B)",
                style = MaterialTheme.typography.labelMedium,
                color = p.mute
            )
        }

        item {
            Surface(
                color = p.panel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(hexScroll)
                ) {
                    val minCardWidth = maxWidth
                    Column(
                        modifier = Modifier
                            .width(IntrinsicSize.Max)
                            .widthIn(min = minCardWidth)
                            .padding(vertical = 6.dp)
                    ) {
                        doc.hexRows.forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (idx % 2 == 1) p.surfaceAlt.copy(alpha = 0.45f) else Color.Transparent)
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = String.format(Locale.ROOT, "%04X  ", row.offset),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    softWrap = false,
                                    color = p.accentInk
                                )
                                Text(
                                    text = row.hexBytes.padEnd(23, ' '),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    softWrap = false,
                                    color = p.ink
                                )
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(14.dp)
                                        .background(p.border)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = row.asciiText,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    softWrap = false,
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

@Composable
private fun LockedDocView(
    doc: ParsedDocument.LockedDoc,
    strings: AppStrings,
    isId: Boolean = false,
    onUnlock: (String) -> Unit = {},
    onOpenAnotherFile: () -> Unit
) {
    val p = LocalVsePalette.current
    var password by remember { mutableStateOf("") }
    Box(modifier = Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Surface(
            color = p.panel,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, p.border)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(VseIcons.Lock, null, tint = p.accentInk, modifier = Modifier.size(38.dp))
                Text(strings.lockedTitle, style = MaterialTheme.typography.titleLarge, color = p.ink)
                Text(strings.localizeSystemMsg(doc.reason), style = MaterialTheme.typography.bodyMedium, color = p.mute, textAlign = TextAlign.Center)
                if (doc.meta.format == DetectedFormat.PDF) {
                    BasicTextField(
                        value = password,
                        onValueChange = { password = it },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                        cursorBrush = SolidColor(p.accent),
                        decorationBox = { inner ->
                            if (password.isEmpty()) Text(if (isId) "Masukkan password PDF…" else "Enter PDF password…", color = p.mute, fontSize = 13.sp)
                            inner()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(p.surfaceAlt, RoundedCornerShape(8.dp))
                            .border(1.dp, p.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                    Button(
                        onClick = { onUnlock(password) },
                        enabled = password.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
                    ) {
                        Text(if (isId) "Buka Kunci PDF" else "Unlock PDF")
                    }
                }
                OutlinedButton(
                    onClick = onOpenAnotherFile,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) {
                    Text(strings.tryAnotherFile, color = p.ink)
                }
            }
        }
    }
}

@Composable
private fun ErrorDocView(
    doc: ParsedDocument.ErrorDoc,
    strings: AppStrings,
    onInspectHex: () -> Unit,
    onOpenAnotherFile: () -> Unit
) {
    val p = LocalVsePalette.current
    val resolvedTitle = when {
        doc.message.contains("permission", ignoreCase = true) ||
            doc.message.contains("Unable to read", ignoreCase = true) ||
            doc.message.contains("EACCES", ignoreCase = true) -> strings.errorAccessTitle
        doc.meta.sizeBytes == 0L || doc.message.contains("empty", ignoreCase = true) -> strings.errorEmptyTitle
        else -> strings.errorTitle
    }
    Box(modifier = Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Surface(
            color = p.panel,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, p.border)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(VseIcons.Warning, null, tint = p.accentInk, modifier = Modifier.size(38.dp))
                Spacer(Modifier.height(10.dp))
                Text(resolvedTitle, style = MaterialTheme.typography.titleLarge, color = p.ink)
                Spacer(Modifier.height(6.dp))
                Text(strings.localizeSystemMsg(doc.message), style = MaterialTheme.typography.bodyMedium, color = p.mute, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                if (doc.fallbackHex != null) {
                    Button(
                        onClick = onInspectHex,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
                    ) {
                        Text(strings.openHexInspector)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedButton(
                    onClick = onOpenAnotherFile,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    border = BorderStroke(1.dp, p.border)
                ) {
                    Text(strings.tryAnotherFile, color = p.ink)
                }
            }
        }
    }
}

@Composable
private fun ArchivalEmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String
) {
    val p = LocalVsePalette.current
    Box(modifier = Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Surface(
            color = p.panel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, p.border)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, null, tint = p.mute, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(10.dp))
                Text(message, style = MaterialTheme.typography.bodyLarge, color = p.mute, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun NoticeBanner(text: String) {
    val p = LocalVsePalette.current
    Surface(
        color = p.accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, p.accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = p.ink,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun DocumentSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    matchCount: Int,
    matchCursor: Int,
    statusOverride: String?,
    strings: AppStrings,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val p = LocalVsePalette.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current

    Surface(color = p.surfaceAlt, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                color = p.panel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(VseIcons.Search, null, tint = p.mute, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = strings.findInDocHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.mute,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onNext()
                                }
                            ),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                            cursorBrush = SolidColor(p.accentInk),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        val badge = statusOverride ?: if (matchCount > 0) "${(matchCursor % matchCount) + 1}/$matchCount" else strings.noDocMatches
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (matchCount > 0) p.accentInk else p.mute,
                            maxLines = 1,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
            }
            if (matchCount > 0) {
                IconButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onPrev()
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(VseIcons.ArrowUp, strings.previousPageDesc, tint = p.accentInk, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onNext()
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(VseIcons.ArrowDown, strings.nextPageDesc, tint = p.accentInk, modifier = Modifier.size(20.dp))
                }
            }
            IconButton(
                onClick = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    onClose()
                },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(VseIcons.Close, strings.clearFilter, tint = p.mute, modifier = Modifier.size(20.dp))
            }
        }
    }
}

private fun applySearchHighlight(
    base: AnnotatedString,
    query: String,
    highlightActive: Boolean = false
): AnnotatedString {
    val q = query.trim()
    if (q.isEmpty() || base.isEmpty()) return base
    val lowerText = base.text.lowercase(Locale.ROOT)
    val lowerQ = q.lowercase(Locale.ROOT)
    var pos = lowerText.indexOf(lowerQ)
    if (pos < 0) return base
    val bg = if (highlightActive) Color(0xFFEA580C) else Color(0xFFFDE68A)
    val fg = if (highlightActive) Color.White else Color(0xFF141518)
    return buildAnnotatedString {
        append(base)
        while (pos >= 0) {
            val end = (pos + lowerQ.length).coerceAtMost(base.length)
            addStyle(SpanStyle(background = bg, color = fg, fontWeight = FontWeight.SemiBold), pos, end)
            pos = lowerText.indexOf(lowerQ, end)
        }
    }
}

private fun buildStyledText(runs: List<TextRun>, forceBold: Boolean = false): AnnotatedString {
    return buildAnnotatedString {
        runs.forEach { run ->
            withStyle(
                SpanStyle(
                    fontWeight = if (forceBold || run.bold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (run.italic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = if (run.underline) TextDecoration.Underline else TextDecoration.None
                )
            ) {
                append(run.text)
            }
        }
    }
}

private fun parseHexColor(hex: String?): Color? {
    val clean = hex?.trim()?.removePrefix("#") ?: return null
    if (clean.length != 6) return null
    return runCatching { Color(android.graphics.Color.parseColor("#$clean")) }.getOrNull()
}
