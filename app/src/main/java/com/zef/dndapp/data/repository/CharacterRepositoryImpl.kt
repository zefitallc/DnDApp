package com.zef.dndapp.data.repository

import android.content.Context
import com.zef.dndapp.domain.model.PlayerCharacterData
import com.zef.dndapp.domain.repository.CharacterRepository
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class CharacterRepositoryImpl(
    private val context: Context
) : CharacterRepository {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private val dir: File
        get() = File(context.filesDir, "characters").also { it.mkdirs() }

    override suspend fun saveCharacter(data: PlayerCharacterData) {
        val file = File(dir, "${data.playerId}.json")
        file.writeText(json.encodeToString(data))
    }

    override suspend fun getCharacter(playerId: String): PlayerCharacterData? {
        val file = File(dir, "$playerId.json")
        return if (file.exists()) json.decodeFromString(file.readText()) else null
    }

    override suspend fun getAllCharacters(): List<PlayerCharacterData> {
        return dir.listFiles()
            ?.filter { it.extension == "json" }
            ?.mapNotNull { try { json.decodeFromString<PlayerCharacterData>(it.readText()) } catch (e: Exception) { null } }
            ?: emptyList()
    }

    override suspend fun deleteCharacter(playerId: String) {
        File(dir, "$playerId.json").delete()
    }
}
