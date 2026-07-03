package com.zef.dndapp.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class SessionSnapshot(
    val id: String,
    val name: String,
    val timestamp: Long,
    val players: List<Player>,
    val characterData: Map<String, PlayerCharacterData>,
    val activeGraphId: String? = null
)
