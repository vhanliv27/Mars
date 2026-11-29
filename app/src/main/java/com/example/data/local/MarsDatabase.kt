package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StoreEntity::class,
        RegionBreakdownEntity::class,
        SegmentBreakdownEntity::class,
        SyncQueueEntity::class,
        ServerNotificationEntity::class,
        DashboardSummaryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MarsDatabase : RoomDatabase() {
    abstract fun marsDao(): MarsDao

    companion object {
        @Volatile
        private var INSTANCE: MarsDatabase? = null

        fun getInstance(context: Context): MarsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MarsDatabase::class.java,
                    "mars_sync_offline_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
