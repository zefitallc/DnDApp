package com.zef.dndapp.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class PlayerCharacterData(
    val playerId: String,
    val definitionId: String = "",
    val fieldValues: Map<String, String> = emptyMap(),
    val fieldMin: Map<String, Int> = emptyMap(),
    val fieldMax: Map<String, Int> = emptyMap(),
    val placedFields: List<PlacedField> = emptyList()
)
