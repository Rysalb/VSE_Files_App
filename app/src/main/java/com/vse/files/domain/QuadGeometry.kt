package com.vse.files.domain

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Normalized 2D coordinate in [0f, 1f] relative to image bounds.
 */
data class Point2D(
    val x: Float,
    val y: Float
) {
    fun isFinite(): Boolean = x.isFinite() && y.isFinite()

    fun clamped(): Point2D = Point2D(
        x = if (x.isFinite()) x.coerceIn(0f, 1f) else 0f,
        y = if (y.isFinite()) y.coerceIn(0f, 1f) else 0f
    )
}

/**
 * Ordered 4-corner document quadrilateral in normalized [0f, 1f] coordinates:
 * topLeft -> topRight -> bottomRight -> bottomLeft.
 */
data class DocumentQuad(
    val topLeft: Point2D,
    val topRight: Point2D,
    val bottomRight: Point2D,
    val bottomLeft: Point2D
) {
    fun asList(): List<Point2D> = listOf(topLeft, topRight, bottomRight, bottomLeft)

    companion object {
        val DEFAULT_MARGIN = DocumentQuad(
            topLeft = Point2D(0.08f, 0.08f),
            topRight = Point2D(0.92f, 0.08f),
            bottomRight = Point2D(0.92f, 0.92f),
            bottomLeft = Point2D(0.08f, 0.92f)
        )

        val FULL_FRAME = DocumentQuad(
            topLeft = Point2D(0f, 0f),
            topRight = Point2D(1f, 0f),
            bottomRight = Point2D(1f, 1f),
            bottomLeft = Point2D(0f, 1f)
        )
    }
}

/**
 * Pure-Kotlin geometry utilities for perspective quad ordering, validation,
 * aspect-ratio estimation, and grayscale luminance edge detection.
 */
object QuadGeometry {

    data class QuadDetectionResult(
        val quad: DocumentQuad,
        val confidence: Float,
        val isDetected: Boolean
    )

    const val MIN_VALID_AREA = 0.01f

    /**
     * Clamps all 4 corners to [0f, 1f], rejecting non-finite coordinates first.
     */
    fun clampQuad(quad: DocumentQuad): DocumentQuad? {
        val points = quad.asList()
        if (points.any { !it.isFinite() }) return null
        return DocumentQuad(
            topLeft = quad.topLeft.clamped(),
            topRight = quad.topRight.clamped(),
            bottomRight = quad.bottomRight.clamped(),
            bottomLeft = quad.bottomLeft.clamped()
        )
    }

    /**
     * Orders an arbitrary 4-point collection into TL -> TR -> BR -> BL clockwise order.
     */
    fun orderCorners(points: List<Point2D>): DocumentQuad? {
        if (points.size != 4) return null
        if (points.any { !it.isFinite() }) return null

        val clamped = points.map { it.clamped() }
        val cx = clamped.sumOf { it.x.toDouble() } / 4.0
        val cy = clamped.sumOf { it.y.toDouble() } / 4.0

        // Sort clockwise around centroid starting from top-left (-3*PI/4)
        val sorted = clamped.sortedBy { p ->
            atan2(p.y - cy, p.x - cx)
        }
        // Find the corner closest to (0, 0) via x+y sum as top-left anchor, preserving cyclic order
        val tlIndex = sorted.indices.minByOrNull { i -> sorted[i].x + sorted[i].y } ?: 0
        val tl = sorted[tlIndex]
        val tr = sorted[(tlIndex + 1) % 4]
        val br = sorted[(tlIndex + 2) % 4]
        val bl = sorted[(tlIndex + 3) % 4]
        return DocumentQuad(topLeft = tl, topRight = tr, bottomRight = br, bottomLeft = bl)
    }

