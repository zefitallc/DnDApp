package com.zef.dndapp.viewmodel

import android.app.Application
import android.content.Intent
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zef.dndapp.data.repository.CharacterRepositoryImpl
import com.zef.dndapp.data.repository.NodeRepositoryImpl
import com.zef.dndapp.data.repository.SessionRepositoryImpl
import com.zef.dndapp.domain.interpreter.DebugCommand
import com.zef.dndapp.domain.interpreter.ExecutionLog
import com.zef.dndapp.domain.interpreter.NodeExecutionContext
import com.zef.dndapp.domain.dndscript.interpreter.PlayerInfo
import com.zef.dndapp.domain.interpreter.NodeGraphExecutor
import com.zef.dndapp.service.MechanicsService
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import com.zef.dndapp.domain.model.AppState
import com.zef.dndapp.domain.model.Player
import com.zef.dndapp.domain.model.PlacedField
import com.zef.dndapp.domain.model.PlayerCharacterData
import com.zef.dndapp.domain.model.SessionSnapshot
import com.zef.dndapp.domain.model.SessionState
import com.zef.dndapp.domain.model.UserRole
import com.zef.dndapp.domain.model.node.NodeGraph
import com.zef.dndapp.domain.model.node.NodeType
import com.zef.dndapp.domain.model.sheet.ValueDefinition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class MainViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val characterRepository = CharacterRepositoryImpl(application)
    private val nodeRepository = NodeRepositoryImpl(application)
    private val sessionRepository = SessionRepositoryImpl(application)

    private val _appState = MutableStateFlow(AppState())
    val appState: StateFlow<AppState> = _appState

    private val _sessionState = MutableStateFlow(SessionState())
    val sessionState: StateFlow<SessionState> = _sessionState

    private val _currentViewingDefinition = MutableStateFlow<ValueDefinition?>(null)
    val currentViewingDefinition: StateFlow<ValueDefinition?> = _currentViewingDefinition

    private val _availableDefinitions = MutableStateFlow<List<ValueDefinition>>(emptyList())
    val availableDefinitions: StateFlow<List<ValueDefinition>> = _availableDefinitions

    private val _currentGraph = MutableStateFlow<NodeGraph?>(null)
    val currentGraph: StateFlow<NodeGraph?> = _currentGraph

    private val _executionLog = MutableStateFlow<List<ExecutionLog>>(emptyList())
    val executionLog: StateFlow<List<ExecutionLog>> = _executionLog

    private val _savedSessions = MutableStateFlow<List<SessionSnapshot>>(emptyList())
    val savedSessions: StateFlow<List<SessionSnapshot>> = _savedSessions

    private val executor = NodeGraphExecutor()

    private val transientCharacterIds = mutableSetOf<String>()

    private var onCharacterUpdateSend: ((String) -> Unit)? = null

    private var gameJob: Job? = null

    fun setCharacterUpdateListener(listener: ((String) -> Unit)?) {
        onCharacterUpdateSend = listener
    }

    fun applyCharacterUpdate(jsonContent: String) {
        try {
            val data = Json.decodeFromString<PlayerCharacterData>(jsonContent)
            val current = _sessionState.value
            val isMaster = _appState.value.role == UserRole.MASTER
            if (!isMaster && !current.characterData.containsKey(data.playerId)) {
                Log.w("MainViewModel", "Ignored CHARACTER_UPDATE for unknown player ${data.playerId}")
                return
            }
            val hasPlayer = current.players.any { it.id == data.playerId }
            _sessionState.value = current.copy(
                players = if (isMaster && !hasPlayer) current.players + Player(id = data.playerId, name = data.fieldValues["имя"] ?: data.fieldValues["name"] ?: "Игрок") else current.players,
                characterData = current.characterData + (data.playerId to data)
            )
            saveCharacter(data.playerId)
            for ((fieldId, value) in data.fieldValues) {
                triggerGameEvents(fieldId, value)
            }
        } catch (e: Exception) {
            Log.e("MainViewModel", "applyCharacterUpdate failed", e)
        }
    }

    init {
        loadCharacters()
        loadSavedSessions()
    }

    private fun loadCharacters() {
        viewModelScope.launch {
            val chars = characterRepository.getAllCharacters()
            val dataMap = chars.associateBy { it.playerId }
            val players = chars.map { Player(id = it.playerId, name = it.fieldValues["имя"] ?: it.fieldValues["name"] ?: "Персонаж") }
            _sessionState.value = _sessionState.value.copy(characterData = dataMap, players = players)
        }
    }

    private fun saveCharacter(playerId: String) {
        if (playerId in transientCharacterIds) return
        val data = _sessionState.value.characterData[playerId] ?: return
        viewModelScope.launch {
            try {
                characterRepository.saveCharacter(data)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Failed to save character $playerId", e)
            }
        }
    }

    fun setRole(role: UserRole) {
        _appState.value = _appState.value.copy(role = role)
    }

    fun createCharacterWithId(playerId: String, definition: ValueDefinition, playerName: String = "Персонаж", persist: Boolean = true): PlayerCharacterData {
        val defaults = definition.variables.associate { it.id to it.defaultValue }
        val mins = definition.variables.mapNotNull { v -> v.min.toIntOrNull()?.let { v.id to it } } .toMap()
        val maxs = definition.variables.mapNotNull { v -> v.max.toIntOrNull()?.let { v.id to it } } .toMap()
        val data = PlayerCharacterData(
            playerId = playerId,
            definitionId = definition.id,
            fieldValues = defaults,
            fieldMin = mins,
            fieldMax = maxs
        )
        val player = Player(id = playerId, name = playerName)
        val current = _sessionState.value
        _sessionState.value = current.copy(
            players = if (current.players.none { it.id == playerId }) current.players + player else current.players,
            characterData = current.characterData + (playerId to data)
        )
        if (persist) saveCharacter(playerId) else transientCharacterIds.add(playerId)
        return data
    }

    fun createCharacterFromTemplate(definition: ValueDefinition, playerName: String = "Персонаж"): PlayerCharacterData {
        val playerId = java.util.UUID.randomUUID().toString()
        val defaults = definition.variables.associate { it.id to it.defaultValue }
        val mins = definition.variables.mapNotNull { v -> v.min.toIntOrNull()?.let { v.id to it } }.toMap()
        val maxs = definition.variables.mapNotNull { v -> v.max.toIntOrNull()?.let { v.id to it } }.toMap()
        val data = PlayerCharacterData(
            playerId = playerId,
            definitionId = definition.id,
            fieldValues = defaults,
            fieldMin = mins,
            fieldMax = maxs
        )
        val player = Player(id = playerId, name = playerName)
        val current = _sessionState.value
        _sessionState.value = current.copy(
            players = if (current.players.none { it.id == playerId }) current.players + player else current.players,
            characterData = current.characterData + (playerId to data)
        )
        saveCharacter(playerId)
        return data
    }

    fun updateCharacterField(playerId: String, definitionId: String, fieldId: String, value: String) {
        val currentData = _sessionState.value.characterData
        val playerData = currentData[playerId]
            ?: PlayerCharacterData(playerId = playerId, definitionId = definitionId)
        val newData = playerData.copy(
            fieldValues = playerData.fieldValues + (fieldId to value)
        )
        _sessionState.value = _sessionState.value.copy(
            characterData = currentData + (playerId to newData)
        )
        saveCharacter(playerId)
        triggerEvents(fieldId, value)
        onCharacterUpdateSend?.invoke(playerId)
    }

    fun updateCharacterMin(playerId: String, definitionId: String, fieldId: String, value: Int) {
        val currentData = _sessionState.value.characterData
        val playerData = currentData[playerId]
            ?: PlayerCharacterData(playerId = playerId, definitionId = definitionId)
        val newData = playerData.copy(
            fieldMin = playerData.fieldMin + (fieldId to value)
        )
        _sessionState.value = _sessionState.value.copy(
            characterData = currentData + (playerId to newData)
        )
        saveCharacter(playerId)
        onCharacterUpdateSend?.invoke(playerId)
    }

    fun updateCharacterMax(playerId: String, definitionId: String, fieldId: String, value: Int) {
        val currentData = _sessionState.value.characterData
        val playerData = currentData[playerId]
            ?: PlayerCharacterData(playerId = playerId, definitionId = definitionId)
        val newData = playerData.copy(
            fieldMax = playerData.fieldMax + (fieldId to value)
        )
        _sessionState.value = _sessionState.value.copy(
            characterData = currentData + (playerId to newData)
        )
        saveCharacter(playerId)
    }

    fun updateCharacterDefinition(playerId: String, definitionId: String) {
        val currentData = _sessionState.value.characterData
        val playerData = currentData[playerId] ?: return
        val newData = playerData.copy(definitionId = definitionId)
        _sessionState.value = _sessionState.value.copy(
            characterData = currentData + (playerId to newData)
        )
        saveCharacter(playerId)
    }

    fun addPlacedField(playerId: String, variableId: String, x: Float, y: Float) {
        val currentData = _sessionState.value.characterData
        val playerData = currentData[playerId] ?: return
        if (playerData.placedFields.any { it.variableId == variableId }) return
        val newData = playerData.copy(
            placedFields = playerData.placedFields + PlacedField(variableId = variableId, x = x, y = y)
        )
        _sessionState.value = _sessionState.value.copy(
            characterData = currentData + (playerId to newData)
        )
        saveCharacter(playerId)
        onCharacterUpdateSend?.invoke(playerId)
    }

    fun movePlacedField(playerId: String, variableId: String, dx: Float, dy: Float) {
        val currentData = _sessionState.value.characterData
        val playerData = currentData[playerId] ?: return
        val newFields = playerData.placedFields.map {
            if (it.variableId == variableId) it.copy(x = it.x + dx, y = it.y + dy) else it
        }
        val newData = playerData.copy(placedFields = newFields)
        _sessionState.value = _sessionState.value.copy(
            characterData = currentData + (playerId to newData)
        )
        saveCharacter(playerId)
        onCharacterUpdateSend?.invoke(playerId)
    }

    fun resizePlacedField(playerId: String, variableId: String, customWidth: Float, customHeight: Float) {
        val currentData = _sessionState.value.characterData
        val playerData = currentData[playerId] ?: return
        val newFields = playerData.placedFields.map {
            if (it.variableId == variableId) it.copy(customWidth = customWidth, customHeight = customHeight) else it
        }
        val newData = playerData.copy(placedFields = newFields)
        _sessionState.value = _sessionState.value.copy(
            characterData = currentData + (playerId to newData)
        )
        saveCharacter(playerId)
        onCharacterUpdateSend?.invoke(playerId)
    }

    fun removePlacedField(playerId: String, variableId: String) {
        val currentData = _sessionState.value.characterData
        val playerData = currentData[playerId] ?: return
        val newData = playerData.copy(
            placedFields = playerData.placedFields.filter { it.variableId != variableId }
        )
        _sessionState.value = _sessionState.value.copy(
            characterData = currentData + (playerId to newData)
        )
        saveCharacter(playerId)
        onCharacterUpdateSend?.invoke(playerId)
    }

    fun togglePinPlacedField(playerId: String, variableId: String) {
        val currentData = _sessionState.value.characterData
        val playerData = currentData[playerId] ?: return
        val newFields = playerData.placedFields.map {
            if (it.variableId == variableId) it.copy(isPinned = !it.isPinned) else it
        }
        val newData = playerData.copy(placedFields = newFields)
        _sessionState.value = _sessionState.value.copy(
            characterData = currentData + (playerId to newData)
        )
        saveCharacter(playerId)
        onCharacterUpdateSend?.invoke(playerId)
    }

    fun setPlacedFieldColor(playerId: String, variableId: String, colorIndex: Int) {
        val currentData = _sessionState.value.characterData
        val playerData = currentData[playerId] ?: return
        val newFields = playerData.placedFields.map {
            if (it.variableId == variableId) it.copy(colorIndex = colorIndex) else it
        }
        val newData = playerData.copy(placedFields = newFields)
        _sessionState.value = _sessionState.value.copy(
            characterData = currentData + (playerId to newData)
        )
        saveCharacter(playerId)
        onCharacterUpdateSend?.invoke(playerId)
    }

    fun getAllCharacters(): List<PlayerCharacterData> {
        return _sessionState.value.characterData.values.toList()
    }

    fun deleteCharacter(playerId: String) {
        val current = _sessionState.value
        _sessionState.value = current.copy(
            players = current.players.filter { it.id != playerId },
            characterData = current.characterData - playerId
        )
        viewModelScope.launch {
            try {
                characterRepository.deleteCharacter(playerId)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Failed to delete character $playerId", e)
            }
        }
    }

    fun setAvailableDefinitions(definitions: List<ValueDefinition>) {
        _availableDefinitions.value = definitions
    }

    fun setCurrentViewingDefinition(definition: ValueDefinition) {
        _currentViewingDefinition.value = definition
    }

    fun setCurrentGraph(graph: NodeGraph) {
        _currentGraph.value = graph
    }

    private var debugChannel: kotlinx.coroutines.channels.Channel<DebugCommand>? = null
    private var debugJob: kotlinx.coroutines.Job? = null

    private val _debugNodeId = MutableStateFlow<String?>(null)
    val debugNodeId: StateFlow<String?> = _debugNodeId

    private val _isDebugging = MutableStateFlow(false)
    val isDebugging: StateFlow<Boolean> = _isDebugging

    fun executeGraphFromStart(graph: NodeGraph) {
        _executionLog.value = emptyList()
        _currentGraph.value = graph
        _isDebugging.value = false
        _debugNodeId.value = null
        debugJob = viewModelScope.launch {
            val context = createContext(graph)
            executor.executeFromStart(context)
            _debugNodeId.value = null
        }
    }

    fun executeGraphWithCharacter(graph: NodeGraph, playerId: String) {
        _executionLog.value = emptyList()
        _currentGraph.value = graph
        _isDebugging.value = false
        _debugNodeId.value = null
        debugJob = viewModelScope.launch {
            val context = createContext(graph, playerId)
            executor.executeFromStart(context)
            _debugNodeId.value = null
        }
    }

    fun debugGraphFromStart(graph: NodeGraph) {
        _executionLog.value = emptyList()
        _currentGraph.value = graph
        _isDebugging.value = true
        _debugNodeId.value = null
        debugChannel = kotlinx.coroutines.channels.Channel()
        debugJob = viewModelScope.launch {
            val context = createContext(graph).apply {
                debugMode = true
                onBeforeNodeExecution = { nodeId ->
                    _debugNodeId.value = nodeId
                    debugChannel!!.receive()
                }
            }
            executor.executeFromStart(context)
            _debugNodeId.value = null
            _isDebugging.value = false
        }
    }

    fun debugStep() {
        debugChannel?.trySend(DebugCommand.STEP)
    }

    fun debugContinue() {
        debugChannel?.trySend(DebugCommand.CONTINUE)
    }

    fun debugStop() {
        debugJob?.cancel()
        debugChannel?.close()
        _debugNodeId.value = null
        _isDebugging.value = false
    }

    private fun loadSavedSessions() {
        viewModelScope.launch {
            _savedSessions.value = sessionRepository.getAllSnapshots()
        }
    }

    fun saveSession(name: String) {
        val state = _sessionState.value
        val snapshot = SessionSnapshot(
            id = java.util.UUID.randomUUID().toString(),
            name = name,
            timestamp = System.currentTimeMillis(),
            players = state.players,
            characterData = state.characterData,
            activeGraphId = state.activeGraphId
        )
        viewModelScope.launch {
            sessionRepository.saveSnapshot(snapshot)
            _savedSessions.value = sessionRepository.getAllSnapshots()
        }
    }

    fun loadSession(id: String) {
        viewModelScope.launch {
            val snapshot = sessionRepository.getSnapshot(id) ?: return@launch
            _sessionState.value = _sessionState.value.copy(
                players = snapshot.players,
                characterData = snapshot.characterData,
                activeGraphId = snapshot.activeGraphId
            )
            for ((playerId, data) in snapshot.characterData) {
                characterRepository.saveCharacter(data)
            }
        }
    }

    fun deleteSession(id: String) {
        viewModelScope.launch {
            sessionRepository.deleteSnapshot(id)
            _savedSessions.value = sessionRepository.getAllSnapshots()
        }
    }

    fun setActiveGraph(graphId: String?) {
        _sessionState.value = _sessionState.value.copy(activeGraphId = graphId)
    }

    fun startGame() {
        val graphId = _sessionState.value.activeGraphId ?: return
        gameJob?.cancel()
        gameJob = viewModelScope.launch {
            val graph = nodeRepository.getGraph(graphId) ?: return@launch
            _sessionState.value = _sessionState.value.copy(isGameRunning = true)
            _executionLog.value = emptyList()
            val allData = _sessionState.value.characterData
            if (allData.isEmpty()) {
                val context = createContext(graph, null)
                executor.executeFromStart(context)
            } else {
                for ((playerId, _) in allData) {
                    val context = createContext(graph, playerId)
                    executor.executeFromStart(context)
                }
            }
            val ctx = getApplication<Application>()
            val intent = Intent(ctx, MechanicsService::class.java)
            ctx.startForegroundService(intent)
        }
    }

    fun stopGame() {
        gameJob?.cancel()
        gameJob = null
        _sessionState.value = _sessionState.value.copy(isGameRunning = false)
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, MechanicsService::class.java)
        ctx.stopService(intent)
    }

    fun executeButtonClick(graph: NodeGraph, buttonNodeId: String, playerId: String? = null) {
        viewModelScope.launch {
            val context = createContext(graph, playerId)
            val hasCondition = executor.hasInputConnection(context, buttonNodeId, "условие")
            val conditionMet = !hasCondition || executor.resolveBooleanInput(context, buttonNodeId, "условие")
            if (conditionMet) {
                executor.executeFromNode(context, buttonNodeId)
            } else {
                context.onLog(ExecutionLog(nodeId = buttonNodeId, nodeLabel = "Кнопка", message = "❌ Условие не выполнено"))
            }
        }
    }

    private fun createContext(graph: NodeGraph, specificPlayerId: String? = null): NodeExecutionContext {
        val playerData = specificPlayerId?.let { pid ->
            _sessionState.value.characterData[pid]
        } ?: _sessionState.value.characterData.values.firstOrNull()
        val definitionId = playerData?.definitionId
        val playerId = playerData?.playerId
        return NodeExecutionContext(
            graph = graph,
            targetPlayerId = specificPlayerId,
            onFieldRead = { fieldId ->
                playerId?.let { pid ->
                    _sessionState.value.characterData[pid]?.fieldValues?.get(fieldId)
                } ?: definitionId?.let { defId ->
                    _availableDefinitions.value.find { it.id == defId }
                        ?.variables?.find { it.id == fieldId }
                        ?.defaultValue?.takeIf { it.isNotEmpty() }
                }
            },
            onFieldWrite = { fieldId, value ->
                if (playerId != null && definitionId != null) {
                    updateCharacterField(playerId, definitionId, fieldId, value)
                }
            },
            onFieldReadMin = { fieldId ->
                playerId?.let { pid ->
                    _sessionState.value.characterData[pid]?.fieldMin?.get(fieldId)
                }
            },
            onFieldReadMax = { fieldId ->
                playerId?.let { pid ->
                    _sessionState.value.characterData[pid]?.fieldMax?.get(fieldId)
                }
            },
            onFieldWriteMin = { fieldId, value ->
                if (playerId != null && definitionId != null) {
                    updateCharacterMin(playerId, definitionId, fieldId, value)
                }
            },
            onFieldWriteMax = { fieldId, value ->
                if (playerId != null && definitionId != null) {
                    updateCharacterMax(playerId, definitionId, fieldId, value)
                }
            },
            onLog = { log ->
                _executionLog.value = _executionLog.value + log
            },
            allPlayers = _sessionState.value.characterData.mapValues { (pid, data) ->
                PlayerInfo(
                    id = pid,
                    name = _sessionState.value.players.find { it.id == pid }?.name ?: pid.take(8),
                    characterData = data
                )
            },
            onFieldWriteToPlayer = { pid, field, value ->
                val data = _sessionState.value.characterData[pid]
                if (data != null) {
                    updateCharacterField(pid, data.definitionId, field, value)
                }
            }
        )
    }

    private fun triggerEvents(fieldId: String, value: String) {
        val graph = _currentGraph.value ?: return
        val eventNodes = graph.nodes.filter {
            it.type == NodeType.EVENT && it.params["fieldId"] == fieldId
        }
        if (eventNodes.isEmpty()) return

        viewModelScope.launch {
            for (eventNode in eventNodes) {
                val context = createContext(graph)
                executor.executeFromEvent(context, eventNode.id, value)
            }
        }
    }

    private fun triggerGameEvents(fieldId: String, value: String) {
        if (!_sessionState.value.isGameRunning) return
        val graphId = _sessionState.value.activeGraphId ?: return
        viewModelScope.launch {
            val graph = nodeRepository.getGraph(graphId) ?: return@launch
            val eventNodes = graph.nodes.filter {
                it.type == NodeType.EVENT && it.params["fieldId"] == fieldId
            }
            val allData = _sessionState.value.characterData
            for (eventNode in eventNodes) {
                if (allData.isEmpty()) {
                    val context = createContext(graph)
                    executor.executeFromEvent(context, eventNode.id, value)
                } else {
                    for ((playerId, _) in allData) {
                        val context = createContext(graph, playerId)
                        executor.executeFromEvent(context, eventNode.id, value)
                    }
                }
            }
        }
    }
}
