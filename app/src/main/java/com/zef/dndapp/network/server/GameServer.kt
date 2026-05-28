package com.zef.dndapp.network.server

import java.net.ServerSocket
import java.net.Socket

class GameServer(
    private val port: Int = 9999
) {

    private var serverSocket: ServerSocket? = null

    fun startServer(
        onClientConnected: (Socket) -> Unit
    ) {

        Thread {

            try {

                serverSocket = ServerSocket(port)

                while (true) {

                    val client = serverSocket!!.accept()

                    onClientConnected(client)
                }

            } catch (e: Exception) {
                e.printStackTrace()
            }

        }.start()
    }

    fun stopServer() {
        serverSocket?.close()
    }
}