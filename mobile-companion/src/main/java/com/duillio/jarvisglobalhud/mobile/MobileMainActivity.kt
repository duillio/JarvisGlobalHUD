package com.duillio.jarvisglobalhud.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duillio.jarvisglobalhud.mobile.data.MobileHudStore
import com.duillio.jarvisglobalhud.mobile.sync.ConnectedWatchNode
import com.duillio.jarvisglobalhud.mobile.sync.HudNotificationManager
import com.duillio.jarvisglobalhud.mobile.sync.MobileDataLayerClient
import com.duillio.jarvisglobalhud.mobile.sync.TelemetrySyncWorker
import com.duillio.jarvisglobalhud.shared.AnimationLevel
import com.duillio.jarvisglobalhud.shared.ChartMode
import com.duillio.jarvisglobalhud.shared.HudConfiguration
import com.duillio.jarvisglobalhud.shared.HudFormatters
import com.duillio.jarvisglobalhud.shared.HudTelemetrySnapshot
import com.duillio.jarvisglobalhud.shared.HudTheme
import com.duillio.jarvisglobalhud.shared.SecondaryTimezone
import kotlinx.coroutines.launch

class MobileMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HudNotificationManager.ensureChannel(applicationContext)
        TelemetrySyncWorker.schedulePeriodic(applicationContext, 15L)

        val store = MobileHudStore(applicationContext)
        val dataLayer = MobileDataLayerClient(applicationContext)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF05080F),
                    surface = Color(0xFF0B121F),
                    primary = Color(0xFFFF9E1B),
                    secondary = Color(0xFF00E5FF)
                )
            ) {
                JarvisMobileCompanionApp(store = store, dataLayer = dataLayer)
            }
        }
    }
}

