package com.zef.dndapp.network.server

import com.zef.dndapp.network.message.GameMessage
import com.zef.dndapp.network.protocol.JsonProtocol
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException

class GameServer(
    private val port: Int = 9999
) {
    private var serverSocket: ServerSocket? = null
    private val clients = mutableListOf<ClientConnection>()
    private var isRunning = false

    data class ClientConnection(
        val socket: Socket,
        val writer: PrintWriter
    )

    fun startServer(
        onClientConnected: (Socket) -> Unit = {},
        onClientDisconnected: (Socket) -> Unit = {},
        onMessageReceived: (GameMessage) -> Unit = {}
    ) {
        if (isRunning) return
        isRunning = true

        Thread {
            try {
                serverSocket = ServerSocket(port)
                serverSocket!!.soTimeout = 1000

                while (isRunning) {
                    try {
                        val client = serverSocket!!.accept()
                        val writer = PrintWriter(client.getOutputStream(), true)
                        synchronized(clients) {
                            clients.add(ClientConnection(client, writer))
                        }
                        onClientConnected(client)
                        listenToClient(client, onClientDisconnected, onMessageReceived)
                    } catch (_: SocketTimeoutException) {
                        // timeout для проверки isRunning
                    }
                }
            } catch (e: Exception) {
                if (isRunning) e.printStackTrace()
            } finally {
                closeAll()
            }
        }.start()
    }

    private fun listenToClient(
        socket: Socket,
        onClientDisconnected: (Socket) -> Unit,
        onMessageReceived: (GameMessage) -> Unit
    ) {
        Thread {
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                while (isRunning) {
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
                synchronized(clients) {
                    clients.removeAll { it.socket == socket }
                }
                onClientDisconnected(socket)
                try { socket.close() } catch (_: Exception) {}
            }
        }.start()
    }

    fun broadcast(message: GameMessage) {
        val raw = JsonProtocol.encode(message)
        synchronized(clients) {
            val toRemove = mutableListOf<ClientConnection>()
            for (c in clients) {
                try {
                    c.writer.println(raw)
                    if (c.writer.checkError()) {
                        toRemove.add(c)
                    }
                } catch (_: Exception) {
                    toRemove.add(c)
                }
            }
            clients.removeAll(toRemove)
        }
    }

    fun stopServer() {
        isRunning = false
        try { serverSocket?.close() } catch (_: Exception) {}
    }

    private fun closeAll() {
        synchronized(clients) {
            for (c in clients) {
                try { c.writer.close() } catch (_: Exception) {}
                try { c.socket.close() } catch (_: Exception) {}
            }
            clients.clear()
        }
    }
}
