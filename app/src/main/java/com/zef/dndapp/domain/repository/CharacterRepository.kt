package com.zef.dndapp.domain.repository

import com.zef.dndapp.domain.model.PlayerCharacterData

interface CharacterRepository {
    suspend fun saveCharacter(data: PlayerCharacterData)
    suspend fun getCharacter(playerId: String): PlayerCharacterData?
    suspend fun getAllCharacters(): List<PlayerCharacterData>
    suspend fun deleteCharacter(playerId: String)
}
