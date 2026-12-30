package com.vse.files.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vse.files.data.LibraryEntry
import com.vse.files.domain.DetectedFormat
import com.vse.files.parser.UniversalFileLoader
import com.vse.files.ui.theme.LocalVsePalette
import com.vse.files.ui.theme.formatBadgeColor

/**
 * Generalized source file picker bottom sheet for All Tools (Convert, Organize, Edit, Sign, Security & Mail Merge).
 * Filters Vault candidates to matching formats and resolves SAF display names cleanly via OpenableColumns.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolSourcePickerSheet(
    title: String,
    subtitle: String,
    library: List<LibraryEntry>,
    isId: Boolean,
    deviceMimeTypes: Array<String>,
    pickButtonLabelId: String,
    pickButtonLabelEn: String,
    formatFilter: (DetectedFormat) -> Boolean,
    onDismiss: () -> Unit,
    onPickedSource: (uriString: String, fileName: String) -> Unit
) {
    val p = LocalVsePalette.current
    val ctx = LocalContext.current
    val candidates = remember(library, formatFilter) {
        library.filter { formatFilter(it.format) }
    }
    val devicePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = UniversalFileLoader.queryDisplayName(ctx, uri).ifBlank { "document" }
            onDismiss()
            onPickedSource(uri.toString(), name)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.panel) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.mute)

            Button(
                onClick = { devicePicker.launch(deviceMimeTypes) },
                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) {
                Text(if (isId) pickButtonLabelId else pickButtonLabelEn, fontWeight = FontWeight.SemiBold)
            }

            if (candidates.isNotEmpty()) {
                HorizontalDivider(color = p.border)
                Text(
                    if (isId) "Atau pilih dari Brankas:" else "Or choose from Vault:",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.mute
                )
                Column(
                    modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    candidates.take(25).forEach { entry ->
                        Surface(
                            color = p.surfaceAlt,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onDismiss()
                                    onPickedSource(entry.uriString, entry.title)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FormatStampBadge(entry.format.label, formatBadgeColor(entry.format.category, p.isDark))
                                Column(Modifier.weight(1f)) {
                                    Text(entry.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(UniversalFileLoader.formatBytes(entry.sizeBytes), style = MaterialTheme.typography.labelSmall, color = p.mute)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/**
 * Clean source picker bottom sheet for OCR Extract Text & Searchable PDF tools.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrSourcePickerSheet(
    title: String,
    subtitle: String,
    library: List<LibraryEntry>,
    isId: Boolean,
    onDismiss: () -> Unit,
    onPickedSource: (uriString: String, fileName: String, isPdf: Boolean) -> Unit
) {
    val p = LocalVsePalette.current
    val ctx = LocalContext.current
    val candidates = remember(library) {
        library.filter { it.format == DetectedFormat.PDF || it.format == DetectedFormat.IMAGE }
    }
    val devicePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = runCatching { ctx.contentResolver.getType(uri) }.getOrNull().orEmpty()
            val name = UniversalFileLoader.queryDisplayName(ctx, uri).ifBlank { "scan_input" }
            val isPdf = mime.contains("pdf", true) || name.endsWith(".pdf", true)
            onDismiss()
            onPickedSource(uri.toString(), if (isPdf && !name.endsWith(".pdf", true)) "$name.pdf" else name, isPdf)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.panel) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.mute)

            Button(
                onClick = { devicePicker.launch(arrayOf("application/pdf", "image/*")) },
                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) {
                Text(if (isId) "Pilih PDF / Gambar dari Perangkat" else "Pick PDF / Image from Device", fontWeight = FontWeight.SemiBold)
            }

            if (candidates.isNotEmpty()) {
                HorizontalDivider(color = p.border)
                Text(
                    if (isId) "Atau pilih dari Brankas:" else "Or choose from Vault:",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.mute
                )
                Column(
                    modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    candidates.take(20).forEach { entry ->
                        Surface(
                            color = p.surfaceAlt,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onDismiss()
                                    onPickedSource(entry.uriString, entry.title, entry.format == DetectedFormat.PDF)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FormatStampBadge(entry.format.label, formatBadgeColor(entry.format.category, p.isDark))
                                Column(Modifier.weight(1f)) {
                                    Text(entry.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(UniversalFileLoader.formatBytes(entry.sizeBytes), style = MaterialTheme.typography.labelSmall, color = p.mute)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/**
 * Dialog showing OCR progress (e.g. "OCR page 2 / 5...") cleanly while Play Services runs.
 */
@Composable
fun OcrProgressDialog(label: String, isId: Boolean = false) {
    val p = LocalVsePalette.current
    AlertDialog(
        onDismissRequest = {},
        containerColor = p.panel,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(strokeWidth = 2.5.dp, color = p.accent, modifier = Modifier.size(24.dp))
                Text(label, style = MaterialTheme.typography.titleSmall, color = p.ink)
            }
        },
        text = {
            Text(
                if (isId) "Diproses langsung di perangkat dengan ML Kit OCR. Pemakaian pertama mengunduh model ringkas sekali saja lewat Google Play Services."
                else "Processing on-device with ML Kit OCR. First run downloads the compact language model once via Google Play Services.",
                style = MaterialTheme.typography.bodySmall,
                color = p.mute
            )
        },
        confirmButton = {}
    )
}

