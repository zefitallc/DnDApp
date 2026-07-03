package com.zef.dndapp.domain.model.node

import kotlinx.serialization.Serializable

@Serializable
data class NodeConnection(
    val id: String,
    val fromNodeId: String,
    val fromPortId: String,
    val toNodeId: String,
    val toPortId: String
)
