package com.vse.files.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.vse.files.domain.FileFormatCategory
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.ui.components.ToolIcons
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.theme.LocalVsePalette
import com.vse.files.ui.theme.formatBadgeColor
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Rich PDF Reader actions bottom sheet (matching Image 4 layout in VSE Warm Paper / Obsidian theme):
 * Header -> 4 Quick Action Tiles (Edit, Sign, Share, Print) -> Full Action List.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderActionsSheet(
    fileName: String,
    sizeBytes: Long,
    pageCount: Int,
    hasToc: Boolean,
    isBookmarked: Boolean,
    bookmarkCount: Int,
    isFullscreen: Boolean,
    isZoomed: Boolean,
    showPageNumberPill: Boolean,
    isSpeaking: Boolean,
    isId: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onSign: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onPages: () -> Unit,
    onContents: () -> Unit,
    onReadAloud: () -> Unit,
    onViewSettings: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShowBookmarks: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onResetZoom: () -> Unit,
    onTogglePageNumberPill: () -> Unit,
    onOpenWith: () -> Unit,
    onRename: () -> Unit,
    onSaveCopy: () -> Unit = {},
    onConvertTools: () -> Unit
) {
    val p = LocalVsePalette.current
    val pdfAccent = formatBadgeColor(FileFormatCategory.PDF, p.isDark)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = p.panel
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: PDF stamp + Title + Meta
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = pdfAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, pdfAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.size(width = 42.dp, height = 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pdfAccent)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = p.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "PDF · ${UniversalFileLoader.formatBytes(sizeBytes)} · $pageCount ${if (isId) "hal" else if (pageCount == 1) "page" else "pages"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.mute
                    )
                }
            }

            // 4 Quick Action Tiles (Edit, Sign, Share, Print)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PdfQuickTile(if (isId) "Edit" else "Edit", VseIcons.PenDraw, pdfAccent) { onDismiss(); onEdit() }
                PdfQuickTile(if (isId) "Tanda" else "Sign", ToolIcons.SignNib, pdfAccent) { onDismiss(); onSign() }
                PdfQuickTile(if (isId) "Bagikan" else "Share", VseIcons.Share, pdfAccent) { onDismiss(); onShare() }
                PdfQuickTile(if (isId) "Cetak" else "Print", VseIcons.FileDoc, pdfAccent) { onDismiss(); onPrint() }
            }

            HorizontalDivider(color = p.border)

            PdfActionListRow(VseIcons.GridTools, if (isId) "Halaman" else "Pages", enabled = true) { onDismiss(); onPages() }
            PdfActionListRow(ToolIcons.PageNumbersIcon, if (isId) "Daftar Isi" else "Contents", enabled = hasToc) { onDismiss(); onContents() }
            PdfActionListRow(
                VseIcons.SwipePages,
                if (isSpeaking) (if (isId) "Berhenti Baca" else "Stop reading") else (if (isId) "Baca dengan Suara" else "Read aloud"),
                enabled = true
            ) { onDismiss(); onReadAloud() }
            PdfActionListRow(VseIcons.SettingsGear, if (isId) "Pengaturan Tampilan" else "View settings", enabled = true) { onDismiss(); onViewSettings() }

            HorizontalDivider(color = p.border)

            PdfActionListRow(
                if (isBookmarked) VseIcons.BookmarkFilled else VseIcons.BookmarkOutline,
                if (isBookmarked) (if (isId) "Hapus Bookmark" else "Remove bookmark") else (if (isId) "Tambah Bookmark" else "Add bookmark"),
                enabled = true
            ) { onDismiss(); onToggleBookmark() }
            PdfActionListRow(
                VseIcons.BookmarkOutline,
                if (bookmarkCount > 0) "${if (isId) "Daftar Bookmark" else "Bookmarks"} ($bookmarkCount)" else (if (isId) "Daftar Bookmark" else "Bookmarks"),
                enabled = bookmarkCount > 0
            ) { onDismiss(); onShowBookmarks() }

            HorizontalDivider(color = p.border)

            PdfActionListRow(
                ToolIcons.CropFrame,
                if (isFullscreen) (if (isId) "Keluar Layar Penuh" else "Exit fullscreen") else (if (isId) "Layar Penuh" else "Fullscreen"),
                enabled = true
            ) { onDismiss(); onToggleFullscreen() }
            PdfActionListRow(ToolIcons.SearchablePdfIcon, if (isId) "Reset Zoom" else "Reset zoom", enabled = isZoomed) { onDismiss(); onResetZoom() }
            PdfActionListRow(
                ToolIcons.PageNumbersIcon,
                if (showPageNumberPill) (if (isId) "Sembunyikan Nomor Halaman" else "Hide page number") else (if (isId) "Tampilkan Nomor Halaman" else "Show page number"),
                enabled = pageCount > 1
            ) { onDismiss(); onTogglePageNumberPill() }

            HorizontalDivider(color = p.border)

            PdfActionListRow(VseIcons.FolderOpen, if (isId) "Buka dengan Aplikasi Lain" else "Open with", enabled = true) { onDismiss(); onOpenWith() }
            PdfActionListRow(VseIcons.DownloadSave, if (isId) "Simpan Salinan" else "Save Copy", enabled = true) { onDismiss(); onSaveCopy() }
            PdfActionListRow(VseIcons.Rename, if (isId) "Ganti Nama" else "Rename", enabled = true) { onDismiss(); onRename() }
            PdfActionListRow(VseIcons.SwapConvert, if (isId) "Konversi & Alat PDF" else "Convert & PDF Tools", enabled = true) { onDismiss(); onConvertTools() }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PdfQuickTile(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    val p = LocalVsePalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tint.copy(alpha = if (p.isDark) 0.2f else 0.11f))
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium), color = p.ink, maxLines = 1)
    }
}

