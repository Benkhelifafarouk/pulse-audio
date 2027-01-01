package com.pulseaudio.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pulseaudio.app.R
import com.pulseaudio.app.domain.model.VisualTheme
import com.pulseaudio.app.ui.theme.themeColorScheme

@Composable
fun visualThemeTitle(theme: VisualTheme): String = stringResource(when (theme) {
    VisualTheme.DARK_EMERALD -> R.string.theme_emerald
    VisualTheme.MIDNIGHT_NEON -> R.string.theme_midnight
    VisualTheme.WARM_AMBER -> R.string.theme_amber
    VisualTheme.SLATE_MINIMAL -> R.string.theme_slate
})

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    current: VisualTheme,
    onSelect: (VisualTheme) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.theme_picker_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.theme_picker_note), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            VisualTheme.entries.forEach { theme ->
                val palette = themeColorScheme(theme)
                val isSelected = current == theme
                Surface(
                    onClick = { onSelect(theme) },
                    modifier = Modifier.fillMaxWidth().semantics { selected = isSelected },
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp,
                        if (isSelected) palette.primary else palette.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.background(Brush.horizontalGradient(
                            listOf(palette.surface, palette.surfaceContainerHigh))).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Original miniature player swatch; no reference images are embedded.
                        Box(
                            modifier = Modifier.size(52.dp).background(
                                Brush.linearGradient(listOf(palette.primaryContainer, palette.secondaryContainer)),
                                RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.primary)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(visualThemeTitle(theme), style = MaterialTheme.typography.titleSmall,
                                color = palette.onSurface)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(palette.primary, palette.secondary, palette.onSurfaceVariant).forEach { color ->
                                    Box(Modifier.size(12.dp).background(color, CircleShape))
                                }
                            }
                        }
                        if (isSelected) Icon(Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.theme_selected), tint = palette.primary)
                    }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.action_close))
            }
        }
    }
}
