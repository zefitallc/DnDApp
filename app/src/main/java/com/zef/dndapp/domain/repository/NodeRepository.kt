package com.zef.dndapp.domain.repository

import com.zef.dndapp.domain.model.node.NodeGraph

interface NodeRepository {
    suspend fun saveGraph(graph: NodeGraph)
    suspend fun getGraph(id: String): NodeGraph?
    suspend fun getAllGraphs(): List<NodeGraph>
    suspend fun deleteGraph(id: String)
}
