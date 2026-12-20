package com.pulseaudio.app.ui.screens.library

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulseaudio.app.PulseApplication
import com.pulseaudio.app.R
import com.pulseaudio.app.domain.model.Playlist
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.playback.PlayerState
import com.pulseaudio.app.ui.components.EmptyState
import com.pulseaudio.app.ui.components.LocalCreatePlaylist
import com.pulseaudio.app.ui.components.PlaylistRow
import com.pulseaudio.app.ui.components.TrackArtwork
import com.pulseaudio.app.ui.components.TrackRow
import com.pulseaudio.app.ui.components.rememberAudioImportLaunchers
import com.pulseaudio.app.ui.theme.PulseBlack
import com.pulseaudio.app.ui.theme.PulseSurface

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    initialTab: LibraryTab,
    isImporting: Boolean,
    onImportFiles: (List<Uri>) -> Unit,
    onImportFolder: (Uri) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val container = (LocalContext.current.applicationContext as PulseApplication).container
    val playerState by container.playbackConnection.playerState.collectAsStateWithLifecycle()
    val launchers = rememberAudioImportLaunchers(onFiles = onImportFiles, onFolder = onImportFolder)
    val createPlaylist = LocalCreatePlaylist.current
    var importMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(initialTab) {
        viewModel.selectTab(initialTab)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseBlack)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.library_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Box {
                IconButton(onClick = { importMenuOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = stringResource(R.string.action_import_files),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = importMenuOpen,
                    onDismissRequest = { importMenuOpen = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_import_files)) },
                        leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                        onClick = {
                            importMenuOpen = false
                            launchers.importFiles()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_import_folder)) },
                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                        onClick = {
                            importMenuOpen = false
                            launchers.importFolder()
                        },
                    )
                }
            }
            IconButton(onClick = createPlaylist) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = stringResource(R.string.home_new_playlist),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (isImporting) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.08f),
            )
        }

        ScrollableTabRow(
            selectedTabIndex = LibraryTab.entries.indexOf(state.tab),
            edgePadding = 8.dp,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            divider = {},
        ) {
            LibraryTab.entries.forEach { tab ->
                val selected = tab == state.tab
                Tab(
                    selected = selected,
                    onClick = { viewModel.selectTab(tab) },
                    text = {
                        Text(
                            text = libraryTabLabel(tab),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    },
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (state.tab) {
                LibraryTab.SONGS -> SongsTab(
                    state = state,
                    playerState = playerState,
                    onQueryChange = viewModel::setQuery,
                    onPlay = { tracks, index ->
                        container.playbackConnection.playTracks(tracks, index)
                    },
                    onImportFiles = launchers::importFiles,
                    onImportFolder = launchers::importFolder,
                )

                LibraryTab.ALBUMS -> AlbumsTab(
                    albums = state.albums,
                    onOpenAlbum = onOpenAlbum,
                )

                LibraryTab.ARTISTS -> ArtistsTab(
                    artists = state.artists,
                    onOpenArtist = onOpenArtist,
                )

                LibraryTab.FOLDERS -> FoldersTab(
                    folders = state.folders,
                    onOpenFolder = onOpenFolder,
                )

                LibraryTab.PLAYLISTS -> PlaylistsTab(
                    playlists = state.playlists,
                    onCreatePlaylist = createPlaylist,
                    onOpenPlaylist = onOpenPlaylist,
                )
            }
        }
    }
}

@Composable
private fun libraryTabLabel(tab: LibraryTab): String = stringResource(
    when (tab) {
        LibraryTab.SONGS -> R.string.library_tab_songs
        LibraryTab.ALBUMS -> R.string.library_tab_albums
        LibraryTab.ARTISTS -> R.string.library_tab_artists
        LibraryTab.FOLDERS -> R.string.library_tab_folders
        LibraryTab.PLAYLISTS -> R.string.library_tab_playlists
    },
)

@Composable
private fun SongsTab(
    state: LibraryUiState,
    playerState: PlayerState,
    onQueryChange: (String) -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
) {
    if (state.allTracks.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Rounded.LibraryMusic,
                title = stringResource(R.string.home_empty_title),
                body = stringResource(R.string.library_empty_songs),
                actions = {
                    Button(onClick = onImportFiles, shape = RoundedCornerShape(50)) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_import_files))
                    }
                    OutlinedButton(onClick = onImportFolder, shape = RoundedCornerShape(50)) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_import_folder))
                    }
                },
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            placeholder = { Text(stringResource(R.string.library_filter_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (state.query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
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

        if (state.songs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.search_no_results, state.query),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                itemsIndexed(state.songs, key = { _, track -> track.id }) { index, track ->
                    TrackRow(
                        track = track,
                        onClick = { onPlay(state.songs, index) },
                        isCurrent = track.id == playerState.currentTrackId,
                        isPlaying = playerState.isPlaying,
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumsTab(
    albums: List<AlbumGroup>,
    onOpenAlbum: (String) -> Unit,
) {
    if (albums.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.library_tab_albums),
                body = stringResource(R.string.library_empty_albums),
            )
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        gridItems(albums, key = { it.name }) { album ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenAlbum(album.name) },
            ) {
                TrackArtwork(
                    artworkFileName = album.artworkFileName,
                    contentDescription = stringResource(R.string.content_album_art, album.name),
                    seed = album.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    shape = RoundedCornerShape(14.dp),
                    iconSize = 40.dp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = album.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = album.artist ?: stringResource(R.string.various_artists),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ArtistsTab(
    artists: List<ArtistGroup>,
    onOpenArtist: (String) -> Unit,
) {
    if (artists.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.library_tab_artists),
                body = stringResource(R.string.library_empty_artists),
            )
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        gridItems(artists, key = { it.name }) { artist ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenArtist(artist.name) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TrackArtwork(
                    artworkFileName = artist.artworkFileName,
                    contentDescription = stringResource(R.string.content_album_art, artist.name),
                    seed = artist.name,
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .aspectRatio(1f),
                    shape = CircleShape,
                    iconSize = 36.dp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = pluralStringResource(R.plurals.track_count, artist.tracks.size, artist.tracks.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FoldersTab(
    folders: List<FolderGroup>,
    onOpenFolder: (String) -> Unit,
) {
    if (folders.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Rounded.FolderOpen,
                title = stringResource(R.string.library_tab_folders),
                body = stringResource(R.string.library_empty_folders),
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(folders, key = { it.path }) { folder ->
            Surface(
                onClick = { onOpenFolder(folder.path) },
                shape = RoundedCornerShape(16.dp),
                color = PulseSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TrackArtwork(
                        artworkFileName = folder.artworkFileName,
                        contentDescription = stringResource(R.string.content_album_art, folder.displayName),
                        seed = folder.path,
                        modifier = Modifier.size(52.dp),
                        shape = RoundedCornerShape(10.dp),
                        iconSize = 24.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = folder.path,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = pluralStringResource(
                                R.plurals.song_count,
                                folder.tracks.size,
                                folder.tracks.size,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistsTab(
    playlists: List<Playlist>,
    onCreatePlaylist: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        item(key = "new_playlist") {
            Button(
                onClick = onCreatePlaylist,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.home_new_playlist))
            }
        }
        if (playlists.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = stringResource(R.string.home_your_playlists),
                    body = stringResource(R.string.library_empty_playlists),
                )
            }
        } else {
            items(playlists, key = { it.id }) { playlist ->
                PlaylistRow(playlist = playlist, onClick = { onOpenPlaylist(playlist.id) })
            }
        }
    }
}
