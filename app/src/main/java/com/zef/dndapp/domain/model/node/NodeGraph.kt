package com.zef.dndapp.domain.model.node

import kotlinx.serialization.Serializable

@Serializable
data class NodeGraph(
    val id: String,
    val name: String,
    val nodes: List<Node> = emptyList(),
    val connections: List<NodeConnection> = emptyList()
)
