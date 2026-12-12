package com.duillio.jarvisglobalhud.shared

import kotlin.math.abs

enum class HudAlertType {
    BTC_MOVE_UP,
    BTC_MOVE_DOWN,
    BTC_ABOVE_LIMIT,
    BTC_BELOW_LIMIT,
    HIGH_RAIN_PROBABILITY,
    STORM_WARNING,
    LOW_BATTERY,
    SYNC_FAILURE
}

data class HudAlertEvent(
    val type: HudAlertType,
    val title: String,
    val message: String,
    val dedupKey: String,
    val createdAtEpochMs: Long
)

/**
 * Pure deterministic alert evaluator with cooldown deduplication.
 */
class AlertEvaluator {
    private val lastTriggeredByKey = mutableMapOf<String, Long>()

    fun evaluate(
        snapshot: HudTelemetrySnapshot,
        settings: AlertSettings,
        batteryPercent: Int? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<HudAlertEvent> {
        val cooldownMs = settings.cooldownMinutes.coerceAtLeast(1) * 60_000L
        val events = mutableListOf<HudAlertEvent>()

        fun emitIfAllowed(type: HudAlertType, key: String, title: String, message: String) {
            val prev = lastTriggeredByKey[key]
            if (prev == null || (nowEpochMs - prev) >= cooldownMs) {
                lastTriggeredByKey[key] = nowEpochMs
                events += HudAlertEvent(type, title, message, key, nowEpochMs)
            }
        }

        snapshot.btc?.let { btc ->
            if (settings.cryptoMove5PctEnabled && abs(btc.change24hPercent) >= 5.0) {
                val up = btc.change24hPercent >= 0
                emitIfAllowed(
                    type = if (up) HudAlertType.BTC_MOVE_UP else HudAlertType.BTC_MOVE_DOWN,
                    key = if (up) "btc_up_5" else "btc_down_5",
                    title = if (up) "JARVIS • BTC em alta forte" else "JARVIS • BTC em queda forte",
                    message = "Bitcoin em ${HudFormatters.formatUsdPrice(btc.priceUsd)} (${HudFormatters.formatChangePercent(btc.change24hPercent)})"
                )
            }
            settings.btcHighThresholdUsd?.let { high ->
                if (btc.priceUsd >= high) {
                    emitIfAllowed(
                        type = HudAlertType.BTC_ABOVE_LIMIT,
                        key = "btc_high_$high",
                        title = "JARVIS • BTC acima do limite",
                        message = "Bitcoin atingiu ${HudFormatters.formatUsdPrice(btc.priceUsd)} (limite ${HudFormatters.formatUsdPrice(high)})"
                    )
                }
            }
            settings.btcLowThresholdUsd?.let { low ->
                if (btc.priceUsd <= low) {
                    emitIfAllowed(
                        type = HudAlertType.BTC_BELOW_LIMIT,
                        key = "btc_low_$low",
                        title = "JARVIS • BTC abaixo do limite",
                        message = "Bitcoin caiu para ${HudFormatters.formatUsdPrice(btc.priceUsd)} (limite ${HudFormatters.formatUsdPrice(low)})"
                    )
                }
            }
        }

        snapshot.weather?.let { w ->
            if (settings.stormAlertEnabled && (w.isStormRisk || HudFormatters.isStormWeatherCode(w.weatherCode))) {
                emitIfAllowed(
                    type = HudAlertType.STORM_WARNING,
                    key = "weather_storm_${w.cityName}",
                    title = "JARVIS • Alerta de Tempestade",
                    message = "${w.cityName}: ${w.conditionText}, ${w.rainProbabilityPercent}% de chuva."
                )
            } else if (settings.weatherRainAlertEnabled && w.rainProbabilityPercent >= settings.rainAlertThresholdPercent) {
                emitIfAllowed(
                    type = HudAlertType.HIGH_RAIN_PROBABILITY,
                    key = "weather_rain_${w.cityName}",
                    title = "JARVIS • Alta probabilidade de chuva",
                    message = "${w.cityName}: ${w.rainProbabilityPercent}% de chuva (${HudFormatters.formatTemperature(w.temperatureC)})."
                )
            }
        }

        if (settings.lowBatteryAlertEnabled && batteryPercent != null && batteryPercent in 1..19) {
            emitIfAllowed(
                type = HudAlertType.LOW_BATTERY,
                key = "system_low_battery",
                title = "JARVIS • Bateria crítica",
                message = "Bateria em $batteryPercent%. Considere ativar o modo ECO."
            )
        }

        if (settings.syncFailureAlertEnabled && snapshot.lastSyncEpochMs > 0L) {
            val staleMs = nowEpochMs - snapshot.lastSyncEpochMs
            if (staleMs > 90 * 60_000L && !snapshot.phoneConnected) {
                emitIfAllowed(
                    type = HudAlertType.SYNC_FAILURE,
                    key = "system_sync_stale",
                    title = "JARVIS • Sincronização atrasada",
                    message = "Sem atualização há mais de 90 minutos. Verifique o pareamento com o relógio."
                )
            }
        }

        return events
    }
}
