package com.zef.dndapp.network.protocol

import com.zef.dndapp.network.message.GameMessage
import kotlinx.serialization.json.Json

object JsonProtocol {

    private val json = Json {

        prettyPrint = true

        ignoreUnknownKeys = true
    }

    fun encode(
        message: GameMessage
    ): String {

        return json.encodeToString(
            GameMessage.serializer(),
            message
        )
    }

    fun decode(
        raw: String
    ): GameMessage {

        return json.decodeFromString(
            GameMessage.serializer(),
            raw
        )
    }
}