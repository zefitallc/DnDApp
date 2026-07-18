package com.zef.dndapp.domain.dndscript.interpreter

import com.zef.dndapp.domain.model.PlayerCharacterData
import kotlin.random.Random

data class PlayerInfo(
    val id: String,
    val name: String,
    val characterData: PlayerCharacterData? = null
)

class DnDScriptContext(
    val selfId: String,
    val allPlayers: Map<String, PlayerInfo>,
    val onLog: (String) -> Unit,
    val onFieldRead: (playerId: String, fieldId: String) -> String?,
    val onFieldWrite: (playerId: String, fieldId: String, value: String) -> Unit,
    val onSend: (playerId: String, message: String) -> Unit,
    val tables: MutableMap<String, String> = mutableMapOf()
)

object Builtins {

    fun register(env: Environment, ctx: DnDScriptContext) {
        env.define("output", NativeFunc("output") { args ->
            val msg = args.getOrElse(0) { Str("") }.toString()
            ctx.onLog(msg)
            Null
        })

        env.define("sheet", NativeFunc("sheet") { args ->
            val field = args.getOrElse(0) { Str("") }.toString()
            when (args.size) {
                1 -> ctx.onFieldRead(ctx.selfId, field)?.let { Str(it) } ?: Null
                2 -> {
                    val value = args[1].toString()
                    ctx.onFieldWrite(ctx.selfId, field, value)
                    Null
                }
                else -> throw InterpreterException("sheet() takes 1 or 2 arguments")
            }
        })

        env.define("sheet_of", NativeFunc("sheet_of") { args ->
            if (args.size < 2) throw InterpreterException("sheet_of() needs at least 2 arguments")
            val target = resolvePlayer(args[0], ctx)
            val field = args[1].toString()
            when (args.size) {
                2 -> ctx.onFieldRead(target, field)?.let { Str(it) } ?: Null
                3 -> {
                    val value = args[2].toString()
                    ctx.onFieldWrite(target, field, value)
                    Null
                }
                else -> throw InterpreterException("sheet_of() takes 2 or 3 arguments")
            }
        })

        env.define("send", NativeFunc("send") { args ->
            val target = resolvePlayer(args.getOrElse(0) { Str("") }, ctx)
            val msg = args.getOrElse(1) { Str("") }.toString()
            ctx.onSend(target, msg)
            Null
        })

        env.define("dice", NativeFunc("dice") { args ->
            val expr = args.getOrElse(0) { Str("1d20") }.toString()
            Str(rollDice(expr).toString())
        })

        env.define("modifier", NativeFunc("modifier") { args ->
            val value = args.getOrElse(0) { Number(10) }.asDouble()
            Number(((value - 10) / 2).toInt().toDouble())
        })

        env.define("advantage", NativeFunc("advantage") { args ->
            val base = args.getOrElse(0) { Number(0) }.asDouble().toInt()
            val r1 = Random.nextInt(1, base + 1)
            val r2 = Random.nextInt(1, base + 1)
            Number(maxOf(r1, r2).toDouble())
        })

        env.define("disadvantage", NativeFunc("disadvantage") { args ->
            val base = args.getOrElse(0) { Number(0) }.asDouble().toInt()
            val r1 = Random.nextInt(1, base + 1)
            val r2 = Random.nextInt(1, base + 1)
            Number(minOf(r1, r2).toDouble())
        })

        env.define("random", NativeFunc("random") { args ->
            val min = args.getOrElse(0) { Number(0) }.asDouble().toInt()
            val max = args.getOrElse(1) { Number(100) }.asDouble().toInt()
            Number(Random.nextInt(min, max + 1).toDouble())
        })

        env.define("lookup", NativeFunc("lookup") { args ->
            val tableStr = args.getOrElse(0) { Str("") }.toString()
            val key = args.getOrElse(1) { Number(0) }.asDouble().toInt()
            Str(lookupTable(tableStr, key))
        })

        env.define("split", NativeFunc("split") { args ->
            val text = args.getOrElse(0) { Str("") }.toString()
            val sep = args.getOrElse(1) { Str(",") }.toString()
            List(text.split(sep).map { Str(it) })
        })

        env.define("join", NativeFunc("join") { args ->
            val list = args.getOrElse(0) { List(emptyList()) }.asList()
            val sep = args.getOrElse(1) { Str(",") }.toString()
            Str(list.joinToString(sep) { it.toString() })
        })

        env.define("number", NativeFunc("number") { args ->
            val v = args.getOrElse(0) { Str("0") }.toString()
            Number(v.toDoubleOrNull() ?: 0.0)
        })

        env.define("string", NativeFunc("string") { args ->
            val v = args.getOrElse(0) { Null }
            Str(v.toString())
        })

        env.define("len", NativeFunc("len") { args ->
            val v = args.getOrElse(0) { List(emptyList()) }
            Number(when (v) {
                is Value.ListValue -> v.elements.size.toDouble()
                is Value.StringValue -> v.value.length.toDouble()
                is Value.DictValue -> v.entries.size.toDouble()
                else -> 0.0
            })
        })

        env.define("round", NativeFunc("round") { args ->
            val v = args.getOrElse(0) { Number(0) }.asDouble()
            Number(kotlin.math.round(v))
        })

        env.define("floor", NativeFunc("floor") { args ->
            val v = args.getOrElse(0) { Number(0) }.asDouble()
            Number(kotlin.math.floor(v))
        })

        env.define("abs", NativeFunc("abs") { args ->
            val v = args.getOrElse(0) { Number(0) }.asDouble()
            Number(kotlin.math.abs(v))
        })

        env.define("min", NativeFunc("min") { args ->
            val a = args.getOrElse(0) { Number(0) }.asDouble()
            val b = args.getOrElse(1) { Number(0) }.asDouble()
            Number(minOf(a, b))
        })

        env.define("max", NativeFunc("max") { args ->
            val a = args.getOrElse(0) { Number(0) }.asDouble()
            val b = args.getOrElse(1) { Number(0) }.asDouble()
            Number(maxOf(a, b))
        })

        // game object
        env.define("game", NativeGameObj(ctx))
    }

