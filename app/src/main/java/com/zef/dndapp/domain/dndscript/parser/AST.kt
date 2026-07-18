package com.zef.dndapp.domain.dndscript.parser

sealed class Stmt {
    data class Expression(val expr: Expr) : Stmt()
    data class Assign(val name: String, val value: Expr) : Stmt()
    data class AssignOp(val name: String, val op: String, val value: Expr) : Stmt()
    data class If(
        val condition: Expr,
        val thenBranch: List<Stmt>,
        val elifBranches: List<ElifBranch>,
        val elseBranch: List<Stmt>?
    ) : Stmt()
    data class For(val variable: String, val iterable: Expr, val body: List<Stmt>) : Stmt()
    data class While(val condition: Expr, val body: List<Stmt>) : Stmt()
    data class FuncDef(val name: String, val params: List<Param>, val body: List<Stmt>) : Stmt()
    data class Return(val value: Expr?) : Stmt()
    data class NodeDef(val label: String, val func: FuncDef) : Stmt()
    data class EventDef(val fieldId: String, val eventType: String, val func: FuncDef) : Stmt()
    data class TableDef(val name: String, val content: String) : Stmt()
}

data class ElifBranch(val condition: Expr, val body: List<Stmt>)
data class Param(val name: String, val type: String = "any")

sealed class Expr {
    data class Literal(val value: Any?) : Expr()
    data class Variable(val name: String) : Expr()
    data class BinaryOp(val left: Expr, val op: String, val right: Expr) : Expr()
    data class UnaryOp(val op: String, val right: Expr) : Expr()
    data class Dice(val count: Int = 1, val sides: Int, val modifier: Int = 0) : Expr()
    data class Call(val callee: String, val args: List<Expr>) : Expr()
    data class PropertyCall(val obj: String, val method: String, val args: List<Expr>) : Expr()
    data class ListLiteral(val elements: List<Expr>) : Expr()
    data class DictLiteral(val entries: List<Pair<String, Expr>>) : Expr()
    data class Range(val start: Expr, val end: Expr) : Expr()
    data class Interpolation(val expr: Expr) : Expr()
}

data class Program(val stmts: List<Stmt>)
