package com.vse.files

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.vse.files.data.ScannerEngine
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vse.files.data.AppThemeMode
import com.vse.files.ui.screens.ConvertMergeScreen
import com.vse.files.ui.screens.CropEnhanceScreen
import com.vse.files.ui.screens.HomeHubScreen
import com.vse.files.ui.screens.ScannerScreen
import com.vse.files.ui.screens.SettingsScreen
import com.vse.files.ui.screens.UniversalReaderScreen
import com.vse.files.ui.strings.StringsProvider
import com.vse.files.ui.theme.VseTheme

class MainActivity : ComponentActivity() {

    private val viewModel: VseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val strings = remember(state.language) { StringsProvider.get(state.language) }
            val snackbarHostState = remember { SnackbarHostState() }

            val filePickerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    viewModel.openExternalUri(uri)
                }
            }

            val folderPickerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree()
            ) { treeUri ->
                if (treeUri != null) {
                    viewModel.onFolderTreeSelected(treeUri)
                }
            }

            val saveCopyLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("*/*")
            ) { destUri ->
                val srcUri = state.currentDoc?.meta?.sourceUri
                if (destUri != null && !srcUri.isNullOrBlank()) {
                    viewModel.saveCopyToUri(srcUri, destUri, strings.savedCopyMsg)
                }
            }

            val readStoragePermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) {
                viewModel.refreshDeviceDocuments()
            }

            val mlKitScannerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartIntentSenderForResult()
            ) { activityResult ->
                if (activityResult.resultCode == Activity.RESULT_OK) {
                    val result = GmsDocumentScanningResult.fromActivityResultIntent(activityResult.data)
                    val pdf = result?.pdf
                    if (pdf != null) {
                        val firstThumb = result.pages?.firstOrNull()?.imageUri
                        viewModel.importMlKitScanPdf(
                            pdfUri = pdf.uri,
                            pageCount = pdf.pageCount,
                            firstPageImageUri = firstThumb,
                            successMsg = strings.scannerAiSavedMsg
                        )
                    } else {
                        val firstPage = result?.pages?.firstOrNull()?.imageUri
                        if (firstPage != null) {
                            viewModel.openImageForScanEdit(firstPage.toString())
                        }
                    }
                }
            }

            val launchSmartScanner: () -> Unit = {
                if (state.userSettings.scannerEngine == ScannerEngine.ML_KIT_AI) {
                    val options = GmsDocumentScannerOptions.Builder()
                        .setGalleryImportAllowed(true)
                        .setPageLimit(50)
                        .setResultFormats(
                            GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                            GmsDocumentScannerOptions.RESULT_FORMAT_JPEG
                        )
                        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                        .build()
                    val scanner = GmsDocumentScanning.getClient(options)
                    scanner.getStartScanIntent(this@MainActivity)
                        .addOnSuccessListener { intentSender ->
                            mlKitScannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                        }
                        .addOnFailureListener {
                            // Automatic graceful fallback when Play Services / RAM requirements are unavailable
                            viewModel.showToast(strings.scannerAiFailedMsg)
                            viewModel.startNewScan()
                        }
                } else {
                    viewModel.startNewScan()
                }
            }

            val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
            androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
                val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
                    if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshDeviceDocuments()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            LaunchedEffect(state.toastMessage) {
                val msg = state.toastMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearToast()
                }
            }

            BackHandler(enabled = state.destination !is AppDestination.Home || state.showingFolderView) {
                when {
                    state.destination is AppDestination.Settings -> viewModel.navigateHome()
                    state.destination is AppDestination.Tools -> viewModel.navigateHome()
                    state.destination is AppDestination.Reader -> viewModel.navigateBackInReader()
                    state.destination == AppDestination.CropEnhance -> {
                        if (state.scanSession.pages.isEmpty()) viewModel.navigateHome()
                        else viewModel.resumeScannerForMorePages()
                    }
                    state.destination == AppDestination.Scanner -> viewModel.navigateHome()
                    state.showingFolderView -> viewModel.navigateUpFolder()
                }
            }

            val view = LocalView.current
            val isDarkChrome = state.themeMode == AppThemeMode.DARK ||
                state.destination == AppDestination.Scanner ||
                state.destination == AppDestination.CropEnhance
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    val ctrl = WindowCompat.getInsetsController(window, view)
                    ctrl.isAppearanceLightStatusBars = !isDarkChrome
                    ctrl.isAppearanceLightNavigationBars = !isDarkChrome
                }
            }

            VseTheme(darkTheme = state.themeMode == AppThemeMode.DARK) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = state.destination,
                        transitionSpec = {
                            (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                scaleIn(initialScale = 0.985f, animationSpec = tween(220, easing = FastOutSlowInEasing))) togetherWith
                                fadeOut(tween(150, easing = FastOutSlowInEasing))
                        },
                        label = "app_destination_transition"
                    ) { dest ->
                    when (dest) {
                        AppDestination.Home -> {
                            HomeHubScreen(
                                state = state,
                                strings = strings,
                                onScanClick = launchSmartScanner,
                                onOpenFileClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                onOpenToolTab = { tab, uri -> viewModel.openTools(tab, uri) },
                                onOpenToolSourceForEdit = { uriStr, fileName, editTab ->
                                    viewModel.openUriForEdit(uriStr, fileName, editTab)
                                },
                                onBrowseFolderClick = {
                                    if (state.folderTreeUri != null && !state.showingFolderView) {
                                        viewModel.toggleFolderView(true)
                                    } else {
                                        folderPickerLauncher.launch(null)
                                    }
                                },
                                onGrantAllDocsAccess = {
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                        com.vse.files.data.DeviceDocumentScanner.openAllFilesAccessSettings(this@MainActivity)
                                    } else {
                                        readStoragePermLauncher.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                                    }
                                },
                                onRefreshDeviceDocs = { viewModel.refreshDeviceDocuments() },
                                onPickAnotherFolder = { folderPickerLauncher.launch(null) },
                                onFolderFileClick = { file ->
                                    if (file.isDirectory) {
                                        viewModel.openFolderSubdirectory(file.documentId, file.name)
                                    } else {
                                        viewModel.openExternalUri(Uri.parse(file.uriString), file.name)
                                    }
                                },
                                onFolderUp = { viewModel.navigateUpFolder() },
                                onSearchChange = { viewModel.setSearchQuery(it) },
                                onFilterSelect = { viewModel.setFilter(it) },
                                onEntryClick = { viewModel.openLibraryEntry(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onRenameEntry = { id, name -> viewModel.renameEntry(id, name) },
                                onShareEntry = { viewModel.shareDocument(it.uriString, it.title) },
                                onShareMultiple = { list ->
                                    viewModel.shareMultipleDocuments(list, strings.selectedCountLabel(list.size))
                                },
                                onDeleteEntry = { viewModel.deleteEntry(it) },
                                onDeleteMultiple = { ids ->
                                    viewModel.deleteMultipleEntries(ids, strings.deletedCountMsg)
                                },
                                onRestoreTrash = { id ->
                                    viewModel.restoreTrashEntry(id, if (state.language == com.vse.files.data.AppLanguage.ID) "Dokumen dipulihkan" else "Document restored")
                                },
                                onDeleteTrashPermanent = { id -> viewModel.permanentlyDeleteTrashEntry(id) },
                                onEmptyTrash = {
                                    viewModel.emptyTrash(if (state.language == com.vse.files.data.AppLanguage.ID) "Sampah dikosongkan" else "Recycle Bin emptied")
                                },
                                onCreateBlankPdf = { title, pages, size, landscape ->
                                    viewModel.createBlankPdfAndOpen(title, pages, size, landscape)
                                },
                                onRunOcrExtractText = { uriStr, name, isPdf ->
                                    viewModel.runOcrExtractText(uriStr, name, isPdf, state.language == com.vse.files.data.AppLanguage.ID)
                                },
                                onRunSearchablePdf = { uriStr, name, isPdf ->
                                    viewModel.runSearchablePdf(uriStr, name, isPdf, state.language == com.vse.files.data.AppLanguage.ID)
                                },
                                onComposeIdCardPdf = { front, back, title ->
                                    viewModel.composeIdCardPdf(front, back, title, state.language == com.vse.files.data.AppLanguage.ID)
                                },
                                onBatchScanClick = { viewModel.startNewScan() },
                                onOpenOcrTxtResult = { uriStr, name ->
                                    viewModel.openExternalUri(Uri.parse(uriStr), name)
                                },
                                onDismissOcrResult = { viewModel.clearOcrResult() },
                                onShowMessage = { msg -> viewModel.showToast(msg) },
                                onToggleLanguage = { viewModel.toggleLanguage() },
                                onToggleTheme = { viewModel.toggleTheme() },
                                onOpenSettings = { viewModel.openSettings() }
                            )
                        }
                        AppDestination.Settings -> {
                            SettingsScreen(
                                state = state,
                                strings = strings,
                                onBack = { viewModel.navigateHome() },
                                onToggleLanguage = { viewModel.toggleLanguage() },
                                onToggleTheme = { viewModel.toggleTheme() },
                                onUpdateSettings = { viewModel.updateUserSettings(it) },
                                onClearCache = { viewModel.clearTempCache(strings.settingsCacheClearedMsg) },
                                onResetDefaults = { viewModel.resetUserSettings(strings.settingsResetDoneMsg) }
                            )
                        }
                        AppDestination.Scanner -> {
                            ScannerScreen(
                                queuedPagesCount = state.scanSession.pages.size,
                                strings = strings,
                                defaultAutoEdge = state.userSettings.autoEdgeDefault,
                                defaultShowGrid = state.userSettings.showGridDefault,
                                autoCaptureOnLock = state.userSettings.autoCaptureOnLock,
                                allocateOutputFile = { viewModel.allocateTempCaptureFile() },
                                onCapturedImage = { uri, editImmediately ->
                                    viewModel.onCapturedOrImportedImage(uri, editImmediately)
                                },
                                onImportImage = { uri ->
                                    viewModel.onCapturedOrImportedImage(uri, editImmediately = true)
                                },
                                onProceedToEdit = { viewModel.openCropEnhance() },
                                onBack = { viewModel.navigateHome() }
                            )
                        }
                        AppDestination.CropEnhance -> {
                            CropEnhanceScreen(
                                state = state,
                                strings = strings,
                                onUpdateQuad = { viewModel.updateQuad(it) },
                                onAutoEdge = { viewModel.runAutoEdgeDetect() },
                                onRotate90 = { viewModel.rotateActivePage() },
                                onSelectFilter = { viewModel.applyFilter(it) },
                                onAdjustTone = { b, c -> viewModel.adjustTone(b, c) },
                                onSelectPage = { viewModel.selectScanPage(it) },
                                onMovePage = { viewModel.moveActivePage(it) },
                                onDeletePage = { viewModel.deleteActivePage() },
                                onAddPage = { viewModel.resumeScannerForMorePages() },
                                onSavePdf = { title -> viewModel.exportScanToPdf(title) },
                                onDiscard = { viewModel.discardScanSession() }
                            )
                        }
                        is AppDestination.Reader -> {
                            UniversalReaderScreen(
                                state = state,
                                strings = strings,
                                onBack = { viewModel.navigateBackInReader() },
                                onShare = { uri, title -> viewModel.shareDocument(uri, title) },
                                onRenameCurrentDoc = { uri, newTitle ->
                                    val match = state.library.firstOrNull { it.uriString == uri }
                                    if (match != null) {
                                        viewModel.renameEntry(match.id, newTitle)
                                    } else {
                                        viewModel.showToast(
                                            if (state.language == com.vse.files.data.AppLanguage.ID)
                                                "File ini belum tersimpan di brankas sehingga tidak bisa diganti nama."
                                            else
                                                "This file is not in your vault yet and cannot be renamed here."
                                        )
                                    }
                                },
                                onSaveCopy = { fileName -> saveCopyLauncher.launch(fileName) },
                                onOpenArchiveEntry = { archiveUri, path -> viewModel.openArchiveEntry(archiveUri, path) },
                                onInspectHexFallback = { viewModel.switchCurrentDocToHexFallback() },
                                onOpenAnotherFile = { filePickerLauncher.launch(arrayOf("*/*")) },
                                onOpenToolsForDoc = { uri -> viewModel.openTools(ToolTab.CONVERT, uri) },
                                onEditImageInStudio = { uri -> viewModel.openImageForScanEdit(uri) },
                                onSaveTextDoc = { uri, name, fmt, txt ->
                                    viewModel.saveEditedTextDoc(uri, name, fmt, txt, strings.savedChangesMsg)
                                },
                                onSaveWordDoc = { uri, name, fmt, blocks ->
                                    viewModel.saveEditedWordDoc(uri, name, fmt, blocks, strings.savedChangesMsg)
                                },
                                onSaveWordDocWithMeta = { uri, name, fmt, blocks, extraMeta ->
                                    viewModel.saveEditedWordDoc(uri, name, fmt, blocks, strings.savedChangesMsg, extraMeta)
                                },
                                onExportMailMerge = { name, blocks, extraMeta, dataUri, dataName, asZip ->
                                    viewModel.exportMailMerge(name, blocks, extraMeta, dataUri, dataName, asZip, strings.savedChangesMsg)
                                },
                                onSaveSpreadsheetDoc = { uri, name, fmt, sheets ->
                                    viewModel.saveEditedSpreadsheetDoc(uri, name, fmt, sheets, strings.savedChangesMsg)
                                },
                                onSavePresentationDoc = { uri, name, slides, ratio ->
                                    viewModel.saveEditedPresentationDoc(uri, name, slides, ratio, strings.savedChangesMsg)
                                },
                                onSavePdfDoc = { uri, name, ops, addPageNumbers ->
                                    viewModel.saveEditedPdfDoc(uri, name, ops, strings.savedChangesMsg, addPageNumbers)
                                },
                                onApplyPdfRedactions = { uri, name, boxes ->
                                    viewModel.applyPdfTransform(uri, name, strings.savedChangesMsg, "redacted") { src, out ->
                                        com.vse.files.converter.PdfAdvancedEngine.redactPdf(src, out, boxes)
                                    }
                                },
                                onApplyPdfOverlays = { uri, name, overlays ->
                                    viewModel.applyPdfTransform(uri, name, strings.savedChangesMsg, "edited") { src, out ->
                                        com.vse.files.converter.PdfAdvancedEngine.applyTextOverlays(src, out, overlays)
                                    }
                                },
                                onApplyPdfInk = { uri, name, strokes ->
                                    viewModel.applyPdfTransform(uri, name, strings.savedChangesMsg, "marked") { src, out ->
                                        com.vse.files.converter.PdfAdvancedEngine.applyInkAnnotations(src, out, strokes)
                                    }
                                },
                                onApplyPdfShapes = { uri, name, shapes ->
                                    viewModel.applyPdfTransform(uri, name, strings.savedChangesMsg, "shapes") { src, out ->
                                        com.vse.files.converter.PdfAdvancedEngine.applyShapes(src, out, shapes)
                                    }
                                },
                                onApplyPdfImage = { uri, name, pageIdx, imgBytes ->
                                    viewModel.applyPdfTransform(uri, name, strings.savedChangesMsg, "img") { src, out ->
                                        com.vse.files.converter.PdfAdvancedEngine.applyImageOverlay(src, out, pageIdx, imgBytes)
                                    }
                                },
                                onCropPdf = { uri, name, l, t, r, b, singlePage ->
                                    viewModel.applyPdfTransform(uri, name, strings.savedChangesMsg, "cropped") { src, out ->
                                        com.vse.files.converter.PdfAdvancedEngine.cropPdfMargins(src, out, l, t, r, b, singlePage)
                                    }
                                },
                                onSavePdfForms = { uri, name, values ->
                                    viewModel.applyPdfTransform(uri, name, strings.savedChangesMsg, "filled") { src, out ->
                                        com.vse.files.converter.PdfAdvancedEngine.fillAcroForm(src, out, values)
                                    }
                                },
                                onSavePdfComments = { uri, name, comments ->
                                    viewModel.applyPdfTransform(uri, name, strings.savedChangesMsg, "notes") { src, out ->
                                        com.vse.files.converter.PdfAdvancedEngine.saveComments(src, out, comments)
                                    }
                                },
                                onEncryptPdf = { uri, name, opts ->
                                    viewModel.applyPdfTransform(uri, name, strings.savedChangesMsg, "locked") { src, out ->
                                        com.vse.files.converter.PdfAdvancedEngine.encryptPdf(src, out, opts)
                                    }
                                },
                                onDecryptPdf = { uri, name, password ->
                                    viewModel.applyPdfTransform(uri, name, strings.savedChangesMsg, "unlocked") { src, out ->
                                        com.vse.files.converter.PdfAdvancedEngine.decryptPdf(src, out, password)
                                    }
                                },
                                onUnlockLockedPdf = { uri, localPath, name, password ->
                                    viewModel.unlockLockedPdf(uri, localPath, name, password, if (state.language == com.vse.files.data.AppLanguage.ID) "PDF berhasil dibuka" else "PDF unlocked")
                                }
                            )
                        }
                        is AppDestination.Tools -> {
                            ConvertMergeScreen(
                                state = state,
                                initialTab = dest.initialTab,
                                preselectedUri = dest.preselectedUri,
                                strings = strings,
                                onBack = { viewModel.navigateHome() },
                                onConvert = { srcUri, title, target ->
                                    viewModel.convertDocumentTo(srcUri, title, target, strings.toolDoneMsg)
                                },
                                onMergePdfs = { uris, outputTitle ->
                                    viewModel.mergePdfEntries(uris, outputTitle, strings.toolDoneMsg)
                                },
                                onSplitPdf = { srcUri, title, spec ->
                                    viewModel.splitOrCompressPdf(srcUri, title, spec, null, strings.toolDoneMsg)
                                },
                                onCompressPdf = { srcUri, title, quality ->
                                    viewModel.splitOrCompressPdf(srcUri, title, null, quality, strings.toolDoneMsg)
                                }
                            )
                        }
                    }
                    }

                    val snackBottomPad = when (state.destination) {
                        AppDestination.Home -> 92.dp
                        AppDestination.Scanner, AppDestination.CropEnhance -> 100.dp
                        is AppDestination.Reader -> 108.dp
                        is AppDestination.Tools -> 20.dp
                        AppDestination.Settings -> 20.dp
                    }
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(androidx.compose.ui.Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = snackBottomPad)
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_VIEW) {
            val uri: Uri? = intent.data
            if (uri != null) {
                viewModel.openExternalUri(uri, mimeOverride = intent.type)
                setIntent(Intent(Intent.ACTION_MAIN))
            }
        }
    }
}
