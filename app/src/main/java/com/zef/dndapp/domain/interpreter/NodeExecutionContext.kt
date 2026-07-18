package com.zef.dndapp.domain.interpreter

import com.zef.dndapp.domain.dndscript.interpreter.PlayerInfo
import com.zef.dndapp.domain.model.node.NodeGraph

data class ExecutionLog(
    val nodeId: String,
    val nodeLabel: String,
    val message: String
)

enum class DebugCommand { STEP, CONTINUE, STOP }

class NodeExecutionContext(
    val graph: NodeGraph,
    val onFieldRead: (fieldId: String) -> String? = { null },
    val onFieldWrite: (fieldId: String, value: String) -> Unit = { _, _ -> },
    val onFieldReadMin: (fieldId: String) -> Int? = { null },
    val onFieldReadMax: (fieldId: String) -> Int? = { null },
    val onFieldWriteMin: (fieldId: String, value: Int) -> Unit = { _, _ -> },
    val onFieldWriteMax: (fieldId: String, value: Int) -> Unit = { _, _ -> },
    val onLog: (ExecutionLog) -> Unit = {},
    val onNodeExecuted: (nodeId: String) -> Unit = {},
    var onBeforeNodeExecution: (suspend (nodeId: String) -> DebugCommand)? = null,
    val targetPlayerId: String? = null,
    val allPlayers: Map<String, PlayerInfo> = emptyMap(),
    val onFieldWriteToPlayer: (playerId: String, fieldId: String, value: String) -> Unit = { _, _, _ -> }
) {
    internal val variables = mutableMapOf<String, String>()
    internal val evaluatedOutputs = mutableMapOf<Pair<String, String>, Any?>()
    internal val executionCount = mutableMapOf<String, Int>()
    var debugMode: Boolean = false

    fun reset() {
        variables.clear()
        evaluatedOutputs.clear()
        executionCount.clear()
    }
}
