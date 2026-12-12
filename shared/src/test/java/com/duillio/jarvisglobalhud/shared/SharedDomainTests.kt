package com.duillio.jarvisglobalhud.shared

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedDomainTests {
    @Test
    fun lunarCalculator_returnsValidRange() {
        val snap = LunarCalculator.calculate(1797084298000L)
        assertTrue(snap.illuminationPercent in 0..100)
        assertTrue(snap.ageDays in 0.0..30.0)
        assertTrue(snap.phaseNamePtBr.isNotBlank())
    }

    @Test
    fun formatters_formatPtBrCorrectly() {
        assertEquals("US$ 96.450", HudFormatters.formatUsdPrice(96450.0))
        assertEquals("R$ 5,84", HudFormatters.formatBrlRate(5.84))
        assertTrue(HudFormatters.formatChangePercent(2.18).contains("+2,18%"))
        assertTrue(HudFormatters.formatChangePercent(-3.45).contains("-3,45%"))
        assertEquals("Tempestade", HudFormatters.weatherCodeToPtBr(95))
        assertTrue(HudFormatters.isStormWeatherCode(95))
        assertFalse(HudFormatters.isStormWeatherCode(0))
    }

    @Test
    fun alertEvaluator_triggersAndDeduplicatesWithinCooldown() {
        val evaluator = AlertEvaluator()
        val now = 1_700_000_000_000L
        val snapshot = HudTelemetrySnapshot(
            btc = CryptoQuote("BTC", 102_000.0, 6.2),
            weather = WeatherSnapshot(
                cityName = "Assis-SP",
                temperatureC = 25.0,
                tempMinC = 19.0,
                tempMaxC = 30.0,
                rainProbabilityPercent = 85,
                weatherCode = 95,
                conditionText = "Tempestade",
                isStormRisk = true
            ),
            lastSyncEpochMs = now
        )
        val settings = AlertSettings(
            cryptoMove5PctEnabled = true,
            btcHighThresholdUsd = 100_000.0,
            stormAlertEnabled = true,
            cooldownMinutes = 60
        )

        val first = evaluator.evaluate(snapshot, settings, batteryPercent = 15, nowEpochMs = now)
        assertEquals(4, first.size) // BTC +5%, BTC above limit, Storm, Low battery

        // Within cooldown: zero duplicate alerts
        val second = evaluator.evaluate(snapshot, settings, batteryPercent = 15, nowEpochMs = now + 5 * 60_000L)
        assertTrue(second.isEmpty())

        // After cooldown: triggers again
        val third = evaluator.evaluate(snapshot, settings, batteryPercent = 15, nowEpochMs = now + 61 * 60_000L)
        assertEquals(4, third.size)
    }

    @Test
    fun telemetrySnapshot_roundTripsJson() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val original = HudTelemetrySnapshot(
            btc = CryptoQuote("BTC", 96450.0, 2.18, 35_000_000_000.0, listOf(94000.0, 95200.0, 96450.0)),
            usdBrl = FxQuote("USD/BRL", 5.84, -0.42),
            phoneConnected = true,
            lastSyncEpochMs = 1797084298000L
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<HudTelemetrySnapshot>(encoded)
        assertEquals(original, decoded)
    }
}
