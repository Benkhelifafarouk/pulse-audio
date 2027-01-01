package com.pulseaudio.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.pulseaudio.app.domain.model.VisualTheme

/** The theme currently applied by [PulseTheme]. */
val LocalVisualTheme = staticCompositionLocalOf { VisualTheme.DEFAULT }

/** Theme-specific visual tokens (glow wash, glass flag) for the active theme. */
val LocalThemeTokens = staticCompositionLocalOf { ThemeTokens(Color.Transparent, glass = false) }

/**
 * Original Pulse Audio palettes. Every value below is hand-picked for Pulse Audio; no
 * third-party theme files, shaders, assets or code are used. The visual direction (a deep
 * emerald default, a glassy midnight neon, warm amber and a quiet slate) is inspired only by
 * the general mood of modern music-player UIs.
 *
 * All four themes stay dark so the system bars (always light icons, see `MainActivity`) and
 * the home-screen widget keep their contrast.
 */
fun themeColorScheme(theme: VisualTheme): ColorScheme {
    val background: Color
    val surface: Color
    val high: Color
    val accent: Color
    val secondary: Color
    val text: Color
    val muted: Color
    when (theme) {
        VisualTheme.DARK_EMERALD -> {
            background = Color(0xFF070A0A); surface = Color(0xFF101615); high = Color(0xFF18201E)
            accent = Color(0xFF1ED760); secondary = Color(0xFF9BD4B4)
            text = Color(0xFFF3F7F4); muted = Color(0xFFA8B5AF)
        }
        VisualTheme.MIDNIGHT_NEON -> {
            // Deep indigo glass with electric blue -> violet neon accents.
            background = Color(0xFF080B1C); surface = Color(0xFF121834); high = Color(0xFF1E2750)
            accent = Color(0xFF8FC2FF); secondary = Color(0xFFC9A8FF)
            text = Color(0xFFF1F4FF); muted = Color(0xFFB3BFDF)
        }
        VisualTheme.WARM_AMBER -> {
            // Roasted umber with a golden amber glow.
            background = Color(0xFF140E09); surface = Color(0xFF221A12); high = Color(0xFF33271B)
            accent = Color(0xFFFFBE6B); secondary = Color(0xFFE9BBA0)
            text = Color(0xFFFFF4E5); muted = Color(0xFFD0BDA6)
        }
        VisualTheme.SLATE_MINIMAL -> {
            // Quiet graphite with a soft steel accent and almost no chroma.
            background = Color(0xFF0F1115); surface = Color(0xFF181B21); high = Color(0xFF252A32)
            accent = Color(0xFFC5D6E5); secondary = Color(0xFFA7BEC9)
            text = Color(0xFFF0F3F6); muted = Color(0xFFB4BEC8)
        }
    }
    // Filled accent surfaces use a dark ink on the light accents of every palette.
    val onAccent = Color(0xFF071016)
    val accentContainer = lerp(surface, accent, 0.18f)
    val secondaryContainer = lerp(surface, secondary, 0.16f)
    val errorContainer = if (theme == VisualTheme.SLATE_MINIMAL) Color(0xFF3A1D1F) else PulseErrorContainer
    val outline = lerp(high, muted, 0.42f)
    val outlineVariant = lerp(high, muted, 0.16f)
    return darkColorScheme(
        primary = accent, onPrimary = onAccent,
        primaryContainer = accentContainer, onPrimaryContainer = text,
        secondary = secondary, onSecondary = onAccent,
        secondaryContainer = secondaryContainer, onSecondaryContainer = text,
        tertiary = secondary, onTertiary = onAccent,
        tertiaryContainer = secondaryContainer, onTertiaryContainer = text,
        background = background, onBackground = text,
        surface = surface, onSurface = text, surfaceVariant = high, onSurfaceVariant = muted,
        surfaceContainerLowest = background, surfaceContainerLow = lerp(background, surface, 0.5f),
        surfaceContainer = surface, surfaceContainerHigh = high,
        surfaceContainerHighest = lerp(high, muted, 0.08f),
        outline = outline, outlineVariant = outlineVariant,
        error = PulseError, onError = Color(0xFF2B0606), errorContainer = errorContainer,
        onErrorContainer = Color(0xFFFFDAD6), scrim = Color(0xCC000000),
    )
}

/** Extra, theme-specific visual tokens that a [ColorScheme] does not express. */
data class ThemeTokens(
    /** Soft wash laid over the screen background to give the theme its mood. */
    val glow: Color,
    /** True for the translucent "glass" treatment used by Midnight Neon. */
    val glass: Boolean,
)

fun themeTokens(theme: VisualTheme): ThemeTokens = when (theme) {
    VisualTheme.DARK_EMERALD -> ThemeTokens(glow = Color(0xFF1ED760).copy(alpha = 0.07f), glass = false)
    VisualTheme.MIDNIGHT_NEON -> ThemeTokens(glow = Color(0xFF6E7BFF).copy(alpha = 0.20f), glass = true)
    VisualTheme.WARM_AMBER -> ThemeTokens(glow = Color(0xFFFF9E3D).copy(alpha = 0.09f), glass = false)
    VisualTheme.SLATE_MINIMAL -> ThemeTokens(glow = Color(0xFFC5D6E5).copy(alpha = 0.04f), glass = false)
}

/** Translucent surface used for glass cards in Midnight Neon; plain surface elsewhere. */
fun glassSurface(scheme: ColorScheme, theme: VisualTheme, alpha: Float = 0.72f): Color =
    if (themeTokens(theme).glass) {
        scheme.surfaceContainerHigh.copy(alpha = alpha).compositeOver(scheme.background)
    } else {
        scheme.surfaceContainerHigh
    }
