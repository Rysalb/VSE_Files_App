package com.vse.files.ui.strings

import com.vse.files.BuildConfig
import com.vse.files.data.AppLanguage
import com.vse.files.domain.FilterPreset

interface AppStrings {
    val appTitle: String
    val appSubtitle: String
    val scanDocument: String
    val openAnyFile: String
    val browseFolder: String
    val closeFolder: String
    val folderLabel: String
    val folderEmpty: String
    val searchHint: String
    val filterAll: String
    val filterScans: String
    val filterFavorites: String
    val emptyTitle: String
    val emptySubtitle: String
    val quickFormatsTitle: String
    val recentDocuments: String
    val pagesLabel: String
    val pageLabel: String
    val scanBadge: String
    val scannerTitle: String
    val singleShot: String
    val batchMode: String
    val importPhoto: String
    val flashOn: String
    val flashOff: String
    val gridOn: String
    val gridOff: String
    val autoEdgeOn: String
    val capture: String
    val reviewQueue: String
    val cameraPermissionTitle: String
    val cameraPermissionBody: String
    val grantPermission: String
    val openSettings: String
    val cropEnhanceTitle: String
    val autoDetect: String
    val rotate90: String
    val brightness: String
    val contrast: String
    val addPage: String
    val savePdf: String
    val exportTitleHint: String
    val savingPdf: String
    val discardScanTitle: String
    val discardScanBody: String
    val discard: String
    val keepEditing: String
    val share: String
    val saveCopy: String
    val savedCopyMsg: String
    val rename: String
    val delete: String
    val cancel: String
    val confirm: String
    val favorite: String
    val back: String
    val sheetsLabel: String
    val slidesLabel: String
    val speakerNotes: String
    val searchInSheet: String
    val renderedView: String
    val sourceView: String
    val archiveEntries: String
    val binaryStrings: String
    val hexInspector: String
    val lockedTitle: String
    val errorTitle: String
    val openHexInspector: String
    val tryAnotherFile: String
    val settingsTheme: String
    val settingsLang: String
    val lightMode: String
    val darkMode: String
    val filterName: (FilterPreset) -> String
    val noMatches: String
    val clearFilter: String
    val cropModeLabel: String
    val previewModeLabel: String
    val applyingFilter: String
    val edgesLocked: String
    val edgesSearching: String
    val formatSummaryPdf: String
    val formatSummaryWord: String
    val formatSummaryExcel: String
    val formatSummaryPpt: String
    val formatSummaryArchive: String
    val formatSummaryBinary: String
    val filterOtherLabel: String
    val documentFallbackTitle: String
    val docEmptyText: String
    val sheetEmptyText: String
    val slidesEmptyText: String
    val slidePrefix: String
    val emptyCellText: String
    val linesUnit: String
    val previewTag: String
    val formatSignatureTitle: String
    val previousPageDesc: String
    val nextPageDesc: String
    val moreOptionsDesc: String
    val moveLeftDesc: String
    val moveRightDesc: String
    val entriesUnit: String
    val copiedMsg: String
    val deletePageTitle: String
    val deletePageBody: String
    val exifDimensions: String
    val exifCamera: String
    val exifCaptured: String
    val exifOrientation: String
    val exifSize: String
    val localizeSystemMsg: (String) -> String
    val toolsLabel: String
    val toolsTitle: String
    val mergePdfTab: String
    val convertTab: String
    val pdfSplitTab: String
    val addPdfFromPhone: String
    val mergeAction: String
    val mergeNeedTwo: String
    val totalPagesUnit: String
    val convertFromLabel: String
    val convertToLabel: String
    val convertAction: String
    val pickSourceFile: String
    val noConvertTargets: String
    val splitRangeHint: String
    val extractPagesAction: String
    val compressPdfAction: String
    val processingTool: String
    val toolDoneMsg: String
    val editDoc: String
    val doneEditing: String
    val saveChanges: String
    val savedChangesMsg: String
    val addBlock: String
    val addHeading: String
    val addTableRow: String
    val addSlide: String
    val cellFormulaHint: String
    val slideTitleLabel: String
    val pdfStampHint: String
    val applyPdfEdits: String
    val editImageInStudio: String
    val moveUpDesc: String
    val moveDownDesc: String
    val errorAccessTitle: String
    val errorEmptyTitle: String
    val unsavedEditsTitle: String
    val unsavedEditsBody: String
    val addColumn: String
    val removeRow: String
    val addTable: String
    val deleteSlide: String
    val lineLabel: String
    val invalidPdfMsg: String
    val compressRasterNote: String
    val pdfToolsMenuLabel: String
    val deleteFileTitle: String
    val deleteFileConfirm: String
    val applyCellLabel: String
    val wordTableLabel: String
    val wordBulletLabel: String
    val wordListLabel: String
    val wordTextLabel: String
    val colPrefix: String
    val newSlideTitle: String
    val newSlideBullet: String
    val slideTitleSuffix: String
    val splitNeedMultiPage: String
    val splitPagesInputLabel: String
    val mergedFilenameLabel: String
    val compressSmallHint: String
    val compressBalancedHint: String
    val compressSharpHint: String
    val noSearchMatchesPrefix: String
    val convertTabShort: String
    val mergeTabShort: String
    val pdfSplitTabShort: String
    val toolsLabelShort: String
    val folderLabelShort: String
    val scanShortLabel: String
    val clearSearchLabel: String
    val mixedStyleFlattenNote: String
    // Settings Screen (Scanner, PDF Tools & Display)
    val settingsTitle: String
    val settingsSubtitle: String
    val settingsSectionGeneral: String
    val settingsSectionScanner: String
    val settingsSectionPdfTools: String
    val settingsSectionReader: String
    val settingsSectionStorage: String
    val settingsSectionAbout: String
    val settingsDefaultFilter: String
    val settingsAutoEdge: String
    val settingsAutoEdgeDesc: String
    val settingsAutoCapture: String
    val settingsAutoCaptureDesc: String
    val settingsGridDefault: String
    val settingsGridDefaultDesc: String
    val settingsScanPrefix: String
    val settingsPdfPageSize: String
    val settingsCompressQuality: String
    val settingsExportDpi: String
    val settingsAutoOpenOutput: String
    val settingsAutoOpenOutputDesc: String
    val settingsShowPptxNotes: String
    val settingsShowPptxNotesDesc: String
    val settingsClearCache: String
    val settingsClearCacheDesc: String
    val settingsCacheClearedMsg: (String) -> String
    val settingsResetDefaults: String
    val settingsResetDoneMsg: String
    val settingsVersionLabel: String
    val settingsOfflineNote: String
    val settingsOpenDesc: String
    val settingsScannerEngine: String
    val scannerEngineAiLabel: String
    val scannerEngineClassicLabel: String
    val scannerEngineAiDesc: String
    val scannerAiSavedMsg: String
    val scannerAiFailedMsg: String
    // Multi-select Vault
    val selectAction: String
    val selectedCountLabel: (Int) -> String
    val selectAllLabel: String
    val clearSelectionLabel: String
    val deleteSelectedTitle: (Int) -> String
    val deleteSelectedConfirm: String
    val deletedCountMsg: (Int) -> String
    // In-document search
    val findInDocHint: String
    val searchDocDesc: String
    val pdfNoEmbeddedText: String
    val searchingDocText: String
    val noDocMatches: String
    // PDF Select & Copy + PdfCraft / WordCraft
    val copyTextAction: String
    val closeTextSheet: String
    val allPagesLabel: String
    val copyPageLabel: String
    val pdfTabPages: String
    val pdfTabAnnotate: String
    val pdfTabSign: String
    val pdfDuplicateLabel: String
    val pdfAddBlankLabel: String
    val pdfPageNumbersLabel: String
    val pdfWatermarkLabel: String
    val pdfPosTop: String
    val pdfPosCenter: String
    val pdfPosBottom: String
    val pdfTargetCurrent: String
    val pdfTargetAll: String
    val pdfApplyAnnotate: String
    val pdfSignHint: String
    val pdfSignClear: String
    val pdfSignApply: String
    val wordTabHome: String
    val wordTabInsert: String
    val wordTabOutline: String
    val wordTabFind: String
    val wordFindHint: String
    val wordReplaceHint: String
    val wordReplaceAll: String
    val wordReplacedMsg: (Int) -> String
    val wordNoHeadings: String
    val wordStatsLabel: (Int, Int) -> String
    val undoLabel: String
    val redoLabel: String
    // Landscape editing hint
    val landscapeTipMsg: String
    val landscapeRotateAction: String
    val portraitRotateAction: String
    val rotateAllLabel: String
    fun pageCountText(count: Int): String = if (count == 1) "1 $pageLabel" else "$count $pagesLabel"

