package com.zef.dndapp.domain.model

data class SessionState(
    val players: List<Player> = emptyList(),
    val characterData: Map<String, PlayerCharacterData> = emptyMap(),
    val activeGraphId: String? = null,
    val isGameRunning: Boolean = false
)