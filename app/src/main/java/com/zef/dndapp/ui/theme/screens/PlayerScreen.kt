package com.zef.dndapp.ui.theme.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zef.dndapp.domain.model.PlayerCharacterData
import com.zef.dndapp.domain.model.sheet.ValueDefinition
import com.zef.dndapp.network.client.GameClient
import com.zef.dndapp.network.discovery.DiscoveryClient
import com.zef.dndapp.network.message.GameMessage
import com.zef.dndapp.viewmodel.MainViewModel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

@Composable
fun PlayerScreen(
    mainViewModel: MainViewModel,
    characterPlayerId: String? = null
) {
    var foundHost by remember { mutableStateOf("Поиск...") }
    var status by remember { mutableStateOf("Не подключён") }
    val playerId = remember { characterPlayerId ?: UUID.randomUUID().toString() }
    val client = remember { GameClient() }
    val discoveryClient = remember { DiscoveryClient() }
    var lastMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        discoveryClient.startListening { foundHost = it }
    }

    DisposableEffect(Unit) {
        onDispose {
            mainViewModel.setCharacterUpdateListener(null)
            discoveryClient.stop()
            client.disconnect()
        }
    }

    val isSearching = foundHost == "Поиск..."
    val isConnecting = status == "Подключение..."

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Найден хост:")
            Spacer(modifier = Modifier.height(8.dp))
            Text(foundHost)
            Spacer(modifier = Modifier.height(16.dp))

            if (lastMessage.isNotEmpty()) {
                Text(lastMessage, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(8.dp))
            }

            val isConnected = status == "Подключено!"

            Button(
                onClick = {
                    status = "Подключение..."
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
                                            val defs = Json.decodeFromString(ListSerializer(ValueDefinition.serializer()), msg.content)
                                            mainViewModel.setAvailableDefinitions(defs)
                                            lastMessage = "Получено ${defs.size} наборов значений"
                                        }
                                    }
                                },
                                onDisconnected = {
                                    status = "Отключён"
                                }
                            )
                            client.sendMessage(
                                GameMessage(
                                    type = "PLAYER_JOIN",
                                    sender = playerId,
                                    content = "Player"
                                )
                            )
                        },
                        onError = { error ->
                            status = "Ошибка: $error"
                        }
                    )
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