@Composable
fun JarvisMobileCompanionApp(store: MobileHudStore, dataLayer: MobileDataLayerClient) {
    val telemetry by store.telemetryFlow.collectAsState(initial = HudTelemetrySnapshot())
    val config by store.configFlow.collectAsState(initial = HudConfiguration())
    val logs by store.logsFlow.collectAsState(initial = emptyList())
    var selectedTab by remember { mutableIntStateOf(0) }
    var connectedWatches by remember { mutableStateOf<List<ConnectedWatchNode>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(Unit) {
        connectedWatches = dataLayer.getConnectedWatches()
    }

    val primaryColor = Color(config.theme.primaryHex)
    val accentColor = Color(config.theme.accentHex)

    Scaffold(
        containerColor = Color(0xFF05080F),
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0B121F)) {
                listOf("HUD", "Temas", "APIs & Alertas", "Logs").forEachIndexed { idx, title ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Text(if (selectedTab == idx) "◆" else "◇", color = if (selectedTab == idx) primaryColor else Color.Gray) },
                        label = { Text(title, fontSize = 11.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "JARVIS GLOBAL HUD",
                color = primaryColor,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
            Text(
                text = "Galaxy Watch 8 Companion • ${if (connectedWatches.isNotEmpty()) "Conectado: ${connectedWatches.first().displayName}" else "Relógio não pareado"}",
                color = if (connectedWatches.isNotEmpty()) Color(0xFF2EE56B) else Color(0xFF8E9AA8),
                fontSize = 12.sp
            )

            when (selectedTab) {
                0 -> DashboardTab(
                    telemetry = telemetry,
                    config = config,
                    primaryColor = primaryColor,
                    accentColor = accentColor,
                    onManualSync = {
                        TelemetrySyncWorker.enqueueImmediate(context)
                        scope.launch {
                            connectedWatches = dataLayer.getConnectedWatches()
                        }
                    }
                )
                1 -> ThemeAndLayoutTab(
                    config = config,
                    onUpdate = { updated ->
                        scope.launch {
                            store.saveConfig(updated)
                            dataLayer.pushConfig(updated)
                            store.appendLog("Configuração enviada: tema=${updated.theme.displayName}, anim=${updated.animationLevel.displayName}")
                        }
                    }
                )
                2 -> ApisAndAlertsTab(
                    config = config,
                    onUpdate = { updated ->
                        scope.launch {
                            store.saveConfig(updated)
                            dataLayer.pushConfig(updated)
                            TelemetrySyncWorker.schedulePeriodic(context, updated.cryptoRefreshMinutes.toLong())
                            store.appendLog("APIs/Alertas atualizados: cidade=${updated.cityName}")
                        }
                    }
                )
                3 -> LogsTab(
                    logs = logs,
                    watches = connectedWatches,
                    lastSyncEpochMs = telemetry.lastSyncEpochMs,
                    onRefreshNodes = {
                        scope.launch {
                            connectedWatches = dataLayer.getConnectedWatches()
                            store.appendLog("Verificação de nós Wear OS: ${connectedWatches.size} encontrado(s)")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DashboardTab(
    telemetry: HudTelemetrySnapshot,
    config: HudConfiguration,
    primaryColor: Color,
    accentColor: Color,
    onManualSync: () -> Unit
) {
    // Interactive circular Watch Face Preview
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0B121F)),
        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("PRÉVIA AO VIVO • ${config.theme.displayName}", color = primaryColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(210.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(color = Color.Black)
                    drawCircle(color = primaryColor, style = Stroke(width = 6f))
                    drawCircle(color = accentColor.copy(alpha = 0.45f), radius = size.minDimension * 0.43f, style = Stroke(width = 2f))
                    // Radar crosshairs
                    drawLine(accentColor.copy(alpha = 0.25f), Offset(size.width * 0.2f, size.height * 0.52f), Offset(size.width * 0.8f, size.height * 0.52f), 1.5f)
                    drawCircle(accentColor.copy(alpha = 0.3f), radius = size.minDimension * 0.18f, center = Offset(size.width * 0.5f, size.height * 0.52f), style = Stroke(1.5f))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("10:39", color = Color.White, fontSize = 30.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text("SÁB 12 DEZ", color = primaryColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "BTC ${telemetry.btc?.let { HudFormatters.formatCompactUsd(it.priceUsd) } ?: "--"}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${telemetry.weather?.let { HudFormatters.formatTemperature(it.temperatureC) } ?: "--°C"} • USD ${telemetry.usdBrl?.let { HudFormatters.formatBrlCompact(it.bid) } ?: "--"}",
                        color = accentColor,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("${telemetry.moon.symbol} ${telemetry.moon.phaseNamePtBr}", color = Color(0xFFB0C4D8), fontSize = 10.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onManualSync,
                colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("ATUALIZAR DADOS & SINCRONIZAR RELÓGIO", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }

    HudMetricCard("₿ Criptomoedas", primaryColor) {
        Text("BTC: ${telemetry.btc?.let { "${HudFormatters.formatUsdPrice(it.priceUsd)} (${HudFormatters.formatChangePercent(it.change24hPercent)})" } ?: "Aguardando coleta"}", color = Color.White, fontSize = 13.sp)
        Text("ETH: ${telemetry.eth?.let { "${HudFormatters.formatUsdPrice(it.priceUsd)} (${HudFormatters.formatChangePercent(it.change24hPercent)})" } ?: "--"}", color = Color(0xFFB0C4D8), fontSize = 12.sp)
        Text("SOL: ${telemetry.sol?.let { "${HudFormatters.formatUsdPrice(it.priceUsd)} (${HudFormatters.formatChangePercent(it.change24hPercent)})" } ?: "--"}", color = Color(0xFFB0C4D8), fontSize = 12.sp)
    }

    HudMetricCard("$ Câmbio & Meteorologia", accentColor) {
        Text("USD/BRL: ${telemetry.usdBrl?.let { "${HudFormatters.formatBrlRate(it.bid)} (${HudFormatters.formatChangePercent(it.changePercent)})" } ?: "Aguardando coleta"}", color = Color.White, fontSize = 13.sp)
        Text("Clima (${config.cityName}): ${telemetry.weather?.let { "${HudFormatters.formatTemperature(it.temperatureC)} • ${it.conditionText} • Chuva ${it.rainProbabilityPercent}%" } ?: "Aguardando coleta"}", color = Color(0xFFB0C4D8), fontSize = 12.sp)
        Text("Última atualização: ${HudFormatters.formatTime(telemetry.lastSyncEpochMs)}", color = Color(0xFF8E9AA8), fontSize = 11.sp)
    }
}

@Composable
private fun ThemeAndLayoutTab(config: HudConfiguration, onUpdate: (HudConfiguration) -> Unit) {
    HudMetricCard("Tema Visual (5 presets)", Color(config.theme.primaryHex)) {
        HudTheme.entries.forEach { t ->
            FilterChip(
                selected = config.theme == t,
                onClick = { onUpdate(config.copy(theme = t)) },
                label = { Text(t.displayName) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    HudMetricCard("Nível de Animação", Color(config.theme.accentHex)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimationLevel.entries.forEach { lvl ->
                FilterChip(
                    selected = config.animationLevel == lvl,
                    onClick = { onUpdate(config.copy(animationLevel = lvl)) },
                    label = { Text(lvl.displayName) }
                )
            }
        }
    }

    HudMetricCard("Gráfico Inferior & Fuso Secundário", Color(config.theme.primaryHex)) {
        ChartMode.entries.forEach { mode ->
            FilterChip(
                selected = config.chartMode == mode,
                onClick = { onUpdate(config.copy(chartMode = mode)) },
                label = { Text(mode.displayName) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryTimezone.entries.forEach { tz ->
                FilterChip(
                    selected = config.secondaryTimezone == tz,
                    onClick = { onUpdate(config.copy(secondaryTimezone = tz)) },
                    label = { Text(tz.label) }
                )
            }
        }
    }
}

@Composable
private fun ApisAndAlertsTab(config: HudConfiguration, onUpdate: (HudConfiguration) -> Unit) {
    var cityInput by remember(config.cityName) { mutableStateOf(config.cityName) }
    var radarUrl by remember(config.radarTokensBaseUrl) { mutableStateOf(config.radarTokensBaseUrl) }
    var vemChuvaUrl by remember(config.vemChuvaBaseUrl) { mutableStateOf(config.vemChuvaBaseUrl) }

    HudMetricCard("Localização Meteorológica", Color(0xFF00E5FF)) {
        OutlinedTextField(
            value = cityInput,
            onValueChange = { cityInput = it },
            label = { Text("Cidade") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = config.cityName == "Assis-SP",
                onClick = { onUpdate(config.copy(cityName = "Assis-SP", cityLatitude = -22.6619, cityLongitude = -50.4122)) },
                label = { Text("Assis-SP") }
            )
            FilterChip(
                selected = config.cityName == "São Paulo-SP",
                onClick = { onUpdate(config.copy(cityName = "São Paulo-SP", cityLatitude = -23.5505, cityLongitude = -46.6333)) },
                label = { Text("São Paulo") }
            )
        }
    }

    HudMetricCard("Notificações Inteligentes", Color(0xFFFF9E1B)) {
        AlertToggleRow("Variação BTC ±5% (24h)", config.alerts.cryptoMove5PctEnabled) {
            onUpdate(config.copy(alerts = config.alerts.copy(cryptoMove5PctEnabled = it)))
        }
        AlertToggleRow("Alta probabilidade de chuva (≥70%)", config.alerts.weatherRainAlertEnabled) {
            onUpdate(config.copy(alerts = config.alerts.copy(weatherRainAlertEnabled = it)))
        }
        AlertToggleRow("Alerta de tempestade", config.alerts.stormAlertEnabled) {
            onUpdate(config.copy(alerts = config.alerts.copy(stormAlertEnabled = it)))
        }
        AlertToggleRow("Bateria abaixo de 20%", config.alerts.lowBatteryAlertEnabled) {
            onUpdate(config.copy(alerts = config.alerts.copy(lowBatteryAlertEnabled = it)))
        }
        AlertToggleRow("Falha prolongada de sincronização", config.alerts.syncFailureAlertEnabled) {
            onUpdate(config.copy(alerts = config.alerts.copy(syncFailureAlertEnabled = it)))
        }
    }

    HudMetricCard("Integrações Opcionais (RadarTokens / VemChuva)", Color(0xFF00E5FF)) {
        OutlinedTextField(
            value = radarUrl,
            onValueChange = { radarUrl = it },
            label = { Text("URL Backend RadarTokens (opcional)") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = vemChuvaUrl,
            onValueChange = { vemChuvaUrl = it },
            label = { Text("URL Backend VemChuva (opcional)") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                onUpdate(config.copy(cityName = cityInput, radarTokensBaseUrl = radarUrl.trim(), vemChuvaBaseUrl = vemChuvaUrl.trim()))
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("SALVAR INTEGRAÇÕES")
        }
    }
}

@Composable
private fun LogsTab(
    logs: List<String>,
    watches: List<ConnectedWatchNode>,
    lastSyncEpochMs: Long,
    onRefreshNodes: () -> Unit
) {
    HudMetricCard("Estado da Conexão Wear OS", Color(0xFF2EE56B)) {
        Text("Última sincronização: ${HudFormatters.formatTime(lastSyncEpochMs)}", color = Color.White, fontSize = 12.sp)
        Text("Nós conectados: ${watches.joinToString { "${it.displayName} (${if (it.isNearby) "próximo" else "remoto"})" }.ifBlank { "Nenhum" }}", color = Color(0xFFB0C4D8), fontSize = 12.sp)
        Button(onClick = onRefreshNodes, modifier = Modifier.fillMaxWidth()) {
            Text("VERIFICAR CONEXÃO COM RELÓGIO")
        }
    }

    HudMetricCard("Logs de Comunicação", Color(0xFF00E5FF)) {
        if (logs.isEmpty()) {
            Text("Nenhum evento registrado ainda.", color = Color.Gray, fontSize = 12.sp)
        } else {
            logs.take(25).forEach { line ->
                Text(line, color = Color(0xFFD0DCE8), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun HudMetricCard(title: String, accent: Color, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0B121F)),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun AlertToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
