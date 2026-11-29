package com.example.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MarsSyncApplication
import com.example.data.local.ServerNotificationEntity
import com.example.notifications.PushNotificationHelper
import java.util.concurrent.TimeUnit

class ServerSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MarsSyncApplication ?: return Result.success()
        val repo = app.repository
        val prefs = app.preferences.getSnapshot()

        if (prefs.simulatedOfflineMode || !app.networkMonitor.checkCurrentConnectivity()) {
            return Result.retry()
        }

        // 1. Flush any offline-queued mutations first
        val flushedCount = repo.flushSyncQueue()
        if (flushedCount > 0 && prefs.pushNotificationsEnabled) {
            PushNotificationHelper.showServerUpdateNotification(
                context = applicationContext,
                title = "Sinkronisasi Offline Selesai",
                body = "$flushedCount perubahan lokal berhasil dikirim ke server Google Apps Script.",
                destinationRoute = "sync_center"
            )
        }

        // 2. Check server for real-time updates (if authenticated or REST JSON endpoint)
        val updateResult = repo.checkServerIncrementalUpdate(fromBackground = true)
        if (updateResult.hasServerChange && prefs.pushNotificationsEnabled) {
            val notifTitle = "Pembaruan Data Server MARS"
            val notifBody = updateResult.changeSummary.ifBlank {
                "Data terbaru dari Google Apps Script telah disinkronkan secara otomatis."
            }
            app.database.marsDao().insertNotification(
                ServerNotificationEntity(
                    title = notifTitle,
                    message = notifBody,
                    category = "SERVER_UPDATE",
                    partKey = updateResult.changedPart
                )
            )
            PushNotificationHelper.showServerUpdateNotification(
                context = applicationContext,
                title = notifTitle,
                body = notifBody,
                destinationRoute = "dashboard"
            )
        }

        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "mars_periodic_server_sync"
        private const val IMMEDIATE_WORK_NAME = "mars_immediate_queue_flush"

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<ServerSyncWorker>(
                15, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun enqueueImmediateSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<ServerSyncWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
