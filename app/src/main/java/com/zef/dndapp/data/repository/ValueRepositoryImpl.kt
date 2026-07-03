package com.zef.dndapp.data.repository

import android.content.Context
import com.zef.dndapp.domain.model.sheet.ValueDefinition
import com.zef.dndapp.domain.repository.ValueRepository
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class ValueRepositoryImpl(
    private val context: Context
) : ValueRepository {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private val dir: File
        get() = File(context.filesDir, "definitions").also { it.mkdirs() }

    override suspend fun saveDefinition(def: ValueDefinition) {
        val file = File(dir, "${def.id}.json")
        file.writeText(json.encodeToString(def))
    }

    override suspend fun getDefinition(id: String): ValueDefinition? {
        val file = File(dir, "$id.json")
        return if (file.exists()) json.decodeFromString(file.readText()) else null
    }

    override suspend fun getAllDefinitions(): List<ValueDefinition> {
        return dir.listFiles()
            ?.filter { it.extension == "json" }
            ?.mapNotNull { try { json.decodeFromString<ValueDefinition>(it.readText()) } catch (e: Exception) { null } }
            ?: emptyList()
    }

    override suspend fun deleteDefinition(id: String) {
        File(dir, "$id.json").delete()
    }
}