/**
 * Selectable & copyable dialog displaying extracted OCR text with one-tap Copy & Open TXT.
 */
@Composable
fun OcrResultDialog(
    title: String,
    text: String,
    savedUri: String?,
    isId: Boolean,
    onOpenTxt: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalVsePalette.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.panel,
        title = {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Surface(
                color = p.surfaceAlt,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 320.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = text.ifBlank { if (isId) "(Tidak ada teks ditemukan)" else "(No text found)" },
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                        color = p.ink,
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!savedUri.isNullOrBlank()) {
                    TextButton(onClick = { onOpenTxt(savedUri, title); onDismiss() }) {
                        Text(if (isId) "Buka TXT" else "Open TXT", color = p.ink)
                    }
                }
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(text))
                        copied = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(if (copied) (if (isId) "Disalin!" else "Copied!") else (if (isId) "Salin" else "Copy"))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isId) "Tutup" else "Close", color = p.mute) }
        }
    )
}

/**
 * 2-sided ID Card / KTP composer dialog -> combines Front & Back photos onto 1 crisp A4 PDF page.
 */
@Composable
fun IdCardComposerDialog(
    isId: Boolean,
    onDismiss: () -> Unit,
    onCreate: (frontUri: String, backUri: String?, title: String) -> Unit
) {
    val p = LocalVsePalette.current
    var title by remember { mutableStateOf(if (isId) "Kartu_ID" else "ID_Card") }
    var frontUri by remember { mutableStateOf<String?>(null) }
    var backUri by remember { mutableStateOf<String?>(null) }

    val frontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) frontUri = uri.toString()
    }
    val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) backUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.panel,
        title = { Text(if (isId) "Scan / Susun Kartu ID (KTP)" else "ID Card PDF Composer", color = p.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (isId) "Pilih foto sisi depan & belakang (opsional) untuk digabung rapi dalam 1 halaman A4."
                    else "Pick front & optional back photos to place neatly onto a single A4 PDF page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.mute
                )
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                    cursorBrush = SolidColor(p.accent),
                    modifier = Modifier.fillMaxWidth().background(p.surfaceAlt, RoundedCornerShape(8.dp)).border(1.dp, p.border, RoundedCornerShape(8.dp)).padding(10.dp)
                )
                OutlinedButton(
                    onClick = { frontPicker.launch("image/*") },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (frontUri != null) (if (isId) "✓ Sisi Depan Dipilih" else "✓ Front Selected")
                        else (if (isId) "Pilih Foto Depan (Wajib)" else "Pick Front Photo (Required)"),
                        color = if (frontUri != null) Color(0xFF15803D) else p.ink
                    )
                }
                OutlinedButton(
                    onClick = { backPicker.launch("image/*") },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (backUri != null) (if (isId) "✓ Sisi Belakang Dipilih" else "✓ Back Selected")
                        else (if (isId) "Pilih Foto Belakang (Opsional)" else "Pick Back Photo (Optional)"),
                        color = if (backUri != null) Color(0xFF15803D) else p.ink
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { frontUri?.let { onCreate(it, backUri, title); onDismiss() } },
                enabled = frontUri != null,
                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                shape = RoundedCornerShape(8.dp)
            ) { Text(if (isId) "Buat PDF A4" else "Create A4 PDF") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isId) "Batal" else "Cancel", color = p.mute) }
        }
    )
}

/**
 * Dialog displaying scanned QR / Barcode payload with Copy and optional Open URL action.
 */
@Composable
fun QrResultDialog(
    value: String,
    isId: Boolean,
    onDismiss: () -> Unit
) {
    val p = LocalVsePalette.current
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    val isUrl = remember(value) {
        value.startsWith("http://", true) || value.startsWith("https://", true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.panel,
        title = { Text(if (isId) "Hasil Scan QR / Barcode" else "QR / Barcode Result", color = p.ink) },
        text = {
            SelectionContainer {
                Surface(color = p.surfaceAlt, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, p.border), modifier = Modifier.fillMaxWidth()) {
                    Text(value, style = MaterialTheme.typography.bodyMedium, color = p.ink, modifier = Modifier.padding(12.dp))
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isUrl) {
                    TextButton(onClick = {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(value)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        onDismiss()
                    }) { Text(if (isId) "Buka Link" else "Open Link", color = p.ink) }
                }
                Button(
                    onClick = { clipboard.setText(AnnotatedString(value)); copied = true },
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                    shape = RoundedCornerShape(8.dp)
                ) { Text(if (copied) (if (isId) "Disalin!" else "Copied!") else (if (isId) "Salin" else "Copy")) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isId) "Tutup" else "Close", color = p.mute) }
        }
    )
}
