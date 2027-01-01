package com.pulseaudio.app.ui.components

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulseaudio.app.PulseApplication
import com.pulseaudio.app.R
import com.pulseaudio.app.audio.volume.DeviceVolumeState
import com.pulseaudio.app.core.util.TextUtils
import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyState
import com.pulseaudio.app.ui.theme.PulseSurface
import com.pulseaudio.app.ui.theme.PulseSurfaceHigh
import com.pulseaudio.app.ui.theme.PulseWarning
import kotlin.math.roundToInt

/**
 * In-player "Device audio" bar. Shows the real Android `STREAM_MUSIC` volume (kept in sync with
 * hardware buttons), quick mute / - / + controls, the DynamicsProcessing safety toggle, the
 * Day / Night / Stealth / Headphone Comfort presets and their estimated software trim.
 */
@Composable
fun DeviceAudioBar(
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val container = (LocalContext.current.applicationContext as PulseApplication).container
    val volumeController = container.deviceVolumeController
    val safetyController = container.audioSafetyController
    val volume by volumeController.state.collectAsStateWithLifecycle()
    val safety by safetyController.state.collectAsStateWithLifecycle()

    DeviceAudioBarContent(
        volume = volume,
        safety = safety,
        accent = accent,
        onSetVolume = volumeController::setVolumeIndex,
        onStepUp = volumeController::stepUp,
        onStepDown = volumeController::stepDown,
        onToggleMute = volumeController::toggleMute,
        onToggleSafety = safetyController::setEnabled,
        onSelectProfile = safetyController::setProfile,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceAudioBarContent(
    volume: DeviceVolumeState,
    safety: AudioSafetyState,
    accent: Color,
    onSetVolume: (Int) -> Unit,
    onStepUp: () -> Unit,
    onStepDown: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSafety: (Boolean) -> Unit,
    onSelectProfile: (AudioProfile) -> Unit,
    modifier: Modifier = Modifier,
    onQuickToggleSafety: () -> Unit = {
        val nightActive = safety.enabled && safety.profile == AudioProfile.NIGHT
        onSelectProfile(if (nightActive) AudioProfile.DAY else AudioProfile.NIGHT)
        onToggleSafety(true)
    },
) {
    val profile = safety.profile
    val statusColor = audioSafetyStatusColor(safety)
    val toggleDescription = safetyToggleDescription(safety.enabled)
    var dragValue by remember { mutableStateOf<Float?>(null) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = PulseSurfaceHigh,
    ) {
        Column(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
        ) {
            // Header: title, live device volume, backend badge and toggle. The badge and its
            // toggle are always enabled: the fallback chain keeps every profile functional even
            // when DynamicsProcessing is unavailable.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (volume.isSilent) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.device_audio_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = volumeSummary(volume),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = safety.enabled,
                    onCheckedChange = onToggleSafety,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.semantics { contentDescription = toggleDescription },
                )
            }
            Spacer(Modifier.height(4.dp))
            // Backend badge on its own line so long labels ("DynamicsProcessing active",
            // "Fallback DSP running", "Fallback DSP läuft") wrap instead of being clipped.
            Surface(
                shape = RoundedCornerShape(50),
                color = statusColor.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = audioSafetyStatusText(safety),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor,
                    maxLines = 2,
                    softWrap = true,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            // Device volume: mute, -, slider, +.
            val minValue = volume.min.toFloat()
            val maxValue = volume.max.coerceAtLeast(volume.min + 1).toFloat()
            val sliderValue = (dragValue ?: volume.current.toFloat()).coerceIn(minValue, maxValue)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleMute,
                    enabled = volume.available,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = if (volume.isSilent) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = stringResource(
                            if (volume.isSilent) R.string.action_unmute else R.string.action_mute,
                        ),
                        tint = if (volume.isSilent) accent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = onStepDown,
                    enabled = volume.canStepDown,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = stringResource(R.string.action_volume_down),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Slider(
                    value = sliderValue,
                    onValueChange = { dragValue = it },
                    onValueChangeFinished = {
                        dragValue?.let { onSetVolume(it.roundToInt()) }
                        dragValue = null
                    },
                    enabled = volume.available && volume.range > 0,
                    valueRange = minValue..maxValue,
                    steps = (volume.range - 1).coerceAtLeast(0),
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onStepUp,
                    enabled = volume.canStepUp,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_volume_up),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Responsive two-column presets: long English/German/Arabic labels can grow vertically.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                maxItemsInEachRow = 2,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AudioProfile.entries.forEach { entry ->
                    FilterChip(
                        selected = profile == entry,
                        onClick = { onSelectProfile(entry) },
                        modifier = Modifier.weight(1f),
                        label = {
                            Text(
                                text = audioProfileTitle(entry),
                                style = MaterialTheme.typography.labelMedium,
                                softWrap = true,
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.White.copy(alpha = 0.06f),
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        border = null,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            QuickNightToggle(
                safety = safety,
                accent = accent,
                onToggle = onQuickToggleSafety,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.device_audio_trim_summary,
                    TextUtils.formatDb(profile.softwareCeilingDb),
                    TextUtils.formatDb(profile.bassTrimDb),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.device_audio_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
            )
        }
    }
}

/** Quick-adjust sheet opened from the mini-player's volume button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceAudioSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PulseSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.22f)) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.device_audio_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 10.dp),
            )
            DeviceAudioBar(
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun volumeSummary(volume: DeviceVolumeState): String = when {
    !volume.available -> stringResource(R.string.device_audio_unavailable)
    volume.isSilent -> stringResource(R.string.device_audio_muted, volume.current, volume.max)
    else -> stringResource(R.string.device_audio_volume_summary, volume.current, volume.max, volume.percent)
}

/**
 * Compact "Night safety" badge used in the device-audio bar and the sound sheet. Tapping it
 * toggles the Night safety preset (Night profile with safety enabled) against Day, without
 * touching the device volume.
 */
@Composable
fun QuickNightToggle(
    safety: AudioSafetyState,
    accent: Color,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = safety.enabled && safety.profile != AudioProfile.DAY
    val label = if (!active) {
        stringResource(R.string.audio_quick_toggle_off)
    } else if (safety.profile == AudioProfile.NIGHT) {
        stringResource(R.string.audio_quick_toggle_on)
    } else {
        audioProfileTitle(safety.profile)
    }
    val description = stringResource(if (active) R.string.audio_quick_toggle_desc_on else R.string.audio_quick_toggle_desc_off)
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(50),
        color = if (active) accent.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.06f),
        modifier = modifier.semantics { contentDescription = description },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = null,
                tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun safetyToggleDescription(enabled: Boolean): String = stringResource(
    if (enabled) R.string.audio_safety_toggle_off else R.string.audio_safety_toggle_on,
)
