package com.zef.dndapp.ui.theme.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zef.dndapp.domain.model.PlayerCharacterData
import com.zef.dndapp.domain.model.node.NodeGraph
import com.zef.dndapp.domain.model.sheet.VariableDef
import com.zef.dndapp.domain.model.sheet.ValueDefinition
import com.zef.dndapp.network.discovery.DiscoveryServer
import com.zef.dndapp.network.discovery.NetworkUtils
import com.zef.dndapp.network.message.GameMessage
import com.zef.dndapp.network.server.GameServer
import com.zef.dndapp.viewmodel.MainViewModel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun MasterScreen(
    mainViewModel: MainViewModel,
    onOpenValuesEditor: () -> Unit = {},
    onOpenNodeEditor: () -> Unit = {},
    onCreateTestCharacter: (definition: ValueDefinition, playerId: String) -> Unit = { _, _ -> },
    onViewPlayerSheet: (playerId: String) -> Unit = {},
    definitions: List<ValueDefinition> = emptyList(),
    onTestCharacterCanvas: ((String) -> Unit)? = null,
    onSaveSeedDefinition: ((ValueDefinition) -> Unit)? = null,
    savedGraphs: List<NodeGraph> = emptyList()
) {
    val ip = remember { NetworkUtils.getLocalIpAddress() }
    var status by remember { mutableStateOf("Запуск сервера...") }
    val server = remember { GameServer() }
    val discoveryServer = remember { DiscoveryServer() }
    var lastMessage by remember { mutableStateOf("Нет сообщений") }
    var players by remember { mutableStateOf<List<String>>(emptyList()) }
    val sessionState by mainViewModel.sessionState.collectAsState()
    val savedSessions by mainViewModel.savedSessions.collectAsState()

    var graphDropdownExpanded by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showLoadDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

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

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Сохранить игру") },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it },
                    label = { Text("Название сохранения") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (saveName.isNotBlank()) {
                            mainViewModel.saveSession(saveName)
                            saveName = ""
                            showSaveDialog = false
                        }
                    }
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Отмена") }
            }
        )
    }

    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    if (showLoadDialog) {
        AlertDialog(
            onDismissRequest = { showLoadDialog = false },
            title = { Text("Загрузить игру") },
            text = {
                if (savedSessions.isEmpty()) {
                    Text("Нет сохранений")
                } else {
                    Column {
                        savedSessions.forEach { snap ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        mainViewModel.loadSession(snap.id)
                                        showLoadDialog = false
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(snap.name, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        dateFormat.format(Date(snap.timestamp)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { mainViewModel.deleteSession(snap.id) }) {
                                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (snap != savedSessions.last()) {
                                HorizontalDivider()
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLoadDialog = false }) { Text("Закрыть") }
            }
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

            Text("Активная механика", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(8.dp))
            Box {
                val currentGraph = savedGraphs.find { it.id == sessionState.activeGraphId }
                OutlinedButton(onClick = { graphDropdownExpanded = true }) {
                    Text(currentGraph?.name ?: "Выберите граф")
                }
                DropdownMenu(
                    expanded = graphDropdownExpanded,
                    onDismissRequest = { graphDropdownExpanded = false }
                ) {
                    savedGraphs.forEach { graph ->
                        DropdownMenuItem(
                            text = { Text(graph.name) },
                            onClick = {
                                mainViewModel.setActiveGraph(graph.id)
                                graphDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            if (sessionState.isGameRunning) {
                Text("Игра запущена", color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { mainViewModel.stopGame() }) {
                    Text("Остановить игру")
                }
            } else {
                Text("Игра остановлена")
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { mainViewModel.startGame() },
                    enabled = sessionState.activeGraphId != null
                ) {
                    Text("Запустить игру")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showSaveDialog = true }) { Text("Сохранить игру") }
                OutlinedButton(onClick = { showLoadDialog = true }) { Text("Загрузить игру") }
            }

            Spacer(modifier = Modifier.height(16.dp))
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
