package com.vse.files.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vse.files.ToolTab
import com.vse.files.domain.DetectedFormat
import com.vse.files.ui.components.ToolIcons
import com.vse.files.ui.components.VseIcons
import com.vse.files.ui.theme.LocalVsePalette

enum class ToolCategoryKey(val labelId: String, val labelEn: String) {
    ALL("Semua", "All"),
    SCAN("Pindai", "Scan"),
    TO_PDF("Ke PDF", "Convert to PDF"),
    FROM_PDF("Dari PDF", "Convert from PDF"),
    ORGANIZE("Atur", "Organize"),
    EDIT_SIGN("Edit & Tanda", "Edit & Sign"),
    SECURITY("Keamanan", "Security"),
    OPTIMIZE("Optimasi & OCR", "Optimize")
}

private data class LayeredToolCardData(
    val id: String,
    val titleId: String,
    val titleEn: String,
    val keywords: String,
    val category: ToolCategoryKey,
    val docTint: Color,
    val badgeColor: Color,
    val icon: ImageVector,
    val onClick: () -> Unit
)

/**
 * Pure-Kotlin helper used by UI and unit tests to filter tool items cleanly.
 */
fun matchesToolFilter(titleEn: String, titleId: String, keywords: String, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    return titleEn.lowercase().contains(q) ||
        titleId.lowercase().contains(q) ||
        keywords.lowercase().contains(q)
}

enum class DirectToolAction {
    IMG_TO_PDF,
    WORD_TO_PDF,
    EXCEL_TO_PDF,
    PPT_TO_PDF,
    TEXT_TO_PDF,
    PDF_TO_WORD,
    PDF_TO_EXCEL,
    PDF_TO_IMAGE,
    SPLIT_PDF,
    COMPRESS_PDF,
    ORGANIZE_PAGES,
    CROP_PDF,
    EDIT_PDF,
    SIGN_PDF,
    WATERMARK_PDF,
    PAGE_NUMBERS_PDF,
    REDACT_PDF,
    FILL_FORMS_PDF,
    PROTECT_PDF,
    UNLOCK_PDF,
    MAIL_MERGE
}

/**
 * Clean, airy "All Tools" catalog inspired by the user's layout reference:
 * Search tools pill -> Horizontal category chips -> Layered document-silhouette + color badge icons
 * -> Bottom Offline Processing privacy card. Styled natively in VSE Warm Paper / Obsidian theme.
 */
