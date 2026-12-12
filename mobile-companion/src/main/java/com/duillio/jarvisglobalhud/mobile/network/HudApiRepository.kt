package com.duillio.jarvisglobalhud.mobile.network

import com.duillio.jarvisglobalhud.shared.CryptoQuote
import com.duillio.jarvisglobalhud.shared.FxQuote
import com.duillio.jarvisglobalhud.shared.HudConfiguration
import com.duillio.jarvisglobalhud.shared.HudFormatters
import com.duillio.jarvisglobalhud.shared.HudTelemetrySnapshot
import com.duillio.jarvisglobalhud.shared.LunarCalculator
import com.duillio.jarvisglobalhud.shared.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Fetches live financial (Binance / CoinGecko), FX (AwesomeAPI / Frankfurter),
 * and meteorological (Open-Meteo) telemetry strictly over HTTPS, with graceful fallback
 * to cached data on network unavailability.
 */
class HudApiRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchAll(config: HudConfiguration, previous: HudTelemetrySnapshot): HudTelemetrySnapshot =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val btcJob = async { runCatching { fetchBinanceTickerWithKlines("BTCUSDT", "BTC", now) }.getOrNull() ?: fetchCoinGeckoFallback("bitcoin", "BTC", now) }
            val ethJob = async { runCatching { fetchBinanceTicker("ETHUSDT", "ETH", now) }.getOrNull() ?: fetchCoinGeckoFallback("ethereum", "ETH", now) }
            val solJob = async { runCatching { fetchBinanceTicker("SOLUSDT", "SOL", now) }.getOrNull() ?: fetchCoinGeckoFallback("solana", "SOL", now) }
            val fxJob = async { runCatching { fetchAwesomeApiUsdBrl(now) }.getOrNull() ?: runCatching { fetchFrankfurterUsdBrl(now) }.getOrNull() }
            val weatherJob = async { runCatching { fetchOpenMeteo(config, now) }.getOrNull() }

            val btc = btcJob.await() ?: previous.btc
            val eth = ethJob.await() ?: previous.eth
            val sol = solJob.await() ?: previous.sol
            val fx = fxJob.await() ?: previous.usdBrl
            val weather = weatherJob.await() ?: previous.weather
            val anyFresh = (btc?.updatedAtEpochMs == now) || (fx?.updatedAtEpochMs == now) || (weather?.updatedAtEpochMs == now)

            HudTelemetrySnapshot(
                btc = btc,
                eth = eth,
                sol = sol,
                usdBrl = fx,
                weather = weather,
                moon = LunarCalculator.calculate(now),
                stepsHistory = previous.stepsHistory,
                lastSyncEpochMs = if (anyFresh) now else previous.lastSyncEpochMs,
                phoneConnected = previous.phoneConnected,
                offlineMode = !anyFresh,
                lastError = if (anyFresh) null else "Sem conectividade com APIs externas — exibindo cache local."
            )
        }

    private fun getString(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "JarvisGlobalHUD/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} for $url")
            return resp.body?.string() ?: error("Empty body")
        }
    }

    private fun fetchBinanceTicker(pair: String, symbol: String, now: Long): CryptoQuote {
        val raw = getString("https://api.binance.com/api/v3/ticker/24hr?symbol=$pair")
        val obj = json.parseToJsonElement(raw).jsonObject
        return CryptoQuote(
            symbol = symbol,
            priceUsd = obj["lastPrice"]!!.jsonPrimitive.content.toDouble(),
            change24hPercent = obj["priceChangePercent"]!!.jsonPrimitive.content.toDouble(),
            volume24hUsd = obj["quoteVolume"]!!.jsonPrimitive.content.toDouble(),
            source = "Binance",
            updatedAtEpochMs = now
        )
    }

    private fun fetchBinanceTickerWithKlines(pair: String, symbol: String, now: Long): CryptoQuote {
        val ticker = fetchBinanceTicker(pair, symbol, now)
        val klinesRaw = runCatching {
            getString("https://api.binance.com/api/v3/klines?symbol=$pair&interval=1h&limit=16")
        }.getOrNull()

        if (klinesRaw == null) return ticker

        val arr = json.parseToJsonElement(klinesRaw).jsonArray
        val closes = mutableListOf<Double>()
        val volumes = mutableListOf<Double>()
        for (el in arr) {
            val row = el.jsonArray
            closes += row[4].jsonPrimitive.content.toDouble()
            volumes += row[5].jsonPrimitive.content.toDouble()
        }
        return ticker.copy(history24h = closes, volumeSeries = volumes)
    }

    private fun fetchCoinGeckoFallback(coinId: String, symbol: String, now: Long): CryptoQuote? {
        return runCatching {
            val raw = getString("https://api.coingecko.com/api/v3/simple/price?ids=$coinId&vs_currencies=usd&include_24hr_change=true&include_24hr_vol=true")
            val coin = json.parseToJsonElement(raw).jsonObject[coinId]!!.jsonObject
            CryptoQuote(
                symbol = symbol,
                priceUsd = coin["usd"]!!.jsonPrimitive.double,
                change24hPercent = coin["usd_24h_change"]?.jsonPrimitive?.double ?: 0.0,
                volume24hUsd = coin["usd_24h_vol"]?.jsonPrimitive?.double ?: 0.0,
                source = "CoinGecko",
                updatedAtEpochMs = now
            )
        }.getOrNull()
    }

    private fun fetchAwesomeApiUsdBrl(now: Long): FxQuote {
        val raw = getString("https://economia.awesomeapi.com.br/json/last/USD-BRL")
        val usdBrl = json.parseToJsonElement(raw).jsonObject["USDBRL"]!!.jsonObject
        return FxQuote(
            pair = "USD/BRL",
            bid = usdBrl["bid"]!!.jsonPrimitive.content.toDouble(),
            changePercent = usdBrl["pctChange"]!!.jsonPrimitive.content.toDouble(),
            source = "AwesomeAPI",
            updatedAtEpochMs = now
        )
    }

    private fun fetchFrankfurterUsdBrl(now: Long): FxQuote {
        val raw = getString("https://api.frankfurter.app/latest?from=USD&to=BRL")
        val rates = json.parseToJsonElement(raw).jsonObject["rates"]!!.jsonObject
        return FxQuote(
            pair = "USD/BRL",
            bid = rates["BRL"]!!.jsonPrimitive.double,
            changePercent = 0.0,
            source = "Frankfurter",
            updatedAtEpochMs = now
        )
    }

    private fun fetchOpenMeteo(config: HudConfiguration, now: Long): WeatherSnapshot {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${config.cityLatitude}&longitude=${config.cityLongitude}" +
            "&current=temperature_2m,precipitation,weather_code" +
            "&hourly=precipitation_probability" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=America%2FSao_Paulo&forecast_days=1"
        val raw = getString(url)
        val root = json.parseToJsonElement(raw).jsonObject
        val current = root["current"]!!.jsonObject
        val daily = root["daily"]!!.jsonObject

        val temp = current["temperature_2m"]!!.jsonPrimitive.double
        val precipMm = current["precipitation"]?.jsonPrimitive?.double ?: 0.0
        val code = current["weather_code"]!!.jsonPrimitive.int
        val tempMax = daily["temperature_2m_max"]!!.jsonArray[0].jsonPrimitive.double
        val tempMin = daily["temperature_2m_min"]!!.jsonArray[0].jsonPrimitive.double
        val rainProb = daily["precipitation_probability_max"]!!.jsonArray[0].jsonPrimitive.int

        return WeatherSnapshot(
            cityName = config.cityName,
            latitude = config.cityLatitude,
            longitude = config.cityLongitude,
            temperatureC = temp,
            tempMinC = tempMin,
            tempMaxC = tempMax,
            rainProbabilityPercent = rainProb,
            precipitationMm = precipMm,
            weatherCode = code,
            conditionText = HudFormatters.weatherCodeToPtBr(code),
            isStormRisk = HudFormatters.isStormWeatherCode(code),
            source = "Open-Meteo",
            updatedAtEpochMs = now
        )
    }
}
