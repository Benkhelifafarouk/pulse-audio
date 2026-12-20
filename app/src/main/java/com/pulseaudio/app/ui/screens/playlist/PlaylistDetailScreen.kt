package com.pulseaudio.app.ui.screens.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulseaudio.app.PulseApplication
import com.pulseaudio.app.R
import com.pulseaudio.app.ui.components.ConfirmDialog
import com.pulseaudio.app.ui.components.EmptyState
import com.pulseaudio.app.ui.components.LocalSnackbar
import com.pulseaudio.app.ui.components.TextInputDialog
import com.pulseaudio.app.ui.screens.shared.TrackCollectionScreen
import com.pulseaudio.app.ui.theme.PulseBlack

@Composable
fun PlaylistDetailScreen(
    viewModel: PlaylistDetailViewModel,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val showMessage = LocalSnackbar.current
    val playback = (LocalContext.current.applicationContext as PulseApplication).container.playbackConnection
    val renamedMessage = stringResource(R.string.playlist_renamed)
    val deletedMessage = stringResource(R.string.playlist_deleted)

    var menuOpen by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val playlist = state.playlist
    if (!state.isLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PulseBlack),
        )
        return
    }

    if (playlist == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PulseBlack)
                .statusBarsPadding(),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = stringResource(R.string.playlist_empty_title),
                    body = stringResource(R.string.playlist_deleted),
                )
            }
        }
        return
    }

    TrackCollectionScreen(
        title = playlist.name,
        subtitle = pluralStringResource(R.plurals.track_count, state.tracks.size, state.tracks.size),
        artworkFileName = state.tracks.firstOrNull()?.artworkFileName,
        fallbackSeed = "playlist:${playlist.name}",
        tracks = state.tracks,
        emptyTitle = stringResource(R.string.playlist_empty_title),
        emptyBody = stringResource(R.string.playlist_empty_body),
        onBack = onBack,
        onPlayTrack = { index -> playback.playTracks(state.tracks, index) },
        onPlayAll = { if (state.tracks.isNotEmpty()) playback.playTracks(state.tracks, 0) },
        onShuffle = { if (state.tracks.isNotEmpty()) playback.playTracks(state.tracks, shuffle = true) },
        playlistContextId = playlist.id,
        topBarActions = {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.action_more),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_rename)) },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            showRenameDialog = true
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_delete),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            showDeleteDialog = true
                        },
                    )
                }
            }
        },
    )

    if (showRenameDialog) {
        TextInputDialog(
            title = stringResource(R.string.playlist_rename_title),
            initialValue = playlist.name,
            placeholder = stringResource(R.string.playlist_name_hint),
            confirmLabel = stringResource(R.string.action_save),
            requiredMessage = stringResource(R.string.playlist_name_required),
            onConfirm = { newName ->
                showRenameDialog = false
                viewModel.rename(newName)
                showMessage(renamedMessage)
            },
            onDismiss = { showRenameDialog = false },
        )
    }

    if (showDeleteDialog) {
        ConfirmDialog(
            title = stringResource(R.string.playlist_delete_title),
            message = stringResource(R.string.playlist_delete_message, playlist.name),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                showDeleteDialog = false
                viewModel.delete {
                    showMessage(deletedMessage)
                    onDeleted()
                }
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}
