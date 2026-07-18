package com.zef.dndapp.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zef.dndapp.data.repository.NodeRepositoryImpl
import com.zef.dndapp.domain.model.node.*
import com.zef.dndapp.domain.model.node.factory.NodeFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class NodeEditorViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = NodeRepositoryImpl(application)

    private val _graph = MutableStateFlow(
        NodeGraph(id = UUID.randomUUID().toString(), name = "Untitled")
    )
    val graph: StateFlow<NodeGraph> = _graph

    private val _selectedNodeId = MutableStateFlow<String?>(null)
    val selectedNodeId: StateFlow<String?> = _selectedNodeId

    private val _connectingPort = MutableStateFlow<Pair<String, String>?>(null)
    val connectingPort: StateFlow<Pair<String, String>?> = _connectingPort

    private val _savedGraphs = MutableStateFlow<List<NodeGraph>>(emptyList())
    val savedGraphs: StateFlow<List<NodeGraph>> = _savedGraphs

    private val _currentGraphId = MutableStateFlow<String?>(null)
    val currentGraphId: StateFlow<String?> = _currentGraphId

    init {
        loadSavedGraphs()
    }

    private fun loadSavedGraphs() {
        viewModelScope.launch {
            _savedGraphs.value = repository.getAllGraphs()
        }
    }

    fun newGraph() {
        _graph.value = NodeGraph(id = UUID.randomUUID().toString(), name = "Untitled")
        _currentGraphId.value = null
    }

    fun setGraph(graph: NodeGraph) {
        _graph.value = graph
    }

    fun loadGraph(id: String) {
        viewModelScope.launch {
            repository.getGraph(id)?.let {
                _graph.value = it
                _currentGraphId.value = id
            }
        }
    }

    fun saveGraph(name: String = _graph.value.name) {
        viewModelScope.launch {
            val g = _graph.value.copy(name = name)
            repository.saveGraph(g)
            _currentGraphId.value = g.id
            loadSavedGraphs()
        }
    }

    fun deleteGraph(id: String) {
        viewModelScope.launch {
            repository.deleteGraph(id)
            loadSavedGraphs()
        }
    }

    fun renameGraph(id: String, newName: String) {
        viewModelScope.launch {
            repository.getGraph(id)?.let {
                repository.saveGraph(it.copy(name = newName))
                if (_currentGraphId.value == id) {
                    _graph.value = _graph.value.copy(name = newName)
                }
                loadSavedGraphs()
            }
        }
    }

    fun setGraphName(name: String) {
        _graph.value = _graph.value.copy(name = name)
    }

    fun addNode(type: NodeType, centerX: Float = 100f, centerY: Float = 100f) {
        val node = NodeFactory.create(type, centerX, centerY)
        _graph.value = _graph.value.copy(
            nodes = _graph.value.nodes + node
        )
    }

    fun removeNode(nodeId: String) {
        val g = _graph.value
        _graph.value = g.copy(
            nodes = g.nodes.filter { it.id != nodeId },
            connections = g.connections.filter {
                it.fromNodeId != nodeId && it.toNodeId != nodeId
            }
        )
    }

    fun moveNode(nodeId: String, dx: Float, dy: Float) {
        val g = _graph.value
        _graph.value = g.copy(
            nodes = g.nodes.map {
                if (it.id == nodeId) it.copy(x = it.x + dx, y = it.y + dy) else it
            }
        )
    }

    fun selectNode(nodeId: String?) {
        _selectedNodeId.value = nodeId
    }

    fun updateNodeParam(nodeId: String, key: String, value: String) {
        val g = _graph.value
        _graph.value = g.copy(
            nodes = g.nodes.map {
                if (it.id == nodeId) it.copy(params = it.params + (key to value)) else it
            }
        )
    }

    fun updateBranchCount(nodeId: String, count: Int) {
        val g = _graph.value
        val node = g.nodes.find { it.id == nodeId } ?: return
        if (node.type != NodeType.BRANCH) return
        val newOutputs = NodeFactory.branchOutputs(count, node.outputs)
        _graph.value = g.copy(
            nodes = g.nodes.map {
                if (it.id == nodeId) it.copy(
                    outputs = newOutputs,
                    params = it.params + ("branches" to count.toString())
                ) else it
            },
            connections = g.connections.filter { conn ->
                if (conn.fromNodeId == nodeId) {
                    newOutputs.any { it.id == conn.fromPortId }
                } else true
            }
        )
    }

    fun updateScriptCode(nodeId: String, code: String) {
        val g = _graph.value
        val node = g.nodes.find { it.id == nodeId } ?: return
        if (node.type != NodeType.SCRIPT) return
        val (newInputs, newOutputs) = try {
            NodeFactory.portsForCode(code)
        } catch (_: Exception) {
            node.inputs to node.outputs
        }
        _graph.value = g.copy(
            nodes = g.nodes.map {
                if (it.id == nodeId) it.copy(
                    params = it.params + ("code" to code),
                    inputs = newInputs,
                    outputs = newOutputs
                ) else it
            },
            connections = g.connections.filter { conn ->
                val validInputs = newInputs.any { it.id == conn.toPortId }
                val validOutputs = newOutputs.any { it.id == conn.fromPortId }
                (conn.toNodeId != nodeId || validInputs) &&
                        (conn.fromNodeId != nodeId || validOutputs)
            }
        )
    }

    fun startConnection(fromNodeId: String, fromPortId: String) {
        _connectingPort.value = fromNodeId to fromPortId
    }

    fun completeConnection(toNodeId: String, toPortId: String) {
        val from = _connectingPort.value ?: return
        val g = _graph.value

        if (from.first == toNodeId) {
            _connectingPort.value = null
            return
        }

        val fromNode = g.nodes.find { it.id == from.first } ?: return
        val toNode = g.nodes.find { it.id == toNodeId } ?: return
        val fromPort = fromNode.outputs.find { it.id == from.second }
        val toPort = toNode.inputs.find { it.id == toPortId }
        if (fromPort == null || toPort == null) {
            _connectingPort.value = null
            return
        }

        val existing = g.connections.find {
            it.fromNodeId == from.first && it.fromPortId == from.second &&
                it.toNodeId == toNodeId && it.toPortId == toPortId
        }
        if (existing != null) {
            _graph.value = g.copy(
                connections = g.connections - existing
            )
            _connectingPort.value = null
            return
        }

        _graph.value = g.copy(
            connections = g.connections + NodeConnection(
                id = UUID.randomUUID().toString(),
                fromNodeId = from.first,
                fromPortId = from.second,
                toNodeId = toNodeId,
                toPortId = toPortId
            )
        )
        _connectingPort.value = null
    }

    fun cancelConnection() {
        _connectingPort.value = null
    }

    fun removeConnection(connectionId: String) {
        _graph.value = _graph.value.copy(
            connections = _graph.value.connections.filter { it.id != connectionId }
        )
    }

    fun exportGraphJson(): String {
        val json = kotlinx.serialization.json.Json { prettyPrint = true }
        val serializer = kotlinx.serialization.serializer<NodeGraph>()
        return json.encodeToString(serializer, _graph.value)
    }

    fun importGraphFromJson(json: String): Boolean {
        return try {
            val decoder = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            val graph = decoder.decodeFromString<NodeGraph>(json)
            _graph.value = graph.copy(id = UUID.randomUUID().toString())
            _currentGraphId.value = null
            viewModelScope.launch {
                repository.saveGraph(_graph.value)
                loadSavedGraphs()
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
