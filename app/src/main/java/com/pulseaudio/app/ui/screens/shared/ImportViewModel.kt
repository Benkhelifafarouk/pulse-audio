package com.pulseaudio.app.ui.screens.shared

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulseaudio.app.domain.repository.DuplicateCandidate
import com.pulseaudio.app.domain.repository.DuplicatePolicy
import com.pulseaudio.app.domain.repository.ImportFailure
import com.pulseaudio.app.domain.repository.ImportFailureReason
import com.pulseaudio.app.domain.repository.ImportReport
import com.pulseaudio.app.domain.repository.ImportSource
import com.pulseaudio.app.domain.repository.MusicRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportUiState(
    val isImporting: Boolean = false,
    val pendingDuplicates: List<DuplicateCandidate> = emptyList(),
    val report: ImportReport? = null,
)

/**
 * Activity-scoped coordinator for SAF imports. Shared by Home and Library so the duplicate
 * skip/keep dialog and the summary dialog are shown once, no matter where import started.
 */
class ImportViewModel(
    private val musicRepository: MusicRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ImportUiState())
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    private var baseReport: ImportReport? = null

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty() || _state.value.isImporting) return
        startImport {
            musicRepository.importSources(
                sources = uris.map { ImportSource(uri = it.toString()) },
                duplicatePolicy = DuplicatePolicy.ASK,
            )
        }
    }

    fun importFolder(treeUri: Uri) {
        if (_state.value.isImporting) return
        startImport {
            musicRepository.importTree(
                treeUri = treeUri.toString(),
                duplicatePolicy = DuplicatePolicy.ASK,
            )
        }
    }

    private fun startImport(block: suspend () -> ImportReport) {
        viewModelScope.launch {
            baseReport = null
            _state.update { it.copy(isImporting = true, pendingDuplicates = emptyList(), report = null) }
            val report = runCatching { block() }.getOrElse { error ->
                ImportReport(
                    failed = listOf(
                        ImportFailure(
                            sourceUri = "",
                            displayName = error.message.orEmpty(),
                            reason = ImportFailureReason.UNREADABLE,
                        ),
                    ),
                )
            }
            if (report.duplicates.isNotEmpty()) {
                baseReport = report.copy(duplicates = emptyList())
                _state.update { it.copy(isImporting = false, pendingDuplicates = report.duplicates) }
            } else {
                _state.update { it.copy(isImporting = false, report = report) }
            }
        }
    }

    /** User chose "Skip duplicates" in the ASK dialog. */
    fun skipDuplicates() {
        val pending = _state.value.pendingDuplicates
        if (pending.isEmpty()) return
        val base = baseReport ?: ImportReport()
        baseReport = null
        _state.update {
            it.copy(
                pendingDuplicates = emptyList(),
                report = base.copy(skippedDuplicates = base.skippedDuplicates + pending.size),
            )
        }
    }

    /** User chose "Keep copies" in the ASK dialog. Re-imports the pending sources with KEEP. */
    fun keepDuplicates() {
        val pending = _state.value.pendingDuplicates
        if (pending.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(isImporting = true, pendingDuplicates = emptyList()) }
            val second = runCatching {
                musicRepository.importSources(
                    sources = pending.map {
                        ImportSource(uri = it.sourceUri, folderPath = it.folderPath)
                    },
                    duplicatePolicy = DuplicatePolicy.KEEP,
                )
            }.getOrElse {
                ImportReport(
                    failed = pending.map {
                        ImportFailure(it.sourceUri, it.title, ImportFailureReason.UNREADABLE)
                    },
                )
            }
            val base = baseReport ?: ImportReport()
            baseReport = null
            _state.update {
                it.copy(
                    isImporting = false,
                    report = base.copy(
                        imported = base.imported + second.imported,
                        skippedDuplicates = base.skippedDuplicates + second.skippedDuplicates,
                        failed = base.failed + second.failed,
                        unsupportedIgnored = base.unsupportedIgnored + second.unsupportedIgnored,
                    ),
                )
            }
        }
    }

    fun dismissReport() {
        baseReport = null
        _state.update { it.copy(report = null) }
    }
}
