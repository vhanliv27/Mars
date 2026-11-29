package com.example

import android.app.Application
import com.example.data.MarsRepository
import com.example.data.local.MarsDatabase
import com.example.data.local.SessionPreferences
import com.example.data.remote.AppsScriptClient
import com.example.data.remote.NetworkMonitor
import com.example.notifications.PushNotificationHelper
import com.example.sync.ServerSyncWorker

class MarsSyncApplication : Application() {

    lateinit var database: MarsDatabase
        private set

    lateinit var preferences: SessionPreferences
        private set

    lateinit var networkMonitor: NetworkMonitor
        private set

    lateinit var apiClient: AppsScriptClient
        private set

    lateinit var repository: MarsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = MarsDatabase.getInstance(this)
        preferences = SessionPreferences(this)
        networkMonitor = NetworkMonitor(this)
        apiClient = AppsScriptClient(this)
        repository = MarsRepository(
            context = this,
            dao = database.marsDao(),
            preferences = preferences,
            apiClient = apiClient,
            networkMonitor = networkMonitor
        )

        PushNotificationHelper.ensureNotificationChannel(this)
        ServerSyncWorker.schedulePeriodicSync(this)
    }
}
