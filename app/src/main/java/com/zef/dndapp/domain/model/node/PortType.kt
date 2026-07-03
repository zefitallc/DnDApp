package com.zef.dndapp.domain.model.node

enum class PortType(val color: Long) {
    EXEC(0xFFB0BEC5),
    NUMBER(0xFF2196F3),
    TEXT(0xFF4CAF50),
    BOOL(0xFFFFC107),
    ANY(0xFF9E9E9E)
}
