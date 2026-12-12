package com.duillio.jarvisglobalhud.mobile.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.duillio.jarvisglobalhud.mobile.data.MobileHudStore
import com.duillio.jarvisglobalhud.mobile.network.HudApiRepository
import com.duillio.jarvisglobalhud.shared.AlertEvaluator
import com.duillio.jarvisglobalhud.shared.HudAlertEvent
import java.util.concurrent.TimeUnit

object HudNotificationManager {
    private const val CHANNEL_ID = "jarvis_hud_alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "JARVIS Global HUD Alertas",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alertas inteligentes de Bitcoin, clima severo e sincronização"
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    fun dispatchAlerts(context: Context, events: List<HudAlertEvent>) {
        if (events.isEmpty()) return
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = NotificationManagerCompat.from(context)
        events.forEach { ev ->
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(ev.title)
                .setContentText(ev.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(ev.message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            nm.notify(ev.dedupKey.hashCode(), notification)
        }
    }
}

class TelemetrySyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = MobileHudStore(applicationContext)
        val repo = HudApiRepository()
        val dataLayer = MobileDataLayerClient(applicationContext)

        val config = store.getConfig()
        val previous = store.getTelemetry()
        store.appendLog("Iniciando coleta de APIs (BTC/ETH/SOL, USD/BRL, ${config.cityName})...")

        val watches = dataLayer.getConnectedWatches()
        val updated = repo.fetchAll(config, previous).copy(phoneConnected = watches.isNotEmpty())
        store.saveTelemetry(updated)

        val pushed = dataLayer.pushTelemetry(updated)
        dataLayer.pushConfig(config)

        val alerts = alertEvaluator.evaluate(updated, config.alerts)
        HudNotificationManager.dispatchAlerts(applicationContext, alerts)

        val summary = buildString {
            append(if (updated.offlineMode) "OFFLINE (cache)" else "OK")
            updated.btc?.let { append(" • BTC $${it.priceUsd.toInt()}") }
            updated.usdBrl?.let { append(" • USD R$${"%.2f".format(it.bid)}") }
            updated.weather?.let { append(" • ${it.temperatureC.toInt()}°C/${it.rainProbabilityPercent}%") }
            append(" • Watch: ${if (watches.isNotEmpty() && pushed) watches.first().displayName else "desconectado"}")
        }
        store.appendLog(summary)
        return Result.success()
    }

    companion object {
        private val alertEvaluator = AlertEvaluator()
        private const val PERIODIC_NAME = "jarvis_hud_periodic_sync"
        private const val IMMEDIATE_NAME = "jarvis_hud_immediate_sync"

        fun schedulePeriodic(context: Context, intervalMinutes: Long = 15L) {
            val safeInterval = intervalMinutes.coerceAtLeast(15L)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<TelemetrySyncWorker>(safeInterval, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }

        fun enqueueImmediate(context: Context) {
            val req = OneTimeWorkRequestBuilder<TelemetrySyncWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_NAME,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }
}