    fun noSearchMatches(query: String): String = "$noSearchMatchesPrefix \"$query\""

    fun lineCountText(count: Int): String = "$count ${if (count == 1) lineLabel else linesUnit}"

    fun exifLabel(rawKey: String): String = when (rawKey) {
        "Dimensions" -> exifDimensions
        "Camera" -> exifCamera
        "Captured" -> exifCaptured
        "Orientation" -> exifOrientation
        "Size" -> exifSize
        else -> rawKey
    }
}

object StringsProvider {
    fun get(lang: AppLanguage): AppStrings = when (lang) {
        AppLanguage.EN -> English
        AppLanguage.ID -> Indonesian
    }

    private val English = object : AppStrings {
        override val appTitle = "VSE Files"
        override val appSubtitle = "View · Scan · Edit"
        override val scanDocument = "Scan Document"
        override val openAnyFile = "Open Any File"
        override val browseFolder = "Browse Folder"
        override val closeFolder = "Vault"
        override val folderLabel = "Device Folder"
        override val folderEmpty = "No files found in this folder."
        override val searchHint = "Search files..."
        override val filterAll = "All"
        override val filterScans = "Scans"
        override val filterFavorites = "Starred"
        override val emptyTitle = "Ready for documents & scans"
        override val emptySubtitle = "Scan paper into multi-page PDFs. Open Office, PDF, archives, and binary files offline."
        override val quickFormatsTitle = "Supported locally"
        override val recentDocuments = "Document Vault"
        override val pagesLabel = "pages"
        override val pageLabel = "page"
        override val scanBadge = "SCAN"
        override val scannerTitle = "Document Studio"
        override val singleShot = "Single"
        override val batchMode = "Batch"
        override val importPhoto = "Import"
        override val flashOn = "Flash on"
        override val flashOff = "Flash off"
        override val gridOn = "Grid on"
        override val gridOff = "Grid off"
        override val autoEdgeOn = "Auto edge"
        override val capture = "Capture"
        override val reviewQueue = "Edit"
        override val cameraPermissionTitle = "Camera access needed to scan"
        override val cameraPermissionBody = "Allow camera access to capture pages, or pick a photo from your gallery."
        override val grantPermission = "Allow Camera"
        override val openSettings = "App Settings"
        override val cropEnhanceTitle = "Crop & Enhance"
        override val autoDetect = "Edges"
        override val rotate90 = "Rotate"
        override val brightness = "Light"
        override val contrast = "Contrast"
        override val addPage = "+ Page"
        override val savePdf = "Save PDF"
        override val exportTitleHint = "Document title"
        override val savingPdf = "Building PDF..."
        override val discardScanTitle = "Discard active scan?"
        override val discardScanBody = "Discarding removes unsaved pages from this scan session."
        override val discard = "Discard"
        override val keepEditing = "Keep Editing"
        override val share = "Share"
        override val saveCopy = "Save Copy"
        override val savedCopyMsg = "Saved copy to device storage"
        override val rename = "Rename"
        override val delete = "Delete"
        override val cancel = "Cancel"
        override val confirm = "Save"
        override val favorite = "Star"
        override val back = "Back"
        override val sheetsLabel = "sheets"
        override val slidesLabel = "slides"
        override val speakerNotes = "Speaker Notes"
        override val searchInSheet = "Find cell text..."
        override val renderedView = "Formatted"
        override val sourceView = "Source"
        override val archiveEntries = "Archive Contents"
        override val binaryStrings = "Extracted Strings"
        override val hexInspector = "Hex & ASCII Inspector"
        override val lockedTitle = "Encrypted File"
        override val errorTitle = "Cannot Parse Structure"
        override val openHexInspector = "Inspect Raw Bytes"
        override val tryAnotherFile = "Open Another File"
        override val settingsTheme = "Appearance"
        override val settingsLang = "Language"
        override val lightMode = "Paper"
        override val darkMode = "Obsidian"
        override val filterName: (FilterPreset) -> String = { preset ->
            when (preset) {
                FilterPreset.ORIGINAL -> "Original"
                FilterPreset.MAGIC_COLOR -> "Magic"
                FilterPreset.GRAYSCALE -> "Gray"
                FilterPreset.CRISP_BW -> "B&W"
            }
        }
        override val noMatches = "No files match this filter."
        override val clearFilter = "Reset filter"
        override val cropModeLabel = "Crop"
        override val previewModeLabel = "Preview"
        override val applyingFilter = "Applying filter..."
        override val edgesLocked = "Edges locked"
        override val edgesSearching = "No document detected"
        override val formatSummaryPdf = "PDF  ·  Multi-page camera scans"
        override val formatSummaryWord = "DOCX / DOC / RTF  ·  Tables & styles"
        override val formatSummaryExcel = "XLSX / XLS / CSV  ·  Sheet grid"
        override val formatSummaryPpt = "PPTX / PPT  ·  Slides & notes"
        override val formatSummaryArchive = "ZIP / APK / EPUB  ·  Browse entries"
        override val formatSummaryBinary = "ANY FILE  ·  Images, code & hex"
        override val filterOtherLabel = "Other"
        override val documentFallbackTitle = "Document"
        override val docEmptyText = "Document has no readable blocks."
        override val sheetEmptyText = "This sheet is empty."
        override val slidesEmptyText = "No slides found."
        override val slidePrefix = "Slide"
        override val emptyCellText = "(empty)"
        override val linesUnit = "lines"
        override val previewTag = "preview"
        override val formatSignatureTitle = "Format Signature"
        override val previousPageDesc = "Previous"
        override val nextPageDesc = "Next"
        override val moreOptionsDesc = "More options"
        override val moveLeftDesc = "Move left"
        override val moveRightDesc = "Move right"
        override val entriesUnit = "entries"
        override val copiedMsg = "Copied to clipboard"
        override val deletePageTitle = "Remove active page?"
        override val deletePageBody = "This removes the selected page from the current scan."
        override val exifDimensions = "Dimensions"
        override val exifCamera = "Camera"
        override val exifCaptured = "Captured"
        override val exifOrientation = "Orientation"
        override val exifSize = "Size"
        override val localizeSystemMsg: (String) -> String = { it }
        override val toolsLabel = "Convert & Merge"
        override val toolsTitle = "PDF & Convert Studio"
        override val mergePdfTab = "Merge PDF"
        override val convertTab = "Convert File"
        override val pdfSplitTab = "Split & Compress"
        override val addPdfFromPhone = "Add PDF"
        override val mergeAction = "Merge PDFs"
        override val mergeNeedTwo = "Select 2 or more PDF files"
        override val totalPagesUnit = "pages total"
        override val convertFromLabel = "Source Document"
        override val convertToLabel = "Convert To"
        override val convertAction = "Convert Now"
        override val pickSourceFile = "Choose File"
        override val noConvertTargets = "Select a PDF, Word, Excel, PPT, Markdown, HTML, or image file."
        override val splitRangeHint = "Pages (e.g. 1-2, 4)"
        override val extractPagesAction = "Extract Pages"
        override val compressPdfAction = "Compress PDF"
        override val processingTool = "Processing..."
        override val toolDoneMsg = "Saved output to vault"
        override val editDoc = "Edit"
        override val doneEditing = "View"
        override val saveChanges = "Save"
        override val savedChangesMsg = "Saved changes to vault"
        override val addBlock = "+ Paragraph"
        override val addHeading = "+ Heading"
        override val addTableRow = "+ Row"
        override val addSlide = "+ Slide"
        override val cellFormulaHint = "Value or =SUM(...)"
        override val slideTitleLabel = "Slide content"
        override val pdfStampHint = "Page 1 stamp (optional)"
        override val applyPdfEdits = "Save PDF"
        override val editImageInStudio = "Crop & Filter"
        override val moveUpDesc = "Move up"
        override val moveDownDesc = "Move down"
        override val errorAccessTitle = "Access Denied"
        override val errorEmptyTitle = "Empty File"
        override val unsavedEditsTitle = "Discard unsaved edits?"
        override val unsavedEditsBody = "Leaving now discards edits made to this document."
        override val addColumn = "+ Col"
        override val removeRow = "- Row"
        override val addTable = "+ Table"
        override val deleteSlide = "Remove Slide"
        override val lineLabel = "line"
        override val invalidPdfMsg = "PDF is empty, corrupt, or encrypted"
        override val compressRasterNote = "Converts pages to JPEG · Best for scanned PDFs"
        override val pdfToolsMenuLabel = "PDF Tools"
        override val deleteFileTitle = "Delete from vault?"
        override val deleteFileConfirm = "Permanently deletes this file from your device:"
        override val applyCellLabel = "Apply cell"
        override val wordTableLabel = "Table"
        override val wordBulletLabel = "• Bullet"
        override val wordListLabel = "1. List"
        override val wordTextLabel = "Text"
        override val colPrefix = "Column"
        override val newSlideTitle = "New Slide"
        override val newSlideBullet = "Key point"
        override val slideTitleSuffix = "Title"
        override val splitNeedMultiPage = "Add a 2+ page PDF to split pages"
        override val splitPagesInputLabel = "PAGE RANGE"
        override val mergedFilenameLabel = "OUTPUT FILENAME"
        override val compressSmallHint = "Smallest"
        override val compressBalancedHint = "Balanced"
        override val compressSharpHint = "Sharper"
        override val noSearchMatchesPrefix = "No files matching"
        override val convertTabShort = "Convert"
        override val mergeTabShort = "Merge"
        override val pdfSplitTabShort = "Split"
        override val toolsLabelShort = "Convert"
        override val folderLabelShort = "Folder"
        override val scanShortLabel = "Scan"
        override val clearSearchLabel = "Clear search"
        override val mixedStyleFlattenNote = "Mixed bold/italic formatting — editing text flattens inline styles"
        override val settingsTitle = "Settings"
        override val settingsSubtitle = "Scanner, PDF & Display"
        override val settingsSectionGeneral = "APPEARANCE & LANGUAGE"
        override val settingsSectionScanner = "SCANNER"
        override val settingsSectionPdfTools = "PDF & CONVERT"
        override val settingsSectionReader = "VIEWER"
        override val settingsSectionStorage = "STORAGE & RESET"
        override val settingsSectionAbout = "ABOUT"
        override val settingsDefaultFilter = "Default scan filter"
        override val settingsAutoEdge = "Auto edge detection"
        override val settingsAutoEdgeDesc = "Lock document borders automatically in camera"
        override val settingsAutoCapture = "Auto capture on lock"
        override val settingsAutoCaptureDesc = "Snap photo automatically after borders hold steady"
        override val settingsGridDefault = "Camera grid overlay"
        override val settingsGridDefaultDesc = "Show 3×3 alignment lines in viewfinder"
        override val settingsScanPrefix = "Default scan filename prefix"
        override val settingsPdfPageSize = "PDF page size"
        override val settingsCompressQuality = "Default compression level"
        override val settingsExportDpi = "Scan export resolution"
        override val settingsAutoOpenOutput = "Auto-open tool output"
        override val settingsAutoOpenOutputDesc = "Open merged or converted file right after completion"
        override val settingsShowPptxNotes = "Show speaker notes"
        override val settingsShowPptxNotesDesc = "Display PowerPoint notes below slides by default"
        override val settingsClearCache = "Clear temporary cache"
        override val settingsClearCacheDesc = "Remove temporary previews without deleting vault files"
        override val settingsCacheClearedMsg: (String) -> String = { mb -> "Cleared $mb of temporary cache" }
        override val settingsResetDefaults = "Reset preferences"
        override val settingsResetDoneMsg = "Preferences restored to defaults"
        override val settingsVersionLabel = "Version ${BuildConfig.VERSION_NAME}"
        override val settingsOfflineNote = "Local processing · Camera permission only (AI scan uses Play Services)"
        override val settingsOpenDesc = "Settings"
        override val settingsScannerEngine = "Scanner engine"
        override val scannerEngineAiLabel = "AI (ML Kit)"
        override val scannerEngineClassicLabel = "Offline (CameraX)"
        override val scannerEngineAiDesc = "AI edge detection, shadow & finger cleanup (needs Play Services)"
        override val scannerAiSavedMsg = "AI scan saved to vault"
        override val scannerAiFailedMsg = "AI scanner unavailable — opening Classic Offline scanner"
        override val selectAction = "Select"
        override val selectedCountLabel: (Int) -> String = { n -> "$n selected" }
        override val selectAllLabel = "Select all"
        override val clearSelectionLabel = "Clear"
        override val deleteSelectedTitle: (Int) -> String = { n -> if (n == 1) "Delete 1 file?" else "Delete $n files?" }
        override val deleteSelectedConfirm = "Selected files will be permanently deleted from your device."
        override val deletedCountMsg: (Int) -> String = { n -> if (n == 1) "Deleted 1 file" else "Deleted $n files" }
        override val findInDocHint = "Find in document..."
        override val searchDocDesc = "Search text"
        override val pdfNoEmbeddedText = "No searchable text (scanned PDF)"
        override val searchingDocText = "Indexing text..."
        override val noDocMatches = "0 matches"
        override val copyTextAction = "Select Text"
        override val closeTextSheet = "PDF View"
        override val allPagesLabel = "All pages"
        override val copyPageLabel = "Copy text"
        override val pdfTabPages = "Pages"
        override val pdfTabAnnotate = "Stamp"
        override val pdfTabSign = "Sign"
        override val pdfDuplicateLabel = "Duplicate"
        override val pdfAddBlankLabel = "+ Blank"
        override val pdfPageNumbersLabel = "Page #"
        override val pdfWatermarkLabel = "Watermark"
        override val pdfPosTop = "Top"
        override val pdfPosCenter = "Center"
        override val pdfPosBottom = "Bottom"
        override val pdfTargetCurrent = "Page 1"
        override val pdfTargetAll = "All"
        override val pdfApplyAnnotate = "Apply stamp"
        override val pdfSignHint = "Draw your signature below"
        override val pdfSignClear = "Clear"
        override val pdfSignApply = "Attach to page"
        override val wordTabHome = "Home"
        override val wordTabInsert = "Insert"
        override val wordTabOutline = "Outline"
        override val wordTabFind = "Find"
        override val wordFindHint = "Find text..."
        override val wordReplaceHint = "Replace with..."
        override val wordReplaceAll = "Replace All"
        override val wordReplacedMsg: (Int) -> String = { n -> "Replaced $n match(es)" }
        override val wordNoHeadings = "Add H1/H2/H3 headings to see document outline."
        override val wordStatsLabel: (Int, Int) -> String = { w, c -> "$w words · $c chars" }
        override val undoLabel = "Undo"
        override val redoLabel = "Redo"
        override val landscapeTipMsg = "Rotate to landscape for a wider editing workspace"
        override val landscapeRotateAction = "Landscape"
        override val portraitRotateAction = "Portrait"
        override val rotateAllLabel = "Rotate All"
    }

