package com.zef.dndapp.network.nearby

import android.content.Context
import android.util.Log
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.zef.dndapp.network.message.GameMessage
import com.zef.dndapp.network.protocol.JsonProtocol

class NearbyServerHelper(
    private val context: Context
) {
    private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(context)
    private val endpoints = mutableMapOf<String, String>()
    var onClientConnected: (() -> Unit)? = null
    var onClientDisconnected: ((String) -> Unit)? = null
    var onMessageReceived: ((GameMessage) -> Unit)? = null

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            connectionsClient.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (result.status.statusCode == ConnectionsStatusCodes.STATUS_OK) {
                endpoints[endpointId] = endpointId
                onClientConnected?.invoke()
            }
        }

        override fun onDisconnected(endpointId: String) {
            endpoints.remove(endpointId)
            onClientDisconnected?.invoke(endpointId)
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            val json = String(bytes, Charsets.UTF_8)
            try {
                val message = JsonProtocol.decode(json)
                onMessageReceived?.invoke(message)
            } catch (e: Exception) {
                Log.e("NearbyServer", "Failed to decode message", e)
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    fun start() {
        connectionsClient.startAdvertising(
            "DnD-Master",
            "com.zef.dndapp",
            connectionLifecycleCallback,
            AdvertisingOptions.Builder().setStrategy(Strategy.P2P_STAR).build()
        )
    }

    fun broadcast(message: GameMessage) {
        val json = JsonProtocol.encode(message)
        val bytes = json.toByteArray(Charsets.UTF_8)
        val payload = Payload.fromBytes(bytes)
        val deadEndpoints = mutableListOf<String>()
        for ((endpointId, _) in endpoints) {
            try {
                connectionsClient.sendPayload(endpointId, payload)
            } catch (e: Exception) {
                deadEndpoints.add(endpointId)
            }
        }
        for (id in deadEndpoints) {
            endpoints.remove(id)
        }
    }

    fun stop() {
        connectionsClient.stopAdvertising()
        connectionsClient.stopAllEndpoints()
        endpoints.clear()
    }
}
