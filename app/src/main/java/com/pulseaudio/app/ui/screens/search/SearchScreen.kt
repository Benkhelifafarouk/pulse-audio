package com.pulseaudio.app.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulseaudio.app.PulseApplication
import com.pulseaudio.app.R
import com.pulseaudio.app.ui.components.EmptyState
import com.pulseaudio.app.ui.components.PlaylistRow
import com.pulseaudio.app.ui.components.SectionHeader
import com.pulseaudio.app.ui.components.TrackRow
import com.pulseaudio.app.ui.theme.PulseBlack
import com.pulseaudio.app.ui.theme.PulseSurface

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onOpenPlaylist: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val container = (LocalContext.current.applicationContext as PulseApplication).container
    val playerState by container.playbackConnection.playerState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseBlack)
            .statusBarsPadding(),
    ) {
        Text(
            text = stringResource(R.string.search_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
        )
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (state.query.isNotEmpty()) {
                {
                    IconButton(onClick = { viewModel.setQuery("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = PulseSurface,
                unfocusedContainerColor = PulseSurface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
            ),
        )

        val hasResults = state.trackResults.isNotEmpty() || state.playlistResults.isNotEmpty()
        when {
            state.query.isBlank() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.search_prompt_title),
                        body = stringResource(R.string.search_prompt_body),
                    )
                }
            }

            !hasResults -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.search_no_results, state.query),
                        body = "",
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    if (state.trackResults.isNotEmpty()) {
                        item(key = "songs_header") {
                            SectionHeader(title = stringResource(R.string.search_section_songs))
                        }
                        itemsIndexed(state.trackResults, key = { _, track -> track.id }) { index, track ->
                            TrackRow(
                                track = track,
                                onClick = {
                                    container.playbackConnection.playTracks(state.trackResults, index)
                                },
                                isCurrent = track.id == playerState.currentTrackId,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                    }
                    if (state.playlistResults.isNotEmpty()) {
                        item(key = "playlists_header") {
                            SectionHeader(title = stringResource(R.string.search_section_playlists))
                        }
                        items(state.playlistResults, key = { it.id }) { playlist ->
                            PlaylistRow(
                                playlist = playlist,
                                onClick = { onOpenPlaylist(playlist.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}
