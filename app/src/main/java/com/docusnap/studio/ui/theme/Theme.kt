package com.docusnap.studio.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

data class GlassColors(
    val isDark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val privacyBannerBg: Color,
    val privacyAccent: Color
)

private val LightGlassColors = GlassColors(
    isDark = false,
    bgTop = PearlBackgroundTop,
    bgBottom = PearlBackgroundBottom,
    cardSurface = PearlGlassSurface,
    cardBorder = PearlGlassBorder,
    privacyBannerBg = Color(0xFFE6F6EE),
    privacyAccent = PrivacyGreen
)

private val DarkGlassColors = GlassColors(
    isDark = true,
    bgTop = MidnightBgTop,
    bgBottom = MidnightBgBottom,
    cardSurface = MidnightGlassSurface,
    cardBorder = MidnightGlassBorder,
    privacyBannerBg = Color(0xFF102A22),
    privacyAccent = PrivacyGreenDark
)

val LocalGlassColors = staticCompositionLocalOf { LightGlassColors }

private val LightColorScheme = lightColorScheme(
    primary = RoyalIndigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E5FF),
    onPrimaryContainer = RoyalIndigoDark,
    secondary = SoftSlateBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EAF8),
    onSecondaryContainer = SlateTextPrimary,
    background = PearlBackgroundTop,
    onBackground = SlateTextPrimary,
    surface = Color.White,
    onSurface = SlateTextPrimary,
    surfaceVariant = Color(0xFFEBEEF7),
    onSurfaceVariant = SlateTextSecondary,
    outline = Color(0xFFCFD6E9),
    error = ErrorRed
)

private val DarkColorScheme = darkColorScheme(
    primary = IndigoAccentDark,
    onPrimary = MidnightBgTop,
    primaryContainer = Color(0xFF283363),
    onPrimaryContainer = Color(0xFFE0E5FF),
    secondary = Color(0xFF9FA8DA),
    onSecondary = MidnightBgTop,
    secondaryContainer = Color(0xFF1E2749),
    onSecondaryContainer = MidnightTextPrimary,
    background = MidnightBgTop,
    onBackground = MidnightTextPrimary,
    surface = Color(0xFF151C38),
    onSurface = MidnightTextPrimary,
    surfaceVariant = Color(0xFF1E2749),
    onSurfaceVariant = MidnightTextSecondary,
    outline = Color(0xFF39446B),
    error = Color(0xFFFF8A80)
)

@Composable
fun DocuSnapStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val glassColors = if (darkTheme) DarkGlassColors else LightGlassColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DocuSnapTypography,
            content = content
        )
    }
}
