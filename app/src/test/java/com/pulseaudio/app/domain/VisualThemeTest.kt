package com.pulseaudio.app.domain

import com.pulseaudio.app.domain.model.VisualTheme
import org.junit.Assert.assertEquals
import org.junit.Test

class VisualThemeTest {

    @Test
    fun themesCoverEmeraldMidnightAmberAndSlate() {
        assertEquals(
            listOf("dark_emerald", "midnight_neon", "warm_amber", "slate_minimal"),
            VisualTheme.entries.map { it.key },
        )
    }

    @Test
    fun fromKeyRoundTripsAndFallsBackToDefault() {
        VisualTheme.entries.forEach { theme ->
            assertEquals(theme, VisualTheme.fromKey(theme.key))
        }
        assertEquals(VisualTheme.DEFAULT, VisualTheme.fromKey(null))
        assertEquals(VisualTheme.DEFAULT, VisualTheme.fromKey("unknown"))
        assertEquals(VisualTheme.DARK_EMERALD, VisualTheme.DEFAULT)
    }
}
