package com.pulseaudio.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.compose.runtime.CompositionLocalProvider
import com.pulseaudio.app.domain.model.VisualTheme

private val PulseTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp,
    ),
)

private val PulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Dark-first theme. [visualTheme] selects one of the four original Pulse Audio palettes
 * (Dark Emerald, Midnight Neon/Glass, Warm Amber, Slate Minimal). When [accent] is provided
 * (album-art colors) it replaces the palette accent as the primary color.
 */
@Composable
fun PulseTheme(
    visualTheme: VisualTheme = VisualTheme.DEFAULT,
    accent: Color? = null,
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(accent, visualTheme) {
        val base = themeColorScheme(visualTheme)
        if (accent == null) base else {
            val safeAccent = accent.asReadableAccent()
            base.copy(
                primary = safeAccent,
                onPrimary = safeAccent.contentColorFor(),
                primaryContainer = safeAccent.copy(alpha = 0.22f).compositeOver(base.surface),
                onPrimaryContainer = base.onSurface,
                secondary = safeAccent,
                onSecondary = safeAccent.contentColorFor(),
                secondaryContainer = safeAccent.copy(alpha = 0.18f).compositeOver(base.surface),
                onSecondaryContainer = base.onSurface,
            )
        }
    }
    CompositionLocalProvider(
        LocalVisualTheme provides visualTheme,
        LocalThemeTokens provides themeTokens(visualTheme),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PulseTypography,
            shapes = PulseShapes,
            content = content,
        )
    }
}

/** Darkens very dark palette colors toward white so they stay visible as an accent on black. */
fun Color.asReadableAccent(): Color {
    val luminance = luminance()
    return when {
        luminance < 0.22f -> Color(
            red = red + (1f - red) * 0.42f,
            green = green + (1f - green) * 0.42f,
            blue = blue + (1f - blue) * 0.42f,
        )

        else -> this
    }
}

/** Picks black-ish or white content for a filled button with [background] color. */
fun Color.contentColorFor(): Color = if (luminance() > 0.48f) Color(0xFF06110C) else Color.White
