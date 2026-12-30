package com.vse.files.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.FileFormatCategory
import com.vse.files.domain.FileTypeClassifier
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.domain.TrashRetentionRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

data class LibraryEntry(
    val id: String,
    val title: String,
    val uriString: String,
    val format: DetectedFormat,
    val sizeBytes: Long,
    val pageCount: Int = 1,
    val isScanned: Boolean = false,
    val isFavorite: Boolean = false,
    val hasParseError: Boolean = false,
    val thumbnailPath: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val category: FileFormatCategory get() = format.category
}

data class TrashEntry(
    val entry: LibraryEntry,
    val deletedAtMs: Long
) {
    fun daysRemaining(nowMs: Long = System.currentTimeMillis()): Int =
        TrashRetentionRules.daysRemaining(deletedAtMs, nowMs)
}

/**
 * Local JSON-backed document & scan vault stored in app-private filesDir/vault/.
 * Includes a 30-day Recycle Bin (soft delete, restore, permanent delete & auto-purge).
 */
class LibraryRepository(private val context: Context) {

    private val vaultDir: File = File(context.filesDir, "vault").apply { mkdirs() }
    private val scansDir: File = File(vaultDir, "scans").apply { mkdirs() }
    private val importsDir: File = File(vaultDir, "imports").apply { mkdirs() }
    private val thumbsDir: File = File(vaultDir, "thumbs").apply { mkdirs() }
    private val trashDir: File = File(vaultDir, "trash").apply { mkdirs() }
    private val indexFile: File = File(vaultDir, "library.json")
    private val backupIndexFile: File = File(vaultDir, "library.json.bak")
    private val trashIndexFile: File = File(vaultDir, "trash.json")
    private val backupTrashIndexFile: File = File(vaultDir, "trash.json.bak")
    private val repoMutex = Mutex()

    @Volatile
    var lastCorruptIndexNotice: String? = null
        private set

    fun consumeCorruptIndexNotice(): String? {
        val msg = lastCorruptIndexNotice
        lastCorruptIndexNotice = null
        return msg
    }

    fun allocateScanOutputFiles(docId: String): Pair<File, File> {
        val pdfFile = File(scansDir, "$docId.pdf")
        val thumbFile = File(thumbsDir, "$docId.jpg")
        return pdfFile to thumbFile
    }

    fun allocateCaptureTempFile(pageId: String): File {
        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
        return File(dir, "$pageId.jpg")
    }

    fun allocateToolOutputFiles(prefix: String, ext: String, isPdf: Boolean): Pair<File, File?> {
        val id = "${prefix}_${System.currentTimeMillis()}"
        val cleanExt = ext.trimStart('.').lowercase().ifBlank { "bin" }
        val dir = if (isPdf) scansDir else importsDir
        val outFile = File(dir, "$id.$cleanExt")
        val thumbFile = if (isPdf) File(thumbsDir, "$id.jpg") else null
        return outFile to thumbFile
    }

