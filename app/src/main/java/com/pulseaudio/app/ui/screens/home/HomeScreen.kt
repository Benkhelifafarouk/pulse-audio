package com.pulseaudio.app.ui.screens.home

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulseaudio.app.PulseApplication
import com.pulseaudio.app.R
import com.pulseaudio.app.domain.model.SmartPlaylist
import com.pulseaudio.app.ui.components.EmptyState
import com.pulseaudio.app.ui.components.LocalCreatePlaylist
import com.pulseaudio.app.ui.components.PlaylistCard
import com.pulseaudio.app.ui.components.SectionHeader
import com.pulseaudio.app.ui.components.TrackRow
import com.pulseaudio.app.ui.components.rememberAudioImportLaunchers
import com.pulseaudio.app.ui.theme.PulseBlack
import com.pulseaudio.app.ui.theme.PulseGreen
import com.pulseaudio.app.ui.theme.PulseSurface
import com.pulseaudio.app.ui.theme.PulseSurfaceHigh
import java.util.Calendar

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    isImporting: Boolean,
    onImportFiles: (List<Uri>) -> Unit,
    onImportFolder: (Uri) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenSmart: (SmartPlaylist) -> Unit,
    onOpenPlaylistsTab: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val container = (LocalContext.current.applicationContext as PulseApplication).container
    val playerState by container.playbackConnection.playerState.collectAsStateWithLifecycle()
    val launchers = rememberAudioImportLaunchers(onFiles = onImportFiles, onFolder = onImportFolder)
    val createPlaylist = LocalCreatePlaylist.current

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = stringResource(
        when (hour) {
            in 5..11 -> R.string.home_greeting_morning
            in 12..17 -> R.string.home_greeting_afternoon
            else -> R.string.home_greeting_evening
        },
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item(key = "header") {
            HomeHeader(greeting = greeting, onOpenSettings = onOpenSettings)
        }

        if (isImporting) {
            item(key = "importing") { ImportingBanner() }
        }

        if (state.isEmpty) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.LibraryMusic,
                    title = stringResource(R.string.home_empty_title),
                    body = stringResource(R.string.home_empty_body),
                    modifier = Modifier.padding(top = 12.dp),
                    actions = {
                        Button(
                            onClick = launchers::importFiles,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 26.dp, vertical = 12.dp),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_import_files))
                        }
                        OutlinedButton(
                            onClick = launchers::importFolder,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 26.dp, vertical = 12.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_import_folder))
                        }
                    },
                )
            }
        } else {
            item(key = "smart_header") {
                SectionHeader(title = stringResource(R.string.home_smart_mixes))
            }
            item(key = "smart_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(SmartPlaylist.entries, key = { it.key }) { bucket ->
                        SmartMixCard(
                            bucket = bucket,
                            count = state.smartTracks[bucket]?.size ?: 0,
                            onClick = { onOpenSmart(bucket) },
                        )
                    }
                }
            }

            item(key = "playlists_header") {
                SectionHeader(
                    title = stringResource(R.string.home_your_playlists),
                    actionLabel = stringResource(R.string.home_see_all),
                    onAction = onOpenPlaylistsTab,
                )
            }
            item(key = "playlists_row") {
                if (state.playlists.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.home_no_playlists),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = createPlaylist) {
                            Text(stringResource(R.string.home_new_playlist))
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "new_playlist") {
                            NewPlaylistCard(onClick = createPlaylist)
                        }
                        items(state.playlists, key = { it.id }) { playlist ->
                            PlaylistCard(playlist = playlist, onClick = { onOpenPlaylist(playlist.id) })
                        }
                    }
                }
            }

            item(key = "recent_header") {
                SectionHeader(
                    title = stringResource(R.string.home_recently_added),
                    actionLabel = stringResource(R.string.home_see_all),
                    onAction = { onOpenSmart(SmartPlaylist.RECENTLY_ADDED) },
                )
            }
            itemsIndexed(
                items = state.recentlyAddedPreview,
                key = { _, track -> track.id },
            ) { index, track ->
                TrackRow(
                    track = track,
                    onClick = {
                        container.playbackConnection.playTracks(state.recentlyAddedPreview, index)
                    },
                    isCurrent = track.id == playerState.currentTrackId,
                    isPlaying = playerState.isPlaying,
                )
            }
        }
    }
}

@Composable
private fun HomeHeader(
    greeting: String,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.home_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.action_settings),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ImportingBanner() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(14.dp),
        color = PulseSurfaceHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.home_importing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private data class SmartVisual(
    val color: Color,
    val icon: ImageVector,
)

@Composable
private fun smartVisual(bucket: SmartPlaylist): SmartVisual = when (bucket) {
    // PulseGreen follows the active theme accent.
    SmartPlaylist.RECENTLY_ADDED -> SmartVisual(PulseGreen, Icons.Rounded.NewReleases)
    SmartPlaylist.FAVORITES -> SmartVisual(Color(0xFFFF5C8A), Icons.Rounded.Favorite)
    SmartPlaylist.MOST_PLAYED -> SmartVisual(Color(0xFFFFB454), Icons.Rounded.Whatshot)
    SmartPlaylist.RECENTLY_PLAYED -> SmartVisual(Color(0xFF4DD7E8), Icons.Rounded.History)
    SmartPlaylist.NEEDS_ATTENTION -> SmartVisual(Color(0xFFFF8A5C), Icons.Rounded.Info)
}

@Composable
fun smartTitle(bucket: SmartPlaylist): String = stringResource(
    when (bucket) {
        SmartPlaylist.RECENTLY_ADDED -> R.string.smart_recently_added
        SmartPlaylist.FAVORITES -> R.string.smart_favorites
        SmartPlaylist.MOST_PLAYED -> R.string.smart_most_played
        SmartPlaylist.RECENTLY_PLAYED -> R.string.smart_recently_played
        SmartPlaylist.NEEDS_ATTENTION -> R.string.smart_needs_attention
    },
)

@Composable
fun smartDescription(bucket: SmartPlaylist): String = stringResource(
    when (bucket) {
        SmartPlaylist.RECENTLY_ADDED -> R.string.smart_recently_added_desc
        SmartPlaylist.FAVORITES -> R.string.smart_favorites_desc
        SmartPlaylist.MOST_PLAYED -> R.string.smart_most_played_desc
        SmartPlaylist.RECENTLY_PLAYED -> R.string.smart_recently_played_desc
        SmartPlaylist.NEEDS_ATTENTION -> R.string.smart_needs_attention_desc
    },
)

@Composable
private fun SmartMixCard(
    bucket: SmartPlaylist,
    count: Int,
    onClick: () -> Unit,
) {
    val visual = smartVisual(bucket)
    val gradient = Brush.linearGradient(
        listOf(
            visual.color.copy(alpha = 0.34f).compositeOver(PulseSurface),
            PulseSurfaceHigh,
            PulseBlack,
        ),
    )
    Box(
        modifier = Modifier
            .width(214.dp)
            .height(124.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(gradient)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(visual.color.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = null,
                        tint = visual.color,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = pluralStringResource(R.plurals.track_count, count, count),
                    style = MaterialTheme.typography.labelSmall,
                    color = visual.color,
                    modifier = Modifier
                        .background(visual.color.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Column {
                Text(
                    text = smartTitle(bucket),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = smartDescription(bucket),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NewPlaylistCard(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(146.dp)
            .height(146.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(PulseSurface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.home_new_playlist),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
