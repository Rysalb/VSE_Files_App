package com.vse.files.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-Kotlin ECMA-376 Excel color resolver:
 * handles 6/8-digit RGB, theme indices (0..11), legacy indexed palette (0..63),
 * HSL tint transforms (-1..+1), and dark-theme luminance adaptation preserving accent fills.
 */
object XlsxColorRules {

    const val MIN_ZOOM = 0.20f
    const val MAX_ZOOM = 4.00f

    // Standard ECMA-376 §18.8.27 indexed color palette (0..63)
    val INDEXED_COLORS: List<String> = listOf(
        "000000", "FFFFFF", "FF0000", "00FF00", "0000FF", "FFFF00", "FF00FF", "00FFFF",
        "000000", "FFFFFF", "FF0000", "00FF00", "0000FF", "FFFF00", "FF00FF", "00FFFF",
        "800000", "008000", "000080", "808000", "800080", "008080", "C0C0C0", "808080",
        "9999FF", "993366", "FFFFCC", "CCFFFF", "660066", "FF8080", "0066CC", "CCCCFF",
        "000080", "FF00FF", "FFFF00", "00FFFF", "800080", "800000", "008080", "0000FF",
        "00CCFF", "CCFFFF", "CCFFCC", "FFFF99", "99CCFF", "FF99CC", "CC99FF", "FFCC99",
        "3366FF", "33CCCC", "99CC00", "FFCC00", "FF9900", "FF6600", "666699", "969696",
        "003366", "339966", "003300", "333300", "993300", "993366", "333399", "333333"
    )

    private val THEME_SLOTS = listOf(
        "lt1", "dk1", "lt2", "dk2",
        "accent1", "accent2", "accent3", "accent4", "accent5", "accent6",
        "hlink", "folHlink"
    )

    private val DEFAULT_OFFICE_THEME = mapOf(
        "lt1" to "FFFFFF",
        "dk1" to "000000",
        "lt2" to "EEECE1",
        "dk2" to "1F497D",
        "accent1" to "4F81BD",
        "accent2" to "C0504D",
        "accent3" to "9BBB59",
        "accent4" to "8064A2",
        "accent5" to "4BACC6",
        "accent6" to "F79646",
        "hlink" to "0000FF",
        "folHlink" to "800080"
    )

    fun resolveColor(
        rgb: String? = null,
        themeIndex: Int? = null,
        indexed: Int? = null,
        tint: Float? = null,
        themeColors: Map<String, String> = emptyMap()
    ): String? {
        val baseHex: String? = when {
            !rgb.isNullOrBlank() -> normalizeRgbHex(rgb)
            themeIndex != null && themeIndex in THEME_SLOTS.indices -> {
                val slot = THEME_SLOTS[themeIndex]
                themeColors[slot]?.let { normalizeRgbHex(it) } ?: DEFAULT_OFFICE_THEME[slot]
            }
            indexed != null && indexed in INDEXED_COLORS.indices -> INDEXED_COLORS[indexed]
            indexed == 64 -> "000000" // system foreground
            indexed == 65 -> "FFFFFF" // system background
            else -> null
        }
        val clean = baseHex ?: return null
        return if (tint != null && tint.isFinite() && tint != 0f) {
            applyTint(clean, tint.coerceIn(-1f, 1f))
        } else {
            clean
        }
    }

    fun normalizeRgbHex(raw: String): String? {
        val s = raw.trim().removePrefix("#").uppercase()
        return when (s.length) {
            6 -> if (s.all { it in '0'..'9' || it in 'A'..'F' }) s else null
            8 -> {
                // Skip fully transparent ARGB ("00xxxxxx") unless caller explicitly meant alpha > 0
                if (s.startsWith("00")) return null
                val tail = s.substring(2)
                if (tail.all { it in '0'..'9' || it in 'A'..'F' }) tail else null
            }
            else -> null
        }
    }

    fun applyTint(hex: String, tint: Float): String {
        val rgb = hex.toIntOrNull(16) ?: return hex
        val t = tint.coerceIn(-1f, 1f)
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        var l = (maxC + minC) * 0.5f
        val d = maxC - minC
        val s = if (d < 1e-5f) 0f else if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
        val h = if (d < 1e-5f) 0f else when (maxC) {
            r -> ((g - b) / d + (if (g < b) 6f else 0f)) / 6f
            g -> ((b - r) / d + 2f) / 6f
            else -> ((r - g) / d + 4f) / 6f
        }
        l = if (t < 0f) l * (1f + t) else l * (1f - t) + t
        l = l.coerceIn(0f, 1f)
        val (ro, go, bo) = hslToRgb(h, s, l)
        return "%02X%02X%02X".format(
            (ro * 255f).roundToInt().coerceIn(0, 255),
            (go * 255f).roundToInt().coerceIn(0, 255),
            (bo * 255f).roundToInt().coerceIn(0, 255)
        )
    }

    private fun hslToRgb(h: Float, s: Float, l: Float): Triple<Float, Float, Float> {
        if (s < 1e-5f) return Triple(l, l, l)
        val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
        val p = 2f * l - q
        fun ch(tRaw: Float): Float {
            var t = tRaw
            if (t < 0f) t += 1f
            if (t > 1f) t -= 1f
            return when {
                t < 1f / 6f -> p + (q - p) * 6f * t
                t < 0.5f -> q
                t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
                else -> p
            }
        }
        return Triple(ch(h + 1f / 3f), ch(h), ch(h - 1f / 3f))
    }

    /**
     * Returns perceived luminance in [0, 1] using BT.601 weights.
     */
    fun luminance(hex: String): Float {
        val clean = normalizeRgbHex(hex) ?: return 1f
        val rgb = clean.toIntOrNull(16) ?: return 1f
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        return (0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 1f)
    }

    /**
     * Computes saturation in [0, 1] to preserve intentional colored schedule highlights in dark mode.
     */
    fun saturation(hex: String): Float {
        val clean = normalizeRgbHex(hex) ?: return 0f
        val rgb = clean.toIntOrNull(16) ?: return 0f
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        return if (maxC < 1e-5f) 0f else ((maxC - minC) / maxC).coerceIn(0f, 1f)
    }

    /**
     * Adapts neutral cell background fills for dark spreadsheet viewing while preserving
     * saturated accent highlights (e.g. yellow/green/blue schedule blocks).
     */
    fun adaptFillForDarkSheet(hex: String): String {
        val clean = normalizeRgbHex(hex) ?: return "181B20"
        val sat = saturation(clean)
        val lum = luminance(clean)
        if (sat >= 0.25f) return clean
        if (sat >= 0.08f && lum >= 0.72f) {
            return applyTint(clean, -0.72f)
        }
        return when {
            lum >= 0.90f -> "1B1F25"
            lum >= 0.65f -> "292E36"
            lum <= 0.12f -> "0A0C0F"
            else -> clean
        }
    }

    /**
     * Picks readable ink against a rendered background color hex.
     */
    fun ensureReadableInk(fgHex: String?, bgHex: String, fallbackDarkBg: Boolean): String {
        val bgLum = luminance(bgHex)
        val candidate = fgHex?.let { normalizeRgbHex(it) }
        if (candidate != null) {
            val fgLum = luminance(candidate)
            val diff = kotlin.math.abs(fgLum - bgLum)
            if (diff >= 0.30f) return candidate
        }
        return if (bgLum < 0.48f || (candidate == null && fallbackDarkBg && bgLum < 0.55f)) {
            "F1F5F9"
        } else {
            "141518"
        }
    }
}

