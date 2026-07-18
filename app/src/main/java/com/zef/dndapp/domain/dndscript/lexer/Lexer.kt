package com.zef.dndapp.domain.dndscript.lexer

class Lexer(private val source: String) {

    private val tokens = mutableListOf<Token>()
    private var start = 0
    private var current = 0
    private var line = 0
    private var column = 0
    private val indentStack = mutableListOf(0)
    private var pendingDedents = 0
    private var atLineStart = true
    private var lineIndent = 0

    private val keywords = mapOf(
        "if" to TokenType.IF, "elif" to TokenType.ELIF,
        "else" to TokenType.ELSE,
        "for" to TokenType.FOR, "while" to TokenType.WHILE,
        "func" to TokenType.FUNC, "return" to TokenType.RETURN,
        "and" to TokenType.AND, "or" to TokenType.OR, "not" to TokenType.NOT,
        "in" to TokenType.IN,
        "true" to TokenType.BOOL, "false" to TokenType.BOOL,
        "null" to TokenType.NULL,
        "table" to TokenType.TABLE
    )

    fun tokenize(): List<Token> {
        while (current < source.length) {
            start = current
            atLineStart = false
            scanToken()
        }
        tokens.add(Token(TokenType.EOF, "", null, line, column))
        return tokens
    }

    private fun scanToken() {
        when (val c = advance()) {
            '(' -> addToken(TokenType.LPAREN)
            ')' -> addToken(TokenType.RPAREN)
            '[' -> addToken(TokenType.LBRACKET)
            ']' -> addToken(TokenType.RBRACKET)
            '{' -> addToken(TokenType.LBRACE)
            '}' -> addToken(TokenType.RBRACE)
            ',' -> addToken(TokenType.COMMA)
            '.' -> addToken(TokenType.DOT)
            ':' -> addToken(TokenType.COLON)
            '@' -> addToken(TokenType.AT)

            '+' -> addToken(TokenType.PLUS)
            '-' -> addToken(TokenType.MINUS)
            '*' -> addToken(TokenType.MUL)
            '/' -> addToken(TokenType.DIV)
            '%' -> addToken(TokenType.MOD)
            '^' -> addToken(TokenType.POW)

            '=' -> {
                if (match('=')) addToken(TokenType.EQ)
                else addToken(TokenType.ASSIGN)
            }
            '!' -> {
                if (match('=')) addToken(TokenType.NEQ)
                else addToken(TokenType.NOT)
            }
            '>' -> {
                if (match('=')) addToken(TokenType.GTE)
                else addToken(TokenType.GT)
            }
            '<' -> {
                if (match('=')) addToken(TokenType.LTE)
                else addToken(TokenType.LT)
            }

            ' ', '\t', '\r' -> { /* skip */ }
            '\n' -> handleNewline()
            '#' -> skipComment()

            '"', '\'' -> readString(c)
            else -> {
                if (c.isDigit()) readNumber()
                else if (isIdentStart(c)) readIdentifier()
                else error("Unexpected character '$c' at $line:$column")
            }
        }
    }

    private fun handleNewline() {
        line++
        column = 0
        start = current

        while (current < source.length && source[current] in " \t") {
            advance()
        }

        if (current >= source.length || source[current] == '\n') {
            return
        }

        lineIndent = current - start
        tokens.add(Token(TokenType.NEWLINE, "\\n", null, line - 1, column))

        when {
            lineIndent > indentStack.last() -> {
                indentStack.add(lineIndent)
                addToken(TokenType.INDENT)
            }
            lineIndent < indentStack.last() -> {
                while (indentStack.isNotEmpty() && lineIndent < indentStack.last()) {
                    indentStack.removeAt(indentStack.size - 1)
                    pendingDedents++
                }
                while (pendingDedents > 0) {
                    addToken(TokenType.DEDENT)
                    pendingDedents--
                }
            }
        }
    }

    private fun skipComment() {
        while (current < source.length && source[current] != '\n') advance()
    }

    private fun readString(quote: Char) {
        while (current < source.length && source[current] != quote) {
            if (source[current] == '\n') line++
            advance()
        }
        if (current >= source.length) {
            error("Unterminated string")
            return
        }
        advance()
        val value = source.substring(start + 1, current - 1)
        addToken(TokenType.STRING, value)
    }

    private fun readNumber() {
        while (current < source.length && source[current].isDigit()) advance()
        if (current < source.length && source[current] == '.' && current + 1 < source.length && source[current + 1].isDigit()) {
            advance()
            while (current < source.length && source[current].isDigit()) advance()
        }
        val text = source.substring(start, current)

        if (current < source.length && source[current] == 'd') {
            advance()
            while (current < source.length && source[current].isDigit()) advance()
            val sides = source.substring(start + text.length + 1, current).toIntOrNull() ?: 0
            val count = text.toIntOrNull() ?: 1
            addToken(TokenType.DICE, "$count d $sides", Pair(count, sides))
        } else {
            val num = if (text.contains('.')) text.toDoubleOrNull() else text.toIntOrNull()
            addToken(TokenType.NUMBER, text, num)
        }
    }

    private fun readIdentifier() {
        while (current < source.length && isIdentPart(source[current])) advance()
        val text = source.substring(start, current)
        val kw = keywords[text]

        if (kw != null) {
            addToken(kw, text)
        } else {
            addToken(TokenType.IDENT, text)
        }
    }

    private fun isIdentStart(c: Char) = c.isLetter() || c == '_'
    private fun isIdentPart(c: Char) = c.isLetterOrDigit() || c == '_'

    private fun advance(): Char {
        column++
        return source[current++]
    }

    private fun match(expected: Char): Boolean {
        if (current >= source.length || source[current] != expected) return false
        current++
        column++
        return true
    }

    private fun addToken(type: TokenType, lexeme: String? = null, literal: Any? = null) {
        val l = lexeme ?: source.substring(start, current)
        tokens.add(Token(type, l, literal, line, column))
    }

    private fun error(message: String) {
        System.err.println("Lexer error at $line:$column: $message")
    }
}
