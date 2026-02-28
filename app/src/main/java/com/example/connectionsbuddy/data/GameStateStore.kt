package com.example.connectionsbuddy.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.dataStore
import com.squareup.moshi.Moshi

private val moshi = Moshi.Builder().build()

val Context.gameStateStore: DataStore<GameState> by dataStore(
    fileName = "game_state.json",
    serializer = GameStateSerializer(moshi)
)
