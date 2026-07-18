package com.zef.dndapp.domain.dndscript.parser

import com.zef.dndapp.domain.dndscript.lexer.Token
import com.zef.dndapp.domain.dndscript.lexer.TokenType

class Parser(private val tokens: List<Token>) {

    private var pos = 0

    fun parse(): Program {
        val stmts = mutableListOf<Stmt>()
        while (!isAtEnd()) {
            val stmt = statement()
            if (stmt != null) stmts.add(stmt)
        }
        return Program(stmts)
    }

    private fun statement(): Stmt? {
        if (check(TokenType.NEWLINE)) {
            advance()
            return null
        }
        if (check(TokenType.AT)) return nodeOrEventDef()
        if (check(TokenType.FUNC)) return funcDef()
        if (check(TokenType.TABLE)) return tableDef()
        if (check(TokenType.IF)) return ifStmt()
        if (check(TokenType.FOR)) return forStmt()
        if (check(TokenType.WHILE)) return whileStmt()
        if (check(TokenType.RETURN)) return returnStmt()
        if (check(TokenType.DEDENT)) {
            advance()
            return null
        }
        return exprStatement()
    }

    private fun nodeOrEventDef(): Stmt {
        consume(TokenType.AT, "expected @")
        val decorator = consume(TokenType.IDENT, "expected @node or @on").lexeme
        consume(TokenType.LPAREN, "expected (")
        if (decorator == "node") {
            val label = consume(TokenType.STRING, "expected node label").literal as String
            consume(TokenType.RPAREN, "expected )")
            val fn = funcDef() as Stmt.FuncDef
            return Stmt.NodeDef(label, fn)
        } else {
            val fieldId = consume(TokenType.STRING, "expected fieldId").literal as String
            consume(TokenType.COMMA, "expected ,")
            val eventType = consume(TokenType.STRING, "expected event type").literal as String
            consume(TokenType.RPAREN, "expected )")
            val fn = funcDef() as Stmt.FuncDef
            return Stmt.EventDef(fieldId, eventType, fn)
        }
    }

    private fun funcDef(): Stmt {
        consume(TokenType.FUNC, "expected func")
        val name = consume(TokenType.IDENT, "expected function name").lexeme
        consume(TokenType.LPAREN, "expected (")
        val params = mutableListOf<Param>()
        if (!check(TokenType.RPAREN)) {
            do {
                val pName = consume(TokenType.IDENT, "expected parameter name").lexeme
                val pType = if (match(TokenType.COLON)) {
                    consume(TokenType.IDENT, "expected type").lexeme
                } else "any"
                params.add(Param(pName, pType))
            } while (match(TokenType.COMMA))
        }
        consume(TokenType.RPAREN, "expected )")
        consume(TokenType.COLON, "expected :")
        val body = block()
        return Stmt.FuncDef(name, params, body)
    }

    private fun tableDef(): Stmt {
        consume(TokenType.TABLE, "expected table")
        val name = consume(TokenType.IDENT, "expected table name").lexeme
        consume(TokenType.ASSIGN, "expected =")
        val content = consume(TokenType.STRING, "expected table content").literal as String
        return Stmt.TableDef(name, content)
    }

    private fun ifStmt(): Stmt {
        consume(TokenType.IF, "expected if")
        val condition = expression()
        consume(TokenType.COLON, "expected :")
        val thenBranch = block()

        val elifs = mutableListOf<ElifBranch>()
        while (check(TokenType.ELIF)) {
            advance()
            val elifCond = expression()
            consume(TokenType.COLON, "expected :")
            elifs.add(ElifBranch(elifCond, block()))
        }

        val elseBranch = if (match(TokenType.ELSE)) {
            consume(TokenType.COLON, "expected :")
            block()
        } else null

        return Stmt.If(condition, thenBranch, elifs, elseBranch)
    }

    private fun forStmt(): Stmt {
        consume(TokenType.FOR, "expected for")
        val varName = consume(TokenType.IDENT, "expected variable name").lexeme
        consume(TokenType.IN, "expected in")
        val iterable = expression()
        consume(TokenType.COLON, "expected :")
        return Stmt.For(varName, iterable, block())
    }

    private fun whileStmt(): Stmt {
        consume(TokenType.WHILE, "expected while")
        val condition = expression()
        consume(TokenType.COLON, "expected :")
        return Stmt.While(condition, block())
    }

    private fun returnStmt(): Stmt {
        consume(TokenType.RETURN, "expected return")
        val value = if (!check(TokenType.NEWLINE) && !check(TokenType.DEDENT) && !check(TokenType.EOF)) {
            expression()
        } else null
        return Stmt.Return(value)
    }

