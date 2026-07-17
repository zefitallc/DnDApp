package com.zef.dndapp.network.nearby

import android.content.Context
import android.util.Log
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.zef.dndapp.network.message.GameMessage
import com.zef.dndapp.network.protocol.JsonProtocol

class NearbyClientHelper(
    private val context: Context
) {
    private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(context)
    private var masterEndpointId: String? = null
    var onHostFound: (() -> Unit)? = null
    var onHostLost: (() -> Unit)? = null
    var onConnected: (() -> Unit)? = null
    var onDisconnected: (() -> Unit)? = null
    var onMessageReceived: ((GameMessage) -> Unit)? = null

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (masterEndpointId == null) {
                masterEndpointId = endpointId
                connectionsClient.requestConnection("DnD-Player", endpointId, connectionLifecycleCallback)
                onHostFound?.invoke()
            }
        }

        override fun onEndpointLost(endpointId: String) {
            if (endpointId == masterEndpointId) {
                masterEndpointId = null
                onHostLost?.invoke()
            }
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            connectionsClient.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (result.status.statusCode == ConnectionsStatusCodes.STATUS_OK) {
                onConnected?.invoke()
            }
        }

        override fun onDisconnected(endpointId: String) {
            masterEndpointId = null
            onDisconnected?.invoke()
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
                Log.e("NearbyClient", "Failed to decode message", e)
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    fun startDiscovery() {
        connectionsClient.startDiscovery(
            "com.zef.dndapp",
            endpointDiscoveryCallback,
            DiscoveryOptions.Builder()
                .setStrategy(Strategy.P2P_STAR)
                .build()
        )
    }

    fun sendMessage(message: GameMessage) {
        val id = masterEndpointId ?: return
        val json = JsonProtocol.encode(message)
        val bytes = json.toByteArray(Charsets.UTF_8)
        connectionsClient.sendPayload(id, Payload.fromBytes(bytes))
    }

    fun disconnect() {
        connectionsClient.stopDiscovery()
        connectionsClient.stopAllEndpoints()
        masterEndpointId = null
    }
}
