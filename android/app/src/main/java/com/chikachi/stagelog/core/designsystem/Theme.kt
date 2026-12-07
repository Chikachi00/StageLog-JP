package com.chikachi.stagelog.core.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    canvas = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFF4F5F7),
    ink = Color(0xFF18181B),
    muted = Color(0xFF71717A),
    line = Color(0xFFECECEE),
    accent = Color(0xFFE04B6E),
    accentSoft = Color(0x14E04B6E),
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
    dynamicColor: Boolean = false,
    languageCode: String = "zh",
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val (colorScheme, extended) = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamicScheme = if (systemDark) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
        val mapped = StageLogExtendedColors(
            canvas = dynamicScheme.background,
            surface = dynamicScheme.surfaceContainerLow,
            surfaceSubtle = dynamicScheme.surfaceContainerHigh,
            ink = dynamicScheme.onSurface,
            muted = dynamicScheme.onSurfaceVariant,
            line = dynamicScheme.outlineVariant,
            accent = dynamicScheme.primary,
            accentSoft = dynamicScheme.primaryContainer,
            accentInk = dynamicScheme.onPrimary,
            isDark = systemDark,
        )
        dynamicScheme.copy(
            secondaryContainer = mapped.accentSoft,
            onSecondaryContainer = dynamicScheme.onPrimaryContainer,
        ) to mapped
    } else {
        val preset = when (mode) {
            StageLogThemeMode.CLASSIC -> ClassicColors
            StageLogThemeMode.SAKURA -> SakuraColors
            StageLogThemeMode.OCEAN -> OceanColors
            StageLogThemeMode.NIGHT -> NightColors
        }
        val scheme = if (preset.isDark) {
            darkColorScheme(
                primary = preset.accent,
                onPrimary = preset.accentInk,
                secondaryContainer = preset.accentSoft,
                onSecondaryContainer = preset.accent,
                background = preset.canvas,
                onBackground = preset.ink,
                surface = preset.surface,
                onSurface = preset.ink,
                surfaceVariant = preset.surfaceSubtle,
                onSurfaceVariant = preset.muted,
                outline = preset.line,
            )
        } else {
            lightColorScheme(
                primary = preset.accent,
                onPrimary = preset.accentInk,
                secondaryContainer = preset.accentSoft,
                onSecondaryContainer = preset.accent,
                background = preset.canvas,
                onBackground = preset.ink,
                surface = preset.surface,
                onSurface = preset.ink,
                surfaceVariant = preset.surfaceSubtle,
                onSurfaceVariant = preset.muted,
                outline = preset.line,
            )
        }
        scheme to preset
    }

    CompositionLocalProvider(
        LocalStageLogColors provides extended,
        LocalStageLogStrings provides stageLogStringsFor(languageCode),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StageLogTypography,
            content = content,
        )
    }
}
