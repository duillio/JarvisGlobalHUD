package com.duillio.jarvisglobalhud.wear.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.duillio.jarvisglobalhud.shared.HudConfiguration
import com.duillio.jarvisglobalhud.shared.HudTelemetrySnapshot
import com.duillio.jarvisglobalhud.shared.LunarCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.wearHudDataStore by preferencesDataStore(name = "jarvis_wear_hud")

class WearTelemetryStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    companion object {
        private val KEY_TELEMETRY = stringPreferencesKey("telemetry_json")
        private val KEY_CONFIG = stringPreferencesKey("config_json")
        private val KEY_ROTATION_INDEX = intPreferencesKey("rotation_index")
    }

    val telemetryFlow: Flow<HudTelemetrySnapshot> = context.wearHudDataStore.data.map { prefs ->
        val raw = prefs[KEY_TELEMETRY]
        if (raw.isNullOrBlank()) {
            HudTelemetrySnapshot(moon = LunarCalculator.calculate(System.currentTimeMillis()))
        } else {
            runCatching { json.decodeFromString<HudTelemetrySnapshot>(raw) }
                .getOrElse { HudTelemetrySnapshot(moon = LunarCalculator.calculate(System.currentTimeMillis())) }
        }
    }

    val configFlow: Flow<HudConfiguration> = context.wearHudDataStore.data.map { prefs ->
        val raw = prefs[KEY_CONFIG]
        if (raw.isNullOrBlank()) {
            HudConfiguration()
        } else {
            runCatching { json.decodeFromString<HudConfiguration>(raw) }
                .getOrElse { HudConfiguration() }
        }
    }

    suspend fun getTelemetry(): HudTelemetrySnapshot = telemetryFlow.first()

    suspend fun getConfig(): HudConfiguration = configFlow.first()

    suspend fun saveTelemetry(snapshot: HudTelemetrySnapshot) {
        context.wearHudDataStore.edit { it[KEY_TELEMETRY] = json.encodeToString(snapshot) }
    }

    suspend fun saveConfig(config: HudConfiguration) {
        context.wearHudDataStore.edit { it[KEY_CONFIG] = json.encodeToString(config) }
    }

    suspend fun nextRotationIndex(size: Int): Int {
        if (size <= 1) return 0
        var nextIdx = 0
        context.wearHudDataStore.edit { prefs ->
            val current = prefs[KEY_ROTATION_INDEX] ?: 0
            nextIdx = (current + 1) % size
            prefs[KEY_ROTATION_INDEX] = nextIdx
        }
        return nextIdx
    }

    suspend fun currentRotationIndex(size: Int): Int {
        if (size <= 1) return 0
        val current = context.wearHudDataStore.data.first()[KEY_ROTATION_INDEX] ?: 0
        return current % size
    }
}
