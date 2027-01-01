package com.pulseaudio.app.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Surface
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulseaudio.app.PulseApplication
import com.pulseaudio.app.R
import com.pulseaudio.app.core.util.TextUtils
import com.pulseaudio.app.domain.playback.RepeatMode
import com.pulseaudio.app.domain.playback.SleepTimerMode
import com.pulseaudio.app.domain.repository.AppSettings
import com.pulseaudio.app.ui.components.LocalDynamicAccentEnabled
import com.pulseaudio.app.ui.components.LocalSnackbar
import com.pulseaudio.app.ui.components.LocalTrackActions
import com.pulseaudio.app.ui.components.ThemePickerSheet
import com.pulseaudio.app.ui.components.TrackArtwork
import com.pulseaudio.app.ui.theme.PulseBlack
import com.pulseaudio.app.ui.theme.PulseFavourite
import com.pulseaudio.app.ui.theme.contentColorFor
import com.pulseaudio.app.ui.theme.rememberArtworkColors
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    onOpenListeningSections: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val container = (LocalContext.current.applicationContext as PulseApplication).container
    val playback = container.playbackConnection
    val musicRepository = container.musicRepository
    val audioSafety = container.audioSafetyController
    val safety by audioSafety.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val showMessage = LocalSnackbar.current
    val trackActions = LocalTrackActions.current
    val dynamicAccent = LocalDynamicAccentEnabled.current

    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showSoundSheet by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = AppSettings(),
    )

    val favoriteAddedMessage = stringResource(R.string.track_favorite_added)
    val favoriteRemovedMessage = stringResource(R.string.track_favorite_removed)

    val track = state.track
    LaunchedEffect(state.player.currentTrackId, track) {
        // If the playing track was deleted, there is nothing to show on this screen.
        if (state.player.hasTrack && track == null) onBack()
    }

    val colors = rememberArtworkColors(
        artworkFileName = track?.artworkFileName,
        dynamicEnabled = dynamicAccent,
        fallbackSeed = track?.title ?: "pulse",
    )
    val accent = colors.accent

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.backgroundTop,
                        lerp(colors.backgroundTop, PulseBlack, 0.55f),
                        PulseBlack,
                    ),
                ),
            ),
    ) {
        if (track == null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            return@BoxWithConstraints
        }
        val artworkHeight = (maxHeight * 0.35f).coerceIn(100.dp, 380.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.player_now_playing).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = track.album,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { showThemePicker = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = stringResource(R.string.theme_picker_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { trackActions.open(track) }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.action_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Compact entry point: device volume, backend details and presets live in the sheet.
            AssistChip(
                onClick = { showSoundSheet = true },
                label = {
                    Text(
                        text = stringResource(R.string.player_safety_chip),
                        maxLines = 2,
                        softWrap = true,
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null) },
            )
            if (state.sleepTimer.isActive) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = accent)
                        Column(
                            modifier = Modifier.weight(1f).clickable { showSleepSheet = true }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Text(
                                stringResource(R.string.sleep_timer_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = if (state.sleepTimer.mode == SleepTimerMode.END_OF_TRACK) {
                                    stringResource(R.string.sleep_timer_ends_track)
                                } else {
                                    stringResource(R.string.sleep_timer_remaining,
                                        TextUtils.formatCountdown(state.sleepTimer.remainingMs ?: 0L))
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        IconButton(onClick = playback::cancelSleepTimer) {
                            Icon(Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.sleep_timer_cancel),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }

            // Scrollable at large font scales / landscape; artwork never consumes control space.
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(artworkHeight)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                val artworkSize = minOf(maxWidth * 0.86f, maxHeight)
                TrackArtwork(
                    artworkFileName = track.artworkFileName,
                    contentDescription = stringResource(R.string.content_album_art, track.title),
                    seed = track.title,
                    modifier = Modifier
                        .size(artworkSize)
                        .shadow(20.dp, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    iconSize = 64.dp,
                )
            }

            // Track info
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = {
                        scope.launch {
                            val nowFavorite = runCatching { musicRepository.toggleFavorite(track.id) }.getOrNull()
                            showMessage(if (nowFavorite == true) favoriteAddedMessage else favoriteRemovedMessage)
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(
                            if (track.isFavorite) R.string.track_favorite_removed else R.string.track_favorite_added,
                        ),
                        tint = if (track.isFavorite) PulseFavourite else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            // Seek bar
            val durationMs = if (state.player.durationMs > 0L) state.player.durationMs else track.durationMs
            val safeDuration = durationMs.coerceAtLeast(1L)
            val currentPosition = state.player.positionMs.coerceIn(0L, safeDuration)
            var dragPosition by remember(track.id) { mutableStateOf<Float?>(null) }
            val sliderValue = (dragPosition ?: currentPosition.toFloat()).coerceIn(0f, safeDuration.toFloat())
            val shownPosition = dragPosition?.toLong() ?: currentPosition

            Column(modifier = Modifier.padding(top = 8.dp)) {
                Slider(
                    value = sliderValue,
                    onValueChange = { dragPosition = it },
                    onValueChangeFinished = {
                        dragPosition?.let { playback.seekTo(it.toLong()) }
                        dragPosition = null
                    },
                    valueRange = 0f..safeDuration.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = TextUtils.formatDuration(shownPosition),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (durationMs > 0L) TextUtils.formatDuration(durationMs) else "--:--",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Transport controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = playback::toggleShuffle, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.action_shuffle),
                        tint = if (state.player.shuffleEnabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp),
                    )
                }
                IconButton(onClick = playback::previous, modifier = Modifier.size(56.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.action_previous),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(38.dp),
                    )
                }
                FilledIconButton(
                    onClick = playback::togglePlayPause,
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = accent,
                        contentColor = accent.contentColorFor(),
                    ),
                ) {
                    Icon(
                        imageVector = if (state.player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (state.player.isPlaying) R.string.action_pause else R.string.action_play,
                        ),
                        modifier = Modifier.size(38.dp),
                    )
                }
                IconButton(onClick = playback::next, modifier = Modifier.size(56.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.action_next),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(38.dp),
                    )
                }
                IconButton(onClick = playback::cycleRepeatMode, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (state.player.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = stringResource(R.string.action_repeat),
                        tint = if (state.player.repeatMode != RepeatMode.OFF) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            // Secondary actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerActionButton(
                    icon = Icons.Rounded.Bedtime,
                    label = stringResource(R.string.player_sleep_timer),
                    modifier = Modifier.weight(1f),
                    active = state.sleepTimer.isActive,
                    activeColor = accent,
                    badge = state.sleepTimer.remainingMs?.let { TextUtils.formatCountdown(it) },
                    onClick = { showSleepSheet = true },
                )
                PlayerActionButton(
                    icon = Icons.Rounded.GraphicEq,
                    label = stringResource(R.string.player_safety_chip),
                    modifier = Modifier.weight(1f),
                    active = safety.protectionActive,
                    activeColor = accent,
                    badge = null,
                    onClick = { showSoundSheet = true },
                )
                PlayerActionButton(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = stringResource(R.string.player_queue_title),
                    modifier = Modifier.weight(1f),
                    active = false,
                    activeColor = accent,
                    badge = state.queue.size.takeIf { it > 0 }?.toString(),
                    onClick = { showQueueSheet = true },
                )
            }
        }
    }

    if (showThemePicker) {
        ThemePickerSheet(
            current = settings.visualTheme,
            onSelect = { theme -> scope.launch { container.settingsRepository.setVisualTheme(theme) } },
            onDismiss = { showThemePicker = false },
        )
    }
    if (showQueueSheet) {
        QueueSheet(
            queue = state.queue,
            currentTrackId = state.player.currentTrackId,
            onDismiss = { showQueueSheet = false },
            onSelect = { index ->
                playback.skipToQueueIndex(index)
                showQueueSheet = false
            },
            onRemove = { index -> playback.removeQueueItem(index) },
            onMove = { from, to -> playback.moveQueueItem(from, to) },
            onOpenListeningSections = {
                showQueueSheet = false
                onOpenListeningSections()
            },
        )
    }

    if (showSleepSheet) {
        SleepTimerSheet(
            state = state.sleepTimer,
            onDismiss = { showSleepSheet = false },
            onSetMinutes = playback::setSleepTimerMinutes,
            onEndOfTrack = playback::setSleepTimerEndOfTrack,
            onCancelTimer = playback::cancelSleepTimer,
        )
    }

    if (showSoundSheet) {
        SoundSheet(
            safety = safety,
            onDismiss = { showSoundSheet = false },
            onToggleEnabled = audioSafety::setEnabled,
            onSelectProfile = audioSafety::setProfile,
        )
    }
}

@Composable
private fun PlayerActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    badge: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
            softWrap = true,
            overflow = TextOverflow.Ellipsis,
        )
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
