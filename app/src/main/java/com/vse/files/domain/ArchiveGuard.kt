package com.vse.files.domain

/**
 * Pure-Kotlin safety guard protecting ZIP / OOXML decompression against
 * Zip Slip path traversal, entry-count floods, and uncompressed size bombs.
 */
data class ArchiveGuardState(
    val entriesCount: Int = 0,
    val totalUncompressedBytes: Long = 0L
) {
    fun isValidInvariant(): Boolean =
        entriesCount in 0..ArchiveGuard.MAX_ENTRIES &&
            totalUncompressedBytes in 0L..ArchiveGuard.MAX_TOTAL_BYTES
}

sealed class GuardDecision {
    data class Accepted(val nextState: ArchiveGuardState, val sanitizedPath: String) : GuardDecision()
    data class Rejected(val reason: String) : GuardDecision()
}

object ArchiveGuard {
    const val MAX_ENTRIES = 500
    const val MAX_TOTAL_BYTES = 32L * 1024L * 1024L
    const val MAX_SINGLE_ENTRY_BYTES = 16L * 1024L * 1024L

    fun sanitizeEntryPath(rawPath: String): String? {
        if (rawPath.isBlank()) return null
        val normalized = rawPath.replace('\\', '/').trim()
        if (normalized.startsWith("/") || normalized.contains('\u0000')) return null
        if (normalized.length >= 2 && normalized[1] == ':') return null
        val segments = normalized.split('/')
        if (segments.any { it == ".." || it == "." }) return null
        return normalized
    }

    fun acceptEntry(
        state: ArchiveGuardState,
        rawPath: String,
        uncompressedBytes: Long
    ): GuardDecision {
        val cleanPath = sanitizeEntryPath(rawPath)
            ?: return GuardDecision.Rejected("Unsafe or empty archive entry path: $rawPath")

        if (uncompressedBytes < 0L) {
            return GuardDecision.Rejected("Negative uncompressed size for $cleanPath")
        }
        if (uncompressedBytes > MAX_SINGLE_ENTRY_BYTES) {
            return GuardDecision.Rejected("Entry exceeds 16 MB single-entry limit: $cleanPath")
        }
        if (state.entriesCount + 1 > MAX_ENTRIES) {
            return GuardDecision.Rejected("Archive exceeds $MAX_ENTRIES entries limit")
        }
        val nextTotal = state.totalUncompressedBytes + uncompressedBytes
        if (nextTotal > MAX_TOTAL_BYTES) {
            return GuardDecision.Rejected("Archive exceeds 32 MB uncompressed limit")
        }

        return GuardDecision.Accepted(
            nextState = ArchiveGuardState(
                entriesCount = state.entriesCount + 1,
                totalUncompressedBytes = nextTotal
            ),
            sanitizedPath = cleanPath
        )
    }
}
