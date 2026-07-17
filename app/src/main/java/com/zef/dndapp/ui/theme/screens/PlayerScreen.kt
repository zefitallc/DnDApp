package com.zef.dndapp.ui.theme.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zef.dndapp.domain.model.PlayerCharacterData
import com.zef.dndapp.domain.model.sheet.ValueDefinition
import com.zef.dndapp.network.ConnectionMode
import com.zef.dndapp.network.client.GameClient
import com.zef.dndapp.network.discovery.DiscoveryClient
import com.zef.dndapp.network.message.GameMessage
import com.zef.dndapp.network.nearby.NearbyClientHelper
import com.zef.dndapp.viewmodel.MainViewModel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

@Composable
fun PlayerScreen(
    mainViewModel: MainViewModel,
    characterPlayerId: String? = null
) {
    val context = LocalContext.current
    var connectionMode by remember { mutableStateOf(ConnectionMode.LAN) }
    var foundHost by remember { mutableStateOf("Поиск...") }
    var status by remember { mutableStateOf("Не подключён") }
    val playerId = remember { characterPlayerId ?: UUID.randomUUID().toString() }
    val client = remember { GameClient() }
    val discoveryClient = remember { DiscoveryClient() }
    val nearbyClient = remember { NearbyClientHelper(context) }
    var lastMessage by remember { mutableStateOf("") }

    LaunchedEffect(connectionMode) {
        when (connectionMode) {
            ConnectionMode.LAN -> {
                discoveryClient.startListening { foundHost = it }
            }
            ConnectionMode.NEARBY -> {
                foundHost = "Поиск..."
                nearbyClient.onHostFound = { foundHost = "Найден мастер" }
                nearbyClient.onHostLost = { foundHost = "Мастер пропал..." }
                nearbyClient.startDiscovery()
            }
        }
    }

    DisposableEffect(connectionMode) {
        onDispose {
            mainViewModel.setCharacterUpdateListener(null)
            when (connectionMode) {
                ConnectionMode.LAN -> {
                    discoveryClient.stop()
                    client.disconnect()
                }
                ConnectionMode.NEARBY -> nearbyClient.disconnect()
            }
        }
    }

    val isSearching = foundHost == "Поиск..."
    val isConnecting = status == "Подключение..."
    val isConnected = status == "Подключено!"

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        BackgroundImage()
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = connectionMode == ConnectionMode.LAN,
                    onClick = { connectionMode = ConnectionMode.LAN },
                    label = { Text("LAN") }
                )
                FilterChip(
                    selected = connectionMode == ConnectionMode.NEARBY,
                    onClick = { connectionMode = ConnectionMode.NEARBY },
                    label = { Text("Nearby") }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text("Найден хост:")
            Spacer(modifier = Modifier.height(8.dp))
            Text(foundHost)
            Spacer(modifier = Modifier.height(16.dp))

            if (lastMessage.isNotEmpty()) {
                Text(lastMessage, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(8.dp))
            }

            Button(
                onClick = {
                    status = "Подключение..."
                    when (connectionMode) {
                        ConnectionMode.LAN -> {
                            client.connect(
                                ip = foundHost,
                                onConnected = {
                                    status = "Подключено!"
                                    mainViewModel.setCharacterUpdateListener { pid ->
                                        val data = mainViewModel.sessionState.value.characterData[pid]
                                        if (data != null) {
                                            val json = Json.encodeToString(PlayerCharacterData.serializer(), data)
                                            client.sendMessage(GameMessage("CHARACTER_UPDATE", pid, json))
                                        }
                                    }
                                    client.startListening(
                                        onMessageReceived = { msg ->
                                            lastMessage = "${msg.sender}: ${msg.content}"
                                            when (msg.type) {
                                                "CHARACTER_UPDATE" -> {
                                                    if (msg.sender != playerId) {
                                                        mainViewModel.applyCharacterUpdate(msg.content)
                                                    }
                                                }
                                                "DEFINITIONS_LIST" -> {
                                                    try {
                                                        val defs = Json.decodeFromString(ListSerializer(ValueDefinition.serializer()), msg.content)
                                                        mainViewModel.setAvailableDefinitions(defs)
                                                        lastMessage = "Получено ${defs.size} наборов значений"
                                                    } catch (e: Exception) {
                                                        lastMessage = "Ошибка разбора определений: ${e.message}"
                                                    }
                                                }
                                            }
                                        },
                                        onDisconnected = { status = "Отключён" }
                                    )
                                    client.sendMessage(
                                        GameMessage(type = "PLAYER_JOIN", sender = playerId, content = "Player")
                                    )
                                },
                                onError = { error -> status = "Ошибка: $error" }
                            )
                        }
                        ConnectionMode.NEARBY -> {
                            nearbyClient.onConnected = {
                                status = "Подключено!"
                                mainViewModel.setCharacterUpdateListener { pid ->
                                    val data = mainViewModel.sessionState.value.characterData[pid]
                                    if (data != null) {
                                        val json = Json.encodeToString(PlayerCharacterData.serializer(), data)
                                        nearbyClient.sendMessage(GameMessage("CHARACTER_UPDATE", pid, json))
                                    }
                                }
                                nearbyClient.sendMessage(
                                    GameMessage(type = "PLAYER_JOIN", sender = playerId, content = "Player")
                                )
                            }
                            nearbyClient.onDisconnected = { status = "Отключён" }
                            nearbyClient.onMessageReceived = { msg ->
                                lastMessage = "${msg.sender}: ${msg.content}"
                                when (msg.type) {
                                    "CHARACTER_UPDATE" -> {
                                        if (msg.sender != playerId) {
                                            mainViewModel.applyCharacterUpdate(msg.content)
                                        }
                                    }
                                    "DEFINITIONS_LIST" -> {
                                        try {
                                            val defs = Json.decodeFromString(ListSerializer(ValueDefinition.serializer()), msg.content)
                                            mainViewModel.setAvailableDefinitions(defs)
                                            lastMessage = "Получено ${defs.size} наборов значений"
                                        } catch (e: Exception) {
                                            lastMessage = "Ошибка разбора определений: ${e.message}"
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                enabled = !isSearching && !isConnecting && !isConnected
            ) {
                Text("Подключиться")
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(status)
        }
    }
}
