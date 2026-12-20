package com.pulseaudio.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.pulseaudio.app.PulseApplication
import com.pulseaudio.app.ui.theme.PulseBlack
import com.pulseaudio.app.ui.theme.fallbackArtworkColors
import java.io.File

@Composable
fun rememberArtworkFile(artworkFileName: String?): File? {
    val context = LocalContext.current
    return remember(artworkFileName, context) {
        if (artworkFileName == null) {
            null
        } else {
            val app = context.applicationContext as? PulseApplication
            app?.container?.storageManager?.artworkFile(artworkFileName)?.takeIf { it.isFile }
        }
    }
}

@Composable
fun ArtworkPlaceholder(
    seed: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 28.dp,
) {
    val colors = remember(seed) { fallbackArtworkColors(seed) }
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(
                    colors.backgroundTop,
                    lerp(colors.accent, PulseBlack, 0.38f),
                    PulseBlack,
                ),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Album art from private storage with a deterministic gradient placeholder when art is
 * missing or fails to decode.
 */
@Composable
fun TrackArtwork(
    artworkFileName: String?,
    contentDescription: String?,
    seed: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    iconSize: Dp = 24.dp,
) {
    val file = rememberArtworkFile(artworkFileName)
    Box(modifier = modifier.clip(shape)) {
        if (file != null) {
            SubcomposeAsyncImage(
                model = file,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                loading = { ArtworkPlaceholder(seed, Modifier.fillMaxSize(), iconSize) },
                error = { ArtworkPlaceholder(seed, Modifier.fillMaxSize(), iconSize) },
                success = { SubcomposeAsyncImageContent() },
            )
        } else {
            ArtworkPlaceholder(seed, Modifier.matchParentSize(), iconSize)
        }
    }
}
