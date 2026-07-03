package com.zef.dndapp.data.repository

import android.content.Context
import com.zef.dndapp.domain.model.node.NodeGraph
import com.zef.dndapp.domain.repository.NodeRepository
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class NodeRepositoryImpl(
    private val context: Context
) : NodeRepository {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private val dir: File
        get() = File(context.filesDir, "graphs").also { it.mkdirs() }

    override suspend fun saveGraph(graph: NodeGraph) {
        val file = File(dir, "${graph.id}.json")
        file.writeText(json.encodeToString(graph))
    }

    override suspend fun getGraph(id: String): NodeGraph? {
        val file = File(dir, "$id.json")
        return if (file.exists()) json.decodeFromString(file.readText()) else null
    }

    override suspend fun getAllGraphs(): List<NodeGraph> {
        return dir.listFiles()
            ?.filter { it.extension == "json" }
            ?.mapNotNull { try { json.decodeFromString<NodeGraph>(it.readText()) } catch (e: Exception) { null } }
            ?: emptyList()
    }

    override suspend fun deleteGraph(id: String) {
        File(dir, "$id.json").delete()
    }
}
