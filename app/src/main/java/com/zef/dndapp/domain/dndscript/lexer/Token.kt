package com.zef.dndapp.domain.dndscript.lexer

enum class TokenType {
    IDENT, NUMBER, STRING, BOOL, NULL,

    IF, ELIF, ELSE, FOR, WHILE, FUNC, RETURN, AND, OR, NOT, IN,

    INDENT, DEDENT,

    PLUS, MINUS, MUL, DIV, MOD, POW,
    EQ, NEQ, GT, LT, GTE, LTE, ASSIGN,
    LPAREN, RPAREN, LBRACKET, RBRACKET, LBRACE, RBRACE,
    COLON, COMMA, DOT, NEWLINE, RANGE,

    DICE, TABLE, AT,

    EOF
}

data class Token(
    val type: TokenType,
    val lexeme: String = "",
    val literal: Any? = null,
    val line: Int = 0,
    val column: Int = 0
)
