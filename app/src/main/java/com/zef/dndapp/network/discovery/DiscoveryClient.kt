package com.zef.dndapp.network.discovery

import java.net.DatagramPacket
import java.net.DatagramSocket

class DiscoveryClient {

    private val port = 8888

    fun startListening(
        onHostFound: (String) -> Unit
    ) {

        Thread {

            try {

                val socket = DatagramSocket(port)

                val buffer = ByteArray(1024)

                while (true) {

                    val packet = DatagramPacket(
                        buffer,
                        buffer.size
                    )

                    socket.receive(packet)

                    val message = String(
                        packet.data,
                        0,
                        packet.length
                    )

                    if (message == "DND_HOST") {

                        val hostIp = packet.address.hostAddress

                        if (hostIp != null) {
                            onHostFound(hostIp)
                        }
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
            }

        }.start()
    }
}