package com.vse.files.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.vse.files.domain.ArchiveGuard
import com.vse.files.domain.DetectedFormat
import com.vse.files.domain.FileTypeClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.max

/**
 * Android file loader bridging SAF content:// URIs and local vault files into
 * ParsedDocument models, streaming PDFs cleanly via PdfRenderer and inspecting any format.
 */
object UniversalFileLoader {

    private const val MAX_IN_MEMORY_FILE_BYTES = 25L * 1024L * 1024L
    const val MAX_STREAM_COPY_BYTES = 64L * 1024L * 1024L

    fun copyStreamBounded(
        input: InputStream,
        output: OutputStream,
        maxBytes: Long = MAX_STREAM_COPY_BYTES
    ): Long {
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalStateException("File exceeds ${maxBytes / (1024L * 1024L)} MB streaming safety limit")
            }
            output.write(buf, 0, read)
        }
        return total
    }

    fun decodeSampledBitmap(
        filePath: String? = null,
        bytes: ByteArray? = null,
        maxEdgePx: Int = 1600
    ): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        when {
            !filePath.isNullOrBlank() -> BitmapFactory.decodeFile(filePath, bounds)
            bytes != null -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            else -> return null
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxEdgePx) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        when {
            !filePath.isNullOrBlank() -> BitmapFactory.decodeFile(filePath, opts)
            bytes != null -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            else -> null
        }
    }.getOrNull()

    suspend fun loadUri(
        context: Context,
        uriString: String,
        displayNameOverride: String? = null,
        mimeOverride: String? = null
    ): ParsedDocument = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        val resolvedMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val mime = resolvedMime?.takeIf { it.isNotBlank() && it != "*/*" && it != "application/octet-stream" }
            ?: mimeOverride?.takeIf { it.isNotBlank() && it != "*/*" }
            ?: resolvedMime
        val resolvedName = displayNameOverride ?: queryDisplayName(context, uri)
        val reportedSize = queryFileSize(context, uri)
        val fallbackFormat = FileTypeClassifier.classify(resolvedName, ByteArray(0), emptySet(), mime)

        // Materialize stream to app cache for reliable magic sniffing, PdfRenderer, & BitmapFactory
        val cacheFile = copyToTempCache(context, uri, resolvedName).getOrElse { err ->
            val meta = DocumentMeta(resolvedName, fallbackFormat, reportedSize, mime, uriString)
            val safeReason = when {
                err is SecurityException || err.message?.contains("EACCES", ignoreCase = true) == true ||
                    err.message?.contains("Permission denied", ignoreCase = true) == true ->
                    "Unable to read file: storage permission denied for this path"
                err.message?.contains("streaming safety limit", ignoreCase = true) == true ->
                    err.message!!
                else -> "Unable to read file: source stream could not be opened"
            }
            return@withContext ParsedDocument.ErrorDoc(
                meta = meta,
                message = safeReason
            )
        }

        val actualSize = cacheFile.length()
        val header = readHeaderBytes(cacheFile, 2048)
        val zipEntries = if (isZipHeader(header)) peekZipEntryNames(cacheFile) else emptySet()
        val format = FileTypeClassifier.classify(resolvedName, header, zipEntries, mime)
        val meta = DocumentMeta(
            fileName = resolvedName,
            format = format,
            sizeBytes = actualSize,
            mimeType = mime,
            sourceUri = uriString
        )

        if (actualSize == 0L) {
            return@withContext ParsedDocument.ErrorDoc(
                meta = meta,
                message = "This file is empty (0 bytes)."
            )
        }

        when (format) {
            DetectedFormat.PDF -> openPdf(meta, cacheFile)
            DetectedFormat.IMAGE -> openImage(meta, cacheFile)
            else -> {
                if (actualSize > MAX_IN_MEMORY_FILE_BYTES) {
                    val sample = readHeaderBytes(cacheFile, 32 * 1024)
                    return@withContext ParsedDocument.ErrorDoc(
                        meta = meta,
                        message = "File exceeds the 25 MB in-memory limit (${formatBytes(actualSize)}). Showing header inspector preview.",
                        fallbackHex = UniversalParsers.buildBinaryFallback(meta, sample)
                    )
                }
                val bytes = cacheFile.readBytes()
                UniversalParsers.parseBytes(meta, bytes)
            }
        }
    }

    suspend fun openNestedArchiveEntry(
        context: Context,
        archiveUriString: String,
        entryPath: String
    ): ParsedDocument = withContext(Dispatchers.IO) {
        val cleanTarget = ArchiveGuard.sanitizeEntryPath(entryPath)
            ?: return@withContext ParsedDocument.ErrorDoc(
                meta = DocumentMeta(entryPath, DetectedFormat.BINARY_UNKNOWN, 0L),
                message = "Blocked unsafe archive entry path: $entryPath"
            )

        val uri = Uri.parse(archiveUriString)
        val entryBytes = runCatching {
            val stream = if (uri.scheme == "file" && uri.path != null) {
                File(uri.path!!).inputStream()
            } else {
                context.contentResolver.openInputStream(uri)
            } ?: throw IllegalStateException("Cannot open archive stream")

            stream.use { input ->
                ZipInputStream(input).use zipLoop@{ zis ->
                    while (true) {
                        val e = zis.nextEntry ?: break
                        if (ArchiveGuard.sanitizeEntryPath(e.name) == cleanTarget) {
                            val baos = ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var total = 0L
                            while (true) {
                                val r = zis.read(buf)
                                if (r <= 0) break
                                total += r
                                if (total > ArchiveGuard.MAX_SINGLE_ENTRY_BYTES) {
                                    throw IllegalStateException("Entry exceeds 16 MB safety limit")
                                }
                                baos.write(buf, 0, r)
                            }
                            return@zipLoop baos.toByteArray()
                        }
                        zis.closeEntry()
                    }
                    null
                }
            }
        }.getOrElse { err ->
            return@withContext ParsedDocument.ErrorDoc(
                meta = DocumentMeta(cleanTarget.substringAfterLast('/'), DetectedFormat.BINARY_UNKNOWN, 0L),
                message = "Failed extracting entry: ${err.message}"
            )
        } ?: return@withContext ParsedDocument.ErrorDoc(
            meta = DocumentMeta(cleanTarget.substringAfterLast('/'), DetectedFormat.BINARY_UNKNOWN, 0L),
            message = "Entry not found in archive: $cleanTarget"
        )

        val entryName = cleanTarget.substringAfterLast('/')
        val header = entryBytes.copyOf(minOf(entryBytes.size, 2048))
        val format = FileTypeClassifier.classify(entryName, header)
        val meta = DocumentMeta(
            fileName = entryName,
            format = format,
            sizeBytes = entryBytes.size.toLong(),
            sourceUri = archiveUriString
        )

        if (format == DetectedFormat.PDF || format == DetectedFormat.IMAGE) {
            val safeEntryName = entryName.replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(64).ifBlank { "entry.bin" }
            val archiveDir = File(context.cacheDir, "archive_entries").apply { mkdirs() }
            archiveDir.listFiles()?.sortedBy { it.lastModified() }?.dropLast(12)?.forEach { it.delete() }
            val outFile = File(archiveDir, "${System.currentTimeMillis()}_$safeEntryName")
            outFile.writeBytes(entryBytes)
            return@withContext if (format == DetectedFormat.PDF) openPdf(meta, outFile) else openImage(meta, outFile)
        }
        UniversalParsers.parseBytes(meta, entryBytes)
    }

    suspend fun renderPdfPage(
        filePath: String,
        pageIndex: Int,
        targetWidthPx: Int = 1280
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(filePath)
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use {
                PdfRenderer(it).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@runCatching null
                    renderer.openPage(pageIndex).use { page ->
                        val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val w = targetWidthPx.coerceIn(320, 2048)
                        val h = (w * ratio).toInt().coerceIn(240, 3200)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

    private fun openPdf(meta: DocumentMeta, file: File): ParsedDocument {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    ParsedDocument.PdfDoc(
                        meta = meta,
                        localFilePath = file.absolutePath,
                        pageCount = renderer.pageCount
                    )
                }
            }
        } catch (sec: SecurityException) {
            ParsedDocument.LockedDoc(
                meta = meta,
                reason = "This PDF is password-protected (${sec.message ?: "locked"}).",
                localFilePath = file.absolutePath
            )
        } catch (e: Exception) {
            if (e.message?.contains("password", ignoreCase = true) == true) {
                ParsedDocument.LockedDoc(
                    meta = meta,
                    reason = "This PDF is password-protected.",
                    localFilePath = file.absolutePath
                )
            } else {
                val preview = readHeaderBytes(file, 16 * 1024)
                ParsedDocument.ErrorDoc(
                    meta = meta,
                    message = "Unable to render PDF structure: ${e.message ?: "corrupt PDF"}",
                    fallbackHex = UniversalParsers.buildBinaryFallback(meta, preview)
                )
            }
        }
    }

    private fun openImage(meta: DocumentMeta, file: File): ParsedDocument {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            val preview = readHeaderBytes(file, 16 * 1024)
            return ParsedDocument.ErrorDoc(
                meta = meta,
                message = "Image header is unreadable or unsupported.",
                fallbackHex = UniversalParsers.buildBinaryFallback(meta, preview)
            )
        }

        val exifPairs = ArrayList<Pair<String, String>>()
        runCatching {
            val exif = ExifInterface(file.absolutePath)
            exif.getAttribute(ExifInterface.TAG_MODEL)?.let { exifPairs.add("Camera" to it) }
            exif.getAttribute(ExifInterface.TAG_DATETIME)?.let { exifPairs.add("Captured" to it) }
            exif.getAttribute(ExifInterface.TAG_ORIENTATION)?.let { exifPairs.add("Orientation" to it) }
        }
        exifPairs.add(0, "Dimensions" to "${bounds.outWidth} × ${bounds.outHeight} px")
        exifPairs.add("Size" to formatBytes(meta.sizeBytes))

        return ParsedDocument.ImageDoc(
            meta = meta,
            localFilePath = file.absolutePath,
            width = bounds.outWidth,
            height = bounds.outHeight,
            exifSummary = exifPairs
        )
    }

    private fun copyToTempCache(context: Context, uri: Uri, fileName: String): Result<File> = runCatching {
        if (uri.scheme == "file" && uri.path != null) {
            val f = File(uri.path!!)
            if (f.exists() && f.canRead()) return@runCatching f
        }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(64).ifBlank { "opened.bin" }
        val dir = File(context.cacheDir, "opened_docs").apply { mkdirs() }
        // Clean old temp copies if > 12 files
        dir.listFiles()?.sortedBy { it.lastModified() }?.dropLast(12)?.forEach { it.delete() }
        val dest = File(dir, "${System.currentTimeMillis()}_$safeName")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { out ->
                copyStreamBounded(input, out, MAX_STREAM_COPY_BYTES)
            }
        } ?: throw IllegalStateException("Cannot open input stream for $uri")
        dest
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "file" && uri.path != null) {
            return File(uri.path!!).name
        }
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "document"
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        if (uri.scheme == "file" && uri.path != null) {
            return File(uri.path!!).length()
        }
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) return cursor.getLong(idx)
                }
            }
        }
        return 0L
    }

    private fun readHeaderBytes(file: File, limit: Int): ByteArray {
        return runCatching {
            file.inputStream().use { ins ->
                val buf = ByteArray(limit)
                val read = ins.read(buf)
                if (read <= 0) ByteArray(0) else buf.copyOf(read)
            }
        }.getOrDefault(ByteArray(0))
    }

    private fun isZipHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    private fun peekZipEntryNames(file: File): Set<String> {
        val names = HashSet<String>()
        runCatching {
            file.inputStream().use { ins ->
                ZipInputStream(ins).use { zis ->
                    var count = 0
                    while (count < 128) {
                        val e = zis.nextEntry ?: break
                        names.add(e.name)
                        zis.closeEntry()
                        count++
                    }
                }
            }
        }
        return names
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.ROOT, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
