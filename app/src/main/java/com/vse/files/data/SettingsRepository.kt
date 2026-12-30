package com.vse.files.data

import android.content.Context
import com.vse.files.domain.FilterPreset
import java.io.File
import java.util.Locale

enum class AppLanguage {
    EN,
    ID
}

enum class AppThemeMode {
    LIGHT,
    DARK
}

enum class ScannerEngine {
    ML_KIT_AI,
    CLASSIC_OFFLINE
}

enum class PdfPageSize(val widthPt: Float, val heightPt: Float, val label: String) {
    A4(595f, 842f, "A4"),
    LETTER(612f, 792f, "Letter"),
    LEGAL(612f, 1008f, "Legal"),
    FIT_IMAGE(0f, 0f, "Fit")
}

enum class ExportDpi(val dpi: Int, val maxEdgePx: Int, val label: String) {
    STANDARD_150(150, 1754, "150 DPI"),
    HIGH_220(220, 2380, "220 DPI"),
    PRINT_300(300, 3000, "300 DPI")
}

data class UserSettings(
    val scannerEngine: ScannerEngine = ScannerEngine.ML_KIT_AI,
    val defaultScanFilter: FilterPreset = FilterPreset.MAGIC_COLOR,
    val autoEdgeDefault: Boolean = true,
    val autoCaptureOnLock: Boolean = false,
    val showGridDefault: Boolean = true,
    val scanFilenamePrefix: String = "Scan",
    val defaultPdfPageSize: PdfPageSize = PdfPageSize.A4,
    val defaultCompressQuality: Int = 72,
    val exportDpi: ExportDpi = ExportDpi.STANDARD_150,
    val autoOpenToolOutput: Boolean = true,
    val showPptxNotes: Boolean = true
)

class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences("vse_settings", Context.MODE_PRIVATE)

    fun loadLanguage(): AppLanguage {
        val saved = prefs.getString("lang", null)
        if (saved != null) {
            return runCatching { AppLanguage.valueOf(saved) }.getOrDefault(AppLanguage.EN)
        }
        val sys = Locale.getDefault().language
        return if (sys == "in" || sys == "id") AppLanguage.ID else AppLanguage.EN
    }

    fun saveLanguage(lang: AppLanguage) {
        prefs.edit().putString("lang", lang.name).apply()
    }

    fun loadThemeMode(): AppThemeMode {
        val saved = prefs.getString("theme", AppThemeMode.LIGHT.name)
        return runCatching { AppThemeMode.valueOf(saved ?: AppThemeMode.LIGHT.name) }
            .getOrDefault(AppThemeMode.LIGHT)
    }

    fun saveThemeMode(mode: AppThemeMode) {
        prefs.edit().putString("theme", mode.name).apply()
    }

    fun loadFolderTreeUri(): String? = prefs.getString("folder_tree_uri", null)?.takeIf { it.isNotBlank() }

    fun saveFolderTreeUri(uriString: String?) {
        prefs.edit().putString("folder_tree_uri", uriString ?: "").apply()
    }

    fun loadUserSettings(): UserSettings {
        val engine = runCatching {
            ScannerEngine.valueOf(prefs.getString("scanner_engine", ScannerEngine.ML_KIT_AI.name)!!)
        }.getOrDefault(ScannerEngine.ML_KIT_AI)
        val filter = runCatching {
            FilterPreset.valueOf(prefs.getString("default_scan_filter", FilterPreset.MAGIC_COLOR.name)!!)
        }.getOrDefault(FilterPreset.MAGIC_COLOR)
        val pageSize = runCatching {
            PdfPageSize.valueOf(prefs.getString("pdf_page_size", PdfPageSize.A4.name)!!)
        }.getOrDefault(PdfPageSize.A4)
        val dpi = runCatching {
            ExportDpi.valueOf(prefs.getString("export_dpi", ExportDpi.STANDARD_150.name)!!)
        }.getOrDefault(ExportDpi.STANDARD_150)
        val rawPrefix = prefs.getString("scan_prefix", "Scan").orEmpty()
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "")
            .take(24)
        return UserSettings(
            scannerEngine = engine,
            defaultScanFilter = filter,
            autoEdgeDefault = prefs.getBoolean("auto_edge_default", true),
            autoCaptureOnLock = prefs.getBoolean("auto_capture_on_lock", false),
            showGridDefault = prefs.getBoolean("show_grid_default", true),
            scanFilenamePrefix = rawPrefix.ifBlank { "Scan" },
            defaultPdfPageSize = pageSize,
            defaultCompressQuality = prefs.getInt("default_compress_quality", 72).coerceIn(45, 92),
            exportDpi = dpi,
            autoOpenToolOutput = prefs.getBoolean("auto_open_tool_output", true),
            showPptxNotes = prefs.getBoolean("show_pptx_notes", true)
        )
    }

    fun saveUserSettings(settings: UserSettings) {
        val safePrefix = settings.scanFilenamePrefix
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "")
            .take(24)
            .ifBlank { "Scan" }
        prefs.edit()
            .putString("scanner_engine", settings.scannerEngine.name)
            .putString("default_scan_filter", settings.defaultScanFilter.name)
            .putBoolean("auto_edge_default", settings.autoEdgeDefault)
            .putBoolean("auto_capture_on_lock", settings.autoCaptureOnLock)
            .putBoolean("show_grid_default", settings.showGridDefault)
            .putString("scan_prefix", safePrefix)
            .putString("pdf_page_size", settings.defaultPdfPageSize.name)
            .putInt("default_compress_quality", settings.defaultCompressQuality.coerceIn(45, 92))
            .putString("export_dpi", settings.exportDpi.name)
            .putBoolean("auto_open_tool_output", settings.autoOpenToolOutput)
            .putBoolean("show_pptx_notes", settings.showPptxNotes)
            .apply()
    }

    fun resetUserSettings(): UserSettings {
        val defaults = UserSettings()
        saveUserSettings(defaults)
        return defaults
    }

    fun clearTempCache(context: Context): Long {
        var freed = 0L
        fun deleteRec(dir: File?) {
            if (dir == null || !dir.exists()) return
            dir.listFiles()?.forEach { f ->
                if (f.isDirectory) {
                    deleteRec(f)
                    f.delete()
                } else {
                    val sz = f.length()
                    if (f.delete()) freed += sz
                }
            }
        }
        deleteRec(context.cacheDir)
        return freed
    }
}
