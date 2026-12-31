package com.vse.files

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vse.files.converter.PdfAndConvertEngine
import com.vse.files.converter.PdfPageOp
import com.vse.files.data.AppLanguage
import com.vse.files.data.AppThemeMode
import com.vse.files.data.LibraryEntry
import com.vse.files.data.UserSettings
import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.DocumentQuad
import com.vse.files.domain.FileFormatCategory
import com.vse.files.domain.FileTypeClassifier
import com.vse.files.domain.FilterPreset
import com.vse.files.domain.ScanEvent
import com.vse.files.domain.ScanSessionReducer
import com.vse.files.domain.ScanSessionState
import com.vse.files.domain.ScanStatus
import com.vse.files.parser.DocumentSerializer
import com.vse.files.parser.ParsedDocument
import com.vse.files.parser.PresentationSlide
import com.vse.files.parser.SheetData
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.parser.WordBlock
import com.vse.files.scanner.ScanImageProcessor
import com.vse.files.ui.strings.StringsProvider
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LibraryFilter {
    ALL,
    SCANS,
    STARRED,
    PDF,
    WORD,
    EXCEL,
    PPT,
    OTHER
}

data class DeviceFolderFile(
    val documentId: String,
    val uriString: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val format: DetectedFormat
)

enum class ToolTab {
    CONVERT,
    MERGE_PDF,
    SPLIT_COMPRESS
}

sealed interface AppDestination {
    data object Home : AppDestination
    data object Scanner : AppDestination
    data object CropEnhance : AppDestination
    data object Settings : AppDestination
    data class Reader(
        val title: String,
        val uriString: String,
        val startInEditMode: Boolean = false,
        val initialEditTab: Int = 0
    ) : AppDestination
    data class Tools(
        val initialTab: ToolTab = ToolTab.CONVERT,
        val preselectedUri: String? = null
    ) : AppDestination
}

data class MainUiState(
    val destination: AppDestination = AppDestination.Home,
    val language: AppLanguage = AppLanguage.EN,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val userSettings: UserSettings = UserSettings(),
    val library: List<LibraryEntry> = emptyList(),
    val deviceDocs: List<LibraryEntry> = emptyList(),
    val hasAllDocsPermission: Boolean = false,
    val isScanningDeviceDocs: Boolean = false,
    val trashEntries: List<com.vse.files.data.TrashEntry> = emptyList(),
    val isLibraryLoaded: Boolean = false,
    val searchQuery: String = "",
    val activeFilter: LibraryFilter = LibraryFilter.ALL,
    val folderTreeUri: String? = null,
    val folderPathStack: List<Pair<String, String>> = emptyList(),
    val folderFiles: List<DeviceFolderFile> = emptyList(),
    val showingFolderView: Boolean = false,
    val scanSession: ScanSessionState = ScanSessionState(),
    val activeSourceBitmap: Bitmap? = null,
    val activePreviewBitmap: Bitmap? = null,
    val isProcessingPreview: Boolean = false,
    val isExportingPdf: Boolean = false,
    val isRunningTool: Boolean = false,
    val ocrProgressLabel: String? = null,
    val ocrResultTitle: String? = null,
    val ocrResultText: String? = null,
    val ocrResultUri: String? = null,
    val lastCompressSummary: Pair<String, String>? = null,
    val currentDoc: ParsedDocument? = null,
    val nestedDocStack: List<ParsedDocument> = emptyList(),
    val isLoadingDoc: Boolean = false,
    val toastMessage: String? = null
) {
    val allDocuments: List<LibraryEntry>
        get() {
            if (deviceDocs.isEmpty()) return library
            val vKeys = library.map { com.vse.files.domain.MergedDocKey(it.id, it.title, it.uriString, it.sizeBytes, it.updatedAtMs) }
            val dKeys = deviceDocs.map { com.vse.files.domain.MergedDocKey(it.id, it.title, it.uriString, it.sizeBytes, it.updatedAtMs) }
            val keepIds = com.vse.files.domain.DeviceDocFilterRules.mergeAndDedupeIds(vKeys, dKeys)
            val byId = HashMap<String, LibraryEntry>(library.size + deviceDocs.size)
            deviceDocs.forEach { byId[it.id] = it }
            library.forEach { byId[it.id] = it }
            return keepIds.mapNotNull { byId[it] }
        }

    val filteredLibrary: List<LibraryEntry>
        get() {
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            return library.filter { entry ->
                val matchesSearch = q.isEmpty() ||
                    entry.title.lowercase(Locale.ROOT).contains(q) ||
                    entry.format.label.lowercase(Locale.ROOT).contains(q) ||
                    entry.format.shortStamp.lowercase(Locale.ROOT).contains(q)
                val matchesFilter = when (activeFilter) {
                    LibraryFilter.ALL -> true
                    LibraryFilter.SCANS -> entry.isScanned
                    LibraryFilter.STARRED -> entry.isFavorite
                    LibraryFilter.PDF -> entry.format.category == FileFormatCategory.PDF
                    LibraryFilter.WORD -> entry.format.category == FileFormatCategory.WORD
                    LibraryFilter.EXCEL -> entry.format.category == FileFormatCategory.EXCEL
                    LibraryFilter.PPT -> entry.format.category == FileFormatCategory.POWERPOINT
                    LibraryFilter.OTHER -> entry.format.category !in setOf(
                        FileFormatCategory.PDF,
                        FileFormatCategory.WORD,
                        FileFormatCategory.EXCEL,
                        FileFormatCategory.POWERPOINT
                    )
                }
                matchesSearch && matchesFilter
            }
        }
}

class VseViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VseApplication
    private val libraryRepo = app.libraryRepository
    private val settingsRepo = app.settingsRepository
    private var previewJob: Job? = null
    private var deviceScanJob: Job? = null

    private val _uiState = MutableStateFlow(
        MainUiState(
            language = settingsRepo.loadLanguage(),
            themeMode = settingsRepo.loadThemeMode(),
            userSettings = settingsRepo.loadUserSettings(),
            folderTreeUri = settingsRepo.loadFolderTreeUri()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val entries = libraryRepo.loadEntries()
            val trash = libraryRepo.loadTrash()
            val recoveryNotice = libraryRepo.consumeCorruptIndexNotice()
            val savedTree = _uiState.value.folderTreeUri
            if (savedTree != null) {
                val treeUri = Uri.parse(savedTree)
                val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                if (rootId != null) {
                    val rootName = rootId.substringAfterLast(':').ifBlank { "Folder" }
                    _uiState.update { it.copy(folderPathStack = listOf(rootId to rootName)) }
                }
            }
            _uiState.update {
                it.copy(
                    library = entries,
                    trashEntries = trash,
                    isLibraryLoaded = true,
                    hasAllDocsPermission = com.vse.files.data.DeviceDocumentScanner.hasAllFilesAccess(app),
                    toastMessage = recoveryNotice ?: it.toastMessage
                )
            }
            refreshDeviceDocuments()
        }
    }

    fun refreshDeviceDocuments() {
        deviceScanJob?.cancel()
        val hasPerm = com.vse.files.data.DeviceDocumentScanner.hasAllFilesAccess(app)
        _uiState.update { it.copy(hasAllDocsPermission = hasPerm, isScanningDeviceDocs = true) }
        deviceScanJob = viewModelScope.launch {
            val found = com.vse.files.data.DeviceDocumentScanner.scanDeviceDocuments(app)
            _uiState.update {
                it.copy(
                    deviceDocs = found,
                    hasAllDocsPermission = com.vse.files.data.DeviceDocumentScanner.hasAllFilesAccess(app),
                    isScanningDeviceDocs = false
                )
            }
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun setSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun setFilter(filter: LibraryFilter) {
        _uiState.update { it.copy(activeFilter = filter, showingFolderView = false) }
    }

    fun toggleFolderView(show: Boolean) {
        val state = _uiState.value
        val treeStr = state.folderTreeUri
        if (show && treeStr != null && state.folderFiles.isEmpty()) {
            val treeUri = Uri.parse(treeStr)
            val targetId = state.folderPathStack.lastOrNull()?.first
                ?: runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            if (targetId != null) {
                if (state.folderPathStack.isEmpty()) {
                    val rootName = targetId.substringAfterLast(':').ifBlank { "Folder" }
                    _uiState.update { it.copy(folderPathStack = listOf(targetId to rootName)) }
                }
                loadFolderChildren(treeUri, targetId)
            }
        }
        _uiState.update { it.copy(showingFolderView = show) }
    }

    fun onFolderTreeSelected(treeUri: Uri) {
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        settingsRepo.saveFolderTreeUri(treeUri.toString())
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return
        val rootName = rootDocId.substringAfterLast(':').ifBlank { "Folder" }
        _uiState.update {
            it.copy(
                folderTreeUri = treeUri.toString(),
                folderPathStack = listOf(rootDocId to rootName),
                showingFolderView = true
            )
        }
        loadFolderChildren(treeUri, rootDocId)
    }

    fun openFolderSubdirectory(docId: String, name: String) {
        val treeStr = _uiState.value.folderTreeUri ?: return
        val treeUri = Uri.parse(treeStr)
        _uiState.update { it.copy(folderPathStack = it.folderPathStack + (docId to name)) }
        loadFolderChildren(treeUri, docId)
    }

    fun navigateUpFolder() {
        val stack = _uiState.value.folderPathStack
        val treeStr = _uiState.value.folderTreeUri ?: return
        if (stack.size <= 1) {
            _uiState.update { it.copy(showingFolderView = false) }
            return
        }
        val nextStack = stack.dropLast(1)
        _uiState.update { it.copy(folderPathStack = nextStack) }
        loadFolderChildren(Uri.parse(treeStr), nextStack.last().first)
    }

    private fun loadFolderChildren(treeUri: Uri, parentDocId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val items = runCatching {
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                )
                buildList {
                    app.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                        val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                        while (cursor.moveToNext()) {
                            val id = cursor.getString(idCol) ?: continue
                            val name = cursor.getString(nameCol) ?: id
                            val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                            val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                            val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                            val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id).toString()
                            val fmt = if (isDir) DetectedFormat.ZIP_ARCHIVE else FileTypeClassifier.classify(name, ByteArray(0), emptySet(), mime)
                            add(DeviceFolderFile(id, childUri, name, isDir, size, fmt))
                        }
                    }
                }.sortedWith(compareByDescending<DeviceFolderFile> { it.isDirectory }.thenBy { it.name.lowercase(Locale.ROOT) })
            }.getOrDefault(emptyList())

            _uiState.update { it.copy(folderFiles = items) }
        }
    }

    fun toggleLanguage() {
        val next = if (_uiState.value.language == AppLanguage.EN) AppLanguage.ID else AppLanguage.EN
        settingsRepo.saveLanguage(next)
        _uiState.update { it.copy(language = next) }
    }

    fun toggleTheme() {
        val next = if (_uiState.value.themeMode == AppThemeMode.LIGHT) AppThemeMode.DARK else AppThemeMode.LIGHT
        settingsRepo.saveThemeMode(next)
        _uiState.update { it.copy(themeMode = next) }
    }

    fun openSettings() {
        _uiState.update { it.copy(destination = AppDestination.Settings) }
    }

    fun updateUserSettings(next: UserSettings) {
        settingsRepo.saveUserSettings(next)
        _uiState.update { it.copy(userSettings = next) }
    }

    fun resetUserSettings(doneMsg: String) {
        val defaults = settingsRepo.resetUserSettings()
        _uiState.update { it.copy(userSettings = defaults, toastMessage = doneMsg) }
    }

    fun clearTempCache(formatter: (String) -> String) {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = settingsRepo.clearTempCache(app)
            val label = if (freed >= 1024L * 1024L) {
                String.format(Locale.ROOT, "%.1f MB", freed / (1024.0 * 1024.0))
            } else {
                "${(freed / 1024L).coerceAtLeast(0L)} KB"
            }
            _uiState.update { it.copy(toastMessage = formatter(label)) }
        }
    }

    fun navigateHome() {
        _uiState.update {
            it.copy(
                destination = AppDestination.Home,
                currentDoc = null,
                nestedDocStack = emptyList()
            )
        }
    }

    fun startNewScan() {
        dispatchScanEvent(ScanEvent.StartSession)
        _uiState.update { it.copy(destination = AppDestination.Scanner) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun importMlKitScanPdf(
        pdfUri: Uri,
        pageCount: Int,
        firstPageImageUri: Uri?,
        successMsg: String
    ) {
        viewModelScope.launch {
            runCatching {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                val prefix = _uiState.value.userSettings.scanFilenamePrefix.ifBlank { "Scan" }
                val safeTitle = "${prefix}_${stamp}.pdf"
                val docId = "scan_ai_${System.currentTimeMillis()}"
                val (pdfFile, thumbFile) = libraryRepo.allocateScanOutputFiles(docId)

                withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(pdfUri)?.use { ins ->
                        pdfFile.outputStream().use { out ->
                            UniversalFileLoader.copyStreamBounded(ins, out, 64L * 1024L * 1024L)
                        }
                    } ?: throw IllegalStateException("Unable to read scanned PDF")

                    // Save compact cover thumbnail from ML Kit's first JPEG page (if available)
                    if (firstPageImageUri != null) {
                        runCatching {
                            val bmp = ScanImageProcessor.decodeBitmapForEdit(app, firstPageImageUri.toString(), maxEdge = 480)
                            if (bmp != null) {
                                thumbFile.outputStream().use { fos ->
                                    bmp.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                                }
                                bmp.recycle()
                            }
                        }
                    }
                    // Fallback: render page 1 of exported PDF if JPEG thumb wasn't returned
                    if (!thumbFile.exists() || thumbFile.length() == 0L) {
                        runCatching {
                            android.os.ParcelFileDescriptor.open(
                                pdfFile,
                                android.os.ParcelFileDescriptor.MODE_READ_ONLY
                            ).use { pfd ->
                                android.graphics.pdf.PdfRenderer(pfd).use { renderer ->
                                    if (renderer.pageCount > 0) {
                                        renderer.openPage(0).use { page ->
                                            val tw = 360
                                            val th = ((tw.toFloat() / page.width.coerceAtLeast(1)) * page.height).toInt().coerceIn(200, 640)
                                            val bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
                                            bmp.eraseColor(android.graphics.Color.WHITE)
                                            page.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                            thumbFile.outputStream().use { fos ->
                                                bmp.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                                            }
                                            bmp.recycle()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val uri = Uri.fromFile(pdfFile).toString()
                val entry = LibraryEntry(
                    id = docId,
                    title = safeTitle,
                    uriString = uri,
                    format = DetectedFormat.PDF,
                    sizeBytes = pdfFile.length(),
                    pageCount = pageCount.coerceAtLeast(1),
                    isScanned = true,
                    thumbnailPath = thumbFile.takeIf { it.exists() && it.length() > 0L }?.absolutePath,
                    updatedAtMs = System.currentTimeMillis()
                )
                val updatedLib = libraryRepo.upsertEntry(entry)
                _uiState.update {
                    it.copy(
                        library = updatedLib,
                        toastMessage = successMsg
                    )
                }
                openUriInReader(uri, safeTitle, persistToVault = false)
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Failed to save AI scan") }
            }
        }
    }

    fun resumeScannerForMorePages() {
        dispatchScanEvent(ScanEvent.AddMorePages)
        _uiState.update { it.copy(destination = AppDestination.Scanner) }
    }

    fun openCropEnhance() {
        val session = _uiState.value.scanSession
        if (session.pages.isEmpty()) return
        val targetIdx = if (session.activePageIndex in session.pages.indices) session.activePageIndex else 0
        dispatchScanEvent(ScanEvent.SelectPage(targetIdx))
        _uiState.update { it.copy(destination = AppDestination.CropEnhance) }
        loadActivePageBitmap()
    }

    fun openTools(tab: ToolTab = ToolTab.CONVERT, preselectedUri: String? = null) {
        _uiState.update {
            it.copy(destination = AppDestination.Tools(initialTab = tab, preselectedUri = preselectedUri))
        }
    }

    fun openImageForScanEdit(uriString: String) {
        dispatchScanEvent(ScanEvent.StartSession)
        onCapturedOrImportedImage(Uri.parse(uriString), editImmediately = true)
    }

    fun saveEditedTextDoc(
        sourceUriString: String,
        fileName: String,
        format: DetectedFormat,
        newText: String,
        successMsg: String
    ) {
        viewModelScope.launch {
            runCatching {
                val ext = FileTypeClassifier.extensionOf(fileName).ifBlank { format.shortStamp.lowercase(Locale.ROOT) }
                val (entry, _) = libraryRepo.saveEditedBytesAndUpsert(
                    sourceUriString = sourceUriString,
                    originalFileName = fileName,
                    targetFormat = format,
                    targetExt = ext
                ) { out ->
                    out.writeText(newText, StandardCharsets.UTF_8)
                    1
                }
                val reloaded = UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                val lib = libraryRepo.loadEntries()
                _uiState.update {
                    it.copy(
                        library = lib,
                        currentDoc = reloaded,
                        destination = AppDestination.Reader(entry.title, entry.uriString),
                        toastMessage = successMsg
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Save failed") }
            }
        }
    }

    fun saveEditedWordDoc(
        sourceUriString: String,
        fileName: String,
        format: DetectedFormat,
        blocks: List<WordBlock>,
        successMsg: String,
        extraMeta: com.vse.files.parser.WordExtraMeta = com.vse.files.parser.WordExtraMeta()
    ) {
        viewModelScope.launch {
            runCatching {
                val targetFmt = if (format == DetectedFormat.RTF) DetectedFormat.RTF else DetectedFormat.DOCX
                val targetExt = if (targetFmt == DetectedFormat.RTF) "rtf" else "docx"
                val bytes = if (targetFmt == DetectedFormat.RTF) {
                    DocumentSerializer.writeRtf(blocks)
                } else {
                    DocumentSerializer.writeDocx(blocks, extraMeta)
                }
                val (entry, _) = libraryRepo.saveEditedBytesAndUpsert(
                    sourceUriString = sourceUriString,
                    originalFileName = fileName,
                    targetFormat = targetFmt,
                    targetExt = targetExt
                ) { out ->
                    out.writeBytes(bytes)
                    1
                }
                val reloaded = UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                val lib = libraryRepo.loadEntries()
                _uiState.update {
                    it.copy(
                        library = lib,
                        currentDoc = reloaded,
                        destination = AppDestination.Reader(entry.title, entry.uriString),
                        toastMessage = successMsg
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Save failed") }
            }
        }
    }

    fun exportMailMerge(
        sourceFileName: String,
        blocks: List<WordBlock>,
        extraMeta: com.vse.files.parser.WordExtraMeta,
        dataUriString: String,
        dataFileName: String,
        asBatchZip: Boolean,
        successMsg: String
    ) {
        viewModelScope.launch {
            runCatching {
                val (dataSet, outBytes, base) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val dataFile = libraryRepo.resolveLocalFileOrCopy(dataUriString, dataFileName)
                        ?: error("Cannot read data source file")
                    val bytes = dataFile.inputStream().use { ins ->
                        val baos = java.io.ByteArrayOutputStream()
                        UniversalFileLoader.copyStreamBounded(ins, baos, maxBytes = 16L * 1024L * 1024L)
                        baos.toByteArray()
                    }
                    val ds = com.vse.files.parser.WordMailMergeEngine.parseDataSet(dataFileName, bytes).getOrThrow()
                    val b = sourceFileName.substringBeforeLast('.')
                    val merged = if (asBatchZip) {
                        com.vse.files.parser.WordMailMergeEngine.mergeToBatchDocxZip(b, blocks, extraMeta, ds)
                    } else {
                        com.vse.files.parser.WordMailMergeEngine.mergeToSingleDocx(blocks, extraMeta, ds)
                    }
                    Triple(ds, merged, b)
                }
                val outName = if (asBatchZip) "${base}_mailmerge.zip" else "${base}_merged.docx"
                val targetFmt = if (asBatchZip) DetectedFormat.ZIP_ARCHIVE else DetectedFormat.DOCX
                val targetExt = if (asBatchZip) "zip" else "docx"
                val (entry, _) = libraryRepo.saveEditedBytesAndUpsert(
                    sourceUriString = "mailmerge://$outName",
                    originalFileName = outName,
                    targetFormat = targetFmt,
                    targetExt = targetExt
                ) { out ->
                    out.writeBytes(outBytes)
                    dataSet.rows.size
                }
                val lib = libraryRepo.loadEntries()
                val reloaded = UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                _uiState.update {
                    it.copy(
                        library = lib,
                        currentDoc = reloaded,
                        destination = AppDestination.Reader(entry.title, entry.uriString),
                        toastMessage = "$successMsg (${dataSet.rows.size} rows)"
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Mail merge failed") }
            }
        }
    }

    fun saveEditedSpreadsheetDoc(
        sourceUriString: String,
        fileName: String,
        format: DetectedFormat,
        sheets: List<SheetData>,
        successMsg: String
    ) {
        viewModelScope.launch {
            runCatching {
                val evaluated = DocumentSerializer.recalculateSheets(sheets)
                val isCsvOrTsv = format == DetectedFormat.CSV || format == DetectedFormat.TSV
                val targetFmt = if (isCsvOrTsv) format else DetectedFormat.XLSX
                val targetExt = when (targetFmt) {
                    DetectedFormat.CSV -> "csv"
                    DetectedFormat.TSV -> "tsv"
                    else -> "xlsx"
                }
                val (entry, _) = libraryRepo.saveEditedBytesAndUpsert(
                    sourceUriString = sourceUriString,
                    originalFileName = fileName,
                    targetFormat = targetFmt,
                    targetExt = targetExt
                ) { out ->
                    if (targetFmt == DetectedFormat.CSV || targetFmt == DetectedFormat.TSV) {
                        val delim = if (targetFmt == DetectedFormat.TSV) '\t' else ','
                        val first = evaluated.firstOrNull() ?: SheetData("Sheet1", 0, 0, emptyList())
                        out.writeText(DocumentSerializer.writeDelimited(first, delim), StandardCharsets.UTF_8)
                    } else {
                        out.writeBytes(DocumentSerializer.writeXlsx(evaluated))
                    }
                    evaluated.size.coerceAtLeast(1)
                }
                val reloaded = UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                val lib = libraryRepo.loadEntries()
                _uiState.update {
                    it.copy(
                        library = lib,
                        currentDoc = reloaded,
                        destination = AppDestination.Reader(entry.title, entry.uriString),
                        toastMessage = successMsg
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Save failed") }
            }
        }
    }

    fun saveEditedPresentationDoc(
        sourceUriString: String,
        fileName: String,
        slides: List<PresentationSlide>,
        aspectRatio: Float,
        successMsg: String
    ) {
        viewModelScope.launch {
            runCatching {
                val bytes = DocumentSerializer.writePptx(slides, aspectRatio)
                val (entry, _) = libraryRepo.saveEditedBytesAndUpsert(
                    sourceUriString = sourceUriString,
                    originalFileName = fileName,
                    targetFormat = DetectedFormat.PPTX,
                    targetExt = "pptx"
                ) { out ->
                    out.writeBytes(bytes)
                    slides.size.coerceAtLeast(1)
                }
                val reloaded = UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                val lib = libraryRepo.loadEntries()
                _uiState.update {
                    it.copy(
                        library = lib,
                        currentDoc = reloaded,
                        destination = AppDestination.Reader(entry.title, entry.uriString),
                        toastMessage = successMsg
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Save failed") }
            }
        }
    }

    fun saveEditedPdfDoc(
        sourceUriString: String,
        fileName: String,
        pageOps: List<PdfPageOp>,
        successMsg: String,
        addPageNumbers: Boolean = false
    ) {
        viewModelScope.launch {
            val localIn = libraryRepo.resolveLocalFileOrCopy(sourceUriString, fileName)
            if (localIn == null) {
                _uiState.update { it.copy(toastMessage = "PDF unreadable") }
                return@launch
            }
            val tmpIn = File(app.cacheDir, "edit_src_${System.currentTimeMillis()}.pdf")
            runCatching {
                localIn.copyTo(tmpIn, overwrite = true)
                val existing = _uiState.value.library.firstOrNull { it.uriString == sourceUriString }
                val thumbFile = existing?.thumbnailPath?.let { File(it) }
                val (entry, _) = libraryRepo.saveEditedBytesAndUpsert(
                    sourceUriString = sourceUriString,
                    originalFileName = fileName,
                    targetFormat = DetectedFormat.PDF,
                    targetExt = "pdf"
                ) { out ->
                    PdfAndConvertEngine.rebuildPdfWithPageOps(
                        inputPdf = tmpIn,
                        outputPdf = out,
                        ops = pageOps,
                        thumbnailOut = thumbFile,
                        addPageNumbers = addPageNumbers
                    ).getOrThrow().pageCount
                }
                val reloaded = UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                val lib = libraryRepo.loadEntries()
                _uiState.update {
                    it.copy(
                        library = lib,
                        currentDoc = reloaded,
                        destination = AppDestination.Reader(entry.title, entry.uriString),
                        toastMessage = successMsg
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "PDF save failed") }
            }
            tmpIn.delete()
        }
    }

    fun applyPdfTransform(
        sourceUriString: String,
        fileName: String,
        successMsg: String,
        suffixLabel: String = "",
        transform: suspend (inputPdf: File, outputPdf: File) -> Result<Int>
    ) {
        viewModelScope.launch {
            val localIn = libraryRepo.resolveLocalFileOrCopy(sourceUriString, fileName)
            if (localIn == null) {
                _uiState.update { it.copy(toastMessage = "PDF unreadable") }
                return@launch
            }
            val tmpIn = File(app.cacheDir, "adv_src_${System.currentTimeMillis()}.pdf")
            runCatching {
                localIn.copyTo(tmpIn, overwrite = true)
                val targetName = if (suffixLabel.isNotBlank()) {
                    "${fileName.substringBeforeLast('.')}_$suffixLabel.pdf"
                } else fileName
                val (entry, _) = libraryRepo.saveEditedBytesAndUpsert(
                    sourceUriString = if (suffixLabel.isNotBlank()) "pdfadv://$targetName" else sourceUriString,
                    originalFileName = targetName,
                    targetFormat = DetectedFormat.PDF,
                    targetExt = "pdf"
                ) { out ->
                    transform(tmpIn, out).getOrThrow()
                }
                val reloaded = UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                val lib = libraryRepo.loadEntries()
                _uiState.update {
                    it.copy(
                        library = lib,
                        currentDoc = reloaded,
                        destination = AppDestination.Reader(entry.title, entry.uriString),
                        toastMessage = successMsg
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "PDF operation failed") }
            }
            tmpIn.delete()
        }
    }

    fun unlockLockedPdf(
        sourceUriString: String,
        localFilePath: String,
        fileName: String,
        password: String,
        successMsg: String
    ) {
        viewModelScope.launch {
            val src = if (localFilePath.isNotBlank()) File(localFilePath) else libraryRepo.resolveLocalFileOrCopy(sourceUriString, fileName)
            if (src == null || !src.exists()) {
                _uiState.update { it.copy(toastMessage = "PDF file not found") }
                return@launch
            }
            val tmpOut = File(app.cacheDir, "unlocked_${System.currentTimeMillis()}_${fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")}")
            com.vse.files.converter.PdfAdvancedEngine.decryptPdf(src, tmpOut, password)
                .onSuccess {
                    val unlockedUri = android.net.Uri.fromFile(tmpOut).toString()
                    val reloaded = UniversalFileLoader.loadUri(app, unlockedUri, fileName)
                    _uiState.update {
                        it.copy(
                            currentDoc = reloaded,
                            destination = AppDestination.Reader(fileName, unlockedUri),
                            toastMessage = successMsg
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(toastMessage = err.message ?: "Incorrect password") }
                }
        }
    }

    fun mergePdfEntries(uris: List<String>, customOutputTitle: String, doneMsg: String) {
        if (_uiState.value.isRunningTool) return
        _uiState.update { it.copy(isRunningTool = true) }
        viewModelScope.launch {
            val inputFiles = ArrayList<File>()
            for ((idx, u) in uris.withIndex()) {
                val f = libraryRepo.resolveLocalFileOrCopy(u, "merge_$idx.pdf")
                if (f == null || !f.exists() || f.length() <= 0L) {
                    _uiState.update {
                        it.copy(
                            isRunningTool = false,
                            toastMessage = "Unable to open PDF #${idx + 1} for merging"
                        )
                    }
                    return@launch
                }
                inputFiles.add(f)
            }
            val stamp = SimpleDateFormat("MMdd_HHmm", Locale.ROOT).format(Date())
            val rawName = customOutputTitle.trim().ifBlank { "Merged_$stamp" }
            val title = if (rawName.endsWith(".pdf", ignoreCase = true)) rawName else "$rawName.pdf"
            val (outFile, thumbFile) = libraryRepo.allocateToolOutputFiles("merged", "pdf", isPdf = true)
            val res = PdfAndConvertEngine.mergePdfs(inputFiles, outFile, thumbFile)
            res.fold(
                onSuccess = { toolRes ->
                    val uri = Uri.fromFile(toolRes.outputFile).toString()
                    val entry = LibraryEntry(
                        id = "merge_${System.currentTimeMillis()}",
                        title = title,
                        uriString = uri,
                        format = DetectedFormat.PDF,
                        sizeBytes = toolRes.outputFile.length(),
                        pageCount = toolRes.pageCount,
                        isScanned = false,
                        thumbnailPath = toolRes.thumbnailFile?.absolutePath,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    val lib = libraryRepo.upsertEntry(entry)
                    val localizedNotice = toolRes.notice?.let { StringsProvider.get(_uiState.value.language).localizeSystemMsg(it) }
                    val msg = if (localizedNotice != null) "$doneMsg · $localizedNotice" else doneMsg
                    _uiState.update { it.copy(library = lib, isRunningTool = false, toastMessage = msg) }
                    if (_uiState.value.userSettings.autoOpenToolOutput) {
                        openUriInReader(uri, title, persistToVault = false)
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isRunningTool = false, toastMessage = err.message ?: "Merge failed") }
                }
            )
        }
    }

    fun convertDocumentTo(sourceUri: String, sourceTitle: String, targetFormat: DetectedFormat, doneMsg: String) {
        if (_uiState.value.isRunningTool) return
        _uiState.update { it.copy(isRunningTool = true) }
        viewModelScope.launch {
            val parsed = UniversalFileLoader.loadUri(app, sourceUri, sourceTitle)
            val localIn = libraryRepo.resolveLocalFileOrCopy(sourceUri, sourceTitle)
            val base = parsed.meta.fileName.substringBeforeLast('.').ifBlank { "Converted" }
            val targetExt = when (targetFormat) {
                DetectedFormat.PDF -> "pdf"
                DetectedFormat.DOCX -> "docx"
                DetectedFormat.XLSX -> "xlsx"
                DetectedFormat.CSV -> "csv"
                DetectedFormat.PPTX -> "pptx"
                DetectedFormat.MARKDOWN -> "md"
                DetectedFormat.HTML -> "html"
                DetectedFormat.IMAGE -> "png"
                DetectedFormat.CODE_TEXT -> "txt"
                else -> "bin"
            }
            val isPdf = targetFormat == DetectedFormat.PDF
            val (outFile, thumbFile) = libraryRepo.allocateToolOutputFiles("conv", targetExt, isPdf = isPdf)
            val res = PdfAndConvertEngine.convertDocument(
                context = app,
                parsed = parsed,
                sourceFile = localIn,
                targetFormat = targetFormat,
                outputFile = outFile,
                thumbnailOut = thumbFile
            )
            res.fold(
                onSuccess = { toolRes ->
                    val actualFmt = toolRes.outputFormat
                    val actualExt = toolRes.outputFile.extension.ifBlank { targetExt }
                    val finalTitle = if (actualFmt == DetectedFormat.ZIP_ARCHIVE && !base.endsWith("_pages")) {
                        "${base}_pages.$actualExt"
                    } else {
                        "$base.$actualExt"
                    }
                    val uri = Uri.fromFile(toolRes.outputFile).toString()
                    val entry = LibraryEntry(
                        id = "conv_${System.currentTimeMillis()}",
                        title = finalTitle,
                        uriString = uri,
                        format = actualFmt,
                        sizeBytes = toolRes.outputFile.length(),
                        pageCount = toolRes.pageCount,
                        isScanned = false,
                        thumbnailPath = toolRes.thumbnailFile?.absolutePath,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    val lib = libraryRepo.upsertEntry(entry)
                    val localizedNotice = toolRes.notice?.let { StringsProvider.get(_uiState.value.language).localizeSystemMsg(it) }
                    val msg = if (localizedNotice != null) "$doneMsg · $localizedNotice" else doneMsg
                    _uiState.update { it.copy(library = lib, isRunningTool = false, toastMessage = msg) }
                    if (_uiState.value.userSettings.autoOpenToolOutput) {
                        openUriInReader(uri, finalTitle, persistToVault = false)
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isRunningTool = false, toastMessage = err.message ?: "Conversion failed") }
                }
            )
        }
    }

    fun splitOrCompressPdf(
        sourceUri: String,
        sourceTitle: String,
        pageSpec: String?,
        compressQuality: Int?,
        doneMsg: String
    ) {
        if (_uiState.value.isRunningTool) return
        _uiState.update { it.copy(isRunningTool = true) }
        viewModelScope.launch {
            val localIn = libraryRepo.resolveLocalFileOrCopy(sourceUri, sourceTitle)
            if (localIn == null) {
                _uiState.update { it.copy(isRunningTool = false, toastMessage = "PDF unreadable") }
                return@launch
            }
            val base = sourceTitle.substringBeforeLast('.').ifBlank { "Document" }
            val (outFile, thumbFile) = libraryRepo.allocateToolOutputFiles("pdfop", "pdf", isPdf = true)
            val res = if (compressQuality != null) {
                PdfAndConvertEngine.compressPdf(localIn, outFile, compressQuality, thumbFile)
            } else {
                PdfAndConvertEngine.splitPdf(localIn, pageSpec.orEmpty(), outFile, thumbFile)
            }
            res.fold(
                onSuccess = { toolRes ->
                    val suffix = if (compressQuality != null) "_compact" else "_pages"
                    val finalTitle = "$base$suffix.pdf"
                    val uri = Uri.fromFile(toolRes.outputFile).toString()
                    val entry = LibraryEntry(
                        id = "pdfop_${System.currentTimeMillis()}",
                        title = finalTitle,
                        uriString = uri,
                        format = DetectedFormat.PDF,
                        sizeBytes = toolRes.outputFile.length(),
                        pageCount = toolRes.pageCount,
                        isScanned = false,
                        thumbnailPath = toolRes.thumbnailFile?.absolutePath,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    val lib = libraryRepo.upsertEntry(entry)
                    val localizedNotice = toolRes.notice?.let { StringsProvider.get(_uiState.value.language).localizeSystemMsg(it) }
                    val msg = if (localizedNotice != null) "$doneMsg · $localizedNotice" else doneMsg
                    _uiState.update {
                        it.copy(
                            library = lib,
                            isRunningTool = false,
                            lastCompressSummary = if (compressQuality != null && localizedNotice != null) {
                                sourceUri to localizedNotice
                            } else {
                                it.lastCompressSummary
                            },
                            toastMessage = msg
                        )
                    }
                    if (_uiState.value.userSettings.autoOpenToolOutput) {
                        openUriInReader(uri, finalTitle, persistToVault = false)
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isRunningTool = false, toastMessage = err.message ?: "PDF tool failed") }
                }
            )
        }
    }

    fun allocateTempCaptureFile(): File {
        val id = "page_${System.currentTimeMillis()}"
        return libraryRepo.allocateCaptureTempFile(id)
    }

    fun onCapturedOrImportedImage(uri: Uri, editImmediately: Boolean = true) {
        viewModelScope.launch {
            val id = "page_${System.currentTimeMillis()}_${_uiState.value.scanSession.pages.size}"
            val bmp = ScanImageProcessor.decodeBitmapForEdit(app, uri.toString(), maxEdge = 1600)
            if (bmp == null) {
                _uiState.update { it.copy(toastMessage = "Could not decode image") }
                return@launch
            }
            val detected = withContext(Dispatchers.Default) {
                ScanImageProcessor.detectQuad(bmp)
            }
            dispatchScanEvent(
                ScanEvent.CapturePage(
                    id = id,
                    sourceUri = uri.toString(),
                    detectedQuad = detected,
                    editImmediately = editImmediately
                )
            )
            // Honor user-configured default scan filter from Settings
            val defaultFilter = _uiState.value.userSettings.defaultScanFilter
            if (defaultFilter != FilterPreset.MAGIC_COLOR) {
                dispatchScanEvent(ScanEvent.ApplyFilter(defaultFilter))
            }
            if (editImmediately) {
                _uiState.update {
                    it.copy(
                        destination = AppDestination.CropEnhance,
                        activeSourceBitmap = bmp
                    )
                }
                refreshActivePreview(bmp)
            } else {
                bmp.recycle()
            }
        }
    }

    fun selectScanPage(index: Int) {
        dispatchScanEvent(ScanEvent.SelectPage(index))
        loadActivePageBitmap()
    }

    fun updateQuad(quad: DocumentQuad) {
        dispatchScanEvent(ScanEvent.UpdateQuad(quad))
        refreshActivePreview(_uiState.value.activeSourceBitmap, debounceMs = 45L)
    }

    fun runAutoEdgeDetect() {
        val src = _uiState.value.activeSourceBitmap ?: return
        viewModelScope.launch {
            val detected = withContext(Dispatchers.Default) {
                ScanImageProcessor.detectQuad(src)
            }
            updateQuad(detected)
        }
    }

    fun rotateActivePage() {
        dispatchScanEvent(ScanEvent.RotatePageRight)
        refreshActivePreview(_uiState.value.activeSourceBitmap)
    }

    fun applyFilter(filter: FilterPreset) {
        dispatchScanEvent(ScanEvent.ApplyFilter(filter))
        refreshActivePreview(_uiState.value.activeSourceBitmap)
    }

    fun adjustTone(brightness: Int, contrast: Int) {
        dispatchScanEvent(ScanEvent.AdjustTone(brightness, contrast))
        refreshActivePreview(_uiState.value.activeSourceBitmap, debounceMs = 55L)
    }

    fun moveActivePage(delta: Int) {
        val session = _uiState.value.scanSession
        val from = session.activePageIndex
        val to = (from + delta).coerceIn(session.pages.indices)
        if (from != to) {
            dispatchScanEvent(ScanEvent.ReorderPage(from, to))
        }
    }

    fun deleteActivePage() {
        val session = _uiState.value.scanSession
        val idx = session.activePageIndex
        if (idx !in session.pages.indices) return
        dispatchScanEvent(ScanEvent.DeletePage(idx))
        val after = _uiState.value.scanSession
        if (after.pages.isEmpty()) {
            _uiState.update {
                it.copy(
                    destination = AppDestination.Scanner,
                    activeSourceBitmap = null,
                    activePreviewBitmap = null
                )
            }
        } else {
            loadActivePageBitmap()
        }
    }

    fun discardScanSession() {
        dispatchScanEvent(ScanEvent.DiscardSession)
        _uiState.update {
            it.copy(
                destination = AppDestination.Home,
                activeSourceBitmap = null,
                activePreviewBitmap = null
            )
        }
    }

    fun exportScanToPdf(customTitle: String) {
        val session = _uiState.value.scanSession
        if (session.pages.isEmpty() || session.status == ScanStatus.EXPORTING || _uiState.value.isExportingPdf) {
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val prefix = _uiState.value.userSettings.scanFilenamePrefix.ifBlank { "Scan" }
        val finalTitle = customTitle.trim().ifBlank { "${prefix}_$stamp" }
        val safeTitle = if (finalTitle.endsWith(".pdf", ignoreCase = true)) finalTitle else "$finalTitle.pdf"
        val docId = "scan_${System.currentTimeMillis()}"
        val (pdfFile, thumbFile) = libraryRepo.allocateScanOutputFiles(docId)

        dispatchScanEvent(ScanEvent.BeginExport)
        _uiState.update { it.copy(isExportingPdf = true) }

        viewModelScope.launch {
            val userSettings = _uiState.value.userSettings
            val result = ScanImageProcessor.exportMultiPagePdf(
                context = app,
                pages = session.pages,
                documentId = docId,
                title = safeTitle,
                outputPdfFile = pdfFile,
                coverThumbFile = thumbFile,
                pageSize = userSettings.defaultPdfPageSize,
                exportDpi = userSettings.exportDpi
            )
            result.fold(
                onSuccess = { receipt ->
                    dispatchScanEvent(ScanEvent.FinishExport(receipt))
                    val uri = Uri.fromFile(pdfFile).toString()
                    val entry = LibraryEntry(
                        id = docId,
                        title = safeTitle,
                        uriString = uri,
                        format = DetectedFormat.PDF,
                        sizeBytes = pdfFile.length(),
                        pageCount = receipt.pageCount,
                        isScanned = true,
                        thumbnailPath = thumbFile.absolutePath,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    val updatedLib = libraryRepo.upsertEntry(entry)
                    _uiState.update {
                        it.copy(
                            library = updatedLib,
                            isExportingPdf = false,
                            activeSourceBitmap = null,
                            activePreviewBitmap = null
                        )
                    }
                    openUriInReader(uri, safeTitle, persistToVault = false)
                },
                onFailure = { err ->
                    dispatchScanEvent(ScanEvent.FailExport(err.message ?: "PDF export failed"))
                    _uiState.update {
                        it.copy(
                            isExportingPdf = false,
                            toastMessage = err.message ?: "PDF export failed"
                        )
                    }
                }
            )
        }
    }

    fun openLibraryEntry(entry: LibraryEntry) {
        val isDeviceItem = entry.id.startsWith("dev_")
        openUriInReader(entry.uriString, entry.title, persistToVault = isDeviceItem)
    }

    fun openUriForEdit(uriString: String, fileName: String, initialEditTab: Int) {
        val isLocalVault = _uiState.value.library.any { it.uriString == uriString }
        openUriInReader(
            uriString = uriString,
            titleOverride = fileName,
            persistToVault = !isLocalVault,
            startInEditMode = true,
            initialEditTab = initialEditTab
        )
    }

    fun openExternalUri(uri: Uri, overrideName: String? = null, mimeOverride: String? = null) {
        openUriInReader(uri.toString(), overrideName, persistToVault = true, mimeOverride = mimeOverride)
    }

    private fun openUriInReader(
        uriString: String,
        titleOverride: String?,
        persistToVault: Boolean,
        mimeOverride: String? = null,
        startInEditMode: Boolean = false,
        initialEditTab: Int = 0
    ) {
        val safeInitialTitle = titleOverride?.takeIf { it.isNotBlank() } ?: run {
            val seg = Uri.parse(uriString).lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
            seg?.takeIf { it.isNotBlank() } ?: "Document"
        }
        _uiState.update {
            it.copy(
                destination = AppDestination.Reader(
                    title = safeInitialTitle,
                    uriString = uriString,
                    startInEditMode = startInEditMode,
                    initialEditTab = initialEditTab
                ),
                isLoadingDoc = true,
                currentDoc = null,
                nestedDocStack = emptyList()
            )
        }
        viewModelScope.launch {
            val parsed = UniversalFileLoader.loadUri(app, uriString, titleOverride, mimeOverride)
            val hasErr = parsed is ParsedDocument.ErrorDoc || parsed is ParsedDocument.LockedDoc
            val isUnreadablePermError = parsed is ParsedDocument.ErrorDoc && (
                parsed.message.contains("Unable to read file", ignoreCase = true) ||
                    parsed.message.contains("no access", ignoreCase = true) ||
                    parsed.message.contains("Permission denied", ignoreCase = true) ||
                    parsed.message.contains("EACCES", ignoreCase = true)
                )
            if (persistToVault && !isUnreadablePermError) {
                var entry = libraryRepo.copyExternalUriToVault(
                    uri = Uri.parse(uriString),
                    fileName = parsed.meta.fileName,
                    detectedFormat = parsed.meta.format,
                    hasParseError = hasErr
                )
                if (parsed is ParsedDocument.PdfDoc && entry.pageCount != parsed.pageCount) {
                    entry = entry.copy(pageCount = parsed.pageCount)
                    libraryRepo.upsertEntry(entry)
                }
                val all = libraryRepo.loadEntries()
                val persistedDoc = if (entry.uriString != uriString && !hasErr) {
                    UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                } else {
                    parsed
                }
                _uiState.update {
                    it.copy(
                        library = all,
                        currentDoc = persistedDoc,
                        destination = AppDestination.Reader(
                            title = entry.title,
                            uriString = entry.uriString,
                            startInEditMode = startInEditMode,
                            initialEditTab = initialEditTab
                        ),
                        isLoadingDoc = false
                    )
                }
            } else {
                val existing = _uiState.value.library.firstOrNull { it.uriString == uriString }
                val updatedLib = if (existing != null && existing.hasParseError != hasErr) {
                    libraryRepo.upsertEntry(existing.copy(hasParseError = hasErr))
                } else {
                    _uiState.value.library
                }
                _uiState.update { it.copy(library = updatedLib, currentDoc = parsed, isLoadingDoc = false) }
            }
        }
    }

    fun openArchiveEntry(archiveUriString: String, entryPath: String) {
        val current = _uiState.value.currentDoc ?: return
        _uiState.update {
            it.copy(
                isLoadingDoc = true,
                nestedDocStack = it.nestedDocStack + current
            )
        }
        viewModelScope.launch {
            val doc = UniversalFileLoader.openNestedArchiveEntry(app, archiveUriString, entryPath)
            _uiState.update { it.copy(currentDoc = doc, isLoadingDoc = false) }
        }
    }

    fun navigateBackInReader() {
        val stack = _uiState.value.nestedDocStack
        if (stack.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    currentDoc = stack.last(),
                    nestedDocStack = stack.dropLast(1)
                )
            }
        } else {
            navigateHome()
        }
    }

    fun switchCurrentDocToHexFallback() {
        val doc = _uiState.value.currentDoc
        if (doc is ParsedDocument.ErrorDoc && doc.fallbackHex != null) {
            _uiState.update {
                it.copy(
                    nestedDocStack = it.nestedDocStack + doc,
                    currentDoc = doc.fallbackHex
                )
            }
        }
    }

    fun toggleFavorite(id: String) {
        viewModelScope.launch {
            val updated = libraryRepo.toggleFavorite(id)
            _uiState.update { it.copy(library = updated) }
        }
    }

    fun renameEntry(id: String, newTitle: String) {
        viewModelScope.launch {
            val oldEntry = _uiState.value.library.firstOrNull { it.id == id }
            val updated = libraryRepo.renameEntry(id, newTitle)
            val newEntry = updated.firstOrNull { it.id == id }
            _uiState.update { st ->
                val activeDoc = st.currentDoc
                val renamedActive = oldEntry != null && newEntry != null && activeDoc != null &&
                    activeDoc.meta.sourceUri == oldEntry.uriString
                if (!renamedActive || newEntry == null || activeDoc == null) {
                    st.copy(library = updated)
                } else {
                    val newPath = runCatching { Uri.parse(newEntry.uriString).path }.getOrNull().orEmpty()
                    val newMeta = activeDoc.meta.copy(fileName = newEntry.title, sourceUri = newEntry.uriString)
                    val nextDoc = when (activeDoc) {
                        is ParsedDocument.PdfDoc -> activeDoc.copy(meta = newMeta, localFilePath = newPath.ifBlank { activeDoc.localFilePath })
                        is ParsedDocument.ImageDoc -> activeDoc.copy(meta = newMeta, localFilePath = newPath.ifBlank { activeDoc.localFilePath })
                        is ParsedDocument.WordDoc -> activeDoc.copy(meta = newMeta)
                        is ParsedDocument.SpreadsheetDoc -> activeDoc.copy(meta = newMeta)
                        is ParsedDocument.PresentationDoc -> activeDoc.copy(meta = newMeta)
                        is ParsedDocument.TextCodeDoc -> activeDoc.copy(meta = newMeta)
                        is ParsedDocument.ArchiveDoc -> activeDoc.copy(meta = newMeta)
                        is ParsedDocument.BinaryFallbackDoc -> activeDoc.copy(meta = newMeta)
                        is ParsedDocument.LockedDoc -> activeDoc.copy(meta = newMeta, localFilePath = newPath.ifBlank { activeDoc.localFilePath })
                        is ParsedDocument.ErrorDoc -> activeDoc.copy(meta = newMeta)
                    }
                    val nextDest = (st.destination as? AppDestination.Reader)?.copy(
                        title = newEntry.title,
                        uriString = newEntry.uriString
                    ) ?: st.destination
                    st.copy(library = updated, currentDoc = nextDoc, destination = nextDest)
                }
            }
        }
    }

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            val updated = libraryRepo.deleteEntry(id)
            val trash = libraryRepo.loadTrash()
            _uiState.update { it.copy(library = updated, trashEntries = trash) }
        }
    }

    fun deleteMultipleEntries(ids: Set<String>, deletedMsg: (Int) -> String) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            var updated = _uiState.value.library
            var removed = 0
            for (id in ids) {
                if (updated.any { it.id == id }) {
                    updated = libraryRepo.deleteEntry(id)
                    removed++
                }
            }
            val trash = libraryRepo.loadTrash()
            _uiState.update {
                it.copy(
                    library = updated,
                    trashEntries = trash,
                    toastMessage = if (removed > 0) deletedMsg(removed) else it.toastMessage
                )
            }
        }
    }

    fun restoreTrashEntry(id: String, msg: String) {
        viewModelScope.launch {
            val (lib, trash) = libraryRepo.restoreFromTrash(id)
            _uiState.update { it.copy(library = lib, trashEntries = trash, toastMessage = msg) }
        }
    }

    fun permanentlyDeleteTrashEntry(id: String) {
        viewModelScope.launch {
            val trash = libraryRepo.permanentlyDeleteTrash(id)
            _uiState.update { it.copy(trashEntries = trash) }
        }
    }

    fun emptyTrash(msg: String) {
        viewModelScope.launch {
            val trash = libraryRepo.emptyTrash()
            _uiState.update { it.copy(trashEntries = trash, toastMessage = msg) }
        }
    }

    fun clearOcrResult() {
        _uiState.update { it.copy(ocrResultTitle = null, ocrResultText = null, ocrResultUri = null) }
    }

    fun runOcrExtractText(
        uriString: String,
        fileName: String,
        isPdf: Boolean,
        isId: Boolean
    ) {
        if (_uiState.value.ocrProgressLabel != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(ocrProgressLabel = if (isId) "Menyiapkan OCR…" else "Preparing OCR…") }
            val local = libraryRepo.resolveLocalFileOrCopy(uriString, fileName)
            if (local == null) {
                _uiState.update { it.copy(ocrProgressLabel = null, toastMessage = if (isId) "File tidak terbaca" else "File unreadable") }
                return@launch
            }
            com.vse.files.converter.OcrEngine.extractTextFromFile(
                context = app,
                uriString = uriString,
                localFile = local,
                isPdf = isPdf,
                isId = isId
            ) { cur, total ->
                val label = if (isId) "OCR halaman $cur / $total…" else "OCR page $cur / $total…"
                _uiState.update { it.copy(ocrProgressLabel = label) }
            }.onSuccess { extracted ->
                val outName = "${fileName.substringBeforeLast('.')}_ocr.txt"
                val savedEntry = runCatching {
                    libraryRepo.saveEditedBytesAndUpsert(
                        sourceUriString = "ocrtxt://${System.currentTimeMillis()}",
                        originalFileName = outName,
                        targetFormat = DetectedFormat.CODE_TEXT,
                        targetExt = "txt"
                    ) { out ->
                        out.writeText(extracted, StandardCharsets.UTF_8)
                        1
                    }.first
                }.getOrNull()
                val lib = libraryRepo.loadEntries()
                _uiState.update {
                    it.copy(
                        library = lib,
                        ocrProgressLabel = null,
                        ocrResultTitle = outName,
                        ocrResultText = extracted,
                        ocrResultUri = savedEntry?.uriString
                    )
                }
            }.onFailure { err ->
                val msg = err.message ?: (if (isId) "OCR gagal — pastikan Play Services tersedia" else "OCR failed — ensure Play Services is available")
                _uiState.update { it.copy(ocrProgressLabel = null, toastMessage = msg) }
            }
        }
    }

    fun runSearchablePdf(
        uriString: String,
        fileName: String,
        isPdf: Boolean,
        isId: Boolean
    ) {
        if (_uiState.value.ocrProgressLabel != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(ocrProgressLabel = if (isId) "Membuat Searchable PDF…" else "Building Searchable PDF…") }
            val local = libraryRepo.resolveLocalFileOrCopy(uriString, fileName)
            if (local == null) {
                _uiState.update { it.copy(ocrProgressLabel = null, toastMessage = if (isId) "File tidak terbaca" else "File unreadable") }
                return@launch
            }
            val outName = "${fileName.substringBeforeLast('.')}_searchable.pdf"
            runCatching {
                var stats: com.vse.files.converter.SearchablePdfStats? = null
                val (entry, _) = libraryRepo.saveEditedBytesAndUpsert(
                    sourceUriString = "ocrpdf://${System.currentTimeMillis()}",
                    originalFileName = outName,
                    targetFormat = DetectedFormat.PDF,
                    targetExt = "pdf"
                ) { out ->
                    val res = if (isPdf) {
                        com.vse.files.converter.OcrEngine.makeSearchablePdf(local, out) { cur, total ->
                            val lbl = if (isId) "OCR PDF hal $cur / $total…" else "OCR PDF page $cur / $total…"
                            _uiState.update { it.copy(ocrProgressLabel = lbl) }
                        }.getOrThrow()
                    } else {
                        com.vse.files.converter.OcrEngine.imageToSearchablePdf(app, uriString, local, out).getOrThrow()
                    }
                    stats = res
                    res.pageCount
                }
                val lib = libraryRepo.loadEntries()
                val loaded = UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                val passthrough = stats?.passthroughPagesCount ?: 0
                val info = if (isId) {
                    if (passthrough > 0) "Searchable PDF siap (${stats?.ocrPagesCount ?: 1} hal di-OCR, $passthrough hal tetap asli, ${stats?.charCount ?: 0} karakter)"
                    else "Searchable PDF siap (${stats?.ocrPagesCount ?: 1} hal di-OCR, ${stats?.charCount ?: 0} karakter)"
                } else {
                    if (passthrough > 0) "Searchable PDF ready (${stats?.ocrPagesCount ?: 1} OCR pages, $passthrough kept as-is, ${stats?.charCount ?: 0} chars)"
                    else "Searchable PDF ready (${stats?.ocrPagesCount ?: 1} OCR pages, ${stats?.charCount ?: 0} chars)"
                }
                _uiState.update {
                    it.copy(
                        library = lib,
                        currentDoc = loaded,
                        destination = AppDestination.Reader(entry.title, entry.uriString),
                        ocrProgressLabel = null,
                        toastMessage = info
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        ocrProgressLabel = null,
                        toastMessage = err.message ?: (if (isId) "Gagal membuat Searchable PDF" else "Searchable PDF failed")
                    )
                }
            }
        }
    }

    fun composeIdCardPdf(
        frontUri: String,
        backUri: String?,
        title: String,
        isId: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(ocrProgressLabel = if (isId) "Menyusun kartu ID…" else "Composing ID Card PDF…") }
            val safeName = title.trim().ifBlank { if (isId) "Kartu_ID" else "ID_Card" }.let {
                if (it.endsWith(".pdf", true)) it else "$it.pdf"
            }
            runCatching {
                val (entry, _) = libraryRepo.saveEditedBytesAndUpsert(
                    sourceUriString = "idcard://${System.currentTimeMillis()}",
                    originalFileName = safeName,
                    targetFormat = DetectedFormat.PDF,
                    targetExt = "pdf"
                ) { out ->
                    com.vse.files.converter.OcrEngine.composeIdCardPdf(
                        context = app,
                        frontUri = frontUri,
                        backUri = backUri,
                        outputPdf = out,
                        frontLabel = if (isId) "DEPAN" else "FRONT",
                        backLabel = if (isId) "BELAKANG" else "BACK"
                    ).getOrThrow()
                }
                val lib = libraryRepo.loadEntries()
                val loaded = UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                _uiState.update {
                    it.copy(
                        library = lib,
                        currentDoc = loaded,
                        destination = AppDestination.Reader(entry.title, entry.uriString),
                        ocrProgressLabel = null,
                        toastMessage = if (isId) "PDF Kartu ID tersimpan" else "ID Card PDF saved"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(ocrProgressLabel = null, toastMessage = err.message ?: "ID Card PDF failed")
                }
            }
        }
    }

    fun createBlankPdfAndOpen(title: String, pageCount: Int, paperSize: String, landscape: Boolean) {
        viewModelScope.launch {
            runCatching {
                val safeName = title.trim().ifBlank { "Blank_Document" }.let {
                    if (it.endsWith(".pdf", true)) it else "$it.pdf"
                }
                val (entry, _) = libraryRepo.saveEditedBytesAndUpsert(
                    sourceUriString = "blankpdf://${System.currentTimeMillis()}",
                    originalFileName = safeName,
                    targetFormat = DetectedFormat.PDF,
                    targetExt = "pdf"
                ) { out ->
                    com.vse.files.converter.PdfAdvancedEngine.createBlankPdf(out, pageCount, paperSize, landscape).getOrThrow()
                }
                val lib = libraryRepo.loadEntries()
                val loaded = UniversalFileLoader.loadUri(app, entry.uriString, entry.title)
                _uiState.update {
                    it.copy(
                        library = lib,
                        currentDoc = loaded,
                        destination = AppDestination.Reader(entry.title, entry.uriString)
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Failed to create PDF") }
            }
        }
    }

    fun saveCopyToUri(sourceUriString: String, destUri: Uri, successMessage: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val srcUri = Uri.parse(sourceUriString)
                val input = if (srcUri.scheme == "file" && srcUri.path != null) {
                    File(srcUri.path!!).inputStream()
                } else {
                    app.contentResolver.openInputStream(srcUri)
                } ?: throw IllegalStateException("Source file unreadable")
                input.use { ins ->
                    app.contentResolver.openOutputStream(destUri)?.use { out ->
                        UniversalFileLoader.copyStreamBounded(ins, out, 64L * 1024L * 1024L)
                    } ?: throw IllegalStateException("Cannot write destination")
                }
            }.onSuccess {
                _uiState.update { it.copy(toastMessage = successMessage) }
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Save failed") }
            }
        }
    }

    fun shareDocument(uriString: String, title: String) {
        runCatching {
            val uri = Uri.parse(uriString)
            val shareUri = if (uri.scheme == "file" && uri.path != null) {
                FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", File(uri.path!!))
            } else {
                uri
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "*/*"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }.onFailure { err ->
            _uiState.update { it.copy(toastMessage = err.message ?: "Unable to share file") }
        }
    }

    fun shareMultipleDocuments(entries: List<LibraryEntry>, chooserTitle: String) {
        if (entries.isEmpty()) return
        if (entries.size == 1) {
            shareDocument(entries.first().uriString, entries.first().title)
            return
        }
        runCatching {
            val uris = ArrayList<Uri>(entries.size)
            for (entry in entries) {
                val parsed = Uri.parse(entry.uriString)
                val shareUri = if (parsed.scheme == "file" && parsed.path != null) {
                    FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", File(parsed.path!!))
                } else {
                    parsed
                }
                uris.add(shareUri)
            }
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }.onFailure { err ->
            _uiState.update { it.copy(toastMessage = err.message ?: "Unable to share selected files") }
        }
    }

    private fun dispatchScanEvent(event: ScanEvent) {
        _uiState.update { state ->
            ScanSessionReducer.reduce(state.scanSession, event).fold(
                onSuccess = { nextSession -> state.copy(scanSession = nextSession) },
                onFailure = { err -> state.copy(toastMessage = err.message) }
            )
        }
    }

    private fun loadActivePageBitmap() {
        val session = _uiState.value.scanSession
        val page = session.pages.getOrNull(session.activePageIndex) ?: return
        _uiState.update { it.copy(isProcessingPreview = true) }
        viewModelScope.launch {
            val src = ScanImageProcessor.decodeBitmapForEdit(app, page.sourceUri, maxEdge = 1600)
            _uiState.update { it.copy(activeSourceBitmap = src) }
            if (src != null) {
                refreshActivePreview(src)
            } else {
                _uiState.update { it.copy(isProcessingPreview = false) }
            }
        }
    }

    private fun refreshActivePreview(source: Bitmap?, debounceMs: Long = 0L) {
        if (source == null) return
        val page = _uiState.value.scanSession.pages.getOrNull(_uiState.value.scanSession.activePageIndex)
            ?: return
        previewJob?.cancel()
        _uiState.update { it.copy(isProcessingPreview = true) }
        previewJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val preview = withContext(Dispatchers.Default) {
                ScanImageProcessor.warpAndEnhance(
                    source = source,
                    quad = page.quad,
                    rotationSteps = page.rotationSteps,
                    filter = page.filter,
                    brightness = page.brightness,
                    contrast = page.contrast,
                    maxEdge = 960
                )
            }
            _uiState.update {
                it.copy(
                    activePreviewBitmap = preview,
                    isProcessingPreview = false
                )
            }
        }
    }
}
