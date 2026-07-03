package com.zef.dndapp.ui.theme.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zef.dndapp.domain.model.PlayerCharacterData
import com.zef.dndapp.domain.model.sheet.VariableDef
import com.zef.dndapp.domain.model.sheet.ValueDefinition
import com.zef.dndapp.network.discovery.DiscoveryServer
import com.zef.dndapp.network.discovery.NetworkUtils
import com.zef.dndapp.network.message.GameMessage
import com.zef.dndapp.network.server.GameServer
import com.zef.dndapp.viewmodel.MainViewModel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

@Composable
fun MasterScreen(
    mainViewModel: MainViewModel,
    onOpenValuesEditor: () -> Unit = {},
    onOpenNodeEditor: () -> Unit = {},
    onCreateTestCharacter: (definition: ValueDefinition, playerId: String) -> Unit = { _, _ -> },
    onViewPlayerSheet: (playerId: String) -> Unit = {},
    definitions: List<ValueDefinition> = emptyList(),
    onTestCharacterCanvas: ((String) -> Unit)? = null,
    onSaveSeedDefinition: ((ValueDefinition) -> Unit)? = null
) {
    val ip = remember { NetworkUtils.getLocalIpAddress() }
    var status by remember { mutableStateOf("Запуск сервера...") }
    val server = remember { GameServer() }
    val discoveryServer = remember { DiscoveryServer() }
    var lastMessage by remember { mutableStateOf("Нет сообщений") }
    var players by remember { mutableStateOf<List<String>>(emptyList()) }
    val sessionState by mainViewModel.sessionState.collectAsState()

    LaunchedEffect(Unit) {
        mainViewModel.setCharacterUpdateListener { playerId ->
            val data = mainViewModel.sessionState.value.characterData[playerId]
            if (data != null) {
                val json = Json.encodeToString(PlayerCharacterData.serializer(), data)
                server.broadcast(GameMessage("CHARACTER_UPDATE", playerId, json))
            }
        }

        server.startServer(
            onClientConnected = {
                status = "Игрок подключился!"
            },
            onClientDisconnected = {
                lastMessage = "Игрок отключился"
            },
            onMessageReceived = { message ->
                lastMessage = "${message.sender}: ${message.content}"
                when (message.type) {
                    "PLAYER_JOIN" -> {
                        if (!players.contains(message.sender)) {
                            players = players + message.sender
                        }
                        if (definitions.isNotEmpty()) {
                            val defJson = Json.encodeToString(ListSerializer(ValueDefinition.serializer()), definitions)
                            server.broadcast(GameMessage("DEFINITIONS_LIST", "master", defJson))
                        }
                    }
                    "CHARACTER_UPDATE" -> {
                        server.broadcast(message)
                        mainViewModel.applyCharacterUpdate(message.content)
                    }
                }
            }
        )
        discoveryServer.startBroadcast()
        status = "Хост на $ip:9999"
    }

    DisposableEffect(Unit) {
        onDispose {
            mainViewModel.setCharacterUpdateListener(null)
            server.stopServer()
            discoveryServer.stop()
        }
    }

    val seedDefinition = remember {
        fun fid(label: String) = label.lowercase().replace(Regex("[^a-zа-я0-9]"), "")
        ValueDefinition(
            id = UUID.randomUUID().toString(),
            name = "Тестовый персонаж",
            variables = listOf(
                VariableDef(id = fid("имя"), name = "Имя", defaultValue = "Бродяга"),
                VariableDef(id = fid("hp"), name = "HP", defaultValue = "20", min = "0", max = "999"),
                VariableDef(id = fid("мана"), name = "Мана", defaultValue = "10", min = "0", max = "999"),
                VariableDef(id = fid("класс"), name = "Класс", defaultValue = "Воин"),
                VariableDef(id = fid("уровень"), name = "Уровень", defaultValue = "1", min = "1", max = "20")
            )
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(status)
            Spacer(modifier = Modifier.height(16.dp))
            Text(lastMessage)
            Spacer(modifier = Modifier.height(24.dp))
            Text("Подключённые игроки")
            Spacer(modifier = Modifier.height(8.dp))
            if (players.isEmpty()) {
                Text("(нет)")
            } else {
                players.forEach { pid ->
                    val playerName = sessionState.players.find { it.id == pid }?.name ?: pid.take(8)
                    val hasSheet = sessionState.characterData.containsKey(pid)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(playerName, modifier = Modifier.weight(1f))
                        if (hasSheet) {
                            TextButton(onClick = { onViewPlayerSheet(pid) }) {
                                Text("Лист")
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedButton(onClick = onOpenValuesEditor) { Text("Значения") }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenNodeEditor) { Text("Механики (ноды)") }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    if (onTestCharacterCanvas != null) {
                        val playerId = UUID.randomUUID().toString()
                        val def = definitions.firstOrNull() ?: seedDefinition
                        if (definitions.isEmpty()) onSaveSeedDefinition?.invoke(def)
                        mainViewModel.createCharacterWithId(playerId, def)
                        onTestCharacterCanvas(playerId)
                    } else {
                        val playerId = UUID.randomUUID().toString()
                        onCreateTestCharacter(seedDefinition, playerId)
                    }
                }
            ) { Text("Тест персонажа") }
        }
    }
}
