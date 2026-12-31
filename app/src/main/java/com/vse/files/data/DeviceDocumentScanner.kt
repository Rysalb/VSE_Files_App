package com.vse.files.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.vse.files.domain.DeviceDocFilterRules
import com.vse.files.domain.FileTypeClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

private fun stableDocId(key: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
    val hex = buildString(16) {
        for (i in 0 until 8) append("%02x".format(digest[i]))
    }
    return "dev_$hex"
}

/**
 * Discovers PDF, Word, Excel, PowerPoint, and text documents directly from device storage
 * (MediaStore.Files + Download/Documents/WhatsApp Documents when All Files Access is granted).
 * 100% local on-device, zero network activity.
 */
object DeviceDocumentScanner {

    fun hasAllFilesAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun openAllFilesAccessSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val specific = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching { context.startActivity(specific); true }.getOrDefault(false)
            if (!launched) {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        } else {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    suspend fun scanDeviceDocuments(context: Context, maxItems: Int = 800): List<LibraryEntry> =
        withContext(Dispatchers.IO) {
            val byPath = LinkedHashMap<String, LibraryEntry>()
            val hasAccess = hasAllFilesAccess(context)

            // 1. Query MediaStore.Files (works on API 26–35; sees all docs once access granted)
            runCatching {
                val uri = MediaStore.Files.getContentUri("external")
                val projection = arrayOf(
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.DISPLAY_NAME,
                    MediaStore.Files.FileColumns.SIZE,
                    MediaStore.Files.FileColumns.DATE_MODIFIED,
                    MediaStore.Files.FileColumns.MIME_TYPE,
                    MediaStore.Files.FileColumns.DATA
                )
                val sort = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                context.contentResolver.query(uri, projection, null, null, sort)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                    val nameIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val modIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val mimeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    val dataIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)

                    while (cursor.moveToNext() && byPath.size < maxItems) {
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                        if (!DeviceDocFilterRules.isSupportedDocumentName(name)) continue
                        val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                        if (size <= 0L) continue
                        val path = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                        if (path.contains("/Android/data/") || path.contains("/.trashed", true)) continue
                        val rowId = if (idIdx >= 0) cursor.getLong(idIdx) else -1L
                        val modSec = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null

                        val contentUri = if (rowId > 0L) {
                            Uri.withAppendedPath(uri, rowId.toString()).toString()
                        } else if (path.isNotBlank()) {
                            Uri.fromFile(File(path)).toString()
                        } else {
                            continue
                        }
                        val key = path.ifBlank { contentUri }
                        if (key in byPath) continue
                        val fmt = FileTypeClassifier.classify(name, ByteArray(0), emptySet(), mime)
                        byPath[key] = LibraryEntry(
                            id = stableDocId(key),
                            title = name,
                            uriString = contentUri,
                            format = fmt,
                            sizeBytes = size,
                            pageCount = 1,
                            isScanned = false,
                            isFavorite = false,
                            updatedAtMs = if (modSec > 0L) modSec * 1000L else System.currentTimeMillis()
                        )
                    }
                }
            }

            // 2. When All Files Access is granted, also walk common user folders for unindexed docs (e.g. WhatsApp / Downloads)
            if (hasAccess && byPath.size < maxItems) {
                val root = Environment.getExternalStorageDirectory()
                val roots = listOf(
                    File(root, "Download"),
                    File(root, "Documents"),
                    File(root, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents"),
                    File(root, "WhatsApp/Media/WhatsApp Documents"),
                    File(root, "Telegram/Telegram Documents")
                )
                fun walkDir(dir: File, depth: Int) {
                    if (depth > 3 || byPath.size >= maxItems) return
                    val children = runCatching { dir.listFiles() }.getOrNull() ?: return
                    for (f in children) {
                        if (byPath.size >= maxItems) break
                        if (f.name.startsWith(".")) continue
                        if (f.isDirectory) {
                            walkDir(f, depth + 1)
                        } else if (f.isFile && f.length() > 0L && DeviceDocFilterRules.isSupportedDocumentName(f.name)) {
                            val abs = f.absolutePath
                            if (abs !in byPath) {
                                val fmt = FileTypeClassifier.classify(f.name, ByteArray(0), emptySet(), null)
                                byPath[abs] = LibraryEntry(
                                    id = stableDocId(abs),
                                    title = f.name,
                                    uriString = Uri.fromFile(f).toString(),
                                    format = fmt,
                                    sizeBytes = f.length(),
                                    pageCount = 1,
                                    isScanned = false,
                                    isFavorite = false,
                                    updatedAtMs = f.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                                )
                            }
                        }
                    }
                }
                roots.filter { it.exists() && it.isDirectory }.forEach { walkDir(it, 0) }
            }

            byPath.values.sortedByDescending { it.updatedAtMs }
        }
}
