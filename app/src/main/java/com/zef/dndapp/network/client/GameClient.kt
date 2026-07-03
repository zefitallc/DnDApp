package com.zef.dndapp.network.client

import com.zef.dndapp.network.message.GameMessage
import com.zef.dndapp.network.protocol.JsonProtocol
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.Socket

class GameClient {

    private var socket: Socket? = null
    private var writer: PrintWriter? = null
    private var isConnected = false

    fun connect(
        ip: String,
        port: Int = 9999,
        timeoutMs: Long = 5000,
        onConnected: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (isConnected) return

        Thread {
            try {
                socket = Socket()
                socket!!.connect(InetSocketAddress(ip, port), timeoutMs.toInt())
                writer = PrintWriter(socket!!.getOutputStream(), true)
                isConnected = true
                onConnected()
            } catch (e: Exception) {
                isConnected = false
                onError(e.message ?: "Connection failed")
                return@Thread
            }
        }.start()
    }

    fun startListening(
        onMessageReceived: (GameMessage) -> Unit = {},
        onDisconnected: () -> Unit = {}
    ) {
        Thread {
            try {
                val reader = BufferedReader(InputStreamReader(socket!!.getInputStream()))
                while (isConnected) {
                    val raw = reader.readLine()
                    if (raw != null) {
                        val message = JsonProtocol.decode(raw)
                        onMessageReceived(message)
                    } else {
                        break
                    }
                }
            } catch (_: Exception) {
            } finally {
                isConnected = false
                onDisconnected()
            }
        }.start()
    }

    fun sendMessage(message: GameMessage) {
        try {
            val raw = JsonProtocol.encode(message)
            writer?.println(raw)
            if (writer?.checkError() == true) {
                disconnect()
            }
        } catch (_: Exception) {
            disconnect()
        }
    }

    fun disconnect() {
        isConnected = false
        try { writer?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        writer = null
        socket = null
    }
}
