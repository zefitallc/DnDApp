package com.zef.dndapp.network.message

import kotlinx.serialization.Serializable

@Serializable
data class GameMessage(

    val type: String,

    val sender: String,

    val content: String
)