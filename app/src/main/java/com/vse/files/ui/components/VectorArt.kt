package com.vse.files.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.vse.files.ui.theme.DarkStudioPalette
import com.vse.files.ui.theme.LightStudioPalette
import com.vse.files.ui.theme.LocalVsePalette

/**
 * Bespoke vector illustration of an archival studio document frame with scanner brackets
 * and an animated laser sweep signaling instant capture.
 */
@Composable
fun ArchivalScannerIllustration(modifier: Modifier = Modifier.size(132.dp)) {
    val p = LocalVsePalette.current
    val beamTransition = rememberInfiniteTransition(label = "scanner_hero_beam")
    val beamFraction by beamTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beam_y"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            color = p.surfaceAlt,
            topLeft = Offset(w * 0.20f, h * 0.14f),
            size = Size(w * 0.62f, h * 0.74f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        val docLeft = w * 0.15f
        val docTop = h * 0.10f
        val docW = w * 0.62f
        val docH = h * 0.76f
        val fold = w * 0.14f

        val sheetPath = Path().apply {
            moveTo(docLeft, docTop)
            lineTo(docLeft + docW - fold, docTop)
            lineTo(docLeft + docW, docTop + fold)
            lineTo(docLeft + docW, docTop + docH)
            lineTo(docLeft, docTop + docH)
            close()
        }
        drawPath(sheetPath, color = p.panel)
        drawPath(sheetPath, color = p.ink, style = Stroke(width = 1.2.dp.toPx()))

        val foldPath = Path().apply {
            moveTo(docLeft + docW - fold, docTop)
            lineTo(docLeft + docW - fold, docTop + fold)
            lineTo(docLeft + docW, docTop + fold)
            close()
        }
        drawPath(foldPath, color = p.surfaceAlt)
        drawPath(foldPath, color = p.ink, style = Stroke(width = 1.0.dp.toPx()))

        val lineX = docLeft + docW * 0.16f
        val lineW = docW * 0.66f
        drawLine(p.ink, Offset(lineX, docTop + docH * 0.28f), Offset(lineX + lineW * 0.65f, docTop + docH * 0.28f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        drawLine(p.mute.copy(alpha = 0.55f), Offset(lineX, docTop + docH * 0.42f), Offset(lineX + lineW, docTop + docH * 0.42f), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(p.mute.copy(alpha = 0.55f), Offset(lineX, docTop + docH * 0.52f), Offset(lineX + lineW * 0.85f, docTop + docH * 0.52f), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(p.mute.copy(alpha = 0.55f), Offset(lineX, docTop + docH * 0.62f), Offset(lineX + lineW * 0.72f, docTop + docH * 0.62f), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)

        val beamY = docTop + docH * beamFraction
        drawLine(
            color = p.accentInk.copy(alpha = 0.22f),
            start = Offset(w * 0.06f, beamY),
            end = Offset(w * 0.90f, beamY),
            strokeWidth = 5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = p.accentInk,
            start = Offset(w * 0.06f, beamY),
            end = Offset(w * 0.90f, beamY),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )

        val bLen = w * 0.10f
        val bPad = w * 0.07f
        val bRight = w * 0.89f
        val bBottom = h * 0.91f
        val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Square)

        drawPath(Path().apply { moveTo(bPad, bPad + bLen); lineTo(bPad, bPad); lineTo(bPad + bLen, bPad) }, p.accentInk, style = stroke)
        drawPath(Path().apply { moveTo(bRight - bLen, bPad); lineTo(bRight, bPad); lineTo(bRight, bPad + bLen) }, p.accentInk, style = stroke)
        drawPath(Path().apply { moveTo(bPad, bBottom - bLen); lineTo(bPad, bBottom); lineTo(bPad + bLen, bBottom) }, p.accentInk, style = stroke)
        drawPath(Path().apply { moveTo(bRight - bLen, bBottom); lineTo(bRight, bBottom); lineTo(bRight, bBottom - bLen) }, p.accentInk, style = stroke)
    }
}

/**
 * Bespoke VSE brand mark matching the adaptive launcher icon:
 * View (archival paper + rules), Scan (vermilion reticle + beam), Edit (angled stylus nib).
 */
@Composable
fun VseLogoMark(modifier: Modifier = Modifier.size(40.dp)) {
    val isDarkSurface = LocalVsePalette.current.isDark
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h) / 108f
        fun ox(v: Float) = v * s
        fun oy(v: Float) = v * s

        val bg = DarkStudioPalette.bg
        val grid = Color(0xFF232730)
        val paper = LightStudioPalette.bg
        val fold = Color(0xFFD9D2C3)
        val ink = DarkStudioPalette.bg
        val red = DarkStudioPalette.accent
        val cobalt = Color(0xFF1D4ED8)

        drawRoundRect(
            color = bg,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(24f * s, 24f * s)
        )
        if (isDarkSurface) {
            drawRoundRect(
                color = Color(0xFF2C303A),
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = CornerRadius(24f * s, 24f * s),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        // Subtle Swiss drafting grid lines
        listOf(27f, 54f, 81f).forEach { g ->
            drawLine(grid, Offset(ox(g), 0f), Offset(ox(g), h), strokeWidth = 1.1f * s)
            drawLine(grid, Offset(0f, oy(g)), Offset(w, oy(g)), strokeWidth = 1.1f * s)
        }

        // Paper sheet + dog-ear fold
        val sheet = Path().apply {
            moveTo(ox(34f), oy(29f))
            lineTo(ox(61f), oy(29f))
            lineTo(ox(71f), oy(39f))
            lineTo(ox(71f), oy(79f))
            lineTo(ox(34f), oy(79f))
            close()
        }
        drawPath(sheet, paper)
        val flap = Path().apply {
            moveTo(ox(61f), oy(29f))
            lineTo(ox(61f), oy(39f))
            lineTo(ox(71f), oy(39f))
            close()
        }
        drawPath(flap, fold)

        // Document lines
        drawLine(ink, Offset(ox(40f), oy(44f)), Offset(ox(63f), oy(44f)), strokeWidth = 3f * s, cap = StrokeCap.Round)
        drawLine(ink, Offset(ox(40f), oy(51f)), Offset(ox(56f), oy(51f)), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
        drawLine(ink, Offset(ox(40f), oy(63f)), Offset(ox(57f), oy(63f)), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
        drawLine(ink, Offset(ox(40f), oy(70f)), Offset(ox(51f), oy(70f)), strokeWidth = 2.6f * s, cap = StrokeCap.Round)

        // Vermilion scanner reticle + beam
        drawLine(red.copy(alpha = 0.25f), Offset(ox(26f), oy(57f)), Offset(ox(82f), oy(57f)), strokeWidth = 5.5f * s)
        drawLine(red, Offset(ox(26f), oy(57f)), Offset(ox(82f), oy(57f)), strokeWidth = 2.4f * s)

        val bracket = Stroke(width = 3.2f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        drawPath(Path().apply { moveTo(ox(26f), oy(37f)); lineTo(ox(26f), oy(25f)); lineTo(ox(38f), oy(25f)) }, red, style = bracket)
        drawPath(Path().apply { moveTo(ox(70f), oy(25f)); lineTo(ox(82f), oy(25f)); lineTo(ox(82f), oy(37f)) }, red, style = bracket)
        drawPath(Path().apply { moveTo(ox(26f), oy(71f)); lineTo(ox(26f), oy(83f)); lineTo(ox(38f), oy(83f)) }, red, style = bracket)
        drawPath(Path().apply { moveTo(ox(70f), oy(83f)); lineTo(ox(82f), oy(83f)); lineTo(ox(82f), oy(71f)) }, red, style = bracket)

        // Drafting stylus nib
        val backing = Path().apply {
            moveTo(ox(54f), oy(72f))
            lineTo(ox(58f), oy(62f))
            lineTo(ox(74f), oy(46f))
            lineTo(ox(80f), oy(52f))
            lineTo(ox(64f), oy(68f))
            close()
        }
        drawPath(backing, ink)
        val body = Path().apply {
            moveTo(ox(60f), oy(62.5f))
            lineTo(ox(73.5f), oy(49f))
            lineTo(ox(77.5f), oy(53f))
            lineTo(ox(64f), oy(66.5f))
            close()
        }
        drawPath(body, cobalt)
        val collar = Path().apply {
            moveTo(ox(70.5f), oy(52f))
            lineTo(ox(73.5f), oy(49f))
            lineTo(ox(77.5f), oy(53f))
            lineTo(ox(74.5f), oy(56f))
            close()
        }
        drawPath(collar, red)
        val tip = Path().apply {
            moveTo(ox(56f), oy(70f))
            lineTo(ox(60f), oy(62.5f))
            lineTo(ox(64f), oy(66.5f))
            close()
        }
        drawPath(tip, paper)
    }
}
