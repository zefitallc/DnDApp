package com.zef.dndapp.network.discovery

import java.net.DatagramPacket
import java.net.DatagramSocket

class DiscoveryClient {

    private val port = 8888
    @Volatile
    private var isRunning = false
    private var socket: DatagramSocket? = null

    fun startListening(onHostFound: (String) -> Unit = {}) {
        if (isRunning) return
        isRunning = true

        Thread {
            try {
                socket = DatagramSocket(port)
                socket!!.soTimeout = 1000
                val buffer = ByteArray(1024)

                while (isRunning) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        socket!!.receive(packet)
                        val message = String(packet.data, 0, packet.length)
                        if (message == "DND_HOST") {
                            val hostIp = packet.address.hostAddress
                            if (hostIp != null) {
                                onHostFound(hostIp)
                            }
                        }
                    } catch (_: java.net.SocketTimeoutException) {
                        // timeout для проверки isRunning
                    }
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
