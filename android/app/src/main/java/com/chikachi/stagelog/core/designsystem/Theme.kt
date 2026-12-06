package com.chikachi.stagelog.core.designsystem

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

enum class StageLogThemeMode(val id: String) {
    CLASSIC("classic"),
    SAKURA("sakura"),
    OCEAN("ocean"),
    NIGHT("night"),
}

@Immutable
data class StageLogExtendedColors(
    val canvas: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentInk: Color,
    val isDark: Boolean,
)

private val ClassicColors = StageLogExtendedColors(
    canvas = Color(0xFFF7F6F2),
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFF1EFE9),
    ink = Color(0xFF1C1917),
    muted = Color(0xFF57534E),
    line = Color(0xFFE4E1D8),
    accent = Color(0xFFC84B31),
    accentSoft = Color(0x1AC84B31),
    accentInk = Color(0xFFFFFFFF),
    isDark = false,
)

private val SakuraColors = StageLogExtendedColors(
    canvas = Color(0xFFFDF7F8),
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFF8EDF0),
    ink = Color(0xFF2B1F27),
    muted = Color(0xFF6E5866),
    line = Color(0xFFECDBE2),
    accent = Color(0xFFD94A76),
    accentSoft = Color(0x1CD94A76),
    accentInk = Color(0xFFFFFFFF),
    isDark = false,
)

private val OceanColors = StageLogExtendedColors(
    canvas = Color(0xFFF4F8FA),
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFEAF2F6),
    ink = Color(0xFF132634),
    muted = Color(0xFF4C6678),
    line = Color(0xFFD4E3EC),
    accent = Color(0xFF0F768E),
    accentSoft = Color(0x1C0F768E),
    accentInk = Color(0xFFFFFFFF),
    isDark = false,
)

private val NightColors = StageLogExtendedColors(
    canvas = Color(0xFF111113),
    surface = Color(0xFF1B1B1F),
    surfaceSubtle = Color(0xFF242429),
    ink = Color(0xFFF4F3EF),
    muted = Color(0xFFA09E98),
    line = Color(0xFF313138),
    accent = Color(0xFFE8A84C),
    accentSoft = Color(0x26E8A84C),
    accentInk = Color(0xFF14110B),
    isDark = true,
)

val LocalStageLogColors = staticCompositionLocalOf { ClassicColors }

private val StageLogTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun StageLogTheme(
    mode: StageLogThemeMode = StageLogThemeMode.CLASSIC,
    content: @Composable () -> Unit,
) {
    val extended = when (mode) {
        StageLogThemeMode.CLASSIC -> ClassicColors
        StageLogThemeMode.SAKURA -> SakuraColors
        StageLogThemeMode.OCEAN -> OceanColors
        StageLogThemeMode.NIGHT -> NightColors
    }

    val colorScheme = if (extended.isDark) {
        darkColorScheme(
            primary = extended.accent,
            onPrimary = extended.accentInk,
            secondaryContainer = extended.accentSoft,
            onSecondaryContainer = extended.accent,
            background = extended.canvas,
            onBackground = extended.ink,
            surface = extended.surface,
            onSurface = extended.ink,
            surfaceVariant = extended.surfaceSubtle,
            onSurfaceVariant = extended.muted,
            outline = extended.line,
        )
    } else {
        lightColorScheme(
            primary = extended.accent,
            onPrimary = extended.accentInk,
            secondaryContainer = extended.accentSoft,
            onSecondaryContainer = extended.accent,
            background = extended.canvas,
            onBackground = extended.ink,
            surface = extended.surface,
            onSurface = extended.ink,
            surfaceVariant = extended.surfaceSubtle,
            onSurfaceVariant = extended.muted,
            outline = extended.line,
        )
    }

    CompositionLocalProvider(LocalStageLogColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StageLogTypography,
            content = content,
        )
    }
}
