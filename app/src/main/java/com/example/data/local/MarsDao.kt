package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MarsDao {

    @Query("SELECT * FROM stores WHERE syncStatus != 'PENDING_DELETE' ORDER BY salesActual DESC, updatedAt DESC")
    fun observeStores(): Flow<List<StoreEntity>>

    @Query("SELECT * FROM stores WHERE syncStatus != 'PENDING_DELETE'")
    suspend fun getAllStoresSnapshot(): List<StoreEntity>

    @Query("SELECT * FROM stores WHERE id = :id LIMIT 1")
    suspend fun getStoreById(id: String): StoreEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStore(store: StoreEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStores(stores: List<StoreEntity>)

    @Query("DELETE FROM stores WHERE id = :id")
    suspend fun deleteStoreById(id: String)

    @Query("DELETE FROM stores WHERE syncStatus = 'SYNCED'")
    suspend fun clearSyncedStores()

    @Transaction
    suspend fun replaceSyncedStoresKeepingPending(remoteStores: List<StoreEntity>) {
        val localAll = getAllStoresSnapshot()
        val pendingById = localAll.filter { it.syncStatus != SyncState.SYNCED }.associateBy { it.id }
        clearSyncedStores()
        val merged = remoteStores.map { remote ->
            val pending = pendingById[remote.id]
            if (pending != null) {
                remote.copy(
                    priorityLevel = pending.priorityLevel,
                    notes = pending.notes,
                    syncStatus = pending.syncStatus,
                    updatedAt = pending.updatedAt
                )
            } else {
                remote
            }
        }
        upsertStores(merged)
    }

    // Regions
    @Query("SELECT * FROM region_breakdowns ORDER BY totalSales DESC")
    fun observeRegions(): Flow<List<RegionBreakdownEntity>>

    @Query("DELETE FROM region_breakdowns")
    suspend fun clearRegions()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRegions(regions: List<RegionBreakdownEntity>)

    @Transaction
    suspend fun replaceRegions(regions: List<RegionBreakdownEntity>) {
        clearRegions()
        insertRegions(regions)
    }

    // Segments
    @Query("SELECT * FROM segment_breakdowns ORDER BY amount DESC")
    fun observeSegments(): Flow<List<SegmentBreakdownEntity>>

    @Query("DELETE FROM segment_breakdowns")
    suspend fun clearSegments()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSegments(segments: List<SegmentBreakdownEntity>)

    @Transaction
    suspend fun replaceSegments(segments: List<SegmentBreakdownEntity>) {
        clearSegments()
        insertSegments(segments)
    }

    // Summary
    @Query("SELECT * FROM dashboard_summary WHERE id = 1 LIMIT 1")
    fun observeSummary(): Flow<DashboardSummaryEntity?>

    @Query("SELECT * FROM dashboard_summary WHERE id = 1 LIMIT 1")
    suspend fun getSummarySnapshot(): DashboardSummaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSummary(summary: DashboardSummaryEntity)

    // Sync Queue
    @Query("SELECT * FROM sync_queue ORDER BY createdAt DESC")
    fun observeSyncQueue(): Flow<List<SyncQueueEntity>>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status IN ('PENDING', 'FAILED', 'SYNCING')")
    fun observePendingQueueCount(): Flow<Int>

    @Query("SELECT * FROM sync_queue WHERE status IN ('PENDING', 'FAILED') ORDER BY createdAt ASC")
    suspend fun getPendingQueueItems(): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSyncItem(item: SyncQueueEntity): Long

    @Query("UPDATE sync_queue SET status = :status, lastError = :error, retryCount = :retryCount WHERE queueId = :queueId")
    suspend fun updateSyncItemStatus(queueId: Long, status: String, error: String?, retryCount: Int)

    @Query("DELETE FROM sync_queue WHERE status = 'DONE'")
    suspend fun clearCompletedQueue()

    @Query("DELETE FROM sync_queue WHERE queueId = :queueId")
    suspend fun deleteQueueItem(queueId: Long)

    // Notifications
    @Query("SELECT * FROM server_notifications ORDER BY timestamp DESC LIMIT 100")
    fun observeNotifications(): Flow<List<ServerNotificationEntity>>

    @Query("SELECT COUNT(*) FROM server_notifications WHERE isRead = 0")
    fun observeUnreadNotificationCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: ServerNotificationEntity): Long

    @Query("UPDATE server_notifications SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllNotificationsRead()

    @Query("DELETE FROM server_notifications")
    suspend fun clearNotifications()
}
