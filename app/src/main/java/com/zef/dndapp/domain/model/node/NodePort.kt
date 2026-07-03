package com.zef.dndapp.domain.model.node

import kotlinx.serialization.Serializable

@Serializable
data class NodePort(
    val id: String,
    val label: String,
    val portType: PortType,
    val direction: PortDirection
)
