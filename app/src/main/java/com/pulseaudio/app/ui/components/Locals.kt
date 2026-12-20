package com.pulseaudio.app.ui.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import com.pulseaudio.app.domain.model.Track

/** Shows a transient message in the app-wide snackbar. */
val LocalSnackbar = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Opens the global track options sheet. [playlistContextId] adds "Remove from playlist". */
class TrackActions(private val onOpen: (Track, Long?) -> Unit = { _, _ -> }) {
    fun open(track: Track, playlistContextId: Long? = null) = onOpen(track, playlistContextId)
}

val LocalTrackActions = staticCompositionLocalOf { TrackActions() }

/** Opens the global "New playlist" dialog. */
val LocalCreatePlaylist = staticCompositionLocalOf<() -> Unit> { {} }

/** Mirrors the user's "Album-art colors" setting so screens can share palette extraction. */
val LocalDynamicAccentEnabled = compositionLocalOf { true }
