package com.duillio.jarvisglobalhud.shared

import kotlinx.serialization.Serializable

object DataLayerContract {
    const val PATH_TELEMETRY = "/jarvis/telemetry"
    const val PATH_CONFIG = "/jarvis/config"
    const val PATH_SYNC_REQUEST = "/jarvis/sync_request"
    const val PATH_PING = "/jarvis/ping"
    const val PATH_ACK = "/jarvis/ack"

    const val KEY_PAYLOAD_JSON = "payload_json"
    const val KEY_TIMESTAMP = "timestamp"
}

@Serializable
enum class HudTheme(
    val id: String,
    val displayName: String,
    val primaryHex: Long,
    val accentHex: Long,
    val mapTintHex: Long
) {
    JARVIS_ORIGINAL("jarvis_original", "JARVIS ORIGINAL", 0xFFFF9E1B, 0xFF00E5FF, 0xFF2979FF),
    IRON_MAN("iron_man", "IRON MAN", 0xFFFF2A2A, 0xFFFFD54F, 0xFFFF5252),
    CYBERPUNK("cyberpunk", "CYBERPUNK", 0xFFFF2EC4, 0xFF9D4EDD, 0xFF00BBF9),
    MILITARY("military", "MILITARY", 0xFF66BB6A, 0xFFFFB300, 0xFF43A047),
    ICE("ice", "ICE", 0xFFE0F7FA, 0xFF4FC3F7, 0xFF81D4FA)
}

@Serializable
enum class AnimationLevel(val id: String, val displayName: String) {
    ECO("eco", "ECO"),
    NORMAL("normal", "NORMAL"),
    TURBO("turbo", "TURBO")
}

@Serializable
enum class ChartMode(val id: String, val displayName: String) {
    BTC_VOLUME("btc_volume", "Volume BTC"),
    BTC_PRICE("btc_price", "Preço BTC"),
    STEPS_HISTORY("steps_history", "Histórico de Passos"),
    DECORATIVE("decorative", "Equalizador HUD")
}

@Serializable
enum class RotationMetric(val id: String, val label: String) {
    BTC("btc", "Bitcoin (BTC)"),
    SOL("sol", "Solana (SOL)"),
    ETH("eth", "Ethereum (ETH)"),
    USD_BRL("usd_brl", "Dólar USD/BRL"),
    TEMPERATURE("temperature", "Temperatura"),
    RAIN_PROB("rain_prob", "Prob. Chuva"),
    MOON_PHASE("moon_phase", "Fase da Lua")
}

@Serializable
enum class SecondaryTimezone(val id: String, val label: String, val zoneId: String) {
    UTC("utc", "UTC", "UTC"),
    NEW_YORK("nyc", "NYC", "America/New_York"),
    LONDON("lon", "LON", "Europe/London")
}

@Serializable
data class CryptoQuote(
    val symbol: String,
    val priceUsd: Double,
    val change24hPercent: Double,
    val volume24hUsd: Double = 0.0,
    val history24h: List<Double> = emptyList(),
    val volumeSeries: List<Double> = emptyList(),
    val source: String = "",
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class FxQuote(
    val pair: String = "USD/BRL",
    val bid: Double,
    val changePercent: Double,
    val source: String = "",
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class WeatherSnapshot(
    val cityName: String = "Assis-SP",
    val latitude: Double = -22.6619,
    val longitude: Double = -50.4122,
    val temperatureC: Double,
    val tempMinC: Double,
    val tempMaxC: Double,
    val rainProbabilityPercent: Int,
    val precipitationMm: Double = 0.0,
    val weatherCode: Int = 0,
    val conditionText: String = "Céu limpo",
    val isStormRisk: Boolean = false,
    val source: String = "",
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class MoonSnapshot(
    val phaseNamePtBr: String,
    val illuminationPercent: Int,
    val ageDays: Double,
    val symbol: String
)

@Serializable
data class HudTelemetrySnapshot(
    val btc: CryptoQuote? = null,
    val eth: CryptoQuote? = null,
    val sol: CryptoQuote? = null,
    val usdBrl: FxQuote? = null,
    val weather: WeatherSnapshot? = null,
    val moon: MoonSnapshot = LunarCalculator.calculate(System.currentTimeMillis()),
    val stepsHistory: List<Int> = emptyList(),
    val lastSyncEpochMs: Long = 0L,
    val phoneConnected: Boolean = false,
    val offlineMode: Boolean = false,
    val lastError: String? = null
)

@Serializable
data class AlertSettings(
    val cryptoMove5PctEnabled: Boolean = true,
    val btcHighThresholdUsd: Double? = null,
    val btcLowThresholdUsd: Double? = null,
    val weatherRainAlertEnabled: Boolean = true,
    val rainAlertThresholdPercent: Int = 70,
    val stormAlertEnabled: Boolean = true,
    val lowBatteryAlertEnabled: Boolean = true,
    val syncFailureAlertEnabled: Boolean = true,
    val cooldownMinutes: Int = 60
)

@Serializable
data class HudConfiguration(
    val theme: HudTheme = HudTheme.JARVIS_ORIGINAL,
    val animationLevel: AnimationLevel = AnimationLevel.NORMAL,
    val chartMode: ChartMode = ChartMode.BTC_VOLUME,
    val stepGoal: Int = 10_000,
    val showSeconds: Boolean = false,
    val showAodMap: Boolean = true,
    val rotationIntervalSeconds: Int = 10,
    val enabledRotationMetrics: List<RotationMetric> = RotationMetric.entries,
    val secondaryTimezone: SecondaryTimezone = SecondaryTimezone.UTC,
    val cryptoRefreshMinutes: Int = 5,
    val fxRefreshMinutes: Int = 15,
    val weatherRefreshMinutes: Int = 30,
    val cityName: String = "Assis-SP",
    val cityLatitude: Double = -22.6619,
    val cityLongitude: Double = -50.4122,
    val useDeviceLocation: Boolean = false,
    val radarTokensBaseUrl: String = "",
    val vemChuvaBaseUrl: String = "",
    val alerts: AlertSettings = AlertSettings()
)