@Composable
private fun PdfActionListRow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val p = LocalVsePalette.current
    val tint = if (enabled) p.ink else p.mute.copy(alpha = 0.45f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 6.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = tint)
    }
}

/**
 * Native Android PrintManager integration for printing local PDF files offline (0 KB APK overhead).
 */
fun printPdfFile(context: Context, pdfFile: File, jobName: String, pageCount: Int = 1, isId: Boolean = false) {
    if (!pdfFile.exists() || pdfFile.length() <= 0L) {
        Toast.makeText(context, if (isId) "File PDF tidak ditemukan" else "PDF file not found", Toast.LENGTH_SHORT).show()
        return
    }
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
    if (printManager == null) {
        Toast.makeText(context, if (isId) "Layanan cetak tidak tersedia" else "Print service unavailable", Toast.LENGTH_SHORT).show()
        return
    }
    val adapter = object : PrintDocumentAdapter() {
        private var lastWrittenKey = ""

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val key = "${pdfFile.absolutePath}|${pdfFile.lastModified()}|${newAttributes.mediaSize}"
            val changed = key != lastWrittenKey
            lastWrittenKey = key
            val info = PrintDocumentInfo.Builder(jobName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pageCount.coerceAtLeast(1))
                .build()
            callback.onLayoutFinished(info, changed)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            Thread {
                val subsetRequested = pages != null && pages.isNotEmpty() && pages.none { it == PageRange.ALL_PAGES }
                runCatching {
                    if (subsetRequested && pages != null) {
                        val requested = LinkedHashSet<Int>()
                        for (range in pages) {
                            val s = range.start.coerceAtLeast(0)
                            val e = range.end.coerceAtMost((pageCount - 1).coerceAtLeast(0))
                            for (pIdx in s..e) requested.add(pIdx)
                        }
                        if (requested.isEmpty()) {
                            callback.onWriteFailed(if (isId) "Rentang halaman tidak valid" else "Invalid page range")
                            return@Thread
                        }
                        com.tom_roush.pdfbox.pdmodel.PDDocument.load(pdfFile).use { srcDoc ->
                            com.tom_roush.pdfbox.pdmodel.PDDocument().use { outDoc ->
                                for (idx in requested) {
                                    if (cancellationSignal?.isCanceled == true) {
                                        callback.onWriteCancelled()
                                        return@Thread
                                    }
                                    if (idx in 0 until srcDoc.numberOfPages) {
                                        outDoc.importPage(srcDoc.getPage(idx))
                                    }
                                }
                                FileOutputStream(destination.fileDescriptor).use { out ->
                                    outDoc.save(out)
                                }
                            }
                        }
                        callback.onWriteFinished(pages)
                    } else {
                        FileInputStream(pdfFile).use { input ->
                            FileOutputStream(destination.fileDescriptor).use { output ->
                                val buf = ByteArray(16 * 1024)
                                while (true) {
                                    if (cancellationSignal?.isCanceled == true) {
                                        callback.onWriteCancelled()
                                        return@Thread
                                    }
                                    val n = input.read(buf)
                                    if (n <= 0) break
                                    output.write(buf, 0, n)
                                }
                            }
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }
                }.onFailure { err ->
                    callback.onWriteFailed(err.message ?: if (isId) "Gagal mencetak PDF" else "Failed to print PDF")
                }
            }.start()
        }
    }
    runCatching { printManager.print(jobName, adapter, null) }
        .onFailure {
            Toast.makeText(context, it.message ?: if (isId) "Gagal membuka dialog cetak" else "Unable to start print job", Toast.LENGTH_SHORT).show()
        }
}

/**
 * Hands a local PDF file off to the system "Open with" chooser safely via FileProvider.
 */
fun openPdfWithSystemChooser(context: Context, pdfFile: File, isId: Boolean = false) {
    if (!pdfFile.exists()) {
        Toast.makeText(context, if (isId) "File PDF tidak ditemukan" else "PDF file not found", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val shareTarget = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        }.getOrElse {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeCopy = File(exportDir, pdfFile.name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
            pdfFile.copyTo(safeCopy, overwrite = true)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", safeCopy)
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(shareTarget, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, pdfFile.name).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }.onFailure { err ->
        Toast.makeText(
            context,
            err.message ?: if (isId) "Tidak ada aplikasi PDF eksternal" else "Unable to open PDF externally",
            Toast.LENGTH_SHORT
        ).show()
    }
}