    private fun exprStatement(): Stmt {
        val expr = expression()

        if (match(TokenType.ASSIGN)) {
            if (expr is Expr.Variable) {
                return Stmt.Assign(expr.name, expression())
            }
            throw error("Invalid assignment target")
        }

        if (match(TokenType.PLUS) && check(TokenType.ASSIGN)) {
            advance()
            val value = expression()
            if (expr is Expr.Variable) return Stmt.AssignOp(expr.name, "+", value)
            throw error("Invalid += target")
        }
        if (match(TokenType.MINUS) && check(TokenType.ASSIGN)) {
            advance()
            val value = expression()
            if (expr is Expr.Variable) return Stmt.AssignOp(expr.name, "-", value)
            throw error("Invalid -= target")
        }
        if (match(TokenType.MUL) && check(TokenType.ASSIGN)) {
            advance()
            val value = expression()
            if (expr is Expr.Variable) return Stmt.AssignOp(expr.name, "*", value)
            throw error("Invalid *= target")
        }
        if (match(TokenType.DIV) && check(TokenType.ASSIGN)) {
            advance()
            val value = expression()
            if (expr is Expr.Variable) return Stmt.AssignOp(expr.name, "/", value)
            throw error("Invalid /= target")
        }

        return Stmt.Expression(expr)
    }

    private fun block(): List<Stmt> {
        if (!match(TokenType.INDENT)) {
            return listOf(statement() ?: return emptyList())
        }
        val stmts = mutableListOf<Stmt>()
        while (!check(TokenType.DEDENT) && !isAtEnd()) {
            val s = statement()
            if (s != null) stmts.add(s)
        }
        if (check(TokenType.DEDENT)) advance()
        return stmts
    }

    private fun expression(): Expr = orExpr()

    private fun orExpr(): Expr {
        var expr = andExpr()
        while (match(TokenType.OR)) {
            val op = previous().lexeme
            val right = andExpr()
            expr = Expr.BinaryOp(expr, op, right)
        }
        return expr
    }

    private fun andExpr(): Expr {
        var expr = notExpr()
        while (match(TokenType.AND)) {
            val op = previous().lexeme
            val right = notExpr()
            expr = Expr.BinaryOp(expr, op, right)
        }
        return expr
    }

    private fun notExpr(): Expr {
        if (match(TokenType.NOT)) {
            return Expr.UnaryOp("!", notExpr())
        }
        return comparison()
    }

    private fun comparison(): Expr {
        var expr = addition()
        while (match(TokenType.EQ, TokenType.NEQ, TokenType.GT, TokenType.LT, TokenType.GTE, TokenType.LTE)) {
            val op = previous().lexeme
            val right = addition()
            expr = Expr.BinaryOp(expr, op, right)
        }
        return expr
    }

    private fun addition(): Expr {
        var expr = term()
        while (match(TokenType.PLUS, TokenType.MINUS)) {
            val op = previous().lexeme
            val right = term()
            expr = Expr.BinaryOp(expr, op, right)
        }
        return expr
    }

    private fun term(): Expr {
        var expr = unary()
        while (match(TokenType.MUL, TokenType.DIV, TokenType.MOD)) {
            val op = previous().lexeme
            val right = unary()
            expr = Expr.BinaryOp(expr, op, right)
        }
        return expr
    }

    private fun unary(): Expr {
        if (match(TokenType.MINUS, TokenType.NOT)) {
            return Expr.UnaryOp(previous().lexeme, unary())
        }
        return primary()
    }

