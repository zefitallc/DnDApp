package com.zef.dndapp.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class PlacedField(
    val variableId: String,
    val x: Float = 0f,
    val y: Float = 0f,
    val customWidth: Float = 0f,
    val customHeight: Float = 0f,
    val isPinned: Boolean = false,
    val colorIndex: Int = -1
)
