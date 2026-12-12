package com.duillio.jarvisglobalhud.mobile.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.duillio.jarvisglobalhud.shared.HudConfiguration
import com.duillio.jarvisglobalhud.shared.HudFormatters
import com.duillio.jarvisglobalhud.shared.HudTelemetrySnapshot
import com.duillio.jarvisglobalhud.shared.LunarCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.mobileHudDataStore by preferencesDataStore(name = "jarvis_mobile_hud")

class MobileHudStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    companion object {
        private val KEY_TELEMETRY = stringPreferencesKey("telemetry_json")
        private val KEY_CONFIG = stringPreferencesKey("config_json")
        private val KEY_LOGS = stringPreferencesKey("sync_logs_json")
    }

    val telemetryFlow: Flow<HudTelemetrySnapshot> = context.mobileHudDataStore.data.map { prefs ->
        prefs[KEY_TELEMETRY]?.let {
            runCatching { json.decodeFromString<HudTelemetrySnapshot>(it) }.getOrNull()
        } ?: HudTelemetrySnapshot(moon = LunarCalculator.calculate(System.currentTimeMillis()))
    }

    val configFlow: Flow<HudConfiguration> = context.mobileHudDataStore.data.map { prefs ->
        prefs[KEY_CONFIG]?.let {
            runCatching { json.decodeFromString<HudConfiguration>(it) }.getOrNull()
        } ?: HudConfiguration()
    }

    val logsFlow: Flow<List<String>> = context.mobileHudDataStore.data.map { prefs ->
        prefs[KEY_LOGS]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        } ?: emptyList()
    }

    suspend fun getTelemetry(): HudTelemetrySnapshot = telemetryFlow.first()
    suspend fun getConfig(): HudConfiguration = configFlow.first()

    suspend fun saveTelemetry(snapshot: HudTelemetrySnapshot) {
        context.mobileHudDataStore.edit { it[KEY_TELEMETRY] = json.encodeToString(snapshot) }
    }

    suspend fun saveConfig(config: HudConfiguration) {
        context.mobileHudDataStore.edit { it[KEY_CONFIG] = json.encodeToString(config) }
    }

    suspend fun appendLog(entry: String) {
        val ts = HudFormatters.formatTime(System.currentTimeMillis())
        context.mobileHudDataStore.edit { prefs ->
            val existing = prefs[KEY_LOGS]?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
            }.orEmpty()
            val updated = (listOf("[$ts] $entry") + existing).take(60)
            prefs[KEY_LOGS] = json.encodeToString(updated)
        }
    }
}
