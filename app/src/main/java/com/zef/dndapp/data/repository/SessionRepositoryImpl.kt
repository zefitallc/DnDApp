package com.zef.dndapp.data.repository

import android.content.Context
import com.zef.dndapp.domain.model.SessionSnapshot
import com.zef.dndapp.domain.repository.SessionRepository
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class SessionRepositoryImpl(
    private val context: Context
) : SessionRepository {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private val dir: File
        get() = File(context.filesDir, "sessions").also { it.mkdirs() }

    override suspend fun saveSnapshot(snapshot: SessionSnapshot) {
        val file = File(dir, "${snapshot.id}.json")
        file.writeText(json.encodeToString(snapshot))
    }

    override suspend fun getSnapshot(id: String): SessionSnapshot? {
        val file = File(dir, "$id.json")
        return if (file.exists()) json.decodeFromString(file.readText()) else null
    }

    override suspend fun getAllSnapshots(): List<SessionSnapshot> {
        return dir.listFiles()
            ?.filter { it.extension == "json" }
            ?.mapNotNull { try { json.decodeFromString<SessionSnapshot>(it.readText()) } catch (e: Exception) { null } }
            ?.sortedByDescending { it.timestamp }
            ?: emptyList()
    }

    override suspend fun deleteSnapshot(id: String) {
        File(dir, "$id.json").delete()
    }
}
