package com.duillio.jarvisglobalhud.mobile.sync

import android.content.Context
import com.duillio.jarvisglobalhud.shared.DataLayerContract
import com.duillio.jarvisglobalhud.shared.HudConfiguration
import com.duillio.jarvisglobalhud.shared.HudTelemetrySnapshot
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class ConnectedWatchNode(val id: String, val displayName: String, val isNearby: Boolean)

class MobileDataLayerClient(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun getConnectedWatches(): List<ConnectedWatchNode> {
        return runCatching {
            Wearable.getNodeClient(context).connectedNodes.await().map {
                ConnectedWatchNode(it.id, it.displayName, it.isNearby)
            }
        }.getOrDefault(emptyList())
    }

    suspend fun pushTelemetry(snapshot: HudTelemetrySnapshot): Boolean {
        return runCatching {
            val req = PutDataMapRequest.create(DataLayerContract.PATH_TELEMETRY).apply {
                dataMap.putString(DataLayerContract.KEY_PAYLOAD_JSON, json.encodeToString(snapshot))
                dataMap.putLong(DataLayerContract.KEY_TIMESTAMP, System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(req).await()
            true
        }.getOrDefault(false)
    }

    suspend fun pushConfig(config: HudConfiguration): Boolean {
        return runCatching {
            val req = PutDataMapRequest.create(DataLayerContract.PATH_CONFIG).apply {
                dataMap.putString(DataLayerContract.KEY_PAYLOAD_JSON, json.encodeToString(config))
                dataMap.putLong(DataLayerContract.KEY_TIMESTAMP, System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(req).await()
            true
        }.getOrDefault(false)
    }
}

class MobileWearableListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path == DataLayerContract.PATH_SYNC_REQUEST) {
            TelemetrySyncWorker.enqueueImmediate(applicationContext)
        }
    }
}
