package com.zef.dndapp.network.discovery

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class DiscoveryServer {

    private val port = 8888
    @Volatile
    private var isRunning = false
    private var socket: DatagramSocket? = null

    fun startBroadcast() {
        if (isRunning) return
        isRunning = true

        Thread {
            try {
                socket = DatagramSocket()
                socket!!.broadcast = true
                val message = "DND_HOST"
                val data = message.toByteArray()
                val packet = DatagramPacket(
                    data, data.size,
                    InetAddress.getByName("255.255.255.255"),
                    port
                )
                while (isRunning) {
                    socket!!.send(packet)
                    Thread.sleep(2000)
                }
            } catch (_: Exception) {
            } finally {
                try { socket?.close() } catch (_: Exception) {}
            }
        }.start()
    }

    fun stop() {
        isRunning = false
        try { socket?.close() } catch (_: Exception) {}
    }
}
