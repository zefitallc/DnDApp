package com.zef.dndapp.network.discovery

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class DiscoveryServer {

    private val port = 8888

    fun startBroadcast() {

        Thread {

            try {

                val socket = DatagramSocket()

                socket.broadcast = true

                while (true) {

                    val message = "DND_HOST"

                    val data = message.toByteArray()

                    val packet = DatagramPacket(
                        data,
                        data.size,
                        InetAddress.getByName("255.255.255.255"),
                        port
                    )

                    socket.send(packet)

                    Thread.sleep(2000)
                }

            } catch (e: Exception) {
                e.printStackTrace()
            }

        }.start()
    }
}