@Composable
fun AllToolsCatalogView(
    isId: Boolean,
    isLandscape: Boolean,
    trashCount: Int,
    onScanDocument: () -> Unit,
    onBatchScan: () -> Unit,
    onIdCardScan: () -> Unit,
    onQrScanner: () -> Unit,
    onOpenToolTab: (ToolTab, String?) -> Unit,
    onPickToolSource: (DirectToolAction) -> Unit,
    onOpenBlankPdf: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenExtractTextOcr: () -> Unit,
    onOpenSearchablePdfOcr: () -> Unit
) {
    val p = LocalVsePalette.current
    val cols = if (isLandscape) 4 else 3
    var toolQuery by rememberSaveable { mutableStateOf("") }
    var selectedCat by rememberSaveable { mutableStateOf(ToolCategoryKey.ALL) }

    val allTools = remember(trashCount, p.isDark) {
        listOf(
            // SCAN
            LayeredToolCardData("scan_doc", "Pindai Dokumen", "Scan Document", "camera scan ocr paper", ToolCategoryKey.SCAN, Color(0xFFD1FAE5), Color(0xFF059669), VseIcons.DocumentScanner, onScanDocument),
            LayeredToolCardData("batch_scan", "Pindai Massal", "Batch Scan", "multi page batch camera", ToolCategoryKey.SCAN, Color(0xFFFFEDD5), Color(0xFFEA580C), ToolIcons.BatchStack, onBatchScan),
            LayeredToolCardData("id_card", "Pindai KTP / ID", "ID Card Scan", "ktp sim card front back", ToolCategoryKey.SCAN, Color(0xFFDBEAFE), Color(0xFF2563EB), ToolIcons.IdCardBadge, onIdCardScan),
            LayeredToolCardData("qr_scan", "Pindai QR", "QR Scanner", "qr barcode link code", ToolCategoryKey.SCAN, Color(0xFFEDE9FE), Color(0xFF7C3AED), ToolIcons.QrCodeIcon, onQrScanner),

            // CONVERT TO PDF (direct source picker)
            LayeredToolCardData("img_pdf", "Gambar ke PDF", "Image to PDF", "jpg png photo gallery", ToolCategoryKey.TO_PDF, Color(0xFFFEE2E2), Color(0xFFDC2626), ToolIcons.ImageToPdf) { onPickToolSource(DirectToolAction.IMG_TO_PDF) },
            LayeredToolCardData("word_pdf", "Word ke PDF", "Word to PDF", "docx doc rtf convert", ToolCategoryKey.TO_PDF, Color(0xFFDBEAFE), Color(0xFF2563EB), ToolIcons.OfficeToPdf) { onPickToolSource(DirectToolAction.WORD_TO_PDF) },
            LayeredToolCardData("xls_pdf", "Excel ke PDF", "Excel to PDF", "xlsx xls csv sheet", ToolCategoryKey.TO_PDF, Color(0xFFDCFCE7), Color(0xFF16A34A), ToolIcons.ExcelGrid) { onPickToolSource(DirectToolAction.EXCEL_TO_PDF) },
            LayeredToolCardData("ppt_pdf", "PPT ke PDF", "PPT to PDF", "pptx ppt slides", ToolCategoryKey.TO_PDF, Color(0xFFFFEDD5), Color(0xFFEA580C), ToolIcons.SlidesDeck) { onPickToolSource(DirectToolAction.PPT_TO_PDF) },
            LayeredToolCardData("txt_pdf", "Teks ke PDF", "Text to PDF", "txt md html code", ToolCategoryKey.TO_PDF, Color(0xFFE2E8F0), Color(0xFF334155), ToolIcons.PdfToText) { onPickToolSource(DirectToolAction.TEXT_TO_PDF) },

            // CONVERT FROM PDF (direct source picker)
            LayeredToolCardData("pdf_word", "PDF ke Word", "PDF to Word", "docx editable convert", ToolCategoryKey.FROM_PDF, Color(0xFFDBEAFE), Color(0xFF2563EB), ToolIcons.PdfToWord) { onPickToolSource(DirectToolAction.PDF_TO_WORD) },
            LayeredToolCardData("pdf_xls", "PDF ke Excel", "PDF to Excel", "xlsx table spreadsheet", ToolCategoryKey.FROM_PDF, Color(0xFFDCFCE7), Color(0xFF16A34A), ToolIcons.PdfToExcel) { onPickToolSource(DirectToolAction.PDF_TO_EXCEL) },
            LayeredToolCardData("pdf_img", "PDF ke Gambar", "PDF to Image", "png jpg zip export", ToolCategoryKey.FROM_PDF, Color(0xFFF3E8FF), Color(0xFF9333EA), ToolIcons.PdfToImage) { onPickToolSource(DirectToolAction.PDF_TO_IMAGE) },

            // ORGANIZE
            LayeredToolCardData("merge", "Gabung PDF", "Merge PDF", "combine join multiple", ToolCategoryKey.ORGANIZE, Color(0xFFEDE9FE), Color(0xFF7C3AED), VseIcons.MergeLayers) { onOpenToolTab(ToolTab.MERGE_PDF, null) },
            LayeredToolCardData("split", "Pisah PDF", "Split PDF", "extract pages range", ToolCategoryKey.ORGANIZE, Color(0xFFD1FAE5), Color(0xFF059669), ToolIcons.SplitPages) { onPickToolSource(DirectToolAction.SPLIT_PDF) },
            LayeredToolCardData("organize", "Atur Halaman", "Organize Pages", "rotate reorder delete", ToolCategoryKey.ORGANIZE, Color(0xFFFEF3C7), Color(0xFFD97706), ToolIcons.RotatePage) { onPickToolSource(DirectToolAction.ORGANIZE_PAGES) },
            LayeredToolCardData("crop", "Potong PDF", "Crop PDF", "trim margin cropbox", ToolCategoryKey.ORGANIZE, Color(0xFFF3E8FF), Color(0xFF9333EA), ToolIcons.CropFrame) { onPickToolSource(DirectToolAction.CROP_PDF) },
            LayeredToolCardData("blank", "PDF Kosong", "Blank PDF", "new create empty page", ToolCategoryKey.ORGANIZE, Color(0xFFCFFAFE), Color(0xFF0891B2), ToolIcons.BlankDocPlus, onOpenBlankPdf),

            // EDIT & SIGN (direct source picker + exact editor tab deep-link)
            LayeredToolCardData("edit_pdf", "Edit PDF", "Edit PDF", "draw highlight text shapes", ToolCategoryKey.EDIT_SIGN, Color(0xFFFCE7F3), Color(0xFFDB2777), VseIcons.Highlighter) { onPickToolSource(DirectToolAction.EDIT_PDF) },
            LayeredToolCardData("sign_pdf", "Tanda Tangan", "Sign PDF", "signature draw png", ToolCategoryKey.EDIT_SIGN, Color(0xFFDBEAFE), Color(0xFF3B82F6), ToolIcons.SignNib) { onPickToolSource(DirectToolAction.SIGN_PDF) },
            LayeredToolCardData("watermark", "Watermark", "Watermark", "stamp diagonal text", ToolCategoryKey.EDIT_SIGN, Color(0xFFCFFAFE), Color(0xFF0E7490), ToolIcons.WatermarkStamp) { onPickToolSource(DirectToolAction.WATERMARK_PDF) },
            LayeredToolCardData("page_num", "Nomor Hal", "Page Numbers", "footer numbering", ToolCategoryKey.EDIT_SIGN, Color(0xFFF3E8FF), Color(0xFF9333EA), ToolIcons.PageNumbersIcon) { onPickToolSource(DirectToolAction.PAGE_NUMBERS_PDF) },
            LayeredToolCardData("redact", "Redaksi", "Redact PDF", "hide black sensitive", ToolCategoryKey.EDIT_SIGN, Color(0xFFE2E8F0), Color(0xFF1F2937), ToolIcons.RedactBar) { onPickToolSource(DirectToolAction.REDACT_PDF) },
            LayeredToolCardData("forms", "AcroForm", "Fill Forms", "checkbox radio input", ToolCategoryKey.EDIT_SIGN, Color(0xFFDBEAFE), Color(0xFF1D4ED8), ToolIcons.FormCheck) { onPickToolSource(DirectToolAction.FILL_FORMS_PDF) },
            LayeredToolCardData("mail_merge", "Mail Merge", "Mail Merge", "word csv xlsx template", ToolCategoryKey.EDIT_SIGN, Color(0xFFE0E7FF), Color(0xFF4F46E5), ToolIcons.MailMergeIcon) { onPickToolSource(DirectToolAction.MAIL_MERGE) },

            // SECURITY (direct source picker + Lock tab)
            LayeredToolCardData("protect", "Kunci PDF", "Protect PDF", "password encrypt aes", ToolCategoryKey.SECURITY, Color(0xFFFEE2E2), Color(0xFFDC2626), VseIcons.Lock) { onPickToolSource(DirectToolAction.PROTECT_PDF) },
            LayeredToolCardData("unlock", "Buka Kunci", "Unlock PDF", "decrypt remove password", ToolCategoryKey.SECURITY, Color(0xFFFFEDD5), Color(0xFFEA580C), ToolIcons.LockOpen) { onPickToolSource(DirectToolAction.UNLOCK_PDF) },
            LayeredToolCardData(
                "trash",
                if (trashCount > 0) "Sampah ($trashCount)" else "Sampah",
                if (trashCount > 0) "Trash ($trashCount)" else "Recycle Bin",
                "deleted restore bin 30",
                ToolCategoryKey.SECURITY,
                Color(0xFFFEE2E2),
                Color(0xFFB83222),
                VseIcons.Delete,
                onOpenTrash
            ),

            // OPTIMIZE & OCR
            LayeredToolCardData("compress", "Kompres PDF", "Compress PDF", "shrink size smaller", ToolCategoryKey.OPTIMIZE, Color(0xFFDCFCE7), Color(0xFF16A34A), ToolIcons.CompressBox) { onPickToolSource(DirectToolAction.COMPRESS_PDF) },
            LayeredToolCardData("extract_ocr", "Ekstrak Teks", "Extract text", "ocr scan copy txt image", ToolCategoryKey.OPTIMIZE, Color(0xFFDBEAFE), Color(0xFF2563EB), ToolIcons.PdfToText, onOpenExtractTextOcr),
            LayeredToolCardData("searchable_ocr", "PDF Bisa Dicari", "Searchable PDF", "ocr searchable layer scan", ToolCategoryKey.OPTIMIZE, Color(0xFFD1FAE5), Color(0xFF059669), ToolIcons.SearchablePdfIcon, onOpenSearchablePdfOcr)
        )
    }

    val sectionsToShow = remember(allTools, selectedCat, toolQuery) {
        val cats = if (selectedCat == ToolCategoryKey.ALL) {
            listOf(
                ToolCategoryKey.SCAN,
                ToolCategoryKey.TO_PDF,
                ToolCategoryKey.FROM_PDF,
                ToolCategoryKey.ORGANIZE,
                ToolCategoryKey.EDIT_SIGN,
                ToolCategoryKey.SECURITY,
                ToolCategoryKey.OPTIMIZE
            )
        } else listOf(selectedCat)

        cats.mapNotNull { cat ->
            val items = allTools.filter {
                it.category == cat && matchesToolFilter(it.titleEn, it.titleId, it.keywords, toolQuery)
            }
            if (items.isEmpty()) null else cat to items
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Pill Search Bar ("Search tools")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(p.panel)
                .border(1.dp, p.border, RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(VseIcons.Search, null, tint = p.mute, modifier = Modifier.size(18.dp))
            BasicTextField(
                value = toolQuery,
                onValueChange = { toolQuery = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.ink),
                cursorBrush = SolidColor(p.accent),
                decorationBox = { inner ->
                    if (toolQuery.isEmpty()) {
                        Text(
                            if (isId) "Cari alat (OCR, gabung, KTP…)" else "Search tools (OCR, merge, ID…)",
                            color = p.mute,
                            fontSize = 14.sp
                        )
                    }
                    inner()
                },
                modifier = Modifier.weight(1f)
            )
            if (toolQuery.isNotEmpty()) {
                Icon(VseIcons.Close, null, tint = p.mute, modifier = Modifier.size(17.dp).clickable { toolQuery = "" })
            }
        }

        // Horizontal Category Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ToolCategoryKey.values().forEach { cat ->
                val active = selectedCat == cat
                Surface(
                    color = if (active) p.ink else p.panel,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, if (active) p.ink else p.border),
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { selectedCat = cat }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text(
                            text = if (isId) cat.labelId else cat.labelEn,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
                            color = if (active) p.bg else p.ink,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Categorized Sections with Airy Layered Document-Badge Icons
        if (sectionsToShow.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isId) "Alat tidak ditemukan untuk \"$toolQuery\"" else "No tools matching \"$toolQuery\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.mute
                )
            }
        } else {
            sectionsToShow.forEach { (cat, items) ->
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isId) cat.labelId else cat.labelEn,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                        color = p.ink
                    )
                    items.chunked(cols).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { tool ->
                                LayeredToolItemCell(
                                    tool = tool,
                                    isId = isId,
                                    isDark = p.isDark,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(cols - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Offline Privacy Card (matching clean trust badge footer)
        Surface(
            color = p.panel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF16A34A).copy(alpha = if (p.isDark) 0.2f else 0.12f))
                ) {
                    Icon(ToolIcons.ShieldCheck, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (isId) "Pemrosesan Lokal & Privat" else "Local & Private Processing",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.ink
                    )
                    Text(
                        if (isId) "Dokumen Anda diproses langsung di perangkat tanpa diunggah ke server. Fitur AI Scan, OCR & QR mengunduh model ringkas sekali saja lewat Google Play Services."
                        else "Your files are processed on-device and never uploaded to any server. AI Scan, OCR & QR download compact models once via Google Play Services.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                        color = p.mute
                    )
                }
            }
        }
    }
}

