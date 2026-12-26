package com.example.connectionsbuddy.data

import com.example.connectionsbuddy.ui.game.WordColor

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GameState(
    val words: List<SavedWord> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SavedWord(
    val id: Int,
    val text: String,
    val color: WordColor,
    val imagePath: String? = null
)
