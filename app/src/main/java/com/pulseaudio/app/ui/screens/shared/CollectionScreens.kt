package com.pulseaudio.app.ui.screens.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulseaudio.app.PulseApplication
import com.pulseaudio.app.R
import com.pulseaudio.app.domain.model.SmartPlaylist
import com.pulseaudio.app.ui.screens.home.smartDescription
import com.pulseaudio.app.ui.screens.home.smartTitle

@Composable
fun SmartBucketScreen(
    bucket: SmartPlaylist,
    viewModel: SmartBucketViewModel,
    onBack: () -> Unit,
) {
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val playback = (LocalContext.current.applicationContext as PulseApplication).container.playbackConnection

    TrackCollectionScreen(
        title = smartTitle(bucket),
        subtitle = smartDescription(bucket),
        artworkFileName = tracks.firstOrNull()?.artworkFileName,
        fallbackSeed = "smart:${bucket.key}",
        tracks = tracks,
        emptyTitle = smartTitle(bucket),
        emptyBody = stringResource(
            if (bucket == SmartPlaylist.NEEDS_ATTENTION) {
                R.string.smart_empty_attention
            } else {
                R.string.smart_empty
            },
        ),
        onBack = onBack,
        onPlayTrack = { index -> playback.playTracks(tracks, index) },
        onPlayAll = { if (tracks.isNotEmpty()) playback.playTracks(tracks, 0) },
        onShuffle = { if (tracks.isNotEmpty()) playback.playTracks(tracks, shuffle = true) },
    )
}

@Composable
fun GroupScreen(
    type: GroupType,
    viewModel: GroupViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val playback = (LocalContext.current.applicationContext as PulseApplication).container.playbackConnection
    val count = state.tracks.size
    val subtitle = when (type) {
        GroupType.ALBUM -> {
            val artist = state.albumArtist ?: stringResource(R.string.various_artists)
            artist + " · " + pluralStringResource(R.plurals.song_count, count, count)
        }

        GroupType.ARTIST -> stringResource(R.string.library_artist_subtitle, count, state.albumCount)
    }

    TrackCollectionScreen(
        title = state.title,
        subtitle = subtitle,
        artworkFileName = state.artworkFileName,
        fallbackSeed = "${type.key}:${state.title}",
        tracks = state.tracks,
        emptyTitle = stringResource(
            if (type == GroupType.ALBUM) R.string.library_tab_albums else R.string.library_tab_artists,
        ),
        emptyBody = stringResource(
            if (type == GroupType.ALBUM) R.string.library_empty_albums else R.string.library_empty_artists,
        ),
        onBack = onBack,
        onPlayTrack = { index -> playback.playTracks(state.tracks, index) },
        onPlayAll = { if (state.tracks.isNotEmpty()) playback.playTracks(state.tracks, 0) },
        onShuffle = { if (state.tracks.isNotEmpty()) playback.playTracks(state.tracks, shuffle = true) },
    )
}
