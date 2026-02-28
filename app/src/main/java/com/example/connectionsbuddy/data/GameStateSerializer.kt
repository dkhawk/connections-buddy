package com.example.connectionsbuddy.data

import androidx.datastore.core.Serializer
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream

class GameStateSerializer(private val moshi: Moshi) : Serializer<GameState> {
    override val defaultValue: GameState
        get() = GameState()

    override suspend fun readFrom(input: InputStream): GameState {
        return try {
            val json = input.bufferedReader().use { it.readText() }
            moshi.adapter(GameState::class.java).fromJson(json) ?: defaultValue
        } catch (e: Exception) {
            defaultValue
        }
    }

    override suspend fun writeTo(t: GameState, output: OutputStream) {
        withContext(Dispatchers.IO) {
            val json = moshi.adapter(GameState::class.java).toJson(t)
            output.write(json.toByteArray())
        }
    }
}
