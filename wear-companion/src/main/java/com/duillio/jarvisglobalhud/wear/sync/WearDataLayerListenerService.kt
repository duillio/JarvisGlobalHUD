package com.duillio.jarvisglobalhud.wear.sync

import android.content.ComponentName
import android.content.Context
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.duillio.jarvisglobalhud.shared.DataLayerContract
import com.duillio.jarvisglobalhud.shared.HudConfiguration
import com.duillio.jarvisglobalhud.shared.HudTelemetrySnapshot
import com.duillio.jarvisglobalhud.wear.complications.BtcComplicationService
import com.duillio.jarvisglobalhud.wear.complications.BtcSparklineComplicationService
import com.duillio.jarvisglobalhud.wear.complications.DynamicChartComplicationService
import com.duillio.jarvisglobalhud.wear.complications.RotatingTelemetryComplicationService
import com.duillio.jarvisglobalhud.wear.complications.SyncStatusComplicationService
import com.duillio.jarvisglobalhud.wear.complications.UsdComplicationService
import com.duillio.jarvisglobalhud.wear.complications.WeatherComplicationService
import com.duillio.jarvisglobalhud.wear.data.WearTelemetryStore
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json

class WearDataLayerListenerService : WearableListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        val store = WearTelemetryStore(applicationContext)
        for (event in dataEvents) {
            if (event.type != DataEvent.TYPE_CHANGED) continue
            val path = event.dataItem.uri.path ?: continue
            val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
            val payload = dataMap.getString(DataLayerContract.KEY_PAYLOAD_JSON) ?: continue

            scope.launch {
                when (path) {
                    DataLayerContract.PATH_TELEMETRY -> {
                        runCatching { json.decodeFromString<HudTelemetrySnapshot>(payload) }
                            .onSuccess { snapshot ->
                                store.saveTelemetry(snapshot.copy(phoneConnected = true, offlineMode = false))
                                requestAllComplicationUpdates(applicationContext)
                            }
                    }
                    DataLayerContract.PATH_CONFIG -> {
                        runCatching { json.decodeFromString<HudConfiguration>(payload) }
                            .onSuccess { config ->
                                store.saveConfig(config)
                                requestAllComplicationUpdates(applicationContext)
                            }
                    }
                }
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path == DataLayerContract.PATH_PING) {
            scope.launch {
                runCatching {
                    Wearable.getMessageClient(applicationContext)
                        .sendMessage(messageEvent.sourceNodeId, DataLayerContract.PATH_ACK, "ok".toByteArray())
                        .await()
                }
            }
        }
    }

    companion object {
        fun requestAllComplicationUpdates(context: Context) {
            val services = listOf(
                WeatherComplicationService::class.java,
                UsdComplicationService::class.java,
                BtcComplicationService::class.java,
                BtcSparklineComplicationService::class.java,
                DynamicChartComplicationService::class.java,
                RotatingTelemetryComplicationService::class.java,
                SyncStatusComplicationService::class.java
            )
            services.forEach { cls ->
                runCatching {
                    ComplicationDataSourceUpdateRequester.create(
                        context,
                        ComponentName(context, cls)
                    ).requestUpdateAll()
                }
            }
        }

        suspend fun requestPhoneSync(context: Context): Boolean {
            return runCatching {
                val nodes = Wearable.getNodeClient(context).connectedNodes.await()
                if (nodes.isEmpty()) return false
                val msgClient = Wearable.getMessageClient(context)
                nodes.forEach { node ->
                    msgClient.sendMessage(node.id, DataLayerContract.PATH_SYNC_REQUEST, ByteArray(0)).await()
                }
                true
            }.getOrDefault(false)
        }
    }
}
