package com.zef.dndapp.domain.dndscript.interpreter

import com.zef.dndapp.domain.dndscript.parser.*
import kotlin.random.Random

class Interpreter(private val context: DnDScriptContext) {

    private val globalEnv = Environment()
    private var currentEnv = globalEnv

    init {
        Builtins.register(globalEnv, context)
    }

    fun interpret(program: Program): Value {
        for (t in context.tables) {
            globalEnv.define(t.key, Str(t.value))
        }
        return executeBlock(program.stmts, globalEnv)
    }

    fun callFunction(name: String, args: List<Value>): Value {
        val fn = currentEnv.get(name)
        return when (fn) {
            is NativeFunc -> fn.fn(args)
            is UserFunc -> {
                val env = Environment(currentEnv)
                fn.params.forEachIndexed { i, param ->
                    env.define(param.name, args.getOrElse(i) { Null })
                }
                currentEnv = env
                try {
                    executeBlock(fn.body, env)
                } finally {
                    currentEnv = currentEnv.parent ?: currentEnv
                }
            }
            else -> throw InterpreterException("'$name' is not a function")
        }
    }

    private var returnValue: Value? = null

    private fun executeBlock(stmts: List<Stmt>, env: Environment): Value {
        val previous = currentEnv
        currentEnv = env
        returnValue = null
        try {
            for (stmt in stmts) {
                execute(stmt)
                if (returnValue != null) break
            }
            return returnValue ?: Null
        } finally {
            currentEnv = previous
        }
    }

    private fun execute(stmt: Stmt) {
        when (stmt) {
            is Stmt.Expression -> evaluate(stmt.expr)
            is Stmt.Assign -> {
                val value = evaluate(stmt.value)
                currentEnv.set(stmt.name, value)
            }
            is Stmt.AssignOp -> {
                val current = currentEnv.get(stmt.name)
                val right = evaluate(stmt.value)
                val result = when (stmt.op) {
                    "+" -> binOp(current, right, "+")
                    "-" -> binOp(current, right, "-")
                    "*" -> binOp(current, right, "*")
                    "/" -> binOp(current, right, "/")
                    else -> throw InterpreterException("Unknown operator ${stmt.op}=")
                }
                currentEnv.set(stmt.name, result)
            }
            is Stmt.If -> {
                val cond = evaluate(stmt.condition)
                if (cond.isTruthy()) {
                    executeBlock(stmt.thenBranch, Environment(currentEnv))
                } else {
                    var handled = false
                    for (elif in stmt.elifBranches) {
                        if (evaluate(elif.condition).isTruthy()) {
                            executeBlock(elif.body, Environment(currentEnv))
                            handled = true
                            break
                        }
                    }
                    if (!handled && stmt.elseBranch != null) {
                        executeBlock(stmt.elseBranch, Environment(currentEnv))
                    }
                }
            }
            is Stmt.For -> {
                val iterable = evaluate(stmt.iterable)
                val elements = when (iterable) {
                    is Value.ListValue -> iterable.elements
                    is Value.NumberValue -> {
                        val n = iterable.value.toInt()
                        (0 until n).map { Number(it.toDouble()) }
                    }
                    is Value.StringValue -> iterable.value.map { Str(it.toString()) }
                    else -> emptyList()
                }
                for (element in elements) {
                    val loopEnv = Environment(currentEnv)
                    loopEnv.define(stmt.variable, element)
                    executeBlock(stmt.body, loopEnv)
                    if (returnValue != null) break
                }
            }
            is Stmt.While -> {
                while (evaluate(stmt.condition).isTruthy()) {
                    executeBlock(stmt.body, Environment(currentEnv))
                    if (returnValue != null) break
                }
            }
            is Stmt.FuncDef -> {
                currentEnv.define(stmt.name, UserFunc(stmt.name, stmt.params, stmt.body))
            }
            is Stmt.Return -> {
                returnValue = if (stmt.value != null) evaluate(stmt.value) else Null
            }
            is Stmt.NodeDef -> {
                currentEnv.define("__node_${stmt.label}", UserFunc(stmt.label, stmt.func.params, stmt.func.body))
            }
            is Stmt.EventDef -> {
                currentEnv.define("__event_${stmt.fieldId}_${stmt.eventType}", UserFunc("on_${stmt.fieldId}", stmt.func.params, stmt.func.body))
            }
            is Stmt.TableDef -> {
                context.tables.toMutableMap()[stmt.name] = stmt.content
                currentEnv.define(stmt.name, Str(stmt.content))
            }
        }
    }