    private val Indonesian = object : AppStrings {
        override val appTitle = "VSE Files"
        override val appSubtitle = "Lihat · Pindai · Edit"
        override val scanDocument = "Pindai Dokumen"
        override val openAnyFile = "Buka File"
        override val browseFolder = "Jelajah Folder"
        override val closeFolder = "Brankas"
        override val folderLabel = "Folder Perangkat"
        override val folderEmpty = "Tidak ada file di folder ini."
        override val searchHint = "Cari file..."
        override val filterAll = "Semua"
        override val filterScans = "Hasil Scan"
        override val filterFavorites = "Favorit"
        override val emptyTitle = "Siap memindai & membuka file"
        override val emptySubtitle = "Pindai kertas jadi PDF multi-halaman. Buka Office, PDF, arsip, dan biner secara offline."
        override val quickFormatsTitle = "Format didukung offline"
        override val recentDocuments = "Brankas Dokumen"
        override val pagesLabel = "hal"
        override val pageLabel = "hal"
        override val scanBadge = "SCAN"
        override val scannerTitle = "Studio Pindai"
        override val singleShot = "Tunggal"
        override val batchMode = "Banyak"
        override val importPhoto = "Galeri"
        override val flashOn = "Kilat aktif"
        override val flashOff = "Kilat mati"
        override val gridOn = "Garis aktif"
        override val gridOff = "Garis mati"
        override val autoEdgeOn = "Deteksi tepi"
        override val capture = "Potret"
        override val reviewQueue = "Edit"
        override val cameraPermissionTitle = "Izin kamera diperlukan"
        override val cameraPermissionBody = "Izinkan kamera untuk memindai halaman, atau impor foto dari galeri."
        override val grantPermission = "Izinkan Kamera"
        override val openSettings = "Pengaturan"
        override val cropEnhanceTitle = "Potong & Pertajam"
        override val autoDetect = "Tepi"
        override val rotate90 = "Putar"
        override val brightness = "Cerah"
        override val contrast = "Kontras"
        override val addPage = "+ Halaman"
        override val savePdf = "Simpan PDF"
        override val exportTitleHint = "Judul dokumen"
        override val savingPdf = "Menyusun PDF..."
        override val discardScanTitle = "Batalkan pindai?"
        override val discardScanBody = "Membatalkan sesi ini menghapus halaman yang belum disimpan."
        override val discard = "Buang"
        override val keepEditing = "Lanjut Edit"
        override val share = "Bagikan"
        override val saveCopy = "Simpan Salinan"
        override val savedCopyMsg = "Salinan tersimpan di penyimpanan HP"
        override val rename = "Ubah Nama"
        override val delete = "Hapus"
        override val cancel = "Batal"
        override val confirm = "Simpan"
        override val favorite = "Favorit"
        override val back = "Kembali"
        override val sheetsLabel = "lembar"
        override val slidesLabel = "slide"
        override val speakerNotes = "Catatan Pembicara"
        override val searchInSheet = "Cari isi sel..."
        override val renderedView = "Tampilan Rapi"
        override val sourceView = "Kode Sumber"
        override val archiveEntries = "Isi Arsip"
        override val binaryStrings = "Teks Terbaca"
        override val hexInspector = "Inspektor Hex & ASCII"
        override val lockedTitle = "File Terenkripsi"
        override val errorTitle = "Struktur Tidak Terbaca"
        override val openHexInspector = "Lihat Byte Mentah"
        override val tryAnotherFile = "Buka File Lain"
        override val settingsTheme = "Tampilan"
        override val settingsLang = "Bahasa"
        override val lightMode = "Kertas"
        override val darkMode = "Gelap"
        override val filterName: (FilterPreset) -> String = { preset ->
            when (preset) {
                FilterPreset.ORIGINAL -> "Asli"
                FilterPreset.MAGIC_COLOR -> "Ajaib"
                FilterPreset.GRAYSCALE -> "Abu-abu"
                FilterPreset.CRISP_BW -> "Hitam/Putih"
            }
        }
        override val noMatches = "Tidak ada dokumen yang cocok."
        override val clearFilter = "Reset filter"
        override val cropModeLabel = "Potong"
        override val previewModeLabel = "Pratinjau"
        override val applyingFilter = "Memproses filter..."
        override val edgesLocked = "Tepi terkunci"
        override val edgesSearching = "Dokumen belum terdeteksi"
        override val formatSummaryPdf = "PDF  ·  Pindai multi-halaman"
        override val formatSummaryWord = "DOCX / DOC / RTF  ·  Tabel & gaya"
        override val formatSummaryExcel = "XLSX / XLS / CSV  ·  Lembar kerja"
        override val formatSummaryPpt = "PPTX / PPT  ·  Slide & catatan"
        override val formatSummaryArchive = "ZIP / APK / EPUB  ·  Isi arsip"
        override val formatSummaryBinary = "SEMUA FILE  ·  Gambar, kode & hex"
        override val filterOtherLabel = "Lainnya"
        override val documentFallbackTitle = "Dokumen"
        override val docEmptyText = "Dokumen tidak memiliki teks terbaca."
        override val sheetEmptyText = "Lembar ini kosong."
        override val slidesEmptyText = "Slide tidak ditemukan."
        override val slidePrefix = "Slide"
        override val emptyCellText = "(kosong)"
        override val linesUnit = "baris"
        override val previewTag = "pratinjau"
        override val formatSignatureTitle = "Tanda Format"
        override val previousPageDesc = "Sebelumnya"
        override val nextPageDesc = "Berikutnya"
        override val moreOptionsDesc = "Opsi lainnya"
        override val moveLeftDesc = "Geser kiri"
        override val moveRightDesc = "Geser kanan"
        override val entriesUnit = "entri"
        override val copiedMsg = "Disalin ke papan klip"
        override val deletePageTitle = "Hapus halaman ini?"
        override val deletePageBody = "Tindakan ini menghapus halaman aktif dari sesi pindai."
        override val exifDimensions = "Dimensi"
        override val exifCamera = "Kamera"
        override val exifCaptured = "Diambil"
        override val exifOrientation = "Orientasi"
        override val exifSize = "Ukuran"
        override val localizeSystemMsg: (String) -> String = { msg ->
            when {
                msg.startsWith("Missing word/document.xml") -> "Berkas word/document.xml hilang dari paket DOCX."
                msg.startsWith("Missing xl/workbook.xml") -> "Berkas xl/workbook.xml hilang dari paket XLSX."
                msg.startsWith("Not a valid ZIP/DOCX") -> "Bukan arsip ZIP/DOCX yang valid."
                msg.contains("storage permission denied", ignoreCase = true) -> "File tidak dapat dibaca: izin penyimpanan ditolak untuk jalur ini."
                msg.contains("source stream could not be opened", ignoreCase = true) -> "File tidak dapat dibaca: aliran sumber tidak dapat dibuka."
                msg.contains("streaming safety limit", ignoreCase = true) -> "Ukuran file melampaui batas aman 64 MB."
                msg.startsWith("Unable to read file") -> "File tidak dapat dibaca."
                msg.startsWith("This file is empty") -> "File kosong (0 byte)."
                msg.startsWith("Unable to render PDF") -> "Struktur PDF rusak atau tidak terbaca."
                msg.startsWith("This PDF is password-protected") -> "PDF dilindungi kata sandi."
                msg.startsWith("Image header is unreadable") -> "Header gambar tidak terbaca."
                msg.startsWith("Unsafe archive entry") -> "Entri arsip tidak aman dilewati demi keamanan."
                msg.startsWith("Already compact") -> msg.replace("Already compact", "Sudah ringkas").replace("kept original size", "ukuran asli dipertahankan")
                msg.startsWith("Rendered first") -> {
                    val nums = Regex("\\d+").findAll(msg).map { it.value }.toList()
                    if (nums.size >= 2) "Menampilkan ${nums[0]} dari ${nums[1]} halaman agar PDF tetap ringan."
                    else "Menampilkan halaman awal agar PDF tetap ringan."
                }
                msg.startsWith("Merged ") -> msg.replace("Merged ", "Berhasil menggabungkan ").replace(" pages", " halaman")
                else -> msg
            }
        }
        override val toolsLabel = "Konversi & Gabung"
        override val toolsTitle = "Studio PDF & Konversi"
        override val mergePdfTab = "Gabung PDF"
        override val convertTab = "Konversi File"
        override val pdfSplitTab = "Pisah & Perkecil"
        override val addPdfFromPhone = "Tambah PDF"
        override val mergeAction = "Gabung PDF"
        override val mergeNeedTwo = "Pilih minimal 2 file PDF"
        override val totalPagesUnit = "total halaman"
        override val convertFromLabel = "Dokumen Sumber"
        override val convertToLabel = "Ubah Format Ke"
        override val convertAction = "Konversi Sekarang"
        override val pickSourceFile = "Pilih File"
        override val noConvertTargets = "Pilih PDF, Word, Excel, PPT, Markdown, HTML, atau gambar."
        override val splitRangeHint = "Halaman (mis. 1-2, 4)"
        override val extractPagesAction = "Ekstrak Halaman"
        override val compressPdfAction = "Perkecil PDF"
        override val processingTool = "Memproses..."
        override val toolDoneMsg = "Hasil tersimpan di brankas"
        override val editDoc = "Edit"
        override val doneEditing = "Lihat"
        override val saveChanges = "Simpan"
        override val savedChangesMsg = "Perubahan tersimpan ke brankas"
        override val addBlock = "+ Paragraf"
        override val addHeading = "+ Judul"
        override val addTableRow = "+ Baris"
        override val addSlide = "+ Slide"
        override val cellFormulaHint = "Isi sel atau =SUM(...)"
        override val slideTitleLabel = "Teks slide"
        override val pdfStampHint = "Stempel hal. 1 (opsional)"
        override val applyPdfEdits = "Simpan PDF"
        override val editImageInStudio = "Potong & Filter"
        override val moveUpDesc = "Naik"
        override val moveDownDesc = "Turun"
        override val errorAccessTitle = "Akses Ditolak"
        override val errorEmptyTitle = "File Kosong"
        override val unsavedEditsTitle = "Buang perubahan?"
        override val unsavedEditsBody = "Keluar sekarang akan membuang perubahan yang belum disimpan."
        override val addColumn = "+ Kolom"
        override val removeRow = "- Baris"
        override val addTable = "+ Tabel"
        override val deleteSlide = "Hapus Slide"
        override val lineLabel = "baris"
        override val invalidPdfMsg = "PDF kosong, rusak, atau terenkripsi"
        override val compressRasterNote = "Konversi halaman ke JPEG · Terbaik untuk hasil scan"
        override val pdfToolsMenuLabel = "Alat PDF"
        override val deleteFileTitle = "Hapus dari brankas?"
        override val deleteFileConfirm = "File ini akan dihapus permanen dari perangkat:"
        override val applyCellLabel = "Terapkan sel"
        override val wordTableLabel = "Tabel"
        override val wordBulletLabel = "• Poin"
        override val wordListLabel = "1. Daftar"
        override val wordTextLabel = "Teks"
        override val colPrefix = "Kolom"
        override val newSlideTitle = "Slide Baru"
        override val newSlideBullet = "Poin utama"
        override val slideTitleSuffix = "Judul"
        override val splitNeedMultiPage = "Pilih PDF minimal 2 halaman untuk dipisah"
        override val splitPagesInputLabel = "RENTANG HALAMAN"
        override val mergedFilenameLabel = "NAMA FILE HASIL"
        override val compressSmallHint = "Terkecil"
        override val compressBalancedHint = "Seimbang"
        override val compressSharpHint = "Tajam"
        override val noSearchMatchesPrefix = "Tidak ada file untuk"
        override val convertTabShort = "Konversi"
        override val mergeTabShort = "Gabung"
        override val pdfSplitTabShort = "Pisah"
        override val toolsLabelShort = "Konversi"
        override val folderLabelShort = "Folder"
        override val scanShortLabel = "Pindai"
        override val clearSearchLabel = "Hapus pencarian"
        override val mixedStyleFlattenNote = "Campuran gaya tebal/miring — mengedit teks akan meratakan gaya"
        override val settingsTitle = "Pengaturan"
        override val settingsSubtitle = "Pemindai, PDF & Tampilan"
        override val settingsSectionGeneral = "TAMPILAN & BAHASA"
        override val settingsSectionScanner = "PEMINDAI"
        override val settingsSectionPdfTools = "PDF & KONVERSI"
        override val settingsSectionReader = "PENAMPIL DOKUMEN"
        override val settingsSectionStorage = "PENYIMPANAN & RESET"
        override val settingsSectionAbout = "TENTANG"
        override val settingsDefaultFilter = "Filter pindai bawaan"
        override val settingsAutoEdge = "Deteksi tepi otomatis"
        override val settingsAutoEdgeDesc = "Kunci bingkai dokumen secara otomatis di kamera"
        override val settingsAutoCapture = "Potret otomatis saat terkunci"
        override val settingsAutoCaptureDesc = "Ambil foto otomatis saat bingkai dokumen stabil"
        override val settingsGridDefault = "Garis kisi kamera"
        override val settingsGridDefaultDesc = "Tampilkan garis bantu 3×3 di layar kamera"
        override val settingsScanPrefix = "Awalan nama file hasil scan"
        override val settingsPdfPageSize = "Ukuran halaman PDF"
        override val settingsCompressQuality = "Tingkat kompresi bawaan"
        override val settingsExportDpi = "Resolusi ekspor scan"
        override val settingsAutoOpenOutput = "Buka hasil otomatis"
        override val settingsAutoOpenOutputDesc = "Langsung buka file hasil gabung atau konversi"
        override val settingsShowPptxNotes = "Tampilkan catatan pembicara"
        override val settingsShowPptxNotesDesc = "Munculkan catatan di bawah slide PPT secara bawaan"
        override val settingsClearCache = "Bersihkan cache sementara"
        override val settingsClearCacheDesc = "Hapus pratinjau sementara tanpa menghapus file brankas"
        override val settingsCacheClearedMsg: (String) -> String = { mb -> "Cache dibersihkan ($mb)" }
        override val settingsResetDefaults = "Reset pengaturan"
        override val settingsResetDoneMsg = "Pengaturan dikembalikan ke bawaan"
        override val settingsVersionLabel = "Versi ${BuildConfig.VERSION_NAME}"
        override val settingsOfflineNote = "Pemrosesan lokal · Hanya izin kamera (scan AI via Play Services)"
        override val settingsOpenDesc = "Pengaturan"
        override val settingsScannerEngine = "Mesin pemindai"
        override val scannerEngineAiLabel = "AI (ML Kit)"
        override val scannerEngineClassicLabel = "Offline (CameraX)"
        override val scannerEngineAiDesc = "Deteksi tepi AI, hapus bayangan & jari otomatis (butuh Play Services)"
        override val scannerAiSavedMsg = "Hasil scan AI tersimpan di brankas"
        override val scannerAiFailedMsg = "Pemindai AI tidak tersedia — membuka pemindai Offline Klasik"
        override val selectAction = "Pilih"
        override val selectedCountLabel: (Int) -> String = { n -> "$n dipilih" }
        override val selectAllLabel = "Pilih semua"
        override val clearSelectionLabel = "Batal"
        override val deleteSelectedTitle: (Int) -> String = { n -> "Hapus $n file?" }
        override val deleteSelectedConfirm = "File yang dipilih akan dihapus permanen dari perangkat."
        override val deletedCountMsg: (Int) -> String = { n -> "$n file berhasil dihapus" }
        override val findInDocHint = "Cari dalam dokumen..."
        override val searchDocDesc = "Cari teks"
        override val pdfNoEmbeddedText = "Tidak ada teks terbaca (PDF hasil scan)"
        override val searchingDocText = "Memindai teks..."
        override val noDocMatches = "0 hasil"
        override val copyTextAction = "Salin Teks"
        override val closeTextSheet = "Tampilan PDF"
        override val allPagesLabel = "Semua hal"
        override val copyPageLabel = "Salin teks"
        override val pdfTabPages = "Halaman"
        override val pdfTabAnnotate = "Stempel"
        override val pdfTabSign = "Tanda Tangan"
        override val pdfDuplicateLabel = "Duplikat"
        override val pdfAddBlankLabel = "+ Kosong"
        override val pdfPageNumbersLabel = "No. Hal"
        override val pdfWatermarkLabel = "Watermark"
        override val pdfPosTop = "Atas"
        override val pdfPosCenter = "Tengah"
        override val pdfPosBottom = "Bawah"
        override val pdfTargetCurrent = "Hal 1"
        override val pdfTargetAll = "Semua"
        override val pdfApplyAnnotate = "Pasang stempel"
        override val pdfSignHint = "Gambar tanda tangan di area bawah"
        override val pdfSignClear = "Hapus"
        override val pdfSignApply = "Tempel ke hal"
        override val wordTabHome = "Beranda"
        override val wordTabInsert = "Sisipkan"
        override val wordTabOutline = "Navigasi"
        override val wordTabFind = "Cari"
        override val wordFindHint = "Cari teks..."
        override val wordReplaceHint = "Ganti dengan..."
        override val wordReplaceAll = "Ganti Semua"
        override val wordReplacedMsg: (Int) -> String = { n -> "$n kata diganti" }
        override val wordNoHeadings = "Tambahkan judul H1/H2/H3 untuk melihat daftar isi."
        override val wordStatsLabel: (Int, Int) -> String = { w, c -> "$w kata · $c kar" }
        override val undoLabel = "Urungkan"
        override val redoLabel = "Ulangi"
        override val landscapeTipMsg = "Putar ke landscape untuk ruang edit lebih lega"
        override val landscapeRotateAction = "Landscape"
        override val portraitRotateAction = "Potret"
        override val rotateAllLabel = "Putar Semua"
    }
}