    suspend fun resolveLocalFileOrCopy(uriString: String, fallbackName: String = "input.bin"): File? =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                val f = File(uri.path!!)
                if (f.exists()) return@withContext f
            }
            val safe = fallbackName.replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(48).ifBlank { "input.bin" }
            val cacheDir = File(context.cacheDir, "tool_inputs").apply { mkdirs() }
            cacheDir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(16)?.forEach { it.delete() }
            val temp = File(cacheDir, "${System.currentTimeMillis()}_$safe")
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { ins ->
                    FileOutputStream(temp).use { out ->
                        UniversalFileLoader.copyStreamBounded(ins, out)
                    }
                } ?: return@runCatching false
                true
            }.getOrDefault(false)
            if (copied && temp.exists()) temp else null
        }

    suspend fun saveEditedBytesAndUpsert(
        sourceUriString: String,
        originalFileName: String,
        targetFormat: DetectedFormat,
        targetExt: String,
        writeToFile: suspend (File) -> Int
    ): Pair<LibraryEntry, File> = withContext(Dispatchers.IO) {
        val entries = loadEntries()
        val existing = entries.firstOrNull { it.uriString == sourceUriString }
        val baseTitle = (existing?.title ?: originalFileName).substringBeforeLast('.').ifBlank { "Edited" }
        val cleanExt = targetExt.trimStart('.').lowercase()
        val finalTitle = uniqueDisplayTitle(entries, "$baseTitle.$cleanExt", excludeId = existing?.id)

        val existingFile = existing?.uriString?.takeIf { it.startsWith("file://") }?.let {
            File(Uri.parse(it).path.orEmpty())
        }
        val canOverwriteInVault = existingFile != null &&
            existingFile.absolutePath.startsWith(vaultDir.absolutePath) &&
            existingFile.extension.equals(cleanExt, ignoreCase = true)

        val destFile = if (canOverwriteInVault && existingFile != null) {
            existingFile
        } else {
            val safeBase = baseTitle.replace(Regex("[^A-Za-z0-9._-]"), "_").take(36).ifBlank { "doc" }
            val parent = if (targetFormat == DetectedFormat.PDF) scansDir else importsDir
            File(parent, "edit_${System.currentTimeMillis()}_$safeBase.$cleanExt")
        }
        destFile.parentFile?.mkdirs()

        val tmpFile = File(destFile.parentFile, "${destFile.name}.tmp")
        val pageCount = writeToFile(tmpFile).coerceAtLeast(1)
        val origBackup = File(destFile.parentFile, "${destFile.name}.orig")
        if (origBackup.exists()) origBackup.delete()
        val hadExisting = destFile.exists()
        if (hadExisting && !destFile.renameTo(origBackup)) {
            destFile.copyTo(origBackup, overwrite = true)
            destFile.delete()
        }
        val replaced = tmpFile.renameTo(destFile) || runCatching {
            tmpFile.copyTo(destFile, overwrite = true)
            tmpFile.delete()
            true
        }.getOrDefault(false)
        if (!replaced) {
            if (hadExisting && origBackup.exists()) {
                origBackup.renameTo(destFile)
            }
            error("Failed to atomically replace vault document ${destFile.name}")
        }
        if (origBackup.exists()) origBackup.delete()

        val nextEntry = LibraryEntry(
            id = existing?.id ?: "edit_${System.currentTimeMillis()}",
            title = finalTitle,
            uriString = Uri.fromFile(destFile).toString(),
            format = targetFormat,
            sizeBytes = destFile.length(),
            pageCount = pageCount,
            isScanned = existing?.isScanned ?: false,
            isFavorite = existing?.isFavorite ?: false,
            hasParseError = false,
            thumbnailPath = existing?.thumbnailPath,
            updatedAtMs = System.currentTimeMillis()
        )
        upsertEntry(nextEntry)
        nextEntry to destFile
    }

    suspend fun loadEntries(): List<LibraryEntry> = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) return@withContext emptyList()
        val parsed = runCatching {
            val arr = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val formatName = obj.optString("format", DetectedFormat.BINARY_UNKNOWN.name)
                    val format = runCatching { DetectedFormat.valueOf(formatName) }
                        .getOrDefault(DetectedFormat.BINARY_UNKNOWN)
                    add(
                        LibraryEntry(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            uriString = obj.getString("uriString"),
                            format = format,
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            pageCount = obj.optInt("pageCount", 1),
                            isScanned = obj.optBoolean("isScanned", false),
                            isFavorite = obj.optBoolean("isFavorite", false),
                            hasParseError = obj.optBoolean("hasParseError", false),
                            thumbnailPath = obj.optString("thumbnailPath", "").ifBlank { null },
                            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedByDescending { it.updatedAtMs }
        }
        parsed.getOrElse {
            runCatching {
                val backup = File(vaultDir, "library.corrupt.${System.currentTimeMillis()}.json")
                indexFile.copyTo(backup, overwrite = true)
            }
            val restored = if (backupIndexFile.exists()) {
                runCatching {
                    val bakArr = JSONArray(backupIndexFile.readText())
                    buildList {
                        for (i in 0 until bakArr.length()) {
                            val obj = bakArr.getJSONObject(i)
                            val fmt = runCatching {
                                DetectedFormat.valueOf(obj.optString("format", DetectedFormat.BINARY_UNKNOWN.name))
                            }.getOrDefault(DetectedFormat.BINARY_UNKNOWN)
                            add(
                                LibraryEntry(
                                    id = obj.getString("id"),
                                    title = obj.getString("title"),
                                    uriString = obj.getString("uriString"),
                                    format = fmt,
                                    sizeBytes = obj.optLong("sizeBytes", 0L),
                                    pageCount = obj.optInt("pageCount", 1),
                                    isScanned = obj.optBoolean("isScanned", false),
                                    isFavorite = obj.optBoolean("isFavorite", false),
                                    hasParseError = obj.optBoolean("hasParseError", false),
                                    thumbnailPath = obj.optString("thumbnailPath", "").ifBlank { null },
                                    updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                                )
                            )
                        }
                    }.sortedByDescending { it.updatedAtMs }
                }.getOrNull()
            } else {
                null
            }
            lastCorruptIndexNotice = if (restored != null) {
                "Vault index recovered from backup"
            } else {
                "Vault index was corrupted and backed up"
            }
            restored ?: emptyList()
        }
    }

    private fun uniqueDisplayTitle(
        existing: List<LibraryEntry>,
        requestedTitle: String,
        excludeId: String? = null
    ): String {
        val used = existing.filter { it.id != excludeId }.map { it.title.lowercase() }.toHashSet()
        if (requestedTitle.lowercase() !in used) return requestedTitle
        val dot = requestedTitle.lastIndexOf('.')
        val stem = if (dot > 0) requestedTitle.substring(0, dot) else requestedTitle
        val ext = if (dot > 0) requestedTitle.substring(dot) else ""
        var n = 2
        while ("$stem ($n)$ext".lowercase() in used) {
            n++
        }
        return "$stem ($n)$ext"
    }

    suspend fun upsertEntry(entry: LibraryEntry): List<LibraryEntry> = withContext(Dispatchers.IO) {
        repoMutex.withLock { upsertEntryUnlocked(entry) }
    }

    private suspend fun upsertEntryUnlocked(entry: LibraryEntry): List<LibraryEntry> {
        val current = loadEntries().toMutableList()
        val existingIdx = current.indexOfFirst { it.id == entry.id || it.uriString == entry.uriString }
        if (existingIdx >= 0) {
            val preservedFav = current[existingIdx].isFavorite || entry.isFavorite
            current[existingIdx] = entry.copy(isFavorite = preservedFav)
        } else {
            val safeTitle = uniqueDisplayTitle(current, entry.title, excludeId = entry.id)
            current.add(0, entry.copy(title = safeTitle))
        }
        val sorted = current.sortedByDescending { it.updatedAtMs }
        saveEntriesSync(sorted)
        return sorted
    }

    suspend fun copyExternalUriToVault(
        uri: Uri,
        fileName: String,
        detectedFormat: DetectedFormat,
        hasParseError: Boolean = false
    ): LibraryEntry = withContext(Dispatchers.IO) {
        // Persist read permission if available from SAF picker
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        val currentEntries = loadEntries()
        val uriMatch = currentEntries.firstOrNull { it.uriString == uri.toString() }
        if (uriMatch != null) {
            val refreshed = uriMatch.copy(
                hasParseError = hasParseError,
                updatedAtMs = System.currentTimeMillis()
            )
            upsertEntry(refreshed)
            return@withContext refreshed
        }

        val id = "doc_${System.currentTimeMillis()}"
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(60).ifBlank { "file.bin" }
        val localCopy = File(importsDir, "${id}_$safeName")

        var copiedOk = false
        runCatching {
            val srcStream = if (uri.scheme == "file" && uri.path != null) {
                File(uri.path!!).inputStream()
            } else {
                context.contentResolver.openInputStream(uri)
            }
            srcStream?.use { input ->
                FileOutputStream(localCopy).use { output ->
                    UniversalFileLoader.copyStreamBounded(input, output)
                }
                copiedOk = true
            }
        }

        val size = if (copiedOk) localCopy.length() else 0L
        val copiedHash = if (copiedOk && localCopy.exists() && size > 0L && size <= 64L * 1024L * 1024L) {
            sha256Hex(localCopy)
        } else null
        val existingMatch = if (copiedHash != null) {
            currentEntries.firstOrNull { candidate ->
                if (candidate.isScanned || candidate.sizeBytes != size || !candidate.uriString.startsWith("file://")) {
                    false
                } else {
                    val f = File(Uri.parse(candidate.uriString).path.orEmpty())
                    f.exists() && sha256Hex(f) == copiedHash
                }
            }
        } else null
        val finalId: String
        val finalUri: String
        val finalTitle: String
        if (existingMatch != null) {
            finalId = existingMatch.id
            finalUri = existingMatch.uriString
            finalTitle = existingMatch.title
            if (copiedOk) localCopy.delete()
        } else {
            finalId = id
            finalUri = if (copiedOk && localCopy.exists()) {
                Uri.fromFile(localCopy).toString()
            } else {
                uri.toString()
            }
            finalTitle = uniqueDisplayTitle(currentEntries, fileName, excludeId = id)
        }

        val checkFile = if (finalUri.startsWith("file://")) {
            File(Uri.parse(finalUri).path.orEmpty())
        } else {
            localCopy
        }
        val inferredFormat = if (detectedFormat == DetectedFormat.BINARY_UNKNOWN && checkFile.exists() && checkFile.canRead()) {
            val hdr = runCatching {
                checkFile.inputStream().use {
                    val b = ByteArray(1024)
                    val n = it.read(b)
                    if (n <= 0) ByteArray(0) else b.copyOf(n)
                }
            }.getOrDefault(ByteArray(0))
            if (hdr.isNotEmpty()) FileTypeClassifier.classify(fileName, hdr) else detectedFormat
        } else {
            detectedFormat
        }

        val entry = LibraryEntry(
            id = finalId,
            title = finalTitle,
            uriString = finalUri,
            format = inferredFormat,
            sizeBytes = size,
            pageCount = 1,
            isScanned = false,
            isFavorite = existingMatch?.isFavorite ?: false,
            hasParseError = hasParseError,
            updatedAtMs = System.currentTimeMillis()
        )
        upsertEntry(entry)
        entry
    }

    suspend fun toggleFavorite(id: String): List<LibraryEntry> = withContext(Dispatchers.IO) {
        repoMutex.withLock {
            val updated = loadEntries().map {
                if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it
            }
            saveEntriesSync(updated)
            updated
        }
    }

    suspend fun renameEntry(id: String, newTitle: String): List<LibraryEntry> = withContext(Dispatchers.IO) {
        repoMutex.withLock {
            val clean = newTitle.trim()
            if (clean.isEmpty()) return@withLock loadEntries()
            val entries = loadEntries()
            val dedupedTitle = uniqueDisplayTitle(entries, clean, excludeId = id)
            val updated = entries.map { entry ->
                if (entry.id != id) {
                    entry
                } else {
                    var nextUri = entry.uriString
                    if (entry.uriString.startsWith("file://")) {
                        val curFile = File(Uri.parse(entry.uriString).path.orEmpty())
                        if (curFile.exists() && curFile.absolutePath.startsWith(vaultDir.absolutePath)) {
                            val ext = curFile.extension
                            val stem = dedupedTitle.substringBeforeLast('.').ifBlank { "file" }
                                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                .take(44)
                            val diskName = if (ext.isNotBlank()) "${id}_$stem.$ext" else "${id}_$stem"
                            val dest = File(curFile.parentFile, diskName)
                            if (dest.absolutePath != curFile.absolutePath && !dest.exists() && curFile.renameTo(dest)) {
                                nextUri = Uri.fromFile(dest).toString()
                            }
                        }
                    }
                    entry.copy(title = dedupedTitle, uriString = nextUri, updatedAtMs = System.currentTimeMillis())
                }
            }.sortedByDescending { it.updatedAtMs }
            saveEntriesSync(updated)
            updated
        }
    }

    suspend fun deleteEntry(id: String): List<LibraryEntry> = withContext(Dispatchers.IO) {
        repoMutex.withLock {
            val current = loadEntries()
            val target = current.firstOrNull { it.id == id }
            if (target != null) {
                val trashItems = loadTrashUnlocked().toMutableList()
                var movedUri = target.uriString
                var movedThumb = target.thumbnailPath
                if (target.uriString.startsWith("file://")) {
                    val f = File(Uri.parse(target.uriString).path.orEmpty())
                    if (f.exists() && f.absolutePath.startsWith(vaultDir.absolutePath)) {
                        val dest = File(trashDir, "${target.id}_${f.name}")
                        if (f.renameTo(dest)) {
                            movedUri = Uri.fromFile(dest).toString()
                        }
                    }
                }
                target.thumbnailPath?.let { tp ->
                    val tf = File(tp)
                    if (tf.exists() && tf.absolutePath.startsWith(vaultDir.absolutePath)) {
                        val tDest = File(trashDir, "thumb_${target.id}_${tf.name}")
                        if (tf.renameTo(tDest)) movedThumb = tDest.absolutePath
                    }
                }
                trashItems.add(0, TrashEntry(target.copy(uriString = movedUri, thumbnailPath = movedThumb), System.currentTimeMillis()))
                saveTrashSync(trashItems)
            }
            val remaining = current.filterNot { it.id == id }
            saveEntriesSync(remaining)
            remaining
        }
    }

    suspend fun loadTrash(): List<TrashEntry> = withContext(Dispatchers.IO) {
        repoMutex.withLock { loadTrashUnlocked() }
    }

    private fun parseTrashJsonArray(rawText: String, now: Long): Pair<List<TrashEntry>, List<LibraryEntry>> {
        val arr = JSONArray(rawText)
        val keep = ArrayList<TrashEntry>()
        val expired = ArrayList<LibraryEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val deletedAt = obj.optLong("deletedAtMs", now)
            val format = runCatching {
                DetectedFormat.valueOf(obj.optString("format", DetectedFormat.BINARY_UNKNOWN.name))
            }.getOrDefault(DetectedFormat.BINARY_UNKNOWN)
            val entry = LibraryEntry(
                id = obj.getString("id"),
                title = obj.getString("title"),
                uriString = obj.getString("uriString"),
                format = format,
                sizeBytes = obj.optLong("sizeBytes", 0L),
                pageCount = obj.optInt("pageCount", 1),
                isScanned = obj.optBoolean("isScanned", false),
                isFavorite = obj.optBoolean("isFavorite", false),
                hasParseError = obj.optBoolean("hasParseError", false),
                thumbnailPath = obj.optString("thumbnailPath", "").ifBlank { null },
                updatedAtMs = obj.optLong("updatedAtMs", deletedAt)
            )
            if (!TrashRetentionRules.isExpired(deletedAt, now)) {
                keep.add(TrashEntry(entry, deletedAt))
            } else {
                expired.add(entry)
            }
        }
        return keep.sortedByDescending { it.deletedAtMs } to expired
    }

    private fun loadTrashUnlocked(): List<TrashEntry> {
        if (!trashIndexFile.exists()) return emptyList()
        val now = System.currentTimeMillis()
        val parsed = runCatching { parseTrashJsonArray(trashIndexFile.readText(), now) }
        return parsed.fold(
            onSuccess = { (keep, expired) ->
                if (expired.isNotEmpty()) {
                    expired.forEach { deleteBackingFiles(it) }
                    saveTrashSync(keep)
                }
                keep
            },
            onFailure = {
                // Never overwrite corrupt trash.json with [] — back it up and try .bak recovery
                runCatching {
                    val corruptCopy = File(vaultDir, "trash.corrupt.${System.currentTimeMillis()}.json")
                    trashIndexFile.copyTo(corruptCopy, overwrite = true)
                }
                val restored = if (backupTrashIndexFile.exists()) {
                    runCatching { parseTrashJsonArray(backupTrashIndexFile.readText(), now) }.getOrNull()
                } else {
                    null
                }
                if (restored != null) {
                    val (keep, expired) = restored
                    expired.forEach { deleteBackingFiles(it) }
                    saveTrashSync(keep)
                    lastCorruptIndexNotice = "Recycle Bin index recovered from backup"
                    keep
                } else {
                    lastCorruptIndexNotice = "Recycle Bin index was corrupted and backed up"
                    emptyList()
                }
            }
        )
    }

    suspend fun restoreFromTrash(id: String): Pair<List<LibraryEntry>, List<TrashEntry>> = withContext(Dispatchers.IO) {
        repoMutex.withLock {
            val trash = loadTrashUnlocked().toMutableList()
            val idx = trash.indexOfFirst { it.entry.id == id }
            if (idx >= 0) {
                val item = trash.removeAt(idx).entry
                var restoredUri = item.uriString
                var restoredThumb = item.thumbnailPath
                if (item.uriString.startsWith("file://")) {
                    val f = File(Uri.parse(item.uriString).path.orEmpty())
                    if (f.exists() && f.absolutePath.startsWith(trashDir.absolutePath)) {
                        val targetDir = if (item.format == DetectedFormat.PDF) scansDir else importsDir
                        val existingNames = targetDir.list()?.map { it.lowercase() }?.toSet().orEmpty()
                        val uniqueName = TrashRetentionRules.resolveRestoreFileName(item.id, f.name, existingNames)
                        val dest = File(targetDir, uniqueName)
                        if (f.renameTo(dest)) {
                            restoredUri = Uri.fromFile(dest).toString()
                        } else {
                            f.copyTo(dest, overwrite = false)
                            f.delete()
                            restoredUri = Uri.fromFile(dest).toString()
                        }
                    }
                }
                item.thumbnailPath?.let { tp ->
                    val tf = File(tp)
                    if (tf.exists() && tf.absolutePath.startsWith(trashDir.absolutePath)) {
                        val existingThumbs = thumbsDir.list()?.map { it.lowercase() }?.toSet().orEmpty()
                        val uniqueThumb = TrashRetentionRules.resolveRestoreFileName("thumb_${item.id}", tf.name, existingThumbs)
                        val dest = File(thumbsDir, uniqueThumb)
                        if (tf.renameTo(dest)) {
                            restoredThumb = dest.absolutePath
                        } else {
                            tf.copyTo(dest, overwrite = false)
                            tf.delete()
                            restoredThumb = dest.absolutePath
                        }
                    }
                }
                val restored = item.copy(uriString = restoredUri, thumbnailPath = restoredThumb, updatedAtMs = System.currentTimeMillis())
                val lib = upsertEntryUnlocked(restored)
                saveTrashSync(trash)
                return@withLock lib to trash
            }
            loadEntries() to trash
        }
    }

    suspend fun permanentlyDeleteTrash(id: String): List<TrashEntry> = withContext(Dispatchers.IO) {
        repoMutex.withLock {
            val trash = loadTrashUnlocked()
            val target = trash.firstOrNull { it.entry.id == id }
            if (target != null) deleteBackingFiles(target.entry)
            val remaining = trash.filterNot { it.entry.id == id }
            saveTrashSync(remaining)
            remaining
        }
    }

    suspend fun emptyTrash(): List<TrashEntry> = withContext(Dispatchers.IO) {
        repoMutex.withLock {
            val trash = loadTrashUnlocked()
            trash.forEach { deleteBackingFiles(it.entry) }
            saveTrashSync(emptyList())
            emptyList()
        }
    }

    private fun deleteBackingFiles(entry: LibraryEntry) {
        entry.thumbnailPath?.let { runCatching { File(it).delete() } }
        if (entry.uriString.startsWith("file://")) {
            val f = File(Uri.parse(entry.uriString).path.orEmpty())
            if (f.absolutePath.startsWith(vaultDir.absolutePath)) runCatching { f.delete() }
        }
    }

    private fun saveTrashSync(items: List<TrashEntry>) {
        val arr = JSONArray()
        for (t in items) {
            val e = t.entry
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("uriString", e.uriString)
                    put("format", e.format.name)
                    put("sizeBytes", e.sizeBytes)
                    put("pageCount", e.pageCount)
                    put("isScanned", e.isScanned)
                    put("isFavorite", e.isFavorite)
                    put("hasParseError", e.hasParseError)
                    put("thumbnailPath", e.thumbnailPath ?: "")
                    put("updatedAtMs", e.updatedAtMs)
                    put("deletedAtMs", t.deletedAtMs)
                }
            )
        }
        val tmp = File(vaultDir, "trash.json.tmp")
        tmp.writeText(arr.toString(2))
        if (trashIndexFile.exists()) {
            runCatching { trashIndexFile.copyTo(backupTrashIndexFile, overwrite = true) }
        }
        runCatching {
            Files.move(tmp.toPath(), trashIndexFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.onFailure {
            Files.move(tmp.toPath(), trashIndexFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun saveEntriesSync(entries: List<LibraryEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("uriString", e.uriString)
                    put("format", e.format.name)
                    put("sizeBytes", e.sizeBytes)
                    put("pageCount", e.pageCount)
                    put("isScanned", e.isScanned)
                    put("isFavorite", e.isFavorite)
                    put("hasParseError", e.hasParseError)
                    put("thumbnailPath", e.thumbnailPath ?: "")
                    put("updatedAtMs", e.updatedAtMs)
                }
            )
        }
        val tmp = File(vaultDir, "library.json.tmp")
        tmp.writeText(arr.toString(2))
        if (indexFile.exists()) {
            runCatching { indexFile.copyTo(backupIndexFile, overwrite = true) }
        }
        runCatching {
            Files.move(tmp.toPath(), indexFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.onFailure {
            Files.move(tmp.toPath(), indexFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun sha256Hex(file: File): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()
}