    private fun evaluate(expr: Expr): Value {
        return when (expr) {
            is Expr.Literal -> when (expr.value) {
                null -> Null
                is Boolean -> Bool(expr.value)
                is Int -> Number(expr.value.toDouble())
                is Double -> Number(expr.value)
                is String -> Str(expr.value)
                else -> Str(expr.value.toString())
            }
            is Expr.Variable -> currentEnv.get(expr.name)
            is Expr.BinaryOp -> {
                val left = evaluate(expr.left)
                val right = evaluate(expr.right)
                binOp(left, right, expr.op)
            }
            is Expr.UnaryOp -> {
                val right = evaluate(expr.right)
                when (expr.op) {
                    "-" -> Number(-right.asDouble())
                    "!" -> Bool(!right.isTruthy())
                    else -> throw InterpreterException("Unknown unary operator ${expr.op}")
                }
            }
            is Expr.Dice -> {
                var total = 0
                for (i in 0 until expr.count) {
                    total += Random.nextInt(1, expr.sides + 1)
                }
                Number((total + expr.modifier).toDouble())
            }
            is Expr.Call -> callFunction(expr.callee, expr.args.map { evaluate(it) })
            is Expr.PropertyCall -> {
                if (expr.obj == "game") {
                    val gameObj = currentEnv.get("game")
                    if (gameObj is NativeGameObj) {
                        if (expr.args.isEmpty()) {
                            gameObj.getProperty(expr.method)
                        } else {
                            gameObj.callMethod(expr.method, expr.args.map { evaluate(it) })
                        }
                    } else throw InterpreterException("game object not available")
                } else throw InterpreterException("Unknown object: ${expr.obj}")
            }
            is Expr.ListLiteral -> List(expr.elements.map { evaluate(it) })
            is Expr.DictLiteral -> {
                val entries = expr.entries.associate { it.first to evaluate(it.second) }
                Dict(entries)
            }
            is Expr.Range -> {
                val start = evaluate(expr.start).asDouble().toInt()
                val end = evaluate(expr.end).asDouble().toInt()
                List((start..end).map { Number(it.toDouble()) })
            }
            is Expr.Interpolation -> {
                val inner = evaluate(expr.expr)
                Str(inner.toString())
            }
        }
    }

    private fun binOp(left: Value, right: Value, op: String): Value {
        return when (op) {
            "+" -> when {
                left is Value.NumberValue && right is Value.NumberValue -> Number(left.value + right.value)
                left is Value.StringValue || right is Value.StringValue -> Str(left.toString() + right.toString())
                left is Value.ListValue && right is Value.ListValue -> List(left.elements + right.elements)
                else -> Number(left.asDouble() + right.asDouble())
            }
            "-" -> Number(left.asDouble() - right.asDouble())
            "*" -> Number(left.asDouble() * right.asDouble())
            "/" -> Number(left.asDouble() / right.asDouble())
            "%" -> Number(left.asDouble() % right.asDouble())
            "==" -> Bool(left.toString() == right.toString())
            "!=" -> Bool(left.toString() != right.toString())
            ">" -> Bool(left.asDouble() > right.asDouble())
            "<" -> Bool(left.asDouble() < right.asDouble())
            ">=" -> Bool(left.asDouble() >= right.asDouble())
            "<=" -> Bool(left.asDouble() <= right.asDouble())
            "and" -> Bool(left.isTruthy() && right.isTruthy())
            "or" -> Bool(left.isTruthy() || right.isTruthy())
            else -> throw InterpreterException("Unknown operator $op")
        }
    }
}

class UserFunc(
    val name: String,
    val params: List<Param>,
    val body: List<Stmt>
) : Value() {
    override fun toString() = "<func $name>"
}
