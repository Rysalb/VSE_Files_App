package com.vse.files.domain

import kotlin.math.abs

data class NormTextRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
)

data class SnapResult(
    val rect: NormTextRect,
    val snappedCenterX: Boolean,
    val snappedCenterY: Boolean,
    val snappedLeftMargin: Boolean,
    val snappedRightMargin: Boolean
)

/**
 * Pure-Kotlin geometry rules for precision PDF "Add Text" / "Edit Text" placement.
 * Handles bounding clamps, snap-to-center / margin guides, fine nudging, and resizing.
 */
object TextSnapRules {

    const val MIN_W = 0.08f
    const val MIN_H = 0.03f
    const val MAX_W = 0.96f
    const val MAX_H = 0.70f
    const val MARGIN_LEFT = 0.06f
    const val MARGIN_RIGHT = 0.94f
    const val SNAP_TOLERANCE = 0.015f
    const val NUDGE_STEP = 0.005f

    fun clampRect(rect: NormTextRect): NormTextRect {
        val w = rect.w.coerceIn(MIN_W, MAX_W)
        val h = rect.h.coerceIn(MIN_H, MAX_H)
        val x = rect.x.coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val y = rect.y.coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return NormTextRect(x, y, w, h)
    }

    fun applySnap(raw: NormTextRect, snapEnabled: Boolean = true, tolerance: Float = SNAP_TOLERANCE): SnapResult {
        require(tolerance >= 0f && tolerance <= 0.1f) { "Snap tolerance out of bounds" }
        val base = clampRect(raw)
        if (!snapEnabled) return SnapResult(base, false, false, false, false)

        var x = base.x
        var y = base.y
        var snapCX = false
        var snapCY = false
        var snapL = false
        var snapR = false

        val centerX = x + base.w * 0.5f
        val centerY = y + base.h * 0.5f

        when {
            abs(centerX - 0.5f) <= tolerance -> {
                x = 0.5f - base.w * 0.5f
                snapCX = true
            }
            abs(x - MARGIN_LEFT) <= tolerance -> {
                x = MARGIN_LEFT
                snapL = true
            }
            abs((x + base.w) - MARGIN_RIGHT) <= tolerance -> {
                x = MARGIN_RIGHT - base.w
                snapR = true
            }
        }
        if (abs(centerY - 0.5f) <= tolerance) {
            y = 0.5f - base.h * 0.5f
            snapCY = true
        }
        return SnapResult(clampRect(NormTextRect(x, y, base.w, base.h)), snapCX, snapCY, snapL, snapR)
    }

    fun nudge(rect: NormTextRect, dx: Float, dy: Float): NormTextRect {
        require(dx.isFinite() && dy.isFinite()) { "Nudge delta must be finite" }
        return clampRect(rect.copy(x = rect.x + dx, y = rect.y + dy))
    }

    fun resize(rect: NormTextRect, dw: Float, dh: Float): NormTextRect {
        require(dw.isFinite() && dh.isFinite()) { "Resize delta must be finite" }
        val nextW = (rect.w + dw).coerceIn(MIN_W, (1f - rect.x).coerceAtLeast(MIN_W))
        val nextH = (rect.h + dh).coerceIn(MIN_H, (1f - rect.y).coerceAtLeast(MIN_H))
        return clampRect(rect.copy(w = nextW, h = nextH))
    }

    fun centerHorizontally(rect: NormTextRect): NormTextRect {
        val c = clampRect(rect)
        return clampRect(c.copy(x = 0.5f - c.w * 0.5f))
    }
}