    private fun primary(): Expr {
        if (match(TokenType.NUMBER)) {
            return Expr.Literal(previous().literal)
        }
        if (match(TokenType.STRING)) {
            return Expr.Literal(previous().literal)
        }
        if (match(TokenType.BOOL)) {
            return Expr.Literal(previous().lexeme.toBoolean())
        }
        if (match(TokenType.NULL)) {
            return Expr.Literal(null)
        }
        if (match(TokenType.DICE)) {
            val pair = previous().literal as Pair<*, *>
            return Expr.Dice(pair.first as Int, pair.second as Int)
        }
        if (match(TokenType.LBRACKET)) {
            val elements = mutableListOf<Expr>()
            if (!check(TokenType.RBRACKET)) {
                do {
                    elements.add(expression())
                } while (match(TokenType.COMMA))
            }
            consume(TokenType.RBRACKET, "expected ]")
            return Expr.ListLiteral(elements)
        }
        if (match(TokenType.LBRACE)) {
            val entries = mutableListOf<Pair<String, Expr>>()
            if (!check(TokenType.RBRACE)) {
                do {
                    val key = consume(TokenType.STRING, "expected string key").literal as String
                    consume(TokenType.COLON, "expected :")
                    entries.add(key to expression())
                } while (match(TokenType.COMMA))
            }
            consume(TokenType.RBRACE, "expected }")
            return Expr.DictLiteral(entries)
        }
        if (match(TokenType.LPAREN)) {
            val expr = expression()
            consume(TokenType.RPAREN, "expected )")
            return expr
        }
        if (match(TokenType.LBRACE)) {
            val expr = expression()
            consume(TokenType.RBRACE, "expected }")
            return Expr.Interpolation(expr)
        }

        if (check(TokenType.IDENT)) {
            val name = peek().lexeme

            if (name == "sheet" || name == "sheet_of") {
                val ident = advance()
                consume(TokenType.LPAREN, "expected (")
                val args = mutableListOf<Expr>()
                if (!check(TokenType.RPAREN)) {
                    do {
                        args.add(expression())
                    } while (match(TokenType.COMMA))
                }
                consume(TokenType.RPAREN, "expected )")

                return when {
                    ident.lexeme == "sheet" && args.size == 1 -> Expr.Call("sheet", args)
                    ident.lexeme == "sheet" && args.size == 2 -> Expr.Call("sheet_write", args)
                    ident.lexeme == "sheet_of" && args.size == 2 -> Expr.Call("sheet_of_read", args)
                    ident.lexeme == "sheet_of" && args.size == 3 -> Expr.Call("sheet_of_write", args)
                    else -> throw error("Invalid sheet() call: ${args.size} args")
                }
            }

            if (name == "game") {
                advance()
                consume(TokenType.DOT, "expected .")
                val method = consume(TokenType.IDENT, "expected property/method").lexeme
                if (check(TokenType.LPAREN)) {
                    advance()
                    val args = mutableListOf<Expr>()
                    if (!check(TokenType.RPAREN)) {
                        do {
                            args.add(expression())
                        } while (match(TokenType.COMMA))
                    }
                    consume(TokenType.RPAREN, "expected )")
                    return Expr.PropertyCall("game", method, args)
                }
                return Expr.PropertyCall("game", method, emptyList())
            }

            advance()
            if (match(TokenType.LPAREN)) {
                val args = mutableListOf<Expr>()
                if (!check(TokenType.RPAREN)) {
                    do {
                        args.add(expression())
                    } while (match(TokenType.COMMA))
                }
                consume(TokenType.RPAREN, "expected )")
                return Expr.Call(name, args)
            }

            if (match(TokenType.DOT, TokenType.DOT)) {
                val end = expression()
                return Expr.Range(Expr.Variable(name), end)
            }

            return Expr.Variable(name)
        }

        if (match(TokenType.NUMBER)) {
            val num = previous().literal
            if (check(TokenType.DICE)) {
                advance()
                val sides = consume(TokenType.NUMBER, "expected die sides").literal as Int
                val mod = if (match(TokenType.PLUS)) {
                    consume(TokenType.NUMBER, "expected modifier").literal as Int
                } else if (match(TokenType.MINUS)) {
                    -(consume(TokenType.NUMBER, "expected modifier").literal as Int)
                } else 0
                return Expr.Dice(num as Int, sides, mod)
            }
            return Expr.Literal(num)
        }

        throw error("Expected expression at ${peek().line}:${peek().column}")
    }

    private fun match(vararg types: TokenType): Boolean {
        for (type in types) {
            if (check(type)) {
                advance()
                return true
            }
        }
        return false
    }

    private fun check(type: TokenType): Boolean {
        if (isAtEnd()) return false
        return peek().type == type
    }

    private fun advance(): Token {
        if (!isAtEnd()) pos++
        return previous()
    }

    private fun isAtEnd() = peek().type == TokenType.EOF

    private fun peek() = tokens[pos]

    private fun previous() = tokens[pos - 1]

    private fun consume(type: TokenType, message: String): Token {
        if (check(type)) return advance()
        throw error("$message at ${peek().line}:${peek().column}, got ${peek().lexeme}")
    }

    private fun error(message: String): Exception {
        val t = if (pos < tokens.size) peek() else tokens.last()
        throw ParserException("$message (line ${t.line}:${t.column})")
    }
}

class ParserException(message: String) : Exception(message)
