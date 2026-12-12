package com.duillio.jarvisglobalhud.wear.complications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.SmallImage
import androidx.wear.watchface.complications.data.SmallImageComplicationData
import androidx.wear.watchface.complications.data.SmallImageType
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.duillio.jarvisglobalhud.shared.HudFormatters
import com.duillio.jarvisglobalhud.shared.LunarCalculator
import com.duillio.jarvisglobalhud.shared.RotationMetric
import com.duillio.jarvisglobalhud.wear.WearMainActivity
import com.duillio.jarvisglobalhud.wear.data.WearTelemetryStore

internal fun openSectionIntent(context: Context, section: String, requestCode: Int): PendingIntent {
    val intent = Intent(context, WearMainActivity::class.java).apply {
        putExtra(WearMainActivity.EXTRA_SECTION, section)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

internal fun plain(text: String) = PlainComplicationText.Builder(text).build()

class WeatherComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData {
        return ShortTextComplicationData.Builder(plain("40%"), plain("Previsão do tempo"))
            .setTitle(plain("26°C"))
            .build()
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val snap = WearTelemetryStore(applicationContext).getTelemetry()
        val w = snap.weather
        val title = w?.let { HudFormatters.formatTemperature(it.temperatureC) } ?: "--°C"
        val text = w?.let { "${it.rainProbabilityPercent}%" } ?: "--%"
        return ShortTextComplicationData.Builder(plain(text), plain("Meteorologia ${w?.cityName ?: "Assis-SP"}"))
            .setTitle(plain(title))
            .setTapAction(openSectionIntent(applicationContext, WearMainActivity.SECTION_WEATHER, 101))
            .build()
    }
}

class UsdComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData {
        return ShortTextComplicationData.Builder(plain("5,84"), plain("Dólar USD/BRL"))
            .setTitle(plain("USD"))
            .build()
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val snap = WearTelemetryStore(applicationContext).getTelemetry()
        val fx = snap.usdBrl
        val arrow = fx?.let { if (it.changePercent >= 0) "▲" else "▼" } ?: ""
        val text = fx?.let { HudFormatters.formatBrlCompact(it.bid) } ?: "--,--"
        return ShortTextComplicationData.Builder(plain(text), plain("Cotação USD/BRL"))
            .setTitle(plain("USD $arrow".trim()))
            .setTapAction(openSectionIntent(applicationContext, WearMainActivity.SECTION_CRYPTO, 102))
            .build()
    }
}

class BtcComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData {
        val sample = "$96.450 +2,18%▲"
        return if (type == ComplicationType.LONG_TEXT) {
            LongTextComplicationData.Builder(plain(sample), plain("Bitcoin")).setTitle(plain("BTC")).build()
        } else {
            ShortTextComplicationData.Builder(plain("$96.450"), plain("Bitcoin")).setTitle(plain("BTC")).build()
        }
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val snap = WearTelemetryStore(applicationContext).getTelemetry()
        val btc = snap.btc
        val priceText = btc?.let { HudFormatters.formatCompactUsd(it.priceUsd) } ?: "--"
        val pctText = btc?.let { HudFormatters.formatChangePercent(it.change24hPercent) } ?: "OFFLINE"
        val tap = openSectionIntent(applicationContext, WearMainActivity.SECTION_CRYPTO, 103)

        return if (request.complicationType == ComplicationType.LONG_TEXT) {
            LongTextComplicationData.Builder(plain("$priceText $pctText"), plain("Cotação Bitcoin"))
                .setTitle(plain("BTC"))
                .setTapAction(tap)
                .build()
        } else {
            ShortTextComplicationData.Builder(plain("$priceText\n$pctText"), plain("Cotação Bitcoin"))
                .setTitle(plain("BTC"))
                .setTapAction(tap)
                .build()
        }
    }
}

class BtcSparklineComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData {
        val bmp = HudChartBitmapRenderer.renderBtcSparkline(
            listOf(93000.0, 94200.0, 93800.0, 95100.0, 94900.0, 96450.0),
            positive = true
        )
        return SmallImageComplicationData.Builder(
            SmallImage.Builder(Icon.createWithBitmap(bmp), SmallImageType.PHOTO).build(),
            plain("Minigráfico Bitcoin")
        ).build()
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val snap = WearTelemetryStore(applicationContext).getTelemetry()
        val history = snap.btc?.history24h.orEmpty()
        val positive = (snap.btc?.change24hPercent ?: 0.0) >= 0.0
        val bmp = HudChartBitmapRenderer.renderBtcSparkline(history, positive)
        return SmallImageComplicationData.Builder(
            SmallImage.Builder(Icon.createWithBitmap(bmp), SmallImageType.PHOTO).build(),
            plain("Minigráfico Bitcoin")
        )
            .setTapAction(openSectionIntent(applicationContext, WearMainActivity.SECTION_CRYPTO, 104))
            .build()
    }
}

class DynamicChartComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData {
        val bmp = HudChartBitmapRenderer.renderDynamicBarChart(
            com.duillio.jarvisglobalhud.shared.HudTelemetrySnapshot(),
            com.duillio.jarvisglobalhud.shared.ChartMode.DECORATIVE
        )
        return SmallImageComplicationData.Builder(
            SmallImage.Builder(Icon.createWithBitmap(bmp), SmallImageType.PHOTO).build(),
            plain("Gráfico Dinâmico HUD")
        ).build()
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val store = WearTelemetryStore(applicationContext)
        val snap = store.getTelemetry()
        val cfg = store.getConfig()
        val bmp = HudChartBitmapRenderer.renderDynamicBarChart(snap, cfg.chartMode)
        return SmallImageComplicationData.Builder(
            SmallImage.Builder(Icon.createWithBitmap(bmp), SmallImageType.PHOTO).build(),
            plain("Gráfico ${cfg.chartMode.displayName}")
        )
            .setTapAction(openSectionIntent(applicationContext, WearMainActivity.SECTION_GLOBAL, 105))
            .build()
    }
}

class RotatingTelemetryComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData {
        return ShortTextComplicationData.Builder(plain("CRESCENTE"), plain("Telemetria Rotativa"))
            .setTitle(plain("LUA"))
            .build()
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val store = WearTelemetryStore(applicationContext)
        val snap = store.getTelemetry()
        val cfg = store.getConfig()
        val metrics = cfg.enabledRotationMetrics.ifEmpty { listOf(RotationMetric.MOON_PHASE) }
        val idx = store.nextRotationIndex(metrics.size)
        val metric = metrics[idx]

        val (title, value) = when (metric) {
            RotationMetric.BTC -> "BTC" to (snap.btc?.let { HudFormatters.formatCompactUsd(it.priceUsd) } ?: "--")
            RotationMetric.ETH -> "ETH" to (snap.eth?.let { HudFormatters.formatCompactUsd(it.priceUsd) } ?: "--")
            RotationMetric.SOL -> "SOL" to (snap.sol?.let { HudFormatters.formatCompactUsd(it.priceUsd) } ?: "--")
            RotationMetric.USD_BRL -> "USD/BRL" to (snap.usdBrl?.let { HudFormatters.formatBrlCompact(it.bid) } ?: "--")
            RotationMetric.TEMPERATURE -> (snap.weather?.cityName ?: "CLIMA") to (snap.weather?.let { HudFormatters.formatTemperature(it.temperatureC) } ?: "--°C")
            RotationMetric.RAIN_PROB -> "CHUVA" to (snap.weather?.let { "${it.rainProbabilityPercent}%" } ?: "--%")
            RotationMetric.MOON_PHASE -> {
                val moon = LunarCalculator.calculate(System.currentTimeMillis())
                "LUA ${moon.illuminationPercent}%" to moon.phaseNamePtBr
            }
        }

        val tap = openSectionIntent(applicationContext, WearMainActivity.SECTION_GLOBAL, 106)
        return if (request.complicationType == ComplicationType.LONG_TEXT) {
            LongTextComplicationData.Builder(plain("$title: $value"), plain("Telemetria Rotativa"))
                .setTapAction(tap)
                .build()
        } else {
            ShortTextComplicationData.Builder(plain(value), plain("Telemetria Rotativa"))
                .setTitle(plain(title))
                .setTapAction(tap)
                .build()
        }
    }
}

class SyncStatusComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData {
        return ShortTextComplicationData.Builder(plain("10:35"), plain("Sincronização"))
            .setTitle(plain("SYNC OK"))
            .build()
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val snap = WearTelemetryStore(applicationContext).getTelemetry()
        val title = when {
            snap.lastSyncEpochMs <= 0L -> "AGUARD."
            snap.phoneConnected -> "SYNC OK"
            else -> "OFFLINE"
        }
        val timeText = HudFormatters.formatTime(snap.lastSyncEpochMs)
        return ShortTextComplicationData.Builder(plain(timeText), plain("Status da sincronização"))
            .setTitle(plain(title))
            .setTapAction(openSectionIntent(applicationContext, WearMainActivity.SECTION_HOME, 107))
            .build()
    }
}
