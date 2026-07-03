package com.zef.dndapp.domain.model.node

import kotlinx.serialization.Serializable

@Serializable
data class Node(
    val id: String,
    val type: NodeType,
    val label: String,
    val x: Float,
    val y: Float,
    val inputs: List<NodePort>,
    val outputs: List<NodePort>,
    val params: Map<String, String> = emptyMap()
)
