package com.zef.dndapp.network.client

import java.net.Socket

class GameClient {

    fun connect(
        ip: String,
        port: Int = 9999,
        onConnected: (Socket) -> Unit
    ) {

        Thread {

            try {

                val socket = Socket(ip, port)

                onConnected(socket)

            } catch (e: Exception) {
                e.printStackTrace()
            }

        }.start()
    }
}