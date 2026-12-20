package com.pulseaudio.app.data.sync

import com.pulseaudio.app.domain.repository.CloudSyncRepository
import com.pulseaudio.app.domain.repository.CloudSyncResult
import com.pulseaudio.app.domain.repository.CloudSyncState
import com.pulseaudio.app.domain.repository.CloudSyncStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Phase 1 implementation: cloud sync is deliberately absent. It has no dependencies, performs
 * no I/O, and can never start an authorization flow or contact a server.
 */
class NoOpCloudSyncRepository : CloudSyncRepository {
    private val _state = MutableStateFlow(CloudSyncState(status = CloudSyncStatus.DISABLED))
    override val state: StateFlow<CloudSyncState> = _state.asStateFlow()

    override suspend fun isAvailable(): Boolean = false

    override suspend fun connect(): CloudSyncResult = CloudSyncResult.Disabled

    override suspend fun disconnect() = Unit

    override suspend fun syncNow(): CloudSyncResult = CloudSyncResult.Disabled
}