    private fun resolvePlayer(arg: Value, ctx: DnDScriptContext): String {
        val raw = arg.toString()
        if (raw == "self") return ctx.selfId
        if (raw in ctx.allPlayers) return raw
        val byName = ctx.allPlayers.values.find { it.name == raw }
        if (byName != null) return byName.id
        return raw
    }

    private fun rollDice(expr: String): Int {
        val regex = Regex("""(\d+)?d(\d+)(?:\s*([+-])\s*(\d+))?""")
        val m = regex.find(expr.trim()) ?: return expr.toIntOrNull() ?: 0
        val count = m.groupValues[1].toIntOrNull() ?: 1
        val sides = m.groupValues[2].toIntOrNull() ?: 20
        val sign = m.groupValues[3]
        val mod = m.groupValues[4].toIntOrNull() ?: 0
        var total = 0
        for (i in 0 until count) total += Random.nextInt(1, sides + 1)
        return if (sign == "-") total - mod else total + mod
    }

    private fun lookupTable(tableStr: String, key: Int): String {
        val lines = tableStr.lines().map { it.trim() }.filter { it.isNotBlank() }
        for (line in lines) {
            val rangeMatch = Regex("""(\d+)\s*-\s*(\d+)\s*:\s*(.*)""").find(line)
            if (rangeMatch != null) {
                val lo = rangeMatch.groupValues[1].toInt()
                val hi = rangeMatch.groupValues[2].toInt()
                if (key in lo..hi) return rangeMatch.groupValues[3].trim()
                continue
            }
            val singleMatch = Regex("""(\d+)\s*:\s*(.*)""").find(line)
            if (singleMatch != null) {
                val num = singleMatch.groupValues[1].toInt()
                if (key == num) return singleMatch.groupValues[2].trim()
            }
        }
        return "ничего"
    }
}

class NativeFunc(val name: String, val fn: (List<Value>) -> Value) : Value() {
    override fun toString() = "<native $name>"
}

class NativeGameObj(val ctx: DnDScriptContext) : Value() {
    override fun toString() = "<game>"

    fun getProperty(name: String): Value = when (name) {
        "me" -> Str(ctx.selfId)
        "players" -> List(ctx.allPlayers.keys.map { Str(it) })
        else -> Null
    }

    fun callMethod(name: String, args: List<Value>): Value = when (name) {
        "player_name" -> {
            val id = args.getOrElse(0) { Str("") }.toString()
            Str(ctx.allPlayers[id]?.name ?: id)
        }
        "player_id" -> {
            val rawName = args.getOrElse(0) { Str("") }.toString()
            val found = ctx.allPlayers.values.find { it.name == rawName }
            Str(found?.id ?: rawName)
        }
        else -> throw InterpreterException("Unknown game method: $name")
    }
}
