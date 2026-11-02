package com.salirezam.somnia.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

@Immutable
data class SomniaColors(
    val background: Color,
    val surface: Color,
    val divider: Color,
    val accent: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val isDark: Boolean
)

val DarkSomniaColors = SomniaColors(
    background = Color(0xFF14161F),    // Night
    surface = Color(0xFF1E2230),       // Dusk
    divider = Color(0xFF2C3144),       // Slate
    accent = Color(0xFFF2B866),        // Lamp
    onAccent = Color(0xFF14161F),
    textPrimary = Color(0xFFEDE6D8),   // Linen
    textSecondary = Color(0xFF9AA0B4), // Fog
    isDark = true
)

val LightSomniaColors = SomniaColors(
    background = Color(0xFFF6F1E7),    // Warm Paper
    surface = Color(0xFFEFE8DA),       // Soft Cream
    divider = Color(0xFFDDD4C2),       // Warm Rule
    accent = Color(0xFFC97A1D),        // Deep Amber
    onAccent = Color(0xFFF6F1E7),
    textPrimary = Color(0xFF1C1E26),   // Warm Ink
    textSecondary = Color(0xFF5F6475), // Graphite
    isDark = false
)

val LocalSomniaColors = staticCompositionLocalOf { DarkSomniaColors }

private val SomniaTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 36.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 30.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 26.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 34.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
)

@Composable
fun SomniaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    isRtl: Boolean = true,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val palette = if (useDark) DarkSomniaColors else LightSomniaColors

    val colorScheme = if (useDark) {
        darkColorScheme(
            background = palette.background,
            surface = palette.surface,
            primary = palette.accent,
            onPrimary = palette.onAccent,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider
        )
    } else {
        lightColorScheme(
            background = palette.background,
            surface = palette.surface,
            primary = palette.accent,
            onPrimary = palette.onAccent,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider
        )
    }

    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalSomniaColors provides palette,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SomniaTypography,
            content = content
        )
    }
}
