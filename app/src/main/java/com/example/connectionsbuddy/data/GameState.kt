package com.example.connectionsbuddy.data

import com.example.connectionsbuddy.ui.game.WordColor
import kotlinx.serialization.Serializable

@Serializable
data class GameState(
    val words: List<SavedWord> = emptyList()
)

@Serializable
data class SavedWord(
    val id: Int,
    val text: String,
    val color: WordColor,
    val imagePath: String? = null
)
