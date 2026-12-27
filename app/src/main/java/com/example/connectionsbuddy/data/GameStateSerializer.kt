package com.example.connectionsbuddy.data

import androidx.datastore.core.Serializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

class GameStateSerializer(private val json: Json = AppJson) : Serializer<GameState> {
    override val defaultValue: GameState
        get() = GameState()

    override suspend fun readFrom(input: InputStream): GameState {
        return try {
            val raw = input.bufferedReader().use { it.readText() }
            json.decodeFromString(GameState.serializer(), raw)
        } catch (_: Exception) {
            defaultValue
        }
    }

    override suspend fun writeTo(t: GameState, output: OutputStream) {
        withContext(Dispatchers.IO) {
            val raw = json.encodeToString(GameState.serializer(), t)
            output.write(raw.toByteArray())
        }
    }
}
