package com.vse.files.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vse.files.domain.FileFormatCategory

@Immutable
data class VsePalette(
    val bg: Color,
    val panel: Color,
    val surfaceAlt: Color,
    val border: Color,
    val ink: Color,
    val mute: Color,
    val accent: Color,
    val accentInk: Color,
    val onAccent: Color,
    val isDark: Boolean
)

val LightStudioPalette = VsePalette(
    bg = Color(0xFFF7F5F0),
    panel = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFEDE9E0),
    border = Color(0xFFD6D0C4),
    ink = Color(0xFF141518),
    mute = Color(0xFF55585F),
    accent = Color(0xFFB83222),
    accentInk = Color(0xFFB83222),
    onAccent = Color(0xFFFFFFFF),
    isDark = false
)

val DarkStudioPalette = VsePalette(
    bg = Color(0xFF0E1013),
    panel = Color(0xFF181B20),
    surfaceAlt = Color(0xFF23272F),
    border = Color(0xFF2E333D),
    ink = Color(0xFFF4F1EA),
    mute = Color(0xFFA0A5AE),
    // #C43625 clears >= 5.3:1 WCAG AA contrast with #FFFFFF button text; accentInk clears >= 5.5:1 on #181B20
    accent = Color(0xFFC43625),
    accentInk = Color(0xFFF06E5D),
    onAccent = Color(0xFFFFFFFF),
    isDark = true
)

val LocalVsePalette = staticCompositionLocalOf { LightStudioPalette }

fun formatBadgeColor(category: FileFormatCategory, isDark: Boolean = false): Color {
    return when (category) {
        FileFormatCategory.PDF -> if (isDark) Color(0xFFFF8A7A) else Color(0xFFA32618)
        FileFormatCategory.WORD -> if (isDark) Color(0xFF93C5FD) else Color(0xFF1E40AF)
        FileFormatCategory.EXCEL -> if (isDark) Color(0xFF86EFAC) else Color(0xFF166534)
        FileFormatCategory.POWERPOINT -> if (isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
        FileFormatCategory.IMAGE -> if (isDark) Color(0xFF5EEAD4) else Color(0xFF115E59)
        FileFormatCategory.MARKDOWN -> if (isDark) Color(0xFFC4B5FD) else Color(0xFF5B21B6)
        FileFormatCategory.TEXT_CODE -> if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
        FileFormatCategory.ARCHIVE -> if (isDark) Color(0xFFE2E8F0) else Color(0xFF3F3F46)
        FileFormatCategory.BINARY -> if (isDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
    }
}

val VseTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun VseTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkStudioPalette else LightStudioPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.ink,
            surface = palette.panel,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.mute,
            outline = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.ink,
            surface = palette.panel,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.mute,
            outline = palette.border
        )
    }

    CompositionLocalProvider(LocalVsePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VseTypography,
            content = content
        )
    }
}
