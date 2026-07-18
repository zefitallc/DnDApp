package com.zef.dndapp.domain.interpreter

import com.zef.dndapp.domain.model.node.*
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.floor
import kotlin.random.Random

class NodeGraphExecutor {

    private val MAX_EXECUTIONS_PER_NODE = 1000

    suspend fun executeFromStart(context: NodeExecutionContext) {
        context.reset()
        val startNode = context.graph.nodes.find { it.type == NodeType.START } ?: return
        val execPort = startNode.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, startNode.id, execPort.id)
    }

    suspend fun executeFromEvent(context: NodeExecutionContext, eventNodeId: String, triggerValue: Any? = null) {
        context.reset()
        val node = context.graph.nodes.find { it.id == eventNodeId } ?: return
        if (node.type != NodeType.EVENT) return

        context.evaluatedOutputs[eventNodeId to getPortIdByLabel(node.outputs, "значение")] = triggerValue

        val execPort = node.outputs.find { it.portType == PortType.EXEC }
        if (execPort != null) {
            followExecOutput(context, eventNodeId, execPort.id)
        }
    }

    private suspend fun executeNode(context: NodeExecutionContext, nodeId: String) {
        val node = context.graph.nodes.find { it.id == nodeId } ?: return
        val count = context.executionCount.getOrDefault(nodeId, 0)
        if (count >= MAX_EXECUTIONS_PER_NODE) return
        context.executionCount[nodeId] = count + 1

        context.onNodeExecuted(nodeId)

        if (context.debugMode) {
            val cmd = context.onBeforeNodeExecution?.invoke(nodeId) ?: DebugCommand.STEP
            when (cmd) {
                DebugCommand.STOP -> return
                DebugCommand.CONTINUE -> context.debugMode = false
                DebugCommand.STEP -> { }
            }
        }

        when (node.type) {
            NodeType.START -> execStart(context, node)
            NodeType.DICE_ROLL -> execDiceRoll(context, node)
            NodeType.CONDITION -> execCondition(context, node)
            NodeType.COMPARE -> execCompare(context, node)
            NodeType.MATH -> execMath(context, node)
            NodeType.VARIABLE_SET -> execVariableSet(context, node)
            NodeType.VARIABLE_GET -> execVariableGet(context, node)
            NodeType.TEXT -> execText(context, node)
            NodeType.OUTPUT -> execOutput(context, node)
            NodeType.INPUT_FIELD -> execInputField(context, node)
            NodeType.RANDOM -> execRandom(context, node)
            NodeType.LOOP -> execLoop(context, node)
            NodeType.DELAY -> execDelay(context, node)
            NodeType.BRANCH -> execBranch(context, node)
            NodeType.EVENT -> { }
            NodeType.SHEET_FIELD -> execSheetField(context, node)
            NodeType.MODIFIER -> execModifier(context, node)
            NodeType.ADVANTAGE -> execAdvantage(context, node)
            NodeType.DICE_EXPRESSION -> execDiceExpression(context, node)
            NodeType.CONCAT -> execConcat(context, node)
            NodeType.TABLE_LOOKUP -> execTableLookup(context, node)
            NodeType.ABILITY_CHECK -> execAbilityCheck(context, node)
            NodeType.BUTTON -> execButton(context, node)
            NodeType.SCRIPT -> execScript(context, node)
        }
    }

    private suspend fun followExecOutput(context: NodeExecutionContext, fromNodeId: String, fromPortId: String) {
        for (conn in context.graph.connections) {
            if (conn.fromNodeId == fromNodeId && conn.fromPortId == fromPortId) {
                executeNode(context, conn.toNodeId)
            }
        }
    }

    private suspend fun resolveInput(context: NodeExecutionContext, nodeId: String, portLabel: String): Any? {
        val node = context.graph.nodes.find { it.id == nodeId } ?: return null
        val port = node.inputs.find { it.label == portLabel } ?: return null

        val connection = context.graph.connections.find {
            it.toNodeId == nodeId && it.toPortId == port.id
        }
        if (connection == null) {
            val paramKey = port.label
            return node.params[paramKey]
        }
        return getSourceOutput(context, connection.fromNodeId, connection.fromPortId)
    }

    private suspend fun getSourceOutput(context: NodeExecutionContext, nodeId: String, portId: String): Any? {
        context.evaluatedOutputs[nodeId to portId]?.let { return it }
        executeNode(context, nodeId)
        return context.evaluatedOutputs[nodeId to portId]
    }

    private fun isNodeApplicableToCharacter(context: NodeExecutionContext, node: Node): Boolean {
        val charId = node.params["characterId"] ?: return true
        if (charId == "all") return true
        return charId == context.targetPlayerId
    }

    private fun getPortIdByLabel(ports: List<NodePort>, label: String): String {
        return ports.find { it.label == label }?.id ?: ""
    }

    private suspend fun resolveInputAsDouble(context: NodeExecutionContext, nodeId: String, portLabel: String): Double {
        val raw = resolveInput(context, nodeId, portLabel)
        return when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
    }

    private suspend fun resolveInputAsBoolean(context: NodeExecutionContext, nodeId: String, portLabel: String): Boolean {
        val raw = resolveInput(context, nodeId, portLabel)
        return when (raw) {
            is Boolean -> raw
            is String -> raw.toBooleanStrictOrNull() ?: raw.isNotEmpty()
            is Number -> raw.toDouble() != 0.0
            else -> false
        }
    }

    private suspend fun resolveInputAsString(context: NodeExecutionContext, nodeId: String, portLabel: String): String {
        return resolveInput(context, nodeId, portLabel)?.toString() ?: ""
    }

    private suspend fun execStart(context: NodeExecutionContext, node: Node) {
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        log(context, node, "Старт")
        followExecOutput(context, node.id, execPort.id)
    }

    private suspend fun execDiceRoll(context: NodeExecutionContext, node: Node) {
        val formula = node.params["formula"] ?: "1d20"
        val result = rollDice(formula)
        val outPort = getPortIdByLabel(node.outputs, "результат")
        context.evaluatedOutputs[node.id to outPort] = result
        log(context, node, "Бросок: $formula = $result")
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, node.id, execPort.id)
    }

    private suspend fun execCondition(context: NodeExecutionContext, node: Node) {
        val condition = resolveInputAsBoolean(context, node.id, "условие")
        val branchPort = if (condition) "да" else "нет"
        log(context, node, "Условие: ${if (condition) "да" else "нет"}")
        followExecOutput(context, node.id, getPortIdByLabel(node.outputs, branchPort))
    }

    private suspend fun execCompare(context: NodeExecutionContext, node: Node) {
        val a = resolveInputAsDouble(context, node.id, "A")
        val b = resolveInputAsDouble(context, node.id, "B")
        val op = node.params["operator"] ?: "=="
        val result = when (op) {
            "==" -> a == b
            "!=" -> a != b
            ">" -> a > b
            "<" -> a < b
            ">=" -> a >= b
            "<=" -> a <= b
            else -> false
        }
        val outPort = getPortIdByLabel(node.outputs, "результат")
        context.evaluatedOutputs[node.id to outPort] = result
        log(context, node, "Сравнение: $a $op $b = $result")
    }

    private suspend fun execMath(context: NodeExecutionContext, node: Node) {
        val a = resolveInputAsDouble(context, node.id, "A")
        val b = resolveInputAsDouble(context, node.id, "B")
        val op = node.params["operator"] ?: "+"
        val result = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b != 0.0) a / b else 0.0
            else -> 0.0
        }
        val outPort = getPortIdByLabel(node.outputs, "результат")
        context.evaluatedOutputs[node.id to outPort] = result
        log(context, node, "Математика: $a $op $b = $result")
    }

    private suspend fun execVariableSet(context: NodeExecutionContext, node: Node) {
        val varName = node.params["varName"] ?: "x"
        var value = resolveInputAsString(context, node.id, "значение")
        if (value.isEmpty()) value = node.params["defaultValue"] ?: ""
        context.variables[varName] = value
        log(context, node, "Переменная '$varName' = $value")
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, node.id, execPort.id)
    }

    private fun execVariableGet(context: NodeExecutionContext, node: Node) {
        val varName = node.params["varName"] ?: "x"
        val value = context.variables[varName] ?: ""
        val outPort = getPortIdByLabel(node.outputs, "значение")
        context.evaluatedOutputs[node.id to outPort] = value
        log(context, node, "Чтение переменной '$varName' = $value")
    }

    private fun execText(context: NodeExecutionContext, node: Node) {
        val value = node.params["value"] ?: ""
        val outPort = getPortIdByLabel(node.outputs, "текст")
        context.evaluatedOutputs[node.id to outPort] = value
    }

    private suspend fun execOutput(context: NodeExecutionContext, node: Node) {
        val message = node.params["message"] ?: ""

        val valueInput = node.inputs.find { it.portType != PortType.EXEC }
        val value = if (valueInput != null) {
            resolveInputAsString(context, node.id, valueInput.label)
        } else ""
        val resolved = message.replace("{value}", value)
        log(context, node, resolved)
    }

    private fun execInputField(context: NodeExecutionContext, node: Node) {
        val fieldId = node.params["fieldId"] ?: ""
        val value = if (isNodeApplicableToCharacter(context, node)) {
            context.onFieldRead(fieldId) ?: ""
        } else ""
        val outPort = getPortIdByLabel(node.outputs, "значение")
        context.evaluatedOutputs[node.id to outPort] = value
        log(context, node, "Поле ввода '$fieldId' = $value")
    }

    private suspend fun execRandom(context: NodeExecutionContext, node: Node) {
        val min = resolveInputAsDouble(context, node.id, "мин").toInt()
        val max = resolveInputAsDouble(context, node.id, "макс").toInt()
        val result = if (min <= max) Random.nextInt(min, max + 1) else 0
        val outPort = getPortIdByLabel(node.outputs, "результат")
        context.evaluatedOutputs[node.id to outPort] = result.toDouble()
        log(context, node, "Случайное: $min..$max = $result")
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, node.id, execPort.id)
    }

    private suspend fun execLoop(context: NodeExecutionContext, node: Node) {
        val count = resolveInputAsDouble(context, node.id, "счётчик").toInt().coerceIn(0, 1000)
        log(context, node, "Повтор: $count раз")
        val bodyPortId = getPortIdByLabel(node.outputs, "тело")
        val nextPortId = getPortIdByLabel(node.outputs, "далее")

        for (i in 0 until count) {
            log(context, node, "Итерация ${i + 1}/$count")
            followExecOutput(context, node.id, bodyPortId)
        }
        followExecOutput(context, node.id, nextPortId)
    }

    private suspend fun execDelay(context: NodeExecutionContext, node: Node) {
        val seconds = node.params["seconds"]?.toDoubleOrNull() ?: 1.0
        log(context, node, "Задержка: ${seconds}с")
        delay((seconds * 1000).toLong())
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, node.id, execPort.id)
    }

    private suspend fun execBranch(context: NodeExecutionContext, node: Node) {
        val index = resolveInputAsDouble(context, node.id, "индекс").toInt()
        log(context, node, "Ветвление: индекс = $index")
        val branchPort = "ветка $index"
        val branchPortId = getPortIdByLabel(node.outputs, branchPort)
        if (branchPortId.isNotEmpty()) {
            followExecOutput(context, node.id, branchPortId)
        } else {
            val nextPortId = getPortIdByLabel(node.outputs, "далее")
            if (nextPortId.isNotEmpty()) {
                followExecOutput(context, node.id, nextPortId)
            }
        }
    }

    private suspend fun execSheetField(context: NodeExecutionContext, node: Node) {
        val fieldId = node.params["fieldId"] ?: return
        val applicable = isNodeApplicableToCharacter(context, node)

        if (applicable) {
            val setMinPort = node.inputs.find { it.label == "уст.мин" }
            val hasSetMin = setMinPort != null && context.graph.connections.any {
                it.toNodeId == node.id && it.toPortId == setMinPort.id
            }
            if (hasSetMin) {
                val minVal = resolveInputAsDouble(context, node.id, "уст.мин").toInt()
                context.onFieldWriteMin(fieldId, minVal)
                log(context, node, "Поле '$fieldId' мин = $minVal")
            }

            val setMaxPort = node.inputs.find { it.label == "уст.макс" }
            val hasSetMax = setMaxPort != null && context.graph.connections.any {
                it.toNodeId == node.id && it.toPortId == setMaxPort.id
            }
            if (hasSetMax) {
                val maxVal = resolveInputAsDouble(context, node.id, "уст.макс").toInt()
                context.onFieldWriteMax(fieldId, maxVal)
                log(context, node, "Поле '$fieldId' макс = $maxVal")
            }

            val writePort = node.inputs.find { it.label == "запись" }
            val hasWrite = writePort != null && context.graph.connections.any {
                it.toNodeId == node.id && it.toPortId == writePort.id
            }
            if (hasWrite) {
                val value = resolveInputAsString(context, node.id, "запись")
                context.onFieldWrite(fieldId, value)
                log(context, node, "Поле '$fieldId' = $value (запись)")
            }

            val readValue = context.onFieldRead(fieldId) ?: ""
            val readPort = getPortIdByLabel(node.outputs, "чтение")
            context.evaluatedOutputs[node.id to readPort] = readValue

            val minPort = getPortIdByLabel(node.outputs, "мин")
            context.onFieldReadMin(fieldId)?.let { context.evaluatedOutputs[node.id to minPort] = it.toDouble() }

            val maxPort = getPortIdByLabel(node.outputs, "макс")
            context.onFieldReadMax(fieldId)?.let { context.evaluatedOutputs[node.id to maxPort] = it.toDouble() }

            val minStr = context.onFieldReadMin(fieldId)?.toString() ?: "—"
            val maxStr = context.onFieldReadMax(fieldId)?.toString() ?: "—"
            log(context, node, "Поле '$fieldId' = ${if (readValue.isEmpty()) "—" else readValue} (мин: $minStr, макс: $maxStr)")
        }

        val execPort = node.outputs.find { it.portType == PortType.EXEC }
        if (execPort != null) {
            followExecOutput(context, node.id, execPort.id)
        }
    }

    private suspend fun execModifier(context: NodeExecutionContext, node: Node) {
        val value = resolveInputAsDouble(context, node.id, "значение")
        val modifier = floor((value - 10) / 2).toInt()
        val modPort = getPortIdByLabel(node.outputs, "модификатор")
        context.evaluatedOutputs[node.id to modPort] = modifier.toDouble()
        log(context, node, "Модификатор: $value → $modifier")
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, node.id, execPort.id)
    }

    private fun rollDice(formula: String): String {
        return try {
            val parts = formula.split("d")
            if (parts.size == 2) {
                val count = parts[0].toIntOrNull() ?: 1
                val sides = parts[1].toIntOrNull() ?: 20
                val rolls = (1..count).map { (1..sides).random() }
                val total = rolls.sum()
                total.toString()
            } else {
                "0"
            }
        } catch (e: Exception) {
            "0"
        }
    }

    private suspend fun execAdvantage(context: NodeExecutionContext, node: Node) {
        val mode = node.params["type"] ?: "advantage"
        val roll1 = (1..20).random()
        val roll2 = (1..20).random()
        val result = if (mode == "advantage") maxOf(roll1, roll2) else minOf(roll1, roll2)
        val outPort = getPortIdByLabel(node.outputs, "результат")
        val r1Port = getPortIdByLabel(node.outputs, "бросок1")
        val r2Port = getPortIdByLabel(node.outputs, "бросок2")
        context.evaluatedOutputs[node.id to outPort] = result.toDouble()
        context.evaluatedOutputs[node.id to r1Port] = roll1.toDouble()
        context.evaluatedOutputs[node.id to r2Port] = roll2.toDouble()
        log(context, node, "${if (mode == "advantage") "Преимущество" else "Помеха"}: $roll1 / $roll2 → $result")
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, node.id, execPort.id)
    }

    private suspend fun execDiceExpression(context: NodeExecutionContext, node: Node) {
        val formula = node.params["formula"] ?: "1d20"
        val result = evalDiceExpression(formula)
        val outPort = getPortIdByLabel(node.outputs, "результат")
        context.evaluatedOutputs[node.id to outPort] = result.toDouble()
        log(context, node, "Выражение: $formula = $result")
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, node.id, execPort.id)
    }

    private suspend fun execConcat(context: NodeExecutionContext, node: Node) {
        val a = resolveInputAsString(context, node.id, "A")
        val b = resolveInputAsString(context, node.id, "B")
        val separator = node.params["separator"] ?: " "
        val result = when {
            a.isEmpty() && b.isEmpty() -> ""
            a.isEmpty() -> b
            b.isEmpty() -> a
            else -> "$a$separator$b"
        }
        val outPort = getPortIdByLabel(node.outputs, "результат")
        context.evaluatedOutputs[node.id to outPort] = result
        log(context, node, "Конкатенация: «$result»")
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, node.id, execPort.id)
    }

    private suspend fun execTableLookup(context: NodeExecutionContext, node: Node) {
        val tableJson = node.params["table"] ?: return
        val key = resolveInputAsString(context, node.id, "ключ")
        val value = try {
            val json = Json { ignoreUnknownKeys = true }
            val obj = json.decodeFromString<JsonObject>(tableJson)
            obj[key]?.jsonPrimitive?.content ?: key
        } catch (_: Exception) {
            key
        }
        val outPort = getPortIdByLabel(node.outputs, "значение")
        context.evaluatedOutputs[node.id to outPort] = value
        log(context, node, "Таблица: ключ «$key» → «$value»")
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, node.id, execPort.id)
    }

    private suspend fun execAbilityCheck(context: NodeExecutionContext, node: Node) {
        val stat = node.params["stat"] ?: "str"
        val statValue = if (isNodeApplicableToCharacter(context, node)) {
            context.onFieldRead(stat)?.toDoubleOrNull() ?: 10.0
        } else 10.0
        val modifier = floor((statValue - 10) / 2).toInt()
        val roll = (1..20).random()
        val total = roll + modifier
        val dc = resolveInputAsDouble(context, node.id, "DC").toInt()
        val success = total >= dc

        val rollPort = getPortIdByLabel(node.outputs, "бросок")
        context.evaluatedOutputs[node.id to rollPort] = total.toDouble()

        log(context, node, "Проверка ${stat.uppercase()}: d20=$roll + $modifier = $total vs DC $dc → ${if (success) "Успех" else "Провал"}")
        val branchPort = if (success) "успех" else "провал"
        followExecOutput(context, node.id, getPortIdByLabel(node.outputs, branchPort))
    }

    private fun evalDiceExpression(expr: String): Int {
        var total = 0
        var i = 0
        var sign = 1
        val s = expr.replace(" ", "")
        while (i < s.length) {
            when (s[i]) {
                '+' -> { sign = 1; i++ }
                '-' -> { sign = -1; i++ }
                else -> {
                    val numStart = i
                    while (i < s.length && s[i].isDigit()) i++
                    val num = if (i > numStart) s.substring(numStart, i).toInt() else 1
                    if (i < s.length && s[i] == 'd') {
                        i++
                        val dieStart = i
                        while (i < s.length && s[i].isDigit()) i++
                        val die = if (i > dieStart) s.substring(dieStart, i).toInt() else 1
                        total += sign * (1..num).sumOf { (1..die).random() }
                    } else {
                        total += sign * num
                    }
                    sign = 1
                }
            }
        }
        return total
    }

    private suspend fun execButton(context: NodeExecutionContext, node: Node) {
        log(context, node, "Кнопка: ${node.params["label"] ?: "Действие"}")
        val execPort = node.outputs.find { it.portType == PortType.EXEC } ?: return
        followExecOutput(context, node.id, execPort.id)
    }

    private suspend fun execScript(context: NodeExecutionContext, node: Node) {
        val code = node.params["code"] ?: return
        if (code.isBlank()) return

        try {
            val lexer = com.zef.dndapp.domain.dndscript.lexer.Lexer(code)
            val tokens = lexer.tokenize()
            val parser = com.zef.dndapp.domain.dndscript.parser.Parser(tokens)
            val program = parser.parse()

            val selfId = context.targetPlayerId ?: "master"
            val allPlayers = context.allPlayers

            val dndsContext = com.zef.dndapp.domain.dndscript.interpreter.DnDScriptContext(
                selfId = selfId,
                allPlayers = allPlayers,
                onLog = { context.onLog(ExecutionLog(node.id, node.label, it)) },
                onFieldRead = { pid, field ->
                    if (pid == selfId || pid == "master") context.onFieldRead(field)
                    else allPlayers[pid]?.characterData?.fieldValues?.get(field)
                },
                onFieldWrite = { pid, field, value ->
                    if (pid == selfId || pid == "master") context.onFieldWrite(field, value)
                    else context.onFieldWriteToPlayer(pid, field, value)
                },
                onSend = { pid, msg ->
                    context.onLog(ExecutionLog(node.id, node.label, "-> $pid: $msg"))
                }
            )

            val interpreter = com.zef.dndapp.domain.dndscript.interpreter.Interpreter(dndsContext)
            interpreter.interpret(program)

            val mainNodeName = "далее"
            val mainPortId = node.outputs.find { it.label == mainNodeName }?.id
            if (mainPortId != null) {
                followExecOutput(context, node.id, mainPortId)
            } else {
                val firstExit = node.outputs.find { it.portType == PortType.EXEC }
                if (firstExit != null) followExecOutput(context, node.id, firstExit.id)
            }
        } catch (e: Exception) {
            context.onLog(ExecutionLog(node.id, node.label, "Script error: ${e.message}"))
        }
    }

    suspend fun executeFromNode(context: NodeExecutionContext, nodeId: String) {
        context.reset()
        execNodePublic(context, nodeId)
    }

    private suspend fun execNodePublic(context: NodeExecutionContext, nodeId: String) {
        executeNode(context, nodeId)
    }

    suspend fun resolveBooleanInput(context: NodeExecutionContext, nodeId: String, portLabel: String): Boolean {
        return resolveInputAsBoolean(context, nodeId, portLabel)
    }

    fun hasInputConnection(context: NodeExecutionContext, nodeId: String, portLabel: String): Boolean {
        val node = context.graph.nodes.find { it.id == nodeId } ?: return false
        val port = node.inputs.find { it.label == portLabel } ?: return false
        return context.graph.connections.any { it.toNodeId == nodeId && it.toPortId == port.id }
    }

    private fun log(context: NodeExecutionContext, node: Node, message: String) {
        context.onLog(ExecutionLog(nodeId = node.id, nodeLabel = node.label, message = message))
    }
}
