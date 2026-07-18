package com.zef.dndapp.domain.model.node.factory

import com.zef.dndapp.domain.model.node.*
import java.util.UUID

object NodeFactory {

    fun create(type: NodeType, x: Float = 100f, y: Float = 100f): Node {
        val (inputs, outputs) = portsForType(type)
        return Node(
            id = UUID.randomUUID().toString(),
            type = type,
            label = type.displayName,
            x = x,
            y = y,
            inputs = inputs,
            outputs = outputs,
            params = defaultParams(type)
        )
    }

    private fun portsForType(type: NodeType): Pair<List<NodePort>, List<NodePort>> {
        return when (type) {
            NodeType.START -> emptyList<NodePort>() to listOf(
                NodePort(uuid(), "выход", PortType.EXEC, PortDirection.OUTPUT)
            )

            NodeType.DICE_ROLL -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "выход", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "результат", PortType.NUMBER, PortDirection.OUTPUT)
            )

            NodeType.CONDITION -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "условие", PortType.BOOL, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "да", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "нет", PortType.EXEC, PortDirection.OUTPUT)
            )

            NodeType.COMPARE -> listOf(
                NodePort(uuid(), "A", PortType.NUMBER, PortDirection.INPUT),
                NodePort(uuid(), "B", PortType.NUMBER, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "результат", PortType.BOOL, PortDirection.OUTPUT)
            )

            NodeType.MATH -> listOf(
                NodePort(uuid(), "A", PortType.NUMBER, PortDirection.INPUT),
                NodePort(uuid(), "B", PortType.NUMBER, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "результат", PortType.NUMBER, PortDirection.OUTPUT)
            )

            NodeType.VARIABLE_SET -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "значение", PortType.ANY, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "выход", PortType.EXEC, PortDirection.OUTPUT)
            )

            NodeType.VARIABLE_GET -> emptyList<NodePort>() to listOf(
                NodePort(uuid(), "значение", PortType.ANY, PortDirection.OUTPUT)
            )

            NodeType.TEXT -> emptyList<NodePort>() to listOf(
                NodePort(uuid(), "текст", PortType.TEXT, PortDirection.OUTPUT)
            )

            NodeType.OUTPUT -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "значение", PortType.ANY, PortDirection.INPUT)
            ) to emptyList<NodePort>()

            NodeType.INPUT_FIELD -> emptyList<NodePort>() to listOf(
                NodePort(uuid(), "значение", PortType.ANY, PortDirection.OUTPUT)
            )

            NodeType.RANDOM -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "мин", PortType.NUMBER, PortDirection.INPUT),
                NodePort(uuid(), "макс", PortType.NUMBER, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "выход", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "результат", PortType.NUMBER, PortDirection.OUTPUT)
            )

            NodeType.LOOP -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "счётчик", PortType.NUMBER, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "тело", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT)
            )

            NodeType.DELAY -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT)
            )

            NodeType.BRANCH -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "индекс", PortType.NUMBER, PortDirection.INPUT)
            ) to branchOutputs(2)

            NodeType.EVENT -> emptyList<NodePort>() to listOf(
                NodePort(uuid(), "сработало", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "значение", PortType.ANY, PortDirection.OUTPUT)
            )

            NodeType.SHEET_FIELD -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "запись", PortType.ANY, PortDirection.INPUT),
                NodePort(uuid(), "уст.мин", PortType.NUMBER, PortDirection.INPUT),
                NodePort(uuid(), "уст.макс", PortType.NUMBER, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "чтение", PortType.ANY, PortDirection.OUTPUT),
                NodePort(uuid(), "мин", PortType.NUMBER, PortDirection.OUTPUT),
                NodePort(uuid(), "макс", PortType.NUMBER, PortDirection.OUTPUT)
            )

            NodeType.MODIFIER -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "значение", PortType.NUMBER, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "модификатор", PortType.NUMBER, PortDirection.OUTPUT)
            )

            NodeType.ADVANTAGE -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "результат", PortType.NUMBER, PortDirection.OUTPUT),
                NodePort(uuid(), "бросок1", PortType.NUMBER, PortDirection.OUTPUT),
                NodePort(uuid(), "бросок2", PortType.NUMBER, PortDirection.OUTPUT)
            )

            NodeType.DICE_EXPRESSION -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "результат", PortType.NUMBER, PortDirection.OUTPUT)
            )

            NodeType.CONCAT -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "A", PortType.ANY, PortDirection.INPUT),
                NodePort(uuid(), "B", PortType.ANY, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "результат", PortType.TEXT, PortDirection.OUTPUT)
            )

            NodeType.TABLE_LOOKUP -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "ключ", PortType.ANY, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "значение", PortType.ANY, PortDirection.OUTPUT)
            )

            NodeType.ABILITY_CHECK -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "DC", PortType.NUMBER, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "успех", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "провал", PortType.EXEC, PortDirection.OUTPUT),
                NodePort(uuid(), "бросок", PortType.NUMBER, PortDirection.OUTPUT)
            )

            NodeType.BUTTON -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT),
                NodePort(uuid(), "условие", PortType.BOOL, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "нажата", PortType.EXEC, PortDirection.OUTPUT)
            )

            NodeType.SCRIPT -> listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT)
            )
        }
    }

    fun portsForCode(code: String): Pair<List<NodePort>, List<NodePort>> {
        val parsed = com.zef.dndapp.domain.dndscript.compiler.ScriptNodeCompiler.compile(code)
        if (parsed.nodes.isEmpty()) {
            return listOf(
                NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT)
            ) to listOf(
                NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT)
            )
        }
        val inputs = mutableListOf(
            NodePort(uuid(), "вход", PortType.EXEC, PortDirection.INPUT)
        )
        val seen = mutableSetOf<String>()
        for (nd in parsed.nodes) {
            for (p in nd.params) {
                if (p.name in seen) continue
                seen.add(p.name)
                val pt = when (p.type) {
                    "number" -> PortType.NUMBER
                    "string", "player" -> PortType.TEXT
                    "bool" -> PortType.BOOL
                    else -> PortType.ANY
                }
                inputs.add(NodePort(uuid(), p.name, pt, PortDirection.INPUT))
            }
        }
        val outputs = mutableListOf<NodePort>()
        for (nd in parsed.nodes) {
            for (ep in nd.exitPorts) {
                if (outputs.none { it.label == ep }) {
                    outputs.add(NodePort(uuid(), ep, PortType.EXEC, PortDirection.OUTPUT))
                }
            }
        }
        if (outputs.isEmpty()) outputs.add(NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT))
        return inputs to outputs
    }

    fun branchOutputs(count: Int, existingOutputs: List<NodePort> = emptyList()): List<NodePort> {
        val outputs = mutableListOf<NodePort>()
        for (i in 0 until count) {
            val label = "ветка $i"
            val existing = existingOutputs.find { it.label == label }
            outputs.add(existing ?: NodePort(uuid(), label, PortType.EXEC, PortDirection.OUTPUT))
        }
        val existingElse = existingOutputs.find { it.label == "далее" }
        outputs.add(existingElse ?: NodePort(uuid(), "далее", PortType.EXEC, PortDirection.OUTPUT))
        return outputs
    }

    private fun defaultParams(type: NodeType): Map<String, String> {
        return when (type) {
            NodeType.DICE_ROLL -> mapOf("formula" to "1d20")
            NodeType.MATH -> mapOf("operator" to "+")
            NodeType.COMPARE -> mapOf("operator" to "==")
            NodeType.VARIABLE_SET -> mapOf("varName" to "x")
            NodeType.VARIABLE_GET -> mapOf("varName" to "x")
            NodeType.TEXT -> mapOf("value" to "text")
            NodeType.OUTPUT -> mapOf("message" to "result: {value}")
            NodeType.INPUT_FIELD -> mapOf("fieldId" to "")
            NodeType.LOOP -> mapOf("count" to "5")
            NodeType.DELAY -> mapOf("seconds" to "1.0")
            NodeType.BRANCH -> mapOf("branches" to "2")
            NodeType.EVENT -> mapOf("fieldId" to "", "eventType" to "changed")
            NodeType.SHEET_FIELD -> mapOf("fieldId" to "", "label" to "Поле", "editable" to "true")
            NodeType.MODIFIER -> mapOf("stat" to "", "formula" to "(value - 10) / 2")
            NodeType.ADVANTAGE -> mapOf("type" to "advantage")
            NodeType.DICE_EXPRESSION -> mapOf("formula" to "1d20")
            NodeType.CONCAT -> mapOf("separator" to " ")
            NodeType.TABLE_LOOKUP -> mapOf("table" to """{"0":"значение"}""")
            NodeType.ABILITY_CHECK -> mapOf("stat" to "str")
            NodeType.BUTTON -> mapOf("label" to "Действие")
            NodeType.SCRIPT -> mapOf("code" to "")
            else -> emptyMap()
        }
    }

    private fun uuid() = UUID.randomUUID().toString()
}
