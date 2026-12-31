package com.vse.files.domain

import java.util.Locale

data class MergedDocKey(
    val id: String,
    val title: String,
    val uriString: String,
    val sizeBytes: Long,
    val updatedAtMs: Long
)

/**
 * Pure-Kotlin helper controlling which device document extensions appear automatically on Home
 * and deduplicating Vault items against discovered device storage documents.
 */
object DeviceDocFilterRules {

    val SUPPORTED_DOCUMENT_EXTENSIONS: Set<String> = setOf(
        "pdf",
        "doc", "docx", "rtf",
        "xls", "xlsx", "csv", "tsv",
        "ppt", "pptx",
        "txt", "md", "html", "htm"
    )

    fun isSupportedDocumentName(fileName: String): Boolean {
        val clean = fileName.trim()
        if (clean.isEmpty() || clean.startsWith(".")) return false
        val dot = clean.lastIndexOf('.')
        if (dot <= 0 || dot >= clean.length - 1) return false
        val ext = clean.substring(dot + 1).lowercase(Locale.ROOT)
        return ext in SUPPORTED_DOCUMENT_EXTENSIONS
    }

    /**
     * Merges Vault items (priority) with auto-scanned device items, dropping duplicates
     * sharing the same URI OR identical (lowercase title + sizeBytes > 0), then sorts newest-first.
     */
    fun mergeAndDedupeIds(
        vaultItems: List<MergedDocKey>,
        deviceItems: List<MergedDocKey>
    ): List<String> {
        val seenUris = HashSet<String>(vaultItems.size + deviceItems.size)
        val seenTitleSize = HashSet<String>(vaultItems.size + deviceItems.size)
        val kept = ArrayList<MergedDocKey>(vaultItems.size + deviceItems.size)

        for (item in vaultItems) {
            if (seenUris.add(item.uriString)) {
                if (item.sizeBytes > 0L) seenTitleSize.add("${item.title.lowercase(Locale.ROOT)}|${item.sizeBytes}")
                kept.add(item)
            }
        }
        for (item in deviceItems) {
            if (!isSupportedDocumentName(item.title)) continue
            if (item.uriString in seenUris) continue
            val tsKey = "${item.title.lowercase(Locale.ROOT)}|${item.sizeBytes}"
            if (item.sizeBytes > 0L && tsKey in seenTitleSize) continue
            seenUris.add(item.uriString)
            if (item.sizeBytes > 0L) seenTitleSize.add(tsKey)
            kept.add(item)
        }
        return kept.sortedByDescending { it.updatedAtMs }.map { it.id }
    }
}
