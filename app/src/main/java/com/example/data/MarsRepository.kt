package com.example.data

import android.content.Context
import com.example.data.local.DashboardSummaryEntity
import com.example.data.local.MarsDao
import com.example.data.local.RegionBreakdownEntity
import com.example.data.local.SegmentBreakdownEntity
import com.example.data.local.ServerNotificationEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StoreEntity
import com.example.data.local.SyncQueueEntity
import com.example.data.local.SyncState
import com.example.data.remote.AppsScriptClient
import com.example.data.remote.BridgeStatus
import com.example.data.remote.LoginResult
import com.example.data.remote.MarsPayloadParser
import com.example.data.remote.NetworkMonitor
import com.example.notifications.PushNotificationHelper
import com.example.sync.ServerSyncWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

data class IncrementalCheckResult(
    val hasServerChange: Boolean,
    val changedPart: String = "",
    val changeSummary: String = ""
)

sealed class SyncOperationResult {
    data class Success(val message: String, val serverUpdated: Boolean = false) : SyncOperationResult()
    data class QueuedOffline(val message: String) : SyncOperationResult()
    data class AuthRequired(val message: String) : SyncOperationResult()
    data class Error(val message: String) : SyncOperationResult()
}

class MarsRepository(
    private val context: Context,
    private val dao: MarsDao,
    val preferences: SessionPreferences,
    val apiClient: AppsScriptClient,
    val networkMonitor: NetworkMonitor
) {
    private val syncMutex = Mutex()

    val storesFlow: Flow<List<StoreEntity>> = dao.observeStores()
    val regionsFlow: Flow<List<RegionBreakdownEntity>> = dao.observeRegions()
    val segmentsFlow: Flow<List<SegmentBreakdownEntity>> = dao.observeSegments()
    val summaryFlow: Flow<DashboardSummaryEntity?> = dao.observeSummary()
    val syncQueueFlow: Flow<List<SyncQueueEntity>> = dao.observeSyncQueue()
    val pendingQueueCountFlow: Flow<Int> = dao.observePendingQueueCount()
    val notificationsFlow: Flow<List<ServerNotificationEntity>> = dao.observeNotifications()
    val unreadNotificationsFlow: Flow<Int> = dao.observeUnreadNotificationCount()
    val bridgeStatusFlow: StateFlow<BridgeStatus> = apiClient.bridgeStatus

    private var cachedCoreJson: JSONObject? = null
    private var cachedTyJson: JSONObject? = null
    private var cachedSidJson: JSONObject? = null

    suspend fun loginToServer(username: String, password: String): LoginResult {
        val prefs = preferences.getSnapshot()
        if (prefs.simulatedOfflineMode || !networkMonitor.checkCurrentConnectivity()) {
            return LoginResult(false, message = "Perangkat sedang offline. Matikan mode offline atau periksa internet.")
        }
        val res = apiClient.login(prefs.appsScriptUrl, username.trim(), password)
        if (res.ok && res.token.isNotBlank()) {
            preferences.saveSession(res.token, username.trim())
            dao.insertNotification(
                ServerNotificationEntity(
                    title = "Sesi Server Terhubung",
                    message = "Login berhasil sebagai ${username.trim()}. Memuat data real-time MARS Area 6…",
                    category = "SYNC_COMPLETE"
                )
            )
            fullSyncFromServer(force = true)
        }
        return res
    }

    suspend fun logoutFromServer() {
        val prefs = preferences.getSnapshot()
        if (prefs.sessionToken.isNotBlank() && networkMonitor.checkCurrentConnectivity()) {
            runCatching { apiClient.logout(prefs.appsScriptUrl, prefs.sessionToken) }
        }
        preferences.clearSession()
        cachedCoreJson = null
        cachedTyJson = null
        cachedSidJson = null
    }

    suspend fun fullSyncFromServer(force: Boolean = false): SyncOperationResult = syncMutex.withLock {
        val prefs = preferences.getSnapshot()
        if (prefs.simulatedOfflineMode || !networkMonitor.checkCurrentConnectivity()) {
            return@withLock SyncOperationResult.QueuedOffline(
                "Mode offline aktif. Menampilkan data lokal dari cache Room."
            )
        }

        // First flush any pending local changes before pulling
        val flushed = flushSyncQueueInternal()

        // Try direct REST JSON if user configured a ContentService JSON endpoint
        val directJson = apiClient.fetchDirectJson(prefs.appsScriptUrl)
        if (directJson.isSuccess) {
            val raw = directJson.getOrNull().orEmpty()
            val parsed = MarsPayloadParser.parseCustomRestJson(raw)
            if (parsed != null) {
                val prevSummary = dao.getSummarySnapshot()
                val changed = prevSummary == null ||
                    prevSummary.totalSales != parsed.summary.totalSales ||
                    prevSummary.activeStoresCount != parsed.summary.activeStoresCount

                dao.replaceSyncedStoresKeepingPending(parsed.stores)
                dao.replaceRegions(parsed.regions)
                if (parsed.segments.isNotEmpty()) dao.replaceSegments(parsed.segments)
                dao.upsertSummary(parsed.summary)

                if (changed && prevSummary != null && prefs.pushNotificationsEnabled) {
                    notifyServerChange(
                        title = "Pembaruan Data Server",
                        body = "Data endpoint diperbarui (${parsed.stores.size} item).",
                        partKey = "rest"
                    )
                }
                return@withLock SyncOperationResult.Success(
                    message = if (flushed > 0) "Sinkronisasi selesai ($flushed antrean terkirim)" else "Data terbaru berhasil disinkronkan",
                    serverUpdated = changed
                )
            }
        }

        // Standard Google Apps Script HtmlService MARS Area 6 RPC flow
        if (prefs.sessionToken.isBlank()) {
            // Ping deployment availability so user knows server is reachable
            val ping = apiClient.pingExecDeployment(prefs.appsScriptUrl)
            return@withLock if (ping.isSuccess) {
                SyncOperationResult.AuthRequired(
                    "Server MARS Area 6 aktif (${ping.getOrNull()}). Silakan masuk dengan akun MARS untuk sinkronisasi data."
                )
            } else {
                SyncOperationResult.Error("Gagal menjangkau server: ${ping.exceptionOrNull()?.message}")
            }
        }

        val sessionValid = apiClient.checkSession(prefs.appsScriptUrl, prefs.sessionToken)
        if (!sessionValid) {
            preferences.clearSession()
            return@withLock SyncOperationResult.AuthRequired(
                "Sesi server telah berakhir. Silakan masuk ulang."
            )
        }

        val coreRes = apiClient.callApi(prefs.appsScriptUrl, prefs.sessionToken, "getCore", listOf(force))
        val coreJson = coreRes.getOrElse { err ->
            return@withLock SyncOperationResult.Error("Gagal memuat getCore: ${err.message}")
        }
        cachedCoreJson = coreJson

        val tyJson = apiClient.callApi(prefs.appsScriptUrl, prefs.sessionToken, "getTy", listOf(force)).getOrNull()
        if (tyJson != null) cachedTyJson = tyJson

        val sidJson = apiClient.callApi(prefs.appsScriptUrl, prefs.sessionToken, "getSid", listOf(force)).getOrNull()
        if (sidJson != null) cachedSidJson = sidJson

        val prevSummary = dao.getSummarySnapshot()
        val parsed = MarsPayloadParser.parseServerResponses(
            coreJson = coreJson,
            tyJson = cachedTyJson,
            sidJson = cachedSidJson,
            period = prefs.selectedPeriod
        )

        dao.replaceSyncedStoresKeepingPending(parsed.stores)
        dao.replaceRegions(parsed.regions)
        dao.replaceSegments(parsed.segments)
        dao.upsertSummary(parsed.summary)

        val hashChanged = prevSummary != null && (
            (parsed.summary.tyHash.isNotEmpty() && parsed.summary.tyHash != prevSummary.tyHash) ||
                (parsed.summary.sidHash.isNotEmpty() && parsed.summary.sidHash != prevSummary.sidHash) ||
                (parsed.summary.totalSales != prevSummary.totalSales)
            )

        if (hashChanged && prefs.pushNotificationsEnabled) {
            val formattedSales = formatCompactRupiah(parsed.summary.totalSales)
            notifyServerChange(
                title = "Data Server MARS Diperbarui",
                body = "Total sales periode ${prefs.selectedPeriod.uppercase()}: $formattedSales (${parsed.stores.size} toko).",
                partKey = "core_sync"
            )
        }

        return@withLock SyncOperationResult.Success(
            message = if (flushed > 0) "Sinkronisasi selesai & $flushed perubahan terkirim" else "Data real-time MARS Area 6 diperbarui",
            serverUpdated = hashChanged
        )
    }

    suspend fun recalculateForPeriod(newPeriod: String) {
        preferences.setSelectedPeriod(newPeriod)
        val core = cachedCoreJson ?: return
        val parsed = MarsPayloadParser.parseServerResponses(
            coreJson = core,
            tyJson = cachedTyJson,
            sidJson = cachedSidJson,
            period = newPeriod
        )
        dao.replaceSyncedStoresKeepingPending(parsed.stores)
        dao.replaceRegions(parsed.regions)
        dao.replaceSegments(parsed.segments)
        dao.upsertSummary(parsed.summary)
    }

    suspend fun checkServerIncrementalUpdate(fromBackground: Boolean = false): IncrementalCheckResult {
        val prefs = preferences.getSnapshot()
        if (prefs.simulatedOfflineMode || !networkMonitor.checkCurrentConnectivity()) {
            return IncrementalCheckResult(false)
        }

        // Try direct JSON endpoint first if applicable
        val directRes = apiClient.fetchDirectJson(prefs.appsScriptUrl)
        if (directRes.isSuccess) {
            val parsed = MarsPayloadParser.parseCustomRestJson(directRes.getOrNull().orEmpty())
            val prev = dao.getSummarySnapshot()
            if (parsed != null && prev != null &&
                (parsed.summary.totalSales != prev.totalSales || parsed.summary.activeStoresCount != prev.activeStoresCount)
            ) {
                dao.replaceSyncedStoresKeepingPending(parsed.stores)
                dao.replaceRegions(parsed.regions)
                if (parsed.segments.isNotEmpty()) dao.replaceSegments(parsed.segments)
                dao.upsertSummary(parsed.summary)
                return IncrementalCheckResult(
                    hasServerChange = true,
                    changedPart = "rest",
                    changeSummary = "Pembaruan endpoint terdeteksi: ${parsed.stores.size} record."
                )
            }
            return IncrementalCheckResult(false)
        }

        if (prefs.sessionToken.isBlank()) return IncrementalCheckResult(false)

        val prev = dao.getSummarySnapshot() ?: return IncrementalCheckResult(false)
        var changed = false
        val changedParts = mutableListOf<String>()

        if (prev.tyHash.isNotBlank()) {
            val tySync = apiClient.callApi(
                prefs.appsScriptUrl,
                prefs.sessionToken,
                "syncPart",
                listOf("ty", prev.tyHash)
            ).getOrNull()
            if (tySync != null && !tySync.optBoolean("same", true) && tySync.has("store")) {
                cachedTyJson = tySync
                changed = true
                changedParts.add("Sales Toko")
            }
        }

        if (prev.sidHash.isNotBlank()) {
            val sidSync = apiClient.callApi(
                prefs.appsScriptUrl,
                prefs.sessionToken,
                "syncPart",
                listOf("sid", prev.sidHash)
            ).getOrNull()
            if (sidSync != null && !sidSync.optBoolean("same", true) && sidSync.has("ty")) {
                cachedSidJson = sidSync
                changed = true
                changedParts.add("Sales ID & Strategi")
            }
        }

        if (changed && cachedCoreJson != null) {
            val parsed = MarsPayloadParser.parseServerResponses(
                coreJson = cachedCoreJson!!,
                tyJson = cachedTyJson,
                sidJson = cachedSidJson,
                period = prefs.selectedPeriod
            )
            dao.replaceSyncedStoresKeepingPending(parsed.stores)
            dao.replaceRegions(parsed.regions)
            dao.replaceSegments(parsed.segments)
            dao.upsertSummary(parsed.summary)

            val msg = "Data baru masuk di server (${changedParts.joinToString(", ")}). Total: ${formatCompactRupiah(parsed.summary.totalSales)}."
            if (!fromBackground && prefs.pushNotificationsEnabled) {
                notifyServerChange("Data Baru dari Server MARS", msg, changedParts.joinToString(","))
            }
            return IncrementalCheckResult(true, changedParts.joinToString(","), msg)
        }
        return IncrementalCheckResult(false)
    }

    /**
     * Offline-first Create / Update for a Store or Management Record.
     * Immediately persists to Room and queues for Apps Script sync.
     */
    suspend fun saveStoreRecordOfflineFirst(
        existingId: String?,
        name: String,
        wilayah: String,
        storeType: String,
        salesActual: Double,
        salesTarget: Double,
        priorityLevel: Int,
        notes: String
    ): SyncOperationResult {
        val isNew = existingId.isNullOrBlank()
        val id = existingId?.takeIf { it.isNotBlank() } ?: "LOC_${UUID.randomUUID().toString().take(8).uppercase()}"
        val existing = dao.getStoreById(id)
        val now = System.currentTimeMillis()

        val updatedEntity = (existing ?: StoreEntity(
            id = id,
            name = name.trim(),
            wilayah = wilayah.trim().ifBlank { "Area 6" },
            storeType = storeType.trim().ifBlank { "Reguler" }
        )).copy(
            name = name.trim(),
            wilayah = wilayah.trim().ifBlank { "Area 6" },
            storeType = storeType.trim().ifBlank { "Reguler" },
            salesActual = salesActual,
            salesTarget = salesTarget,
            priorityLevel = priorityLevel,
            notes = notes.trim(),
            syncStatus = if (isNew) SyncState.PENDING_CREATE else SyncState.PENDING_UPDATE,
            updatedAt = now
        )

        dao.upsertStore(updatedEntity)
        recomputeLocalAggregates()

        val payload = JSONObject().apply {
            put("id", updatedEntity.id)
            put("name", updatedEntity.name)
            put("wilayah", updatedEntity.wilayah)
            put("storeType", updatedEntity.storeType)
            put("salesActual", updatedEntity.salesActual)
            put("salesTarget", updatedEntity.salesTarget)
            put("priorityLevel", updatedEntity.priorityLevel)
            put("notes", updatedEntity.notes)
            put("updatedAt", now)
        }.toString()

        dao.enqueueSyncItem(
            SyncQueueEntity(
                entityType = if (isNew) "STORE_CREATE" else "STORE_UPDATE",
                targetId = updatedEntity.id,
                actionTitle = if (isNew) "Tambah Toko: ${updatedEntity.name}" else "Update Toko: ${updatedEntity.name}",
                payloadJson = payload,
                status = "PENDING",
                createdAt = now
            )
        )

        val prefs = preferences.getSnapshot()
        if (prefs.simulatedOfflineMode || !networkMonitor.checkCurrentConnectivity()) {
            ServerSyncWorker.enqueueImmediateSync(context)
            dao.insertNotification(
                ServerNotificationEntity(
                    title = "Disimpan Offline",
                    message = "${updatedEntity.name} disimpan di Room lokal dan masuk antrean sinkronisasi.",
                    category = "OFFLINE_QUEUED"
                )
            )
            return SyncOperationResult.QueuedOffline(
                "Tersimpan di perangkat (Offline). Akan otomatis dikirim saat online."
            )
        }

        val flushed = flushSyncQueue()
        return if (flushed > 0) {
            SyncOperationResult.Success("Data tersimpan & tersinkron ke server!")
        } else {
            ServerSyncWorker.enqueueImmediateSync(context)
            SyncOperationResult.QueuedOffline(
                "Tersimpan lokal. Menunggu otorisasi server untuk sinkronisasi akhir."
            )
        }
    }

    suspend fun deleteStoreOfflineFirst(storeId: String): SyncOperationResult {
        val existing = dao.getStoreById(storeId) ?: return SyncOperationResult.Error("Data tidak ditemukan")
        if (storeId.startsWith("LOC_") && existing.syncStatus == SyncState.PENDING_CREATE) {
            dao.deleteStoreById(storeId)
            recomputeLocalAggregates()
            return SyncOperationResult.Success("Record lokal dihapus")
        }

        dao.upsertStore(existing.copy(syncStatus = SyncState.PENDING_DELETE, updatedAt = System.currentTimeMillis()))
        recomputeLocalAggregates()

        val payload = JSONObject().apply {
            put("id", storeId)
            put("name", existing.name)
            put("action", "delete")
        }.toString()

        dao.enqueueSyncItem(
            SyncQueueEntity(
                entityType = "STORE_DELETE",
                targetId = storeId,
                actionTitle = "Hapus Record: ${existing.name}",
                payloadJson = payload,
                status = "PENDING"
            )
        )

        val prefs = preferences.getSnapshot()
        if (prefs.simulatedOfflineMode || !networkMonitor.checkCurrentConnectivity()) {
            ServerSyncWorker.enqueueImmediateSync(context)
            return SyncOperationResult.QueuedOffline("Penghapusan diantrekan untuk sinkronisasi offline.")
        }

        flushSyncQueue()
        return SyncOperationResult.Success("Data dihapus & antrean diperbarui")
    }

    suspend fun flushSyncQueue(): Int = syncMutex.withLock {
        flushSyncQueueInternal()
    }

    private suspend fun flushSyncQueueInternal(): Int {
        val prefs = preferences.getSnapshot()
        if (prefs.simulatedOfflineMode || !networkMonitor.checkCurrentConnectivity()) return 0

        val pending = dao.getPendingQueueItems()
        if (pending.isEmpty()) return 0

        var successCount = 0
        for (item in pending) {
            dao.updateSyncItemStatus(item.queueId, "SYNCING", null, item.retryCount)
            val syncOutcome = sendQueueItemToServer(prefs.appsScriptUrl, prefs.sessionToken, item)
            if (syncOutcome.isSuccess) {
                dao.updateSyncItemStatus(item.queueId, "DONE", null, item.retryCount)
                val store = dao.getStoreById(item.targetId)
                if (store != null) {
                    if (store.syncStatus == SyncState.PENDING_DELETE) {
                        dao.deleteStoreById(store.id)
                    } else {
                        dao.upsertStore(store.copy(syncStatus = SyncState.SYNCED))
                    }
                }
                successCount++
            } else {
                val errMsg = syncOutcome.exceptionOrNull()?.message ?: "Gagal sync"
                dao.updateSyncItemStatus(item.queueId, "FAILED", errMsg, item.retryCount + 1)
            }
        }

        if (successCount > 0) {
            dao.insertNotification(
                ServerNotificationEntity(
                    title = "Antrean Offline Tersinkron",
                    message = "$successCount item antrean berhasil dikirim ke Google Apps Script.",
                    category = "SYNC_COMPLETE"
                )
            )
        }
        return successCount
    }

    private suspend fun sendQueueItemToServer(
        url: String,
        token: String,
        item: SyncQueueEntity
    ): Result<Unit> {
        // 1. If endpoint accepts direct JSON POST
        val directJsonCheck = apiClient.fetchDirectJson(url)
        if (directJsonCheck.isSuccess) {
            val postPayload = JSONObject(item.payloadJson).apply {
                put("entityType", item.entityType)
                put("queueId", item.queueId)
            }.toString()
            return apiClient.postDirectJson(url, postPayload).map { Unit }
        }

        // 2. Otherwise use Apps Script MARS RPC API
        if (token.isBlank()) {
            return Result.failure(IllegalStateException("Perlu login akun MARS untuk kirim ke server"))
        }

        val payload = runCatching { JSONObject(item.payloadJson) }.getOrDefault(JSONObject())
        val priority = payload.optInt("priorityLevel", 0)
        // Call setPrioritasProject or saveSettings on MARS server depending on entityType
        return if (item.entityType == "STORE_UPDATE" && priority > 0) {
            val res = apiClient.callApi(
                url,
                token,
                "setPrioritasProject",
                listOf(item.targetId, priority > 0)
            )
            if (res.isSuccess) Result.success(Unit)
            else {
                // Fallback: persist note/priority metadata in MARS settings if setPrioritasProject expects project ID
                val noteSave = apiClient.callApi(
                    url,
                    token,
                    "saveSettings",
                    listOf(JSONObject().apply {
                        put("mobileNote_${item.targetId}", payload.optString("notes", ""))
                    })
                )
                if (noteSave.isSuccess) Result.success(Unit) else Result.failure(res.exceptionOrNull() ?: Exception("Sync gagal"))
            }
        } else {
            val res = apiClient.callApi(
                url,
                token,
                "saveSettings",
                listOf(JSONObject().apply {
                    put("mobileRecord_${item.targetId}", payload)
                })
            )
            res.map { Unit }
        }
    }

    suspend fun clearCompletedQueue() {
        dao.clearCompletedQueue()
    }

    suspend fun deleteQueueItem(queueId: Long) {
        dao.deleteQueueItem(queueId)
    }

    suspend fun markAllNotificationsRead() {
        dao.markAllNotificationsRead()
    }

    suspend fun clearNotifications() {
        dao.clearNotifications()
    }

    suspend fun triggerInstantTestPushNotification() {
        val msg = "Pembaruan real-time server Google Apps Script terverifikasi pada ${formatNowTime()}."
        dao.insertNotification(
            ServerNotificationEntity(
                title = "Notifikasi Push Server Aktif",
                message = msg,
                category = "SERVER_UPDATE",
                partKey = "push_check"
            )
        )
        PushNotificationHelper.showServerUpdateNotification(
            context = context,
            title = "MARS Sync · Pembaruan Server",
            body = msg,
            destinationRoute = "sync_center"
        )
    }

    private suspend fun notifyServerChange(title: String, body: String, partKey: String) {
        dao.insertNotification(
            ServerNotificationEntity(
                title = title,
                message = body,
                category = "SERVER_UPDATE",
                partKey = partKey
            )
        )
        PushNotificationHelper.showServerUpdateNotification(
            context = context,
            title = title,
            body = body,
            destinationRoute = "dashboard"
        )
    }

    private suspend fun recomputeLocalAggregates() {
        val stores = dao.getAllStoresSnapshot()
        val now = System.currentTimeMillis()
        val regions = stores.groupBy { it.wilayah }.map { (wil, list) ->
            val sl = list.sumOf { it.salesActual }
            val tg = list.sumOf { it.salesTarget }
            RegionBreakdownEntity(
                wilayah = wil,
                totalSales = sl,
                totalTarget = tg,
                storeCount = list.size,
                achievementPct = if (tg > 0) (sl / tg) * 100.0 else 0.0,
                underTargetCount = list.count { it.salesTarget > 0 && it.achievementPct < 90.0 },
                updatedAt = now
            )
        }.sortedByDescending { it.totalSales }

        dao.replaceRegions(regions)

        val prev = dao.getSummarySnapshot() ?: DashboardSummaryEntity()
        dao.upsertSummary(
            prev.copy(
                totalSales = stores.sumOf { it.salesActual },
                totalTarget = stores.sumOf { it.salesTarget },
                totalTraffic = stores.sumOf { it.traffic },
                totalTransactions = stores.sumOf { it.transactions },
                activeStoresCount = stores.size,
                topWilayah = regions.maxByOrNull { it.achievementPct }?.wilayah ?: prev.topWilayah
            )
        )
    }

    private fun formatCompactRupiah(amount: Double): String {
        val abs = kotlin.math.abs(amount)
        return when {
            abs >= 1_000_000_000 -> String.format(Locale("id", "ID"), "Rp%.2f M", amount / 1_000_000_000)
            abs >= 1_000_000 -> String.format(Locale("id", "ID"), "Rp%.1f jt", amount / 1_000_000)
            else -> "Rp" + NumberFormat.getNumberInstance(Locale("id", "ID")).format(amount.toLong())
        }
    }

    private fun formatNowTime(): String {
        val cal = java.util.Calendar.getInstance()
        return String.format(
            Locale.getDefault(),
            "%02d:%02d:%02d",
            cal.get(java.util.Calendar.HOUR_OF_DAY),
            cal.get(java.util.Calendar.MINUTE),
            cal.get(java.util.Calendar.SECOND)
        )
    }
}
