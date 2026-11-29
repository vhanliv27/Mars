package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object SyncState {
    const val SYNCED = "SYNCED"
    const val PENDING_CREATE = "PENDING_CREATE"
    const val PENDING_UPDATE = "PENDING_UPDATE"
    const val PENDING_DELETE = "PENDING_DELETE"
}

@Entity(tableName = "stores")
data class StoreEntity(
    @PrimaryKey val id: String,
    val name: String,
    val wilayah: String,
    val storeType: String = "-",
    val location: String = "",
    val salesActual: Double = 0.0,
    val salesTarget: Double = 0.0,
    val salesLy: Double = 0.0,
    val traffic: Int = 0,
    val trafficTarget: Int = 0,
    val transactions: Int = 0,
    val transactionsTarget: Int = 0,
    val salesIdAmount: Double = 0.0,
    val offlineSales: Double = 0.0,
    val onlineSales: Double = 0.0,
    val projectSales: Double = 0.0,
    val priorityLevel: Int = 0, // 0 = Normal, 1 = Prioritas, 2 = Kritis
    val notes: String = "",
    val syncStatus: String = SyncState.SYNCED,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val achievementPct: Double
        get() = if (salesTarget > 0.0) (salesActual / salesTarget) * 100.0 else 0.0

    val growthLyPct: Double?
        get() = if (salesLy > 0.0) ((salesActual / salesLy) - 1.0) * 100.0 else null

    val gapToTarget: Double
        get() = salesActual - salesTarget
}

@Entity(tableName = "region_breakdowns")
data class RegionBreakdownEntity(
    @PrimaryKey val wilayah: String,
    val totalSales: Double,
    val totalTarget: Double,
    val storeCount: Int,
    val achievementPct: Double,
    val underTargetCount: Int,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "segment_breakdowns")
data class SegmentBreakdownEntity(
    @PrimaryKey val segmentKey: String,
    val categoryGroup: String, // "CHANNEL" or "STRATEGY" or "STORE_TYPE"
    val label: String,
    val amount: Double,
    val percentage: Float,
    val colorToken: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val queueId: Long = 0,
    val entityType: String, // "STORE_RECORD", "STORE_PRIORITY", "SETTINGS", "CUSTOM_API"
    val targetId: String,
    val actionTitle: String,
    val payloadJson: String,
    val status: String = "PENDING", // PENDING, SYNCING, FAILED, DONE
    val retryCount: Int = 0,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "server_notifications")
data class ServerNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val category: String, // SERVER_UPDATE, SYNC_COMPLETE, TARGET_ALERT, OFFLINE_QUEUED
    val partKey: String = "",
    val isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "dashboard_summary")
data class DashboardSummaryEntity(
    @PrimaryKey val id: Int = 1,
    val lastServerAt: String = "",
    val lastSyncAt: Long = 0L,
    val tyHash: String = "",
    val sidHash: String = "",
    val deptHash: String = "",
    val totalSales: Double = 0.0,
    val totalTarget: Double = 0.0,
    val totalTraffic: Int = 0,
    val totalTransactions: Int = 0,
    val totalSalesIdAmount: Double = 0.0,
    val activeStoresCount: Int = 0,
    val employeesCount: Int = 0,
    val activeProjectsCount: Int = 0,
    val topWilayah: String = "-",
    val serverWarnings: String = ""
)
