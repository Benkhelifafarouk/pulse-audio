package com.pulseaudio.app.ui.screens.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulseaudio.app.R
import com.pulseaudio.app.domain.repository.ImportFailureReason
import com.pulseaudio.app.ui.theme.PulseSurfaceHigh

/**
 * Duplicate prompt + import summary. Rendered once at the app root so Home and Library share
 * identical behavior.
 */
@Composable
fun ImportDialogs(
    state: ImportUiState,
    onSkipDuplicates: () -> Unit,
    onKeepDuplicates: () -> Unit,
    onDismissReport: () -> Unit,
) {
    val pending = state.pendingDuplicates
    if (pending.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onSkipDuplicates,
            containerColor = PulseSurfaceHigh,
            title = {
                Text(
                    text = stringResource(R.string.import_duplicates_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column {
                    Text(
                        text = pluralStringResource(
                            R.plurals.import_duplicates_message,
                            pending.size,
                            pending.size,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    pending.take(4).forEach { candidate ->
                        Text(
                            text = "• ${candidate.title} — ${candidate.artist}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (pending.size > 4) {
                        Text(
                            text = "+${pending.size - 4}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onKeepDuplicates) {
                    Text(stringResource(R.string.import_keep_duplicates))
                }
            },
            dismissButton = {
                TextButton(onClick = onSkipDuplicates) {
                    Text(stringResource(R.string.import_skip_duplicates))
                }
            },
        )
    }

    val report = state.report
    if (report != null) {
        AlertDialog(
            onDismissRequest = onDismissReport,
            containerColor = PulseSurfaceHigh,
            title = {
                Text(
                    text = stringResource(R.string.import_result_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column {
                    if (!report.hasAnything) {
                        Text(
                            text = stringResource(R.string.import_no_audio_files),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = stringResource(
                                R.string.import_summary,
                                report.imported.size,
                                report.skippedDuplicates,
                                report.failed.size,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (report.failed.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            report.failed.take(4).forEach { failure ->
                                val reason = stringResource(
                                    if (failure.reason == ImportFailureReason.UNREADABLE) {
                                        R.string.import_failure_unreadable
                                    } else {
                                        R.string.import_failure_copy
                                    },
                                )
                                Text(
                                    text = stringResource(
                                        R.string.import_failed_line,
                                        failure.displayName.ifBlank { reason },
                                        reason,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            if (report.failed.size > 4) {
                                Text(
                                    text = "+${report.failed.size - 4}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissReport) {
                    Text(stringResource(R.string.action_done))
                }
            },
        )
    }
}