@Composable
private fun LayeredToolItemCell(
    tool: LayeredToolCardData,
    isId: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val p = LocalVsePalette.current
    val sheetBg = if (isDark) tool.badgeColor.copy(alpha = 0.22f) else tool.docTint
    val lineColor = if (isDark) Color.White.copy(alpha = 0.2f) else tool.badgeColor.copy(alpha = 0.22f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { tool.onClick() }
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        // Layered Document Silhouette + Overlapping Rounded Badge Icon
        Box(modifier = Modifier.size(width = 56.dp, height = 50.dp)) {
            // Back tilted-look mini document sheet
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(width = 36.dp, height = 44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(sheetBg)
                    .padding(horizontal = 6.dp, vertical = 9.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.fillMaxWidth(0.75f).height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(lineColor))
                    Box(Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(lineColor))
                    Box(Modifier.fillMaxWidth(0.55f).height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(lineColor))
                }
            }
            // Front vivid rounded icon badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-2).dp, y = (-2).dp)
                    .size(31.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(tool.badgeColor)
                    .border(1.5.dp, p.bg, RoundedCornerShape(9.dp))
            ) {
                Icon(
                    imageVector = tool.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = if (isId) tool.titleId else tool.titleEn,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                lineHeight = 14.sp
            ),
            color = p.ink,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
