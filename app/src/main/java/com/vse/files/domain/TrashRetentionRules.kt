package com.vse.files.domain

/**
 * Pure-Kotlin 30-day Recycle Bin retention and filename conflict rules used by LibraryRepository.
 */
object TrashRetentionRules {

    const val RETENTION_DAYS: Int = 30
    const val DAY_MS: Long = 24L * 60L * 60L * 1000L
    const val RETENTION_MS: Long = RETENTION_DAYS * DAY_MS

    fun daysRemaining(deletedAtMs: Long, nowMs: Long): Int {
        require(deletedAtMs >= 0L && nowMs >= 0L) { "Timestamps must be non-negative" }
        val elapsed = (nowMs - deletedAtMs).coerceAtLeast(0L)
        val left = RETENTION_MS - elapsed
        if (left <= 0L) return 0
        // Round up so 1 second after delete reports 30 days left instead of 29
        return ((left + DAY_MS - 1L) / DAY_MS).toInt().coerceIn(1, RETENTION_DAYS)
    }

    fun isExpired(deletedAtMs: Long, nowMs: Long): Boolean {
        require(deletedAtMs >= 0L && nowMs >= 0L) { "Timestamps must be non-negative" }
        return (nowMs - deletedAtMs) > RETENTION_MS
    }

    fun resolveRestoreFileName(
        entryId: String,
        trashedFileName: String,
        existingNamesLower: Set<String>
    ): String {
        val raw = trashedFileName.removePrefix("${entryId}_").ifBlank { "${entryId}_restored.bin" }
        if (raw.lowercase() !in existingNamesLower) return raw
        val dot = raw.lastIndexOf('.')
        val stem = if (dot > 0) raw.substring(0, dot) else raw
        val ext = if (dot > 0) raw.substring(dot) else ""
        var n = 2
        while ("${stem}_restored_$n$ext".lowercase() in existingNamesLower) {
            n++
        }
        return "${stem}_restored_$n$ext"
    }
}
