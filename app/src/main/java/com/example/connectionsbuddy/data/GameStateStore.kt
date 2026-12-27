package com.example.connectionsbuddy.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.dataStore

val Context.gameStateStore: DataStore<GameState> by dataStore(
    fileName = "game_state.json",
    serializer = GameStateSerializer(AppJson)
)
