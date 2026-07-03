package com.zef.dndapp.domain.model.sheet

import kotlinx.serialization.Serializable

@Serializable
data class VariableDef(
    val id: String,
    val name: String,
    val type: String = "string",
    val defaultValue: String = "",
    val min: String = "",
    val max: String = ""
)
