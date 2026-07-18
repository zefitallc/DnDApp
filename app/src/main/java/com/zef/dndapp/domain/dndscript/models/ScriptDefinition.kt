package com.zef.dndapp.domain.dndscript.models

import com.zef.dndapp.domain.dndscript.parser.Param
import com.zef.dndapp.domain.dndscript.parser.Stmt

data class ScriptNodeDef(
    val label: String,
    val params: List<Param>,
    val exitPorts: List<String>,
    val body: List<Stmt>
)

data class ScriptEventDef(
    val fieldId: String,
    val eventType: String,
    val params: List<Param>,
    val body: List<Stmt>
)

data class ScriptDefinition(
    val rawCode: String,
    val nodes: List<ScriptNodeDef> = emptyList(),
    val events: List<ScriptEventDef> = emptyList()
)
