package com.duillio.jarvisglobalhud.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TitleCard
import com.duillio.jarvisglobalhud.shared.ChartMode
import com.duillio.jarvisglobalhud.shared.HudFormatters
import com.duillio.jarvisglobalhud.shared.LunarCalculator
import com.duillio.jarvisglobalhud.wear.data.WearTelemetryStore
import com.duillio.jarvisglobalhud.wear.sync.WearDataLayerListenerService
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class WearMainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_SECTION = "section"
        const val SECTION_HOME = "home"
        const val SECTION_CRYPTO = "crypto"
        const val SECTION_WEATHER = "weather"
        const val SECTION_GLOBAL = "global"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialSection = intent?.getStringExtra(EXTRA_SECTION) ?: SECTION_HOME
        val store = WearTelemetryStore(applicationContext)

        setContent {
            MaterialTheme {
                JarvisWearApp(store = store, initialSection = initialSection)
            }
        }
    }
}

private val HudBg = Color(0xFF000000)
private val HudGold = Color(0xFFFF9E1B)
private val HudCyan = Color(0xFF00E5FF)
private val HudGreen = Color(0xFF2EE56B)
private val HudRed = Color(0xFFFF3B30)
private val HudCardBg = Color(0xFF0D1420)

@Composable
fun JarvisWearApp(store: WearTelemetryStore, initialSection: String) {
    val telemetry by store.telemetryFlow.collectAsState(initial = com.duillio.jarvisglobalhud.shared.HudTelemetrySnapshot())
    val config by store.configFlow.collectAsState(initial = com.duillio.jarvisglobalhud.shared.HudConfiguration())
    var section by remember { mutableStateOf(initialSection) }
    var syncStatusMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HudBg),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text(
                text = "JARVIS GLOBAL HUD",
                color = HudGold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }

        // Section selector chips
        item {
            Chip(
                onClick = {
                    section = when (section) {
                        WearMainActivity.SECTION_HOME -> WearMainActivity.SECTION_CRYPTO
                        WearMainActivity.SECTION_CRYPTO -> WearMainActivity.SECTION_WEATHER
                        WearMainActivity.SECTION_WEATHER -> WearMainActivity.SECTION_GLOBAL
                        else -> WearMainActivity.SECTION_HOME
                    }
                },
                label = {
                    val label = when (section) {
                        WearMainActivity.SECTION_CRYPTO -> "Cripto & Câmbio"
                        WearMainActivity.SECTION_WEATHER -> "Clima & Lua"
                        WearMainActivity.SECTION_GLOBAL -> "Hubs Globais"
                        else -> "Visão Geral"
                    }
                    Text("Módulo: $label", fontSize = 11.sp, color = HudCyan)
                },
                colors = ChipDefaults.chipColors(backgroundColor = HudCardBg),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (section == WearMainActivity.SECTION_HOME || section == WearMainActivity.SECTION_CRYPTO) {
            item {
                val btc = telemetry.btc
                TitleCard(
                    onClick = { section = WearMainActivity.SECTION_CRYPTO },
                    title = { Text("₿ BITCOIN (BTC)", color = HudGold, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    backgroundPainter = androidx.wear.compose.material.CardDefaults.cardBackgroundPainter(HudCardBg, HudCardBg)
                ) {
                    if (btc != null) {
                        Text(HudFormatters.formatUsdPrice(btc.priceUsd), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(
                            HudFormatters.formatChangePercent(btc.change24hPercent),
                            color = if (btc.change24hPercent >= 0) HudGreen else HudRed,
                            fontSize = 12.sp
                        )
                    } else {
                        Text("Aguardando sincronização", color = Color.Gray, fontSize = 11.sp)
                    }
                }
            }
            item {
                val fx = telemetry.usdBrl
                TitleCard(
                    onClick = {},
                    title = { Text("$ DÓLAR USD/BRL", color = HudGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    backgroundPainter = androidx.wear.compose.material.CardDefaults.cardBackgroundPainter(HudCardBg, HudCardBg)
                ) {
                    if (fx != null) {
                        Text(HudFormatters.formatBrlRate(fx.bid), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            HudFormatters.formatChangePercent(fx.changePercent),
                            color = if (fx.changePercent >= 0) HudGreen else HudRed,
                            fontSize = 11.sp
                        )
                    } else {
                        Text("Aguardando sincronização", color = Color.Gray, fontSize = 11.sp)
                    }
                }
            }
            if (section == WearMainActivity.SECTION_CRYPTO) {
                telemetry.eth?.let { eth ->
                    item {
                        TitleCard(
                            onClick = {},
                            title = { Text("ETH (Ethereum)", color = HudCyan, fontSize = 11.sp) },
                            backgroundPainter = androidx.wear.compose.material.CardDefaults.cardBackgroundPainter(HudCardBg, HudCardBg)
                        ) {
                            Text("${HudFormatters.formatUsdPrice(eth.priceUsd)} • ${HudFormatters.formatChangePercent(eth.change24hPercent)}", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
                telemetry.sol?.let { sol ->
                    item {
                        TitleCard(
                            onClick = {},
                            title = { Text("SOL (Solana)", color = HudCyan, fontSize = 11.sp) },
                            backgroundPainter = androidx.wear.compose.material.CardDefaults.cardBackgroundPainter(HudCardBg, HudCardBg)
                        ) {
                            Text("${HudFormatters.formatUsdPrice(sol.priceUsd)} • ${HudFormatters.formatChangePercent(sol.change24hPercent)}", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        if (section == WearMainActivity.SECTION_HOME || section == WearMainActivity.SECTION_WEATHER) {
            item {
                val w = telemetry.weather
                TitleCard(
                    onClick = { section = WearMainActivity.SECTION_WEATHER },
                    title = { Text("CLIMA • ${w?.cityName ?: config.cityName}", color = HudCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    backgroundPainter = androidx.wear.compose.material.CardDefaults.cardBackgroundPainter(HudCardBg, HudCardBg)
                ) {
                    if (w != null) {
                        Text("${HudFormatters.formatTemperature(w.temperatureC)} • Chuva ${w.rainProbabilityPercent}%", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("${w.conditionText} (${w.tempMinC.toInt()}°/${w.tempMaxC.toInt()}°)", color = Color(0xFFB0C4D8), fontSize = 11.sp)
                    } else {
                        Text("Sem dados meteorológicos", color = Color.Gray, fontSize = 11.sp)
                    }
                }
            }
            item {
                val moon = LunarCalculator.calculate(System.currentTimeMillis())
                TitleCard(
                    onClick = {},
                    title = { Text("FASE LUNAR", color = HudGold, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    backgroundPainter = androidx.wear.compose.material.CardDefaults.cardBackgroundPainter(HudCardBg, HudCardBg)
                ) {
                    Text("${moon.symbol} ${moon.phaseNamePtBr} (${moon.illuminationPercent}%)", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        if (section == WearMainActivity.SECTION_GLOBAL) {
            item {
                val fmt = DateTimeFormatter.ofPattern("HH:mm")
                val hubs = listOf(
                    "São Paulo" to "America/Sao_Paulo",
                    "Nova York" to "America/New_York",
                    "Londres" to "Europe/London",
                    "Dubai" to "Asia/Dubai",
                    "Tóquio" to "Asia/Tokyo",
                    "Singapura" to "Asia/Singapore",
                    "Sydney" to "Australia/Sydney"
                )
                TitleCard(
                    onClick = {},
                    title = { Text("HUBS GLOBAIS", color = HudCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    backgroundPainter = androidx.wear.compose.material.CardDefaults.cardBackgroundPainter(HudCardBg, HudCardBg)
                ) {
                    Column {
                        hubs.forEach { (city, tz) ->
                            val t = ZonedDateTime.now(ZoneId.of(tz)).format(fmt)
                            Text("$city: $t", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }
            item {
                Chip(
                    onClick = {
                        scope.launch {
                            val modes = ChartMode.entries
                            val next = modes[(modes.indexOf(config.chartMode) + 1) % modes.size]
                            store.saveConfig(config.copy(chartMode = next))
                            WearDataLayerListenerService.requestAllComplicationUpdates(context)
                        }
                    },
                    label = { Text("Gráfico: ${config.chartMode.displayName}", fontSize = 11.sp) },
                    colors = ChipDefaults.chipColors(backgroundColor = HudCardBg),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Chip(
                onClick = {
                    scope.launch {
                        syncStatusMsg = "Solicitando..."
                        val ok = WearDataLayerListenerService.requestPhoneSync(context)
                        WearDataLayerListenerService.requestAllComplicationUpdates(context)
                        syncStatusMsg = if (ok) "Pedido enviado ao S25" else "Smartphone offline"
                    }
                },
                label = { Text("Sincronizar Agora", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold) },
                colors = ChipDefaults.chipColors(backgroundColor = HudGold),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = syncStatusMsg ?: "Última sinc: ${HudFormatters.formatTime(telemetry.lastSyncEpochMs)}",
                color = Color(0xFF8E9AA8),
                fontSize = 10.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
