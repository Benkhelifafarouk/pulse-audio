package com.pulseaudio.app.domain.repository

import kotlinx.coroutines.flow.StateFlow

enum class CloudSyncStatus {
    DISABLED,
    IDLE,
    SYNCING,
    AUTH_REQUIRED,
    ERROR,
}

data class CloudSyncState(
    val status: CloudSyncStatus = CloudSyncStatus.DISABLED,
    val lastSyncedAt: Long? = null,
    val detail: String? = null,
)

sealed interface CloudSyncResult {
    data object Disabled : CloudSyncResult
    data object Unavailable : CloudSyncResult
    data object AuthRequired : CloudSyncResult
    data class Success(
        val uploaded: Int,
        val downloaded: Int,
        val syncedAt: Long,
    ) : CloudSyncResult

    data class Failure(val reason: String) : CloudSyncResult
}

/**
 * Stable seam for future cloud sync phases (v0.2.0+).
 *
 * Phase 1 ships only [com.pulseaudio.app.data.sync.NoOpCloudSyncRepository], which never
 * touches the network and reports [CloudSyncStatus.DISABLED]. Future Google Drive work can
 * replace the binding in AppContainer without changing UI or domain code.
 */
interface CloudSyncRepository {
    val state: StateFlow<CloudSyncState>

    suspend fun isAvailable(): Boolean

    /** Starts an opt-in authorization flow in a future phase. No-op in Phase 1. */
    suspend fun connect(): CloudSyncResult

    suspend fun disconnect()

    suspend fun syncNow(): CloudSyncResult
}
