package com.pulseaudio.app.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import com.pulseaudio.app.PulseApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Dynamic colors for the player and screen accents. Derived from the current cover with
 * AndroidX Palette, or from a deterministic palette when there is no artwork.
 */
data class ArtworkColors(
    val accent: Color = PulseGreen,
    val secondary: Color = PulseGreen,
    val backgroundTop: Color = Color(0xFF0D1A15),
    val backgroundBottom: Color = PulseBlack,
    val isFromArtwork: Boolean = false,
)

private val FALLBACK_ACCENTS = listOf(
    PulseGreen,
    Color(0xFF6C8CFF),
    Color(0xFFFFB454),
    Color(0xFFFF6F91),
    Color(0xFF4DD7E8),
    Color(0xFFB28CFF),
    Color(0xFF6FE0A3),
    Color(0xFFFF8A5C),
)

/** Deterministic placeholder palette for tracks without embedded artwork. */
fun fallbackArtworkColors(seed: String): ArtworkColors {
    if (seed == "pulse") {
        return ArtworkColors(
            accent = PulseGreen,
            secondary = Color(0xFF3C9A6B),
            backgroundTop = Color(0xFF0D1D16),
            backgroundBottom = PulseBlack,
            isFromArtwork = false,
        )
    }
    val index = (seed.hashCode() and 0x7FFFFFFF) % FALLBACK_ACCENTS.size
    val primary = FALLBACK_ACCENTS[index]
    val secondary = FALLBACK_ACCENTS[(index + 3) % FALLBACK_ACCENTS.size]
    return ArtworkColors(
        accent = primary.asReadableAccent(),
        secondary = secondary.asReadableAccent(),
        backgroundTop = lerp(primary, PulseBlack, 0.68f),
        backgroundBottom = PulseBlack,
        isFromArtwork = false,
    )
}

/**
 * Loads palette colors for [artworkFileName] from private storage. Returns brand/default
 * colors when [dynamicEnabled] is false, and deterministic seed colors when art is missing.
 */
@Composable
fun rememberArtworkColors(
    artworkFileName: String?,
    dynamicEnabled: Boolean,
    fallbackSeed: String,
): ArtworkColors {
    val context = LocalContext.current
    val fallback = fallbackArtworkColors(fallbackSeed)
    val state by produceState(
        initialValue = if (dynamicEnabled) fallback else BrandColors,
        key1 = artworkFileName,
        key2 = dynamicEnabled,
        key3 = fallbackSeed,
    ) {
        if (!dynamicEnabled) {
            value = BrandColors
            return@produceState
        }
        value = fallback
        if (artworkFileName == null) return@produceState
        value = withContext(Dispatchers.IO) {
            extractColors(context, artworkFileName) ?: fallback
        }
    }
    return state
}

private val BrandColors = ArtworkColors(
    accent = PulseGreen,
    secondary = PulseGreen,
    backgroundTop = Color(0xFF0D1A15),
    backgroundBottom = PulseBlack,
    isFromArtwork = false,
)

private fun extractColors(context: Context, artworkFileName: String): ArtworkColors? {
    val app = context.applicationContext as? PulseApplication ?: return null
    val file = app.container.storageManager.artworkFile(artworkFileName) ?: return null
    if (!file.isFile) return null

    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > 160 || bounds.outHeight / sample > 160) sample *= 2
        val bitmap = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null

        val palette = try {
            Palette.from(bitmap).clearFilters().generate()
        } finally {
            bitmap.recycle()
        }
        val primary = palette.getVibrantSwatch()
            ?: palette.getLightVibrantSwatch()
            ?: palette.getDominantSwatch()
            ?: return null
        val secondary = palette.getLightVibrantSwatch()
            ?: palette.getMutedSwatch()
            ?: palette.getDarkVibrantSwatch()
            ?: primary

        val accent = Color(primary.rgb).asReadableAccent()
        ArtworkColors(
            accent = accent,
            secondary = Color(secondary.rgb).asReadableAccent(),
            backgroundTop = lerp(accent, PulseBlack, 0.62f),
            backgroundBottom = PulseBlack,
            isFromArtwork = true,
        )
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
}
