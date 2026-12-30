package com.vse.files.domain

/**
 * Pure-Kotlin coordinate & CropBox transform math for PDF pages with /Rotate 0, 90, 180, 270.
 * Maps visual upright top-left UI coordinates (0..1) into unrotated PDF user-space coordinates.
 */
data class PdfAffineTransform(
    val a: Float,
    val b: Float,
    val c: Float,
    val d: Float,
    val e: Float,
    val f: Float,
    val visualWidth: Float,
    val visualHeight: Float
)

data class PdfCropFractions(
    val left: Float,
    val bottom: Float,
    val right: Float,
    val top: Float
)

object PdfPageCoordMath {

    fun normalizeRotation(rotationDeg: Int): Int {
        val mod = ((rotationDeg % 360) + 360) % 360
        return when {
            mod in 45..134 -> 90
            mod in 135..224 -> 180
            mod in 225..314 -> 270
            else -> 0
        }
    }

    /**
     * Affine transform mapping visual upright PDF coordinates (vx in 0..visualWidth right,
     * vy in 0..visualHeight up) onto unrotated PDF page coordinates inside [originX..originX+pageW, originY..originY+pageH].
     */
    fun visualToPageTransform(
        rotationDeg: Int,
        originX: Float,
        originY: Float,
        pageW: Float,
        pageH: Float
    ): PdfAffineTransform {
        require(pageW > 0f && pageH > 0f) { "PDF page dimensions must be positive" }
        return when (normalizeRotation(rotationDeg)) {
            90 -> PdfAffineTransform(0f, 1f, -1f, 0f, originX + pageW, originY, visualWidth = pageH, visualHeight = pageW)
            180 -> PdfAffineTransform(-1f, 0f, 0f, -1f, originX + pageW, originY + pageH, visualWidth = pageW, visualHeight = pageH)
            270 -> PdfAffineTransform(0f, -1f, 1f, 0f, originX, originY + pageH, visualWidth = pageH, visualHeight = pageW)
            else -> PdfAffineTransform(1f, 0f, 0f, 1f, originX, originY, visualWidth = pageW, visualHeight = pageH)
        }
    }

    /**
     * Maps normalized visual top-left point (nx, ny) to unrotated normalized PDF point (ux, uy)
     * where uy=0 is bottom and uy=1 is top.
     */
    fun mapVisualPointToUnrotated(nx: Float, ny: Float, rotationDeg: Int): Pair<Float, Float> {
        val cx = nx.coerceIn(0f, 1f)
        val cy = ny.coerceIn(0f, 1f)
        return when (normalizeRotation(rotationDeg)) {
            90 -> cy to cx
            180 -> (1f - cx) to cy
            270 -> (1f - cy) to (1f - cx)
            else -> cx to (1f - cy)
        }
    }

    /**
     * Maps visual crop fractions (left, top, right, bottom) into unrotated CropBox edge fractions
     * (left, bottom, right, top), rejecting excessive combined trims >= 0.85.
     */
    fun mapVisualCropFractionsToPage(
        visualLeft: Float,
        visualTop: Float,
        visualRight: Float,
        visualBottom: Float,
        rotationDeg: Int
    ): PdfCropFractions {
        require(visualLeft >= 0f && visualTop >= 0f && visualRight >= 0f && visualBottom >= 0f) {
            "Crop margins cannot be negative"
        }
        require(visualLeft + visualRight < 0.85f && visualTop + visualBottom < 0.85f) {
            "Crop margins are too large"
        }
        val l = visualLeft.coerceIn(0f, 0.4f)
        val t = visualTop.coerceIn(0f, 0.4f)
        val r = visualRight.coerceIn(0f, 0.4f)
        val b = visualBottom.coerceIn(0f, 0.4f)
        return when (normalizeRotation(rotationDeg)) {
            90 -> PdfCropFractions(left = t, bottom = l, right = b, top = r)
            180 -> PdfCropFractions(left = r, bottom = t, right = l, top = b)
            270 -> PdfCropFractions(left = b, bottom = r, right = t, top = l)
            else -> PdfCropFractions(left = l, bottom = b, right = r, top = t)
        }
    }
}
