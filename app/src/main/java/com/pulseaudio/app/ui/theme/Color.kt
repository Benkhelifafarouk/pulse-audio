package com.pulseaudio.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Fixed brand seeds are only used by the pure artwork fallback algorithm.
val DefaultPulseBlack = Color(0xFF070A0A)
val DefaultPulseGreen = Color(0xFF1ED760)

// Compatibility aliases keep every existing screen, sheet and navigation surface theme-aware.
// They are @Composable getters so the active [MaterialTheme] palette drives every surface.
val PulseBlack: Color @Composable get() = MaterialTheme.colorScheme.background
val PulseSurface: Color @Composable get() = MaterialTheme.colorScheme.surface
val PulseSurfaceHigh: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
val PulseSurfaceHighest: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerHighest
val PulseGreen: Color @Composable get() = MaterialTheme.colorScheme.primary
val PulseOnGreen: Color @Composable get() = MaterialTheme.colorScheme.onPrimary
val PulseTextPrimary: Color @Composable get() = MaterialTheme.colorScheme.onSurface
val PulseTextSecondary: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val PulseOutline: Color @Composable get() = MaterialTheme.colorScheme.outline
val PulseError = Color(0xFFFF6B6B)
val PulseErrorContainer = Color(0xFF4A1717)
val PulseWarning = Color(0xFFFFB454)
val PulseFavourite = Color(0xFFFF5C8A)
