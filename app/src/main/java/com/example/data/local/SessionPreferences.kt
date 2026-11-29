package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mars_sync_prefs")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettingsState(
    val appsScriptUrl: String = DEFAULT_APPS_SCRIPT_URL,
    val sessionToken: String = "",
    val username: String = "",
    val selectedPeriod: String = "mtd", // day, 7, mtd, lm, ytd
    val autoSyncIntervalSec: Int = 30,
    val pushNotificationsEnabled: Boolean = true,
    val simulatedOfflineMode: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
) {
    companion object {
        const val DEFAULT_APPS_SCRIPT_URL =
            "https://script.google.com/macros/s/AKfycbzBSvMhVEUrZBddkeWsXncst2pKRDZlEjQP-qKHpXsussHI1d6hVfTPQ1mRndvRziIfsg/exec"
    }
}

class SessionPreferences(private val context: Context) {

    private object Keys {
        val APPS_SCRIPT_URL = stringPreferencesKey("apps_script_url")
        val SESSION_TOKEN = stringPreferencesKey("session_token")
        val USERNAME = stringPreferencesKey("username")
        val SELECTED_PERIOD = stringPreferencesKey("selected_period")
        val AUTO_SYNC_SEC = intPreferencesKey("auto_sync_sec")
        val PUSH_ENABLED = booleanPreferencesKey("push_enabled")
        val SIMULATED_OFFLINE = booleanPreferencesKey("simulated_offline")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<AppSettingsState> = context.dataStore.data.map { prefs ->
        AppSettingsState(
            appsScriptUrl = prefs[Keys.APPS_SCRIPT_URL]
                ?.takeIf { it.isNotBlank() }
                ?: AppSettingsState.DEFAULT_APPS_SCRIPT_URL,
            sessionToken = prefs[Keys.SESSION_TOKEN] ?: "",
            username = prefs[Keys.USERNAME] ?: "",
            selectedPeriod = prefs[Keys.SELECTED_PERIOD] ?: "mtd",
            autoSyncIntervalSec = prefs[Keys.AUTO_SYNC_SEC] ?: 30,
            pushNotificationsEnabled = prefs[Keys.PUSH_ENABLED] ?: true,
            simulatedOfflineMode = prefs[Keys.SIMULATED_OFFLINE] ?: false,
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM)
        )
    }

    suspend fun getSnapshot(): AppSettingsState = settingsFlow.first()

    suspend fun saveSession(token: String, username: String) {
        context.dataStore.edit {
            it[Keys.SESSION_TOKEN] = token
            it[Keys.USERNAME] = username
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit {
            it[Keys.SESSION_TOKEN] = ""
            it[Keys.USERNAME] = ""
        }
    }

    suspend fun setAppsScriptUrl(url: String) {
        context.dataStore.edit {
            it[Keys.APPS_SCRIPT_URL] = url.trim().ifEmpty { AppSettingsState.DEFAULT_APPS_SCRIPT_URL }
        }
    }

    suspend fun setSelectedPeriod(period: String) {
        context.dataStore.edit { it[Keys.SELECTED_PERIOD] = period }
    }

    suspend fun setAutoSyncInterval(seconds: Int) {
        context.dataStore.edit { it[Keys.AUTO_SYNC_SEC] = seconds }
    }

    suspend fun setPushEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PUSH_ENABLED] = enabled }
    }

    suspend fun setSimulatedOffline(offline: Boolean) {
        context.dataStore.edit { it[Keys.SIMULATED_OFFLINE] = offline }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
