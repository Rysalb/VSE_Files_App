package com.vse.files.domain

import kotlin.math.max

data class ViewportTransform(
    val zoom: Float,
    val panX: Float,
    val panY: Float
)

data class ClampedMerge(
    val startRow: Int,
    val startCol: Int,
    val endRow: Int,
    val endCol: Int
)

/**
 * Pure-Kotlin math powering smooth 20%-400% focal-point pinch zoom,
 * O(log N) visible row/column culling, and safe merged-range normalization.
 */
object SpreadsheetViewportMath {

    const val MIN_ZOOM = 0.20f
    const val MAX_ZOOM = 4.00f

    fun buildCumulativeOffsets(sizes: FloatArray): FloatArray {
        val out = FloatArray(sizes.size + 1)
        var acc = 0f
        for (i in sizes.indices) {
            val safe = if (sizes[i].isFinite() && sizes[i] > 0f) sizes[i] else 0f
            acc += safe
            out[i + 1] = acc
        }
        return out
    }

    /**
     * Binary search returning index i such that offsets[i] <= target < offsets[i+1],
     * clamped to [0, sizes.size - 1]. Returns 0 for empty/degenerate offset arrays.
     */
    fun findIndexAtOffset(offsets: FloatArray, target: Float): Int {
        val count = offsets.size - 1
        if (count <= 0) return 0
        if (!target.isFinite() || target <= 0f) {
            var firstVisible = 0
            while (firstVisible < count - 1 && offsets[firstVisible + 1] <= offsets[firstVisible]) {
                firstVisible++
            }
            return firstVisible
        }
        val total = offsets[count]
        if (target >= total) return count - 1
        var lo = 0
        var hi = count - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            when {
                target < offsets[mid] -> hi = mid - 1
                target >= offsets[mid + 1] -> lo = mid + 1
                else -> return mid
            }
        }
        return lo.coerceIn(0, count - 1)
    }

    fun fitZoomForWidth(contentWidth: Float, viewportWidth: Float): Float {
        require(contentWidth >= 0f && viewportWidth >= 0f) { "Dimensions must be non-negative" }
        if (contentWidth <= 1f || viewportWidth <= 1f) return 1f
        return (viewportWidth / contentWidth).coerceIn(MIN_ZOOM, 1.25f)
    }

    fun clampPan(pan: Float, contentSize: Float, zoom: Float, viewportSize: Float): Float {
        if (!pan.isFinite() || !contentSize.isFinite() || !zoom.isFinite() || !viewportSize.isFinite()) return 0f
        val scaled = contentSize * zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val maxPan = max(0f, scaled - viewportSize)
        return pan.coerceIn(0f, maxPan)
    }

    /**
     * Zooms smoothly around the touch focal point (focalX, focalY) in content viewport space
     * (measured relative to the top-left of the cell area, excluding sticky row/col headers).
     */
    fun zoomAtFocalPoint(
        curZoom: Float,
        zoomFactor: Float,
        curPanX: Float,
        curPanY: Float,
        focalX: Float,
        focalY: Float,
        panDeltaX: Float,
        panDeltaY: Float,
        contentW: Float,
        contentH: Float,
        viewW: Float,
        viewH: Float
    ): ViewportTransform {
        require(curZoom > 0f && zoomFactor > 0f) { "Zoom values must be positive" }
        val nextZoom = (curZoom * zoomFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val worldX = (curPanX + focalX) / curZoom
        val worldY = (curPanY + focalY) / curZoom
        val rawPanX = worldX * nextZoom - focalX - panDeltaX
        val rawPanY = worldY * nextZoom - focalY - panDeltaY
        return ViewportTransform(
            zoom = nextZoom,
            panX = clampPan(rawPanX, contentW, nextZoom, viewW),
            panY = clampPan(rawPanY, contentH, nextZoom, viewH)
        )
    }

    /**
     * Normalizes a parsed Excel merge range (e.g. A1:R2), rejecting invalid, out-of-bounds,
     * or degenerate 1x1 spans.
     */
    fun normalizeMergeRange(
        r1: Int,
        c1: Int,
        r2: Int,
        c2: Int,
        maxRows: Int,
        maxCols: Int
    ): ClampedMerge? {
        require(maxRows >= 0 && maxCols >= 0) { "Grid limits must be non-negative" }
        if (maxRows == 0 || maxCols == 0) return null
        val sr = minOf(r1, r2)
        val er = maxOf(r1, r2)
        val sc = minOf(c1, c2)
        val ec = maxOf(c1, c2)
        if (sr < 0 || sc < 0 || sr >= maxRows || sc >= maxCols) return null
        val clampedEr = er.coerceAtMost(maxRows - 1)
        val clampedEc = ec.coerceAtMost(maxCols - 1)
        if (clampedEr == sr && clampedEc == sc) return null
        return ClampedMerge(sr, sc, clampedEr, clampedEc)
    }
}