    /**
     * Computes polygon area using the shoelace formula on normalized coordinates.
     */
    fun quadArea(quad: DocumentQuad): Float {
        val pts = quad.asList()
        var sum = 0.0
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            sum += (a.x.toDouble() * b.y.toDouble()) - (b.x.toDouble() * a.y.toDouble())
        }
        return abs(sum * 0.5).toFloat()
    }

    /**
     * Verifies all four interior turns point the same direction (strictly convex).
     */
    fun isConvex(quad: DocumentQuad): Boolean {
        val pts = quad.asList()
        var expectedSign = 0
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % 4]
            val c = pts[(i + 2) % 4]
            val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            if (abs(cross) < 1e-6f) return false
            val sign = if (cross > 0f) 1 else -1
            if (expectedSign == 0) {
                expectedSign = sign
            } else if (expectedSign != sign) {
                return false
            }
        }
        return true
    }

    /**
     * Checks that a quad is finite, inside [0, 1], strictly convex, and covers >= MIN_VALID_AREA.
     */
    fun isValidQuad(quad: DocumentQuad): Boolean {
        val pts = quad.asList()
        if (pts.any { !it.isFinite() }) return false
        if (pts.any { it.x < 0f || it.x > 1f || it.y < 0f || it.y > 1f }) return false
        if (!isConvex(quad)) return false
        return quadArea(quad) >= MIN_VALID_AREA
    }

    /**
     * Estimates target output aspect ratio (width / height) from pixel dimensions and quad edges.
     */
    fun estimateTargetAspectRatio(
        quad: DocumentQuad,
        sourceWidth: Int,
        sourceHeight: Int
    ): Float {
        if (sourceWidth <= 0 || sourceHeight <= 0) return 1f / 1.414f
        val topW = hypot(
            ((quad.topRight.x - quad.topLeft.x) * sourceWidth).toDouble(),
            ((quad.topRight.y - quad.topLeft.y) * sourceHeight).toDouble()
        )
        val bottomW = hypot(
            ((quad.bottomRight.x - quad.bottomLeft.x) * sourceWidth).toDouble(),
            ((quad.bottomRight.y - quad.bottomLeft.y) * sourceHeight).toDouble()
        )
        val leftH = hypot(
            ((quad.bottomLeft.x - quad.topLeft.x) * sourceWidth).toDouble(),
            ((quad.bottomLeft.y - quad.topLeft.y) * sourceHeight).toDouble()
        )
        val rightH = hypot(
            ((quad.bottomRight.x - quad.topRight.x) * sourceWidth).toDouble(),
            ((quad.bottomRight.y - quad.topRight.y) * sourceHeight).toDouble()
        )
        val avgW = max(1.0, (topW + bottomW) * 0.5)
        val avgH = max(1.0, (leftH + rightH) * 0.5)
        return (avgW / avgH).toFloat().coerceIn(0.25f, 4.0f)
    }

    /**
     * Pure-Kotlin Sobel edge gradient + bright-sheet quad detector on a downsampled
     * grayscale buffer [0f..255f]. Falls back cleanly to DEFAULT_MARGIN when contrast is uniform.
     */
    fun detectDocumentQuadFromLuma(
        luma: FloatArray,
        width: Int,
        height: Int
    ): DocumentQuad = detectDocumentQuadWithConfidence(luma, width, height).quad

    /**
     * Detects a candidate document quad using a two-stage pure-Kotlin pipeline:
     * 1) Gaussian smoothing + directional Sobel + oriented edge-line fitting (detects light paper
     *    even against light/textured gray walls with perspective skew, like poster scans).
     * 2) Bright-sheet corner fallback for steeply angled (>16 deg) white paper on dark surfaces.
     *
     * Rejects blank frames and uniform repeating textures (e.g. checkerboards).
     */
    fun detectDocumentQuadWithConfidence(
        luma: FloatArray,
        width: Int,
        height: Int
    ): QuadDetectionResult {
        if (width < 16 || height < 16 || luma.size < width * height) {
            return QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false)
        }

        // 1) Separable 3x3 Gaussian blur to suppress wall speckle & sensor noise
        val smooth = FloatArray(width * height)
        val temp = FloatArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val xm = max(0, x - 1)
                val xp = min(width - 1, x + 1)
                temp[row + x] = (luma[row + xm] + 2f * luma[row + x] + luma[row + xp]) * 0.25f
            }
        }
        for (y in 0 until height) {
            val ym = max(0, y - 1) * width
            val yc = y * width
            val yp = min(height - 1, y + 1) * width
            for (x in 0 until width) {
                smooth[yc + x] = (temp[ym + x] + 2f * temp[yc + x] + temp[yp + x]) * 0.25f
            }
        }

        // 2) Directional Sobel gradients (gx, gy, total mag)
        val gxArr = FloatArray(width * height)
        val gyArr = FloatArray(width * height)
        val grad = FloatArray(width * height)
        var maxGrad = 0f
        var gradSum = 0.0
        var gradCount = 0
        for (y in 1 until height - 1) {
            val row = y * width
            val rUp = (y - 1) * width
            val rDn = (y + 1) * width
            for (x in 1 until width - 1) {
                val tl = smooth[rUp + x - 1]
                val tc = smooth[rUp + x]
                val tr = smooth[rUp + x + 1]
                val ml = smooth[row + x - 1]
                val mr = smooth[row + x + 1]
                val bl = smooth[rDn + x - 1]
                val bc = smooth[rDn + x]
                val br = smooth[rDn + x + 1]
                val gx = (-tl + tr - 2f * ml + 2f * mr - bl + br)
                val gy = (-tl - 2f * tc - tr + bl + 2f * bc + br)
                val g = hypot(gx.toDouble(), gy.toDouble()).toFloat()
                gxArr[row + x] = gx
                gyArr[row + x] = gy
                grad[row + x] = g
                if (g > maxGrad) maxGrad = g
                gradSum += g
                gradCount++
            }
        }
        if (maxGrad < 18f) {
            return QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false)
        }
        val meanGrad = (gradSum / gradCount.coerceAtLeast(1)).toFloat()
        // Reject dense uniform repeating grids/checkerboards (very high average gradient across frame)
        if (meanGrad > maxGrad * 0.36f) {
            return QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false)
        }

        // 3) Reject strongly periodic checkerboard scenes via sign-alternation count along central row/col
        val midY = height / 2
        val midX = width / 2
        val rowFlips = countLumaSignFlips(smooth, midY * width, 1, width - 2, 16f)
        val colFlips = countLumaSignFlips(smooth, midX, width, height - 2, 16f)
        if (rowFlips >= 10 && colFlips >= 10 && meanGrad > 28f) {
            return QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false)
        }

        // 4) Oriented edge-line rectangle detector (primary — works on low-contrast gray walls too!)
        val lineResult = detectByOrientedBorderLines(smooth, gxArr, gyArr, maxGrad, meanGrad, width, height)
        if (lineResult.isDetected) return lineResult

        // 5) Fallback: bright-sheet Sobel 4-extreme detector (handles steeply tilted white paper on dark desk)
        return detectByBrightSheetFallback(luma, grad, maxGrad, width, height)
    }

    private fun countLumaSignFlips(
        luma: FloatArray,
        startOffset: Int,
        stride: Int,
        count: Int,
        minStep: Float
    ): Int {
        if (count < 4) return 0
        var flips = 0
        var prevSign = 0
        var prevVal = luma[startOffset]
        for (i in 1 until count) {
            val v = luma[startOffset + i * stride]
            val d = v - prevVal
            if (abs(d) >= minStep) {
                val sign = if (d > 0f) 1 else -1
                if (prevSign != 0 && sign != prevSign) flips++
                prevSign = sign
                prevVal = v
            }
        }
        return flips
    }

    private data class BorderLine(
        val isVertical: Boolean,
        val interceptNorm: Float, // x at y=0.5 (vertical) or y at x=0.5 (horizontal)
        val slope: Float,         // dx/dy (vertical) or dy/dx (horizontal)
        val polarity: Float,      // signed gradient direction consistency [-1..1]
        val score: Float
    )

    private fun detectByOrientedBorderLines(
        smooth: FloatArray,
        gxArr: FloatArray,
        gyArr: FloatArray,
        maxGrad: Float,
        meanGrad: Float,
        width: Int,
        height: Int
    ): QuadDetectionResult {
        // Compute low-frequency directional step-edge maps over a ±3 px normal span (boosts real
        // paper-to-wall borders & soft shadows while suppressing thin printed lines & wall speckles).
        val stepX = FloatArray(width * height)
        val stepY = FloatArray(width * height)
        for (y in 3 until height - 3) {
            val row = y * width
            for (x in 3 until width - 3) {
                val leftAvg = (smooth[row + x - 3] + smooth[row + x - 2] + smooth[row + x - 1]) / 3f
                val rightAvg = (smooth[row + x + 1] + smooth[row + x + 2] + smooth[row + x + 3]) / 3f
                val topAvg = (smooth[(y - 3) * width + x] + smooth[(y - 2) * width + x] + smooth[(y - 1) * width + x]) / 3f
                val botAvg = (smooth[(y + 1) * width + x] + smooth[(y + 2) * width + x] + smooth[(y + 3) * width + x]) / 3f
                stepX[row + x] = rightAvg - leftAvg
                stepY[row + x] = botAvg - topAvg
            }
        }

        // Compute adaptive low-contrast edge floor so subtle white-on-gray-wall borders still register.
        val edgeCap = max(24f, min(maxGrad * 0.24f, max(meanGrad * 1.2f, 38f)))
        val minStep = 3.4f
        val slopes = floatArrayOf(
            -0.28f, -0.22f, -0.17f, -0.12f, -0.08f, -0.05f, -0.025f,
            0f,
            0.025f, 0.05f, 0.08f, 0.12f, 0.17f, 0.22f, 0.28f
        )

        // Allow consistent polarity of EITHER sign along each edge (a white sheet curling on a light
        // wall often creates a dark seam on one side and a bright step on the opposite side).
        val leftCandidates = findBorderLineCandidates(
            isVertical = true, searchStart = 0.04f, searchEnd = 0.42f,
            stepMap = stepX, orthoStepMap = stepY, rawGrad = gxArr, orthoGrad = gyArr,
            minStep = minStep, edgeCap = edgeCap, slopes = slopes, width = width, height = height
        )
        val rightCandidates = findBorderLineCandidates(
            isVertical = true, searchStart = 0.58f, searchEnd = 0.94f,
            stepMap = stepX, orthoStepMap = stepY, rawGrad = gxArr, orthoGrad = gyArr,
            minStep = minStep, edgeCap = edgeCap, slopes = slopes, width = width, height = height
        )
        val topCandidates = findBorderLineCandidates(
            isVertical = false, searchStart = 0.04f, searchEnd = 0.42f,
            stepMap = stepY, orthoStepMap = stepX, rawGrad = gyArr, orthoGrad = gxArr,
            minStep = minStep, edgeCap = edgeCap, slopes = slopes, width = width, height = height
        )
        val botCandidates = findBorderLineCandidates(
            isVertical = false, searchStart = 0.58f, searchEnd = 0.94f,
            stepMap = stepY, orthoStepMap = stepX, rawGrad = gyArr, orthoGrad = gxArr,
            minStep = minStep, edgeCap = edgeCap, slopes = slopes, width = width, height = height
        )

        if (leftCandidates.isEmpty() || rightCandidates.isEmpty() ||
            topCandidates.isEmpty() || botCandidates.isEmpty()
        ) {
            return QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false)
        }

        var bestQuad: DocumentQuad? = null
        var bestScore = 0f

        for (tLine in topCandidates) {
            for (bLine in botCandidates) {
                for (lLine in leftCandidates) {
                    for (rLine in rightCandidates) {
                        val tl = intersectHV(tLine, lLine) ?: continue
                        val tr = intersectHV(tLine, rLine) ?: continue
                        val br = intersectHV(bLine, rLine) ?: continue
                        val bl = intersectHV(bLine, lLine) ?: continue
                        val quad = DocumentQuad(tl, tr, br, bl)
                        if (!isValidQuad(quad)) continue
                        val area = quadArea(quad)
                        if (area !in 0.14f..0.85f) continue

                        val xs = quad.asList().map { it.x }
                        val ys = quad.asList().map { it.y }
                        val bboxArea = ((xs.max() - xs.min()) * (ys.max() - ys.min())).coerceAtLeast(1e-5f)
                        val rect = area / bboxArea
                        if (rect < 0.72f) continue

                        // Require real paper background inside center (rejects hollow dark frames / window strips!)
                        val p75Inner = interiorPaperPercentile(smooth, quad, width, height, 0.75f)
                        if (p75Inner < 100f) continue

                        // Evaluate segment coverage & polarity consistency along all 4 trimmed edges
                        val sTop = measureSegmentSupport(tl, tr, false, stepY, gyArr, minStep, edgeCap, width, height)
                        val sRight = measureSegmentSupport(tr, br, true, stepX, gxArr, minStep, edgeCap, width, height)
                        val sBot = measureSegmentSupport(br, bl, false, stepY, gyArr, minStep, edgeCap, width, height)
                        val sLeft = measureSegmentSupport(bl, tl, true, stepX, gxArr, minStep, edgeCap, width, height)

                        val minCov = min(min(sTop.coverage, sBot.coverage), min(sLeft.coverage, sRight.coverage))
                        val avgCov = (sTop.coverage + sRight.coverage + sBot.coverage + sLeft.coverage) * 0.25f
                        if (minCov < 0.34f || avgCov < 0.56f) continue

                        val avgPol = (abs(sTop.polarity) + abs(sRight.polarity) + abs(sBot.polarity) + abs(sLeft.polarity)) * 0.25f
                        if (avgPol < 0.38f) continue

                        val areaBonus = 0.74f + 0.26f * area.coerceIn(0f, 1f)
                        val strengthNorm = ((sTop.meanStrength + sRight.meanStrength + sBot.meanStrength + sLeft.meanStrength) * 0.25f)
                        val sheetStep = measureInteriorVsExteriorMean(smooth, quad, width, height)
                        val stepBonus = ((sheetStep + 8f) / 36f).coerceIn(0f, 0.22f)

                        val score = (avgCov * 0.40f + avgPol * 0.22f + strengthNorm.coerceIn(0f, 1f) * 0.18f + rect * 0.08f + stepBonus * 0.28f) * areaBonus
                        if (score > bestScore) {
                            bestScore = score
                            bestQuad = quad
                        }
                    }
                }
            }
        }

        val winner = bestQuad ?: return QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false)
        val meanLumaDiff = measureBoundaryContrast(smooth, winner, width, height)
        if (meanLumaDiff < 3.5f && bestScore < 0.52f) {
            return QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false)
        }
        val confidence = bestScore.coerceIn(0f, 1f)
        return QuadDetectionResult(winner, confidence, confidence >= 0.42f)
    }

    private fun interiorPaperPercentile(
        smooth: FloatArray,
        quad: DocumentQuad,
        width: Int,
        height: Int,
        pct: Float
    ): Float {
        val xs = quad.asList().map { it.x }
        val ys = quad.asList().map { it.y }
        val minX = xs.min(); val maxX = xs.max()
        val minY = ys.min(); val maxY = ys.max()
        val cx0 = ((minX + (maxX - minX) * 0.24f) * (width - 1)).toInt().coerceIn(0, width - 1)
        val cx1 = ((minX + (maxX - minX) * 0.76f) * (width - 1)).toInt().coerceIn(cx0, width - 1)
        val cy0 = ((minY + (maxY - minY) * 0.24f) * (height - 1)).toInt().coerceIn(0, height - 1)
        val cy1 = ((minY + (maxY - minY) * 0.76f) * (height - 1)).toInt().coerceIn(cy0, height - 1)
        val hist = IntArray(256)
        var total = 0
        for (y in cy0..cy1 step 2) {
            val row = y * width
            for (x in cx0..cx1 step 2) {
                val v = smooth[row + x].toInt().coerceIn(0, 255)
                hist[v]++
                total++
            }
        }
        if (total == 0) return 0f
        val target = (total * pct).toInt().coerceIn(1, total)
        var acc = 0
        for (i in 0..255) {
            acc += hist[i]
            if (acc >= target) return i.toFloat()
        }
        return 255f
    }

    private fun measureInteriorVsExteriorMean(
        smooth: FloatArray,
        quad: DocumentQuad,
        width: Int,
        height: Int
    ): Float {
        val pts = quad.asList()
        var inSum = 0f; var outSum = 0f; var count = 0
        for (e in 0 until 4) {
            val a = pts[e]; val b = pts[(e + 1) % 4]
            val dx = b.x - a.x; val dy = b.y - a.y
            val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1e-4f)
            val nx = -dy / len; val ny = dx / len // inward normal for CW quad
            for (s in 1 until 10) {
                val t = s / 10f
                val mx = a.x + dx * t; val my = a.y + dy * t
                val ix = ((mx + nx * 0.045f) * (width - 1)).toInt().coerceIn(0, width - 1)
                val iy = ((my + ny * 0.045f) * (height - 1)).toInt().coerceIn(0, height - 1)
                val ox = ((mx - nx * 0.045f) * (width - 1)).toInt().coerceIn(0, width - 1)
                val oy = ((my - ny * 0.045f) * (height - 1)).toInt().coerceIn(0, height - 1)
                inSum += smooth[iy * width + ix]
                outSum += smooth[oy * width + ox]
                count++
            }
        }
        return if (count > 0) (inSum - outSum) / count else 0f
    }

    private fun findBorderLineCandidates(
        isVertical: Boolean,
        searchStart: Float,
        searchEnd: Float,
        stepMap: FloatArray,
        orthoStepMap: FloatArray,
        rawGrad: FloatArray,
        orthoGrad: FloatArray,
        minStep: Float,
        edgeCap: Float,
        slopes: FloatArray,
        width: Int,
        height: Int
    ): List<BorderLine> {
        val bins = if (isVertical) width else height
        val length = if (isVertical) height else width
        val startBin = (searchStart * (bins - 1)).toInt().coerceIn(4, bins - 5)
        val endBin = (searchEnd * (bins - 1)).toInt().coerceIn(startBin, bins - 5)

        val alongStart = (0.14f * (length - 1)).toInt().coerceIn(4, length - 5)
        val alongEnd = (0.86f * (length - 1)).toInt().coerceIn(alongStart + 1, length - 5)

        val scored = ArrayList<BorderLine>()
        for (slope in slopes) {
            val profile = FloatArray(bins)
            val polSum = FloatArray(bins)
            for (b in startBin..endBin) {
                var sum = 0f
                var signedSum = 0f
                var hits = 0
                var samples = 0
                for (a in alongStart..alongEnd step 2) {
                    val normAlongOff = (a.toFloat() / (length - 1).toFloat()) - 0.5f
                    val coordOrtho = (b + slope * normAlongOff * (length - 1)).toInt()
                    if (coordOrtho !in 3 until bins - 3) continue
                    samples++
                    // Sample ±1 px normal jitter to track slightly bowed/curled paper edges cleanly
                    var bestEff = 0f
                    var bestSigned = 0f
                    for (d in -1..1) {
                        val c = (coordOrtho + d).coerceIn(3, bins - 4)
                        val px = if (isVertical) c else a
                        val py = if (isVertical) a else c
                        val idx = py * width + px
                        val sv = stepMap[idx]
                        val gv = rawGrad[idx]
                        val oStep = abs(orthoStepMap[idx])
                        val oGrad = abs(orthoGrad[idx])
                        val mag = max(abs(sv), abs(gv) * 0.45f)
                        val eff = mag - max(oStep, oGrad * 0.45f) * 0.25f
                        if (eff > bestEff) {
                            bestEff = eff
                            bestSigned = if (abs(sv) >= 1.5f) sv else gv
                        }
                    }
                    if (bestEff >= minStep) {
                        val normMag = (bestEff / edgeCap).coerceIn(0f, 1.0f)
                        sum += normMag
                        signedSum += if (bestSigned >= 0f) normMag else -normMag
                        hits++
                    }
                }
                if (samples == 0) continue
                val cov = hits.toFloat() / samples.toFloat()
                if (cov >= 0.36f && sum > 0f) {
                    val signedPol = (signedSum / sum).coerceIn(-1f, 1f)
                    val absPol = abs(signedPol)
                    val outerBias = if (searchStart < 0.5f) {
                        1.0f + 0.10f * (1f - (b.toFloat() / bins.toFloat()))
                    } else {
                        1.0f + 0.10f * (b.toFloat() / bins.toFloat())
                    }
                    profile[b] = (sum / samples.toFloat()) * (0.42f + 0.58f * cov) * (0.45f + 0.55f * absPol) * outerBias
                    polSum[b] = signedPol
                }
            }

            // Pick local peaks along this slope angle
            val minPeak = 0.045f
            for (b in startBin..endBin) {
                val v = profile[b]
                if (v < minPeak) continue
                val left = if (b > startBin) profile[b - 1] else 0f
                val right = if (b < endBin) profile[b + 1] else 0f
                if (v >= left && v >= right) {
                    val intercept = b.toFloat() / (bins - 1).toFloat()
                    val normSlope = slope * ((length - 1).toFloat() / (bins - 1).toFloat())
                    scored.add(BorderLine(isVertical, intercept, normSlope, polSum[b], v))
                }
            }
        }

        // Non-max suppress close candidates while keeping distinct outer vs inner contenders
        scored.sortByDescending { it.score }
        val kept = ArrayList<BorderLine>(8)
        for (cand in scored) {
            val tooClose = kept.any { abs(it.interceptNorm - cand.interceptNorm) < 0.04f }
            if (!tooClose) {
                kept.add(cand)
                if (kept.size >= 8) break
            }
        }
        return kept
    }

    private fun intersectHV(hLine: BorderLine, vLine: BorderLine): Point2D? {
        val a = hLine.interceptNorm - 0.5f * hLine.slope
        val b = hLine.slope
        val c = vLine.interceptNorm - 0.5f * vLine.slope
        val d = vLine.slope
        val denom = 1f - b * d
        if (abs(denom) < 1e-4f) return null
        val x = (c + d * a) / denom
        val y = a + b * x
        if (!x.isFinite() || !y.isFinite()) return null
        if (x !in -0.02f..1.02f || y !in -0.02f..1.02f) return null
        return Point2D(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
    }

    private data class SegmentSupport(val coverage: Float, val polarity: Float, val meanStrength: Float)

    private fun measureSegmentSupport(
        a: Point2D,
        b: Point2D,
        isVertical: Boolean,
        stepMap: FloatArray,
        rawGrad: FloatArray,
        minStep: Float,
        edgeCap: Float,
        width: Int,
        height: Int
    ): SegmentSupport {
        val samples = 28
        var hits = 0
        var sumMag = 0f
        var signedMag = 0f
        for (s in 1 until samples) {
            val t = s.toFloat() / samples.toFloat()
            val px = ((a.x + (b.x - a.x) * t) * (width - 1)).toInt().coerceIn(3, width - 4)
            val py = ((a.y + (b.y - a.y) * t) * (height - 1)).toInt().coerceIn(3, height - 4)
            var bestMag = 0f
            var bestSigned = 0f
            for (d in -2..2) {
                val sx = if (isVertical) (px + d).coerceIn(3, width - 4) else px
                val sy = if (isVertical) py else (py + d).coerceIn(3, height - 4)
                val idx = sy * width + sx
                val sv = stepMap[idx]
                val gv = rawGrad[idx]
                val mag = max(abs(sv), abs(gv) * 0.45f)
                if (mag > bestMag) {
                    bestMag = mag
                    bestSigned = if (abs(sv) >= 1.5f) sv else gv
                }
            }
            if (bestMag >= minStep * 0.9f) {
                hits++
                val c = (bestMag / edgeCap).coerceIn(0f, 1.0f)
                sumMag += c
                signedMag += if (bestSigned >= 0f) c else -c
            }
        }
        val total = (samples - 1).toFloat()
        val cov = hits / total
        val pol = if (sumMag > 0f) (signedMag / sumMag).coerceIn(-1f, 1f) else 0f
        val mean = sumMag / total
        return SegmentSupport(cov, pol, mean)
    }

    private fun measureBoundaryContrast(smooth: FloatArray, quad: DocumentQuad, width: Int, height: Int): Float {
        val pts = quad.asList()
        var diffSum = 0f
        var count = 0
        for (e in 0 until 4) {
            val a = pts[e]
            val b = pts[(e + 1) % 4]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1e-4f)
            // Normal pointing inward for CW quad
            val nx = -dy / len
            val ny = dx / len
            for (s in 1 until 8) {
                val t = s / 8f
                val mx = a.x + dx * t
                val my = a.y + dy * t
                val ix = ((mx + nx * 0.035f) * (width - 1)).toInt().coerceIn(0, width - 1)
                val iy = ((my + ny * 0.035f) * (height - 1)).toInt().coerceIn(0, height - 1)
                val ox = ((mx - nx * 0.035f) * (width - 1)).toInt().coerceIn(0, width - 1)
                val oy = ((my - ny * 0.035f) * (height - 1)).toInt().coerceIn(0, height - 1)
                diffSum += abs(smooth[iy * width + ix] - smooth[oy * width + ox])
                count++
            }
        }
        return if (count > 0) diffSum / count else 0f
    }

    private fun detectByBrightSheetFallback(
        luma: FloatArray,
        grad: FloatArray,
        maxGrad: Float,
        width: Int,
        height: Int
    ): QuadDetectionResult {
        val threshold = max(24f, maxGrad * 0.22f)
        var bestTlScore = Float.POSITIVE_INFINITY
        var bestTrScore = Float.NEGATIVE_INFINITY
        var bestBrScore = Float.NEGATIVE_INFINITY
        var bestBlScore = Float.POSITIVE_INFINITY

        var tlPt: Point2D? = null
        var trPt: Point2D? = null
        var brPt: Point2D? = null
        var blPt: Point2D? = null
        var edgeHits = 0

        val marginX = max(2, (width * 0.03f).toInt())
        val marginY = max(2, (height * 0.03f).toInt())

        for (y in marginY until height - marginY) {
            val row = y * width
            for (x in marginX until width - marginX) {
                if (grad[row + x] >= threshold) {
                    edgeHits++
                    val nx = x.toFloat() / (width - 1).toFloat()
                    val ny = y.toFloat() / (height - 1).toFloat()
                    val sum = nx + ny
                    val diff = nx - ny
                    if (sum < bestTlScore) { bestTlScore = sum; tlPt = Point2D(nx, ny) }
                    if (diff > bestTrScore) { bestTrScore = diff; trPt = Point2D(nx, ny) }
                    if (sum > bestBrScore) { bestBrScore = sum; brPt = Point2D(nx, ny) }
                    if (diff < bestBlScore) { bestBlScore = diff; blPt = Point2D(nx, ny) }
                }
            }
        }

        if (edgeHits < 12 || tlPt == null || trPt == null || brPt == null || blPt == null) {
            return QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false)
        }

        val ordered = orderCorners(listOf(tlPt, trPt, brPt, blPt))
            ?: return QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false)

        val area = quadArea(ordered)
        val xs = ordered.asList().map { it.x }
        val ys = ordered.asList().map { it.y }
        val minX = xs.min()
        val maxX = xs.max()
        val minY = ys.min()
        val maxY = ys.max()
        val bboxArea = ((maxX - minX) * (maxY - minY)).coerceAtLeast(1e-5f)
        val rectangularity = area / bboxArea
        if (!isValidQuad(ordered) || area !in 0.14f..0.78f || rectangularity < 0.72f) {
            return QuadDetectionResult(DocumentQuad.DEFAULT_MARGIN, 0f, false)
        }

        val corners = ordered.asList()
        var supportedEdges = 0
        var totalContinuity = 0f
        val edgeThresh = threshold * 0.55f
        for (e in 0 until 4) {
            val a = corners[e]
            val b = corners[(e + 1) % 4]
            var hitsOnEdge = 0
            val samples = 7
            for (s in 1 until samples) {
                val t = s / samples.toFloat()
                val px = ((a.x + (b.x - a.x) * t) * (width - 1)).toInt().coerceIn(1, width - 2)
                val py = ((a.y + (b.y - a.y) * t) * (height - 1)).toInt().coerceIn(1, height - 2)
                var peak = 0f
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        peak = max(peak, grad[(py + dy) * width + (px + dx)])
                    }
                }
                if (peak >= edgeThresh) hitsOnEdge++
            }
            val frac = hitsOnEdge / (samples - 1f)
            totalContinuity += frac
            if (frac >= 0.55f) supportedEdges++
        }

        var interiorSum = 0.0
        var interiorCount = 0
        var exteriorSum = 0.0
        var exteriorCount = 0
        var interiorSqGrad = 0.0
        val inLeft = (minX + (maxX - minX) * 0.18f) * (width - 1)
        val inRight = (minX + (maxX - minX) * 0.82f) * (width - 1)
        val inTop = (minY + (maxY - minY) * 0.18f) * (height - 1)
        val inBot = (minY + (maxY - minY) * 0.82f) * (height - 1)
        for (y in 2 until height - 2 step 2) {
            val row = y * width
            for (x in 2 until width - 2 step 2) {
                val lum = luma[row + x]
                if (x >= inLeft && x <= inRight && y >= inTop && y <= inBot) {
                    interiorSum += lum
                    interiorSqGrad += grad[row + x]
                    interiorCount++
                } else {
                    exteriorSum += lum
                    exteriorCount++
                }
            }
        }
        val meanInterior = (interiorSum / interiorCount.coerceAtLeast(1)).toFloat()
        val meanExterior = (exteriorSum / exteriorCount.coerceAtLeast(1)).toFloat()
        val meanInteriorGrad = (interiorSqGrad / interiorCount.coerceAtLeast(1)).toFloat()
        val hasBrightUniformInterior = meanInterior >= 115f &&
            (meanInterior - meanExterior) >= 18f &&
            meanInteriorGrad < maxGrad * 0.28f

        val avgContinuity = totalContinuity / 4f
        val isStrongDocument = supportedEdges >= 3 && avgContinuity >= 0.55f && hasBrightUniformInterior
        val confidence = ((avgContinuity * 0.65f) + (rectangularity * 0.35f)).coerceIn(0f, 1f)
        return QuadDetectionResult(
            quad = if (isStrongDocument) ordered else DocumentQuad.DEFAULT_MARGIN,
            confidence = confidence,
            isDetected = isStrongDocument
        )
    }
}
