package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MarsSyncApplication
import com.example.data.SyncOperationResult
import com.example.data.local.AppSettingsState
import com.example.data.local.DashboardSummaryEntity
import com.example.data.local.RegionBreakdownEntity
import com.example.data.local.SegmentBreakdownEntity
import com.example.data.local.ServerNotificationEntity
import com.example.data.local.StoreEntity
import com.example.data.local.SyncQueueEntity
import com.example.data.local.ThemeMode
import com.example.data.remote.BridgeStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MarsUiState(
    val stores: List<StoreEntity> = emptyList(),
    val regions: List<RegionBreakdownEntity> = emptyList(),
    val segments: List<SegmentBreakdownEntity> = emptyList(),
    val summary: DashboardSummaryEntity = DashboardSummaryEntity(),
    val syncQueue: List<SyncQueueEntity> = emptyList(),
    val pendingQueueCount: Int = 0,
    val notifications: List<ServerNotificationEntity> = emptyList(),
    val unreadNotificationsCount: Int = 0,
    val settings: AppSettingsState = AppSettingsState(),
    val isDeviceOnline: Boolean = true,
    val bridgeStatus: BridgeStatus = BridgeStatus.Idle,
    val isSyncing: Boolean = false,
    val isAuthenticating: Boolean = false,
    val selectedWilayahFilter: String = "",
    val searchQuery: String = "",
    val bannerMessage: String? = null,
    val authErrorMessage: String? = null
) {
    val effectivelyOnline: Boolean
        get() = isDeviceOnline && !settings.simulatedOfflineMode

    val isAuthenticated: Boolean
        get() = settings.sessionToken.isNotBlank()
}

class MarsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MarsSyncApplication
    private val repo = app.repository
    private val prefs = app.preferences

    private val _isSyncing = MutableStateFlow(false)
    private val _isAuthenticating = MutableStateFlow(false)
    private val _selectedWilayah = MutableStateFlow("")
    private val _searchQuery = MutableStateFlow("")
    private val _bannerMessage = MutableStateFlow<String?>(null)
    private val _authErrorMessage = MutableStateFlow<String?>(null)

    private val baseFlow = combine(
        repo.storesFlow,
        repo.regionsFlow,
        repo.segmentsFlow,
        repo.summaryFlow,
        repo.syncQueueFlow
    ) { stores, regions, segments, summary, queue ->
        BaseData(stores, regions, segments, summary ?: DashboardSummaryEntity(), queue)
    }

    private val metaFlow = combine(
        repo.pendingQueueCountFlow,
        repo.notificationsFlow,
        repo.unreadNotificationsFlow,
        prefs.settingsFlow,
        app.networkMonitor.isOnline
    ) { pendingCount, notifications, unreadCount, settings, online ->
        MetaData(pendingCount, notifications, unreadCount, settings, online)
    }

    private val uiControlsFlow = combine(
        repo.bridgeStatusFlow,
        _isSyncing,
        _isAuthenticating,
        _selectedWilayah,
        _searchQuery
    ) { bridge, syncing, authLoading, wil, query ->
        UiControls(bridge, syncing, authLoading, wil, query)
    }

    val uiState: StateFlow<MarsUiState> = combine(
        baseFlow,
        metaFlow,
        uiControlsFlow,
        _bannerMessage,
        _authErrorMessage
    ) { base, meta, controls, banner, authErr ->
        MarsUiState(
            stores = base.stores,
            regions = base.regions,
            segments = base.segments,
            summary = base.summary,
            syncQueue = base.syncQueue,
            pendingQueueCount = meta.pendingCount,
            notifications = meta.notifications,
            unreadNotificationsCount = meta.unreadCount,
            settings = meta.settings,
            isDeviceOnline = meta.isOnline,
            bridgeStatus = controls.bridgeStatus,
            isSyncing = controls.isSyncing,
            isAuthenticating = controls.isAuthenticating,
            selectedWilayahFilter = controls.wilayahFilter,
            searchQuery = controls.searchQuery,
            bannerMessage = banner,
            authErrorMessage = authErr
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MarsUiState()
    )

    init {
        observeConnectivityForAutoFlush()
        startForegroundRealTimePolling()
        viewModelScope.launch {
            refreshFromServer(force = false)
        }
    }

    private fun observeConnectivityForAutoFlush() {
        viewModelScope.launch {
            combine(app.networkMonitor.isOnline, prefs.settingsFlow) { online, s ->
                online && !s.simulatedOfflineMode
            }
                .distinctUntilChanged()
                .collect { canSync ->
                    if (canSync) {
                        val flushed = repo.flushSyncQueue()
                        if (flushed > 0) {
                            _bannerMessage.value = "Koneksi kembali! $flushed perubahan offline otomatis terkirim."
                        }
                    }
                }
        }
    }

    private fun startForegroundRealTimePolling() {
        viewModelScope.launch {
            while (isActive) {
                val intervalSec = prefs.getSnapshot().autoSyncIntervalSec.coerceIn(15, 300)
                delay(intervalSec * 1000L)
                if (!_isSyncing.value) {
                    val res = repo.checkServerIncrementalUpdate(fromBackground = false)
                    if (res.hasServerChange) {
                        _bannerMessage.value = res.changeSummary
                    }
                }
            }
        }
    }

    fun refreshFromServer(force: Boolean = true) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            when (val res = repo.fullSyncFromServer(force)) {
                is SyncOperationResult.Success -> _bannerMessage.value = res.message
                is SyncOperationResult.QueuedOffline -> _bannerMessage.value = res.message
                is SyncOperationResult.AuthRequired -> _bannerMessage.value = res.message
                is SyncOperationResult.Error -> _bannerMessage.value = res.message
            }
            _isSyncing.value = false
        }
    }

    fun login(username: String, password: String, onSuccess: () -> Unit = {}) {
        if (username.isBlank() || password.isBlank()) {
            _authErrorMessage.value = "Masukkan username dan password MARS Area 6."
            return
        }
        viewModelScope.launch {
            _isAuthenticating.value = true
            _authErrorMessage.value = null
            val res = repo.loginToServer(username, password)
            _isAuthenticating.value = false
            if (res.ok) {
                _bannerMessage.value = "Berhasil terhubung sebagai $username"
                onSuccess()
            } else {
                _authErrorMessage.value = res.message
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repo.logoutFromServer()
            _bannerMessage.value = "Sesi server ditutup."
        }
    }

    fun selectPeriod(period: String) {
        viewModelScope.launch {
            repo.recalculateForPeriod(period)
        }
    }

    fun setWilayahFilter(wilayah: String) {
        _selectedWilayah.value = if (_selectedWilayah.value == wilayah) "" else wilayah
    }

    fun clearWilayahFilter() {
        _selectedWilayah.value = ""
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun saveStoreRecord(
        existingId: String?,
        name: String,
        wilayah: String,
        storeType: String,
        salesActual: Double,
        salesTarget: Double,
        priorityLevel: Int,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repo.saveStoreRecordOfflineFirst(
                existingId = existingId,
                name = name,
                wilayah = wilayah,
                storeType = storeType,
                salesActual = salesActual,
                salesTarget = salesTarget,
                priorityLevel = priorityLevel,
                notes = notes
            )
            _bannerMessage.value = when (res) {
                is SyncOperationResult.Success -> res.message
                is SyncOperationResult.QueuedOffline -> res.message
                is SyncOperationResult.AuthRequired -> res.message
                is SyncOperationResult.Error -> res.message
            }
        }
    }

    fun deleteStoreRecord(storeId: String) {
        viewModelScope.launch {
            val res = repo.deleteStoreOfflineFirst(storeId)
            _bannerMessage.value = when (res) {
                is SyncOperationResult.Success -> res.message
                is SyncOperationResult.QueuedOffline -> res.message
                is SyncOperationResult.AuthRequired -> res.message
                is SyncOperationResult.Error -> res.message
            }
        }
    }

    fun flushQueueNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            val count = repo.flushSyncQueue()
            _isSyncing.value = false
            _bannerMessage.value = if (count > 0) {
                "$count item antrean berhasil dikirim ke server."
            } else {
                "Tidak ada antrean yang terkirim (cek koneksi atau sesi login)."
            }
        }
    }

    fun clearCompletedQueue() {
        viewModelScope.launch { repo.clearCompletedQueue() }
    }

    fun deleteQueueItem(queueId: Long) {
        viewModelScope.launch { repo.deleteQueueItem(queueId) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repo.markAllNotificationsRead() }
    }

    fun clearNotifications() {
        viewModelScope.launch { repo.clearNotifications() }
    }

    fun triggerTestPushNotification() {
        viewModelScope.launch {
            repo.triggerInstantTestPushNotification()
            _bannerMessage.value = "Notifikasi push server dikirim!"
        }
    }

    fun updateAppsScriptUrl(url: String) {
        viewModelScope.launch {
            prefs.setAppsScriptUrl(url)
            _bannerMessage.value = "URL Google Apps Script diperbarui."
        }
    }

    fun setSimulatedOffline(offline: Boolean) {
        viewModelScope.launch {
            prefs.setSimulatedOffline(offline)
            _bannerMessage.value = if (offline) {
                "Simulasi Mode Offline diaktifkan — perubahan disimpan ke Room & antrean."
            } else {
                "Simulasi Mode Offline dimatikan — menyinkronkan antrean…"
            }
        }
    }

    fun setPushNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setPushEnabled(enabled) }
    }

    fun setAutoSyncInterval(seconds: Int) {
        viewModelScope.launch { prefs.setAutoSyncInterval(seconds) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun clearAuthError() {
        _authErrorMessage.value = null
    }

    private data class BaseData(
        val stores: List<StoreEntity>,
        val regions: List<RegionBreakdownEntity>,
        val segments: List<SegmentBreakdownEntity>,
        val summary: DashboardSummaryEntity,
        val syncQueue: List<SyncQueueEntity>
    )

    private data class MetaData(
        val pendingCount: Int,
        val notifications: List<ServerNotificationEntity>,
        val unreadCount: Int,
        val settings: AppSettingsState,
        val isOnline: Boolean
    )

    private data class UiControls(
        val bridgeStatus: BridgeStatus,
        val isSyncing: Boolean,
        val isAuthenticating: Boolean,
        val wilayahFilter: String,
        val searchQuery: String
    )
}
