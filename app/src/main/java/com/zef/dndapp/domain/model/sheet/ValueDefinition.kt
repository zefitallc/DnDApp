package com.zef.dndapp.domain.model.sheet

import kotlinx.serialization.Serializable

@Serializable
data class ValueDefinition(
    val id: String,
    val name: String,
    val variables: List<VariableDef> = emptyList()
)
