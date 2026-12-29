package com.example.connectionsbuddy.data

import com.example.connectionsbuddy.ui.game.WordColor
import kotlinx.serialization.Serializable

@Serializable
data class GameState(
    val words: List<SavedWord> = emptyList()
) {
    fun hasBoard(): Boolean =
        words.size == 16 && words.any { it.text.isNotBlank() || !it.imagePath.isNullOrBlank() }

    /**
     * True when all 16 tiles are grouped cleanly into the 4 category colors (4 each).
     */
    fun isCompleted(): Boolean {
        if (!hasBoard()) return false
        return listOf(WordColor.PURPLE, WordColor.BLUE, WordColor.GREEN, WordColor.YELLOW)
            .all { color -> words.count { it.color == color } == 4 }
    }

    /**
     * True when a puzzle board exists and is not yet completely grouped into all 4 colors.
     */
    fun isInProgress(): Boolean = hasBoard() && !isCompleted()
}

@Serializable
data class SavedWord(
    val id: Int,
    val text: String,
    val color: WordColor,
    val imagePath: String? = null
)
