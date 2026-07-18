package com.zef.dndapp.ui.theme.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zef.dndapp.domain.model.PlayerCharacterData
import com.zef.dndapp.domain.model.node.NodeGraph
import com.zef.dndapp.domain.model.sheet.VariableDef
import com.zef.dndapp.domain.model.sheet.ValueDefinition
import com.zef.dndapp.network.ConnectionMode
import com.zef.dndapp.network.discovery.DiscoveryServer
import com.zef.dndapp.network.discovery.NetworkUtils
import com.zef.dndapp.network.message.GameMessage
import com.zef.dndapp.network.nearby.NearbyServerHelper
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
    val context = LocalContext.current
    var connectionMode by remember { mutableStateOf(ConnectionMode.LAN) }
    val ip = remember { NetworkUtils.getLocalIpAddress() }
    var status by remember { mutableStateOf("Запуск сервера...") }
    val server = remember { GameServer() }
    val discoveryServer = remember { DiscoveryServer() }
    val nearbyServer = remember { NearbyServerHelper(context) }
    var players by remember { mutableStateOf<List<String>>(emptyList()) }
    val sessionState by mainViewModel.sessionState.collectAsState()
    val savedSessions by mainViewModel.savedSessions.collectAsState()

    val darkBtnColors = ButtonDefaults.outlinedButtonColors(
        containerColor = Color.Black.copy(alpha = 0.35f),
        contentColor = Color.White
    )
    val darkBtnShape = RoundedCornerShape(12.dp)

    var graphDropdownExpanded by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showLoadDialog by remember { mutableStateOf(false) }
    var showPlayerSheetsDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    fun broadcastMessage(msg: GameMessage) {
        when (connectionMode) {
            ConnectionMode.LAN -> server.broadcast(msg)
            ConnectionMode.NEARBY -> nearbyServer.broadcast(msg)
        }
    }

    fun handleMessage(message: GameMessage) {
        when (message.type) {
            "PLAYER_JOIN" -> {
                if (!players.contains(message.sender)) {
                    players = players + message.sender
                }
                if (definitions.isNotEmpty()) {
                    val defJson = Json.encodeToString(ListSerializer(ValueDefinition.serializer()), definitions)
                    broadcastMessage(GameMessage("DEFINITIONS_LIST", "master", defJson))
                }
            }
            "CHARACTER_UPDATE" -> {
                broadcastMessage(message)
                mainViewModel.applyCharacterUpdate(message.content)
            }
        }
    }

    LaunchedEffect(connectionMode) {
        mainViewModel.setCharacterUpdateListener { playerId ->
            val data = mainViewModel.sessionState.value.characterData[playerId]
            if (data != null) {
                val json = Json.encodeToString(PlayerCharacterData.serializer(), data)
                broadcastMessage(GameMessage("CHARACTER_UPDATE", playerId, json))
            }
        }

        when (connectionMode) {
            ConnectionMode.LAN -> {
                server.startServer(
                    onClientConnected = { status = "Игрок подключился!" },
                    onClientDisconnected = { },
                    onMessageReceived = { handleMessage(it) }
                )
                discoveryServer.startBroadcast()
                status = "Хост на $ip:9999 (LAN)"
            }
            ConnectionMode.NEARBY -> {
                nearbyServer.onClientConnected = { status = "Игрок подключился!" }
                nearbyServer.onClientDisconnected = { }
                nearbyServer.onMessageReceived = { handleMessage(it) }
                nearbyServer.start()
                status = "Ожидание подключений (Nearby)..."
            }
        }
    }

    DisposableEffect(connectionMode) {
        onDispose {
            mainViewModel.setCharacterUpdateListener(null)
            when (connectionMode) {
                ConnectionMode.LAN -> {
                    server.stopServer()
                    discoveryServer.stop()
                }
                ConnectionMode.NEARBY -> nearbyServer.stop()
            }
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

    if (showPlayerSheetsDialog) {
        AlertDialog(
            onDismissRequest = { showPlayerSheetsDialog = false },
            title = { Text("Листы игроков") },
            text = {
                if (players.isEmpty()) {
                    Text("Нет подключённых игроков")
                } else {
                    Column {
                        players.forEach { pid ->
                            val playerName = sessionState.players.find { it.id == pid }?.name ?: pid.take(8)
                            val hasSheet = sessionState.characterData.containsKey(pid)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = hasSheet) {
                                        if (hasSheet) {
                                            onViewPlayerSheet(pid)
                                            showPlayerSheetsDialog = false
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(playerName, style = MaterialTheme.typography.bodyLarge)
                                    if (!hasSheet) {
                                        Text(
                                            "Нет данных персонажа",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (hasSheet) {
                                    Text("→", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (pid != players.last()) {
                                HorizontalDivider()
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlayerSheetsDialog = false }) { Text("Закрыть") }
            }
        )
    }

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
                    label = { Text("LAN") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Black.copy(alpha = 0.35f),
                        labelColor = Color.White
                    )
                )
                FilterChip(
                    selected = connectionMode == ConnectionMode.NEARBY,
                    onClick = { connectionMode = ConnectionMode.NEARBY },
                    label = { Text("Nearby") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Black.copy(alpha = 0.35f),
                        labelColor = Color.White
                    )
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(status)
            Spacer(modifier = Modifier.height(16.dp))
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
            Spacer(modifier = Modifier.height(8.dp))
            if (players.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showPlayerSheetsDialog = true },
                    colors = darkBtnColors,
                    shape = darkBtnShape
                ) { Text("Просмотр листов") }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val currentGraph = savedGraphs.find { it.id == sessionState.activeGraphId }
                Box {
                    OutlinedButton(
                        onClick = { graphDropdownExpanded = true },
                        colors = darkBtnColors,
                        shape = darkBtnShape,
                        modifier = Modifier.width(180.dp)
                    ) {
                        Text(currentGraph?.name ?: "Выберите граф", maxLines = 1)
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
                if (sessionState.isGameRunning) {
                    OutlinedButton(
                        onClick = { mainViewModel.stopGame() },
                        colors = darkBtnColors,
                        shape = darkBtnShape
                    ) { Text("⏹ Остановить") }
                } else {
                    OutlinedButton(
                        onClick = { mainViewModel.startGame() },
                        enabled = sessionState.activeGraphId != null,
                        colors = darkBtnColors,
                        shape = darkBtnShape
                    ) { Text("▶ Запустить") }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showSaveDialog = true }, colors = darkBtnColors, shape = darkBtnShape) { Text("Сохранить игру") }
                OutlinedButton(onClick = { showLoadDialog = true }, colors = darkBtnColors, shape = darkBtnShape) { Text("Загрузить игру") }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenValuesEditor, colors = darkBtnColors, shape = darkBtnShape) { Text("Значения") }
                OutlinedButton(onClick = onOpenNodeEditor, colors = darkBtnColors, shape = darkBtnShape) { Text("Механики (ноды)") }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    if (onTestCharacterCanvas != null) {
                        val playerId = UUID.randomUUID().toString()
                        val def = definitions.firstOrNull() ?: seedDefinition
                        if (definitions.isEmpty()) onSaveSeedDefinition?.invoke(def)
                        mainViewModel.createCharacterWithId(playerId, def, persist = false)
                        onTestCharacterCanvas(playerId)
                    } else {
                        val playerId = UUID.randomUUID().toString()
                        onCreateTestCharacter(seedDefinition, playerId)
                    }
                },
                colors = darkBtnColors,
                shape = darkBtnShape
            ) { Text("Тест персонажа") }
        }
    }
}
