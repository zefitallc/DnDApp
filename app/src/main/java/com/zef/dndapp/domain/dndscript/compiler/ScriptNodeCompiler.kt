package com.zef.dndapp.domain.dndscript.compiler

import com.zef.dndapp.domain.dndscript.lexer.Lexer
import com.zef.dndapp.domain.dndscript.models.ScriptDefinition
import com.zef.dndapp.domain.dndscript.models.ScriptNodeDef
import com.zef.dndapp.domain.dndscript.models.ScriptEventDef
import com.zef.dndapp.domain.dndscript.parser.Parser
import com.zef.dndapp.domain.dndscript.parser.Stmt

object ScriptNodeCompiler {

    fun compile(code: String): ScriptDefinition {
        val lexer = Lexer(code)
        val tokens = lexer.tokenize()
        val parser = Parser(tokens)
        val program = parser.parse()

        val nodes = mutableListOf<ScriptNodeDef>()
        val events = mutableListOf<ScriptEventDef>()

        for (stmt in program.stmts) {
            when (stmt) {
                is Stmt.NodeDef -> {
                    val exitPorts = extractExitPorts(stmt.func.body)
                    nodes.add(ScriptNodeDef(
                        label = stmt.label,
                        params = stmt.func.params,
                        exitPorts = exitPorts,
                        body = stmt.func.body
                    ))
                }
                is Stmt.EventDef -> {
                    events.add(ScriptEventDef(
                        fieldId = stmt.fieldId,
                        eventType = stmt.eventType,
                        params = stmt.func.params,
                        body = stmt.func.body
                    ))
                }
                else -> {}
            }
        }

        return ScriptDefinition(rawCode = code, nodes = nodes, events = events)
    }

    private fun extractExitPorts(body: List<Stmt>): List<String> {
        val calls = mutableSetOf<String>()
        for (stmt in body) {
            extractCalls(stmt, calls)
        }
        val builtins = setOf(
            "output", "sheet", "sheet_of", "send", "dice", "modifier",
            "advantage", "disadvantage", "random", "lookup", "split",
            "join", "number", "string", "len", "round", "floor", "abs",
            "min", "max"
        )
        return calls.filter { it !in builtins }.toList()
    }

    private fun extractCalls(stmt: Stmt, acc: MutableSet<String>) {
        when (stmt) {
            is Stmt.Expression -> extractExprCalls(stmt.expr, acc)
            is Stmt.Assign -> extractExprCalls(stmt.value, acc)
            is Stmt.If -> {
                extractExprCalls(stmt.condition, acc)
                stmt.thenBranch.forEach { extractCalls(it, acc) }
                stmt.elifBranches.forEach { elif ->
                    extractExprCalls(elif.condition, acc)
                    elif.body.forEach { extractCalls(it, acc) }
                }
                stmt.elseBranch?.forEach { extractCalls(it, acc) }
            }
            is Stmt.For -> {
                extractExprCalls(stmt.iterable, acc)
                stmt.body.forEach { extractCalls(it, acc) }
            }
            is Stmt.While -> {
                extractExprCalls(stmt.condition, acc)
                stmt.body.forEach { extractCalls(it, acc) }
            }
            is Stmt.Return -> stmt.value?.let { extractExprCalls(it, acc) }
            is Stmt.FuncDef -> stmt.body.forEach { extractCalls(it, acc) }
            else -> {}
        }
    }

    private fun extractExprCalls(expr: com.zef.dndapp.domain.dndscript.parser.Expr, acc: MutableSet<String>) {
        when (expr) {
            is com.zef.dndapp.domain.dndscript.parser.Expr.Call -> {
                acc.add(expr.callee)
                expr.args.forEach { extractExprCalls(it, acc) }
            }
            is com.zef.dndapp.domain.dndscript.parser.Expr.BinaryOp -> {
                extractExprCalls(expr.left, acc)
                extractExprCalls(expr.right, acc)
            }
            is com.zef.dndapp.domain.dndscript.parser.Expr.UnaryOp -> extractExprCalls(expr.right, acc)
            is com.zef.dndapp.domain.dndscript.parser.Expr.ListLiteral -> expr.elements.forEach { extractExprCalls(it, acc) }
            is com.zef.dndapp.domain.dndscript.parser.Expr.DictLiteral -> expr.entries.map { it.second }.forEach { extractExprCalls(it, acc) }
            is com.zef.dndapp.domain.dndscript.parser.Expr.Range -> {
                extractExprCalls(expr.start, acc)
                extractExprCalls(expr.end, acc)
            }
            is com.zef.dndapp.domain.dndscript.parser.Expr.Interpolation -> extractExprCalls(expr.expr, acc)
            else -> {}
        }
    }
}
