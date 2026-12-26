package com.example.connectionsbuddy.ui.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.connectionsbuddy.data.GameState
import com.example.connectionsbuddy.data.SavedWord
import com.example.connectionsbuddy.platform.StateRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Shared, platform-independent game state holder ready for KMP `commonMain`.
 */
class GameViewModel(
    private val repository: StateRepository
) : ViewModel() {

    val words = mutableStateListOf<GameWord>().apply {
        repeat(16) { add(GameWord(it, "")) }
    }

    var activeColor by mutableStateOf(WordColor.PURPLE)
    var hasInitialized by mutableStateOf(false)

    // For drag and drop state
    var draggingRowIndex by mutableStateOf<Int?>(null)
    var dragOffsetY by mutableStateOf(0f)
    var measuredRowHeight by mutableStateOf(0f)

    val rowColors = listOf(WordColor.PURPLE, WordColor.BLUE, WordColor.GREEN, WordColor.YELLOW)

    fun initialize(
        extractedWords: List<String>,
        extractedImagePaths: List<String?> = emptyList()
    ) {
        if (hasInitialized) return

        viewModelScope.launch {
            val savedState = repository.gameState.first()

            if (extractedWords.isNotEmpty() || extractedImagePaths.any { !it.isNullOrBlank() }) {
                // New extraction overrides store
                words.clear()
                val count = maxOf(extractedWords.size, extractedImagePaths.size).coerceAtMost(16)
                for (index in 0 until count) {
                    words.add(
                        GameWord(
                            id = index,
                            text = extractedWords.getOrElse(index) { "" },
                            imagePath = extractedImagePaths.getOrNull(index)?.takeIf { it.isNotBlank() }
                        )
                    )
                }
                while (words.size < 16) {
                    words.add(GameWord(words.size, ""))
                }
                saveState()
            } else if (savedState.words.size == 16) {
                // Load from repository
                words.clear()
                savedState.words.forEach {
                    words.add(GameWord(it.id, it.text, it.color, it.imagePath))
                }
            }

            hasInitialized = true
        }
    }

    fun updateWordColor(wordId: Int, newColor: WordColor) {
        if (newColor != WordColor.NONE) {
            val count = words.count { it.color == newColor }
            if (count >= 4) {
                val word = words.find { it.id == wordId }
                if (word?.color != newColor) return
            }
        }
        val index = words.indexOfFirst { it.id == wordId }
        if (index != -1) {
            words[index] = words[index].copy(color = newColor)
            saveState()
        }
    }

    fun updateWordText(wordId: Int, newText: String) {
        val index = words.indexOfFirst { it.id == wordId }
        if (index != -1) {
            words[index] = words[index].copy(text = newText)
            saveState()
        }
    }

    fun clearBoard() {
        for (i in words.indices) {
            words[i] = words[i].copy(color = WordColor.NONE)
        }
        saveState()
    }

    fun swapRows(draggedIndex: Int, targetIndex: Int) {
        if (draggedIndex == targetIndex) return

        val colorIndices = (0..3).toMutableList()
        val movedIndex = colorIndices.removeAt(draggedIndex)
        colorIndices.add(targetIndex, movedIndex)

        val newWords = words.map { word ->
            val colorIdx = rowColors.indexOf(word.color)
            if (colorIdx != -1) {
                val newPos = colorIndices.indexOf(colorIdx)
                word.copy(color = rowColors[newPos])
            } else {
                word
            }
        }

        words.clear()
        words.addAll(newWords)
        saveState()
    }

    private fun saveState() {
        viewModelScope.launch {
            val savedList = words.map { SavedWord(it.id, it.text, it.color, it.imagePath) }
            repository.saveGameState(GameState(savedList))
        }
    }

    fun getSortedWords(): List<GameWord> {
        val result = MutableList<GameWord?>(16) { null }
        val unassignedWords = words.toMutableList()

        // 1. Place colored words in their designated rows
        rowColors.forEachIndexed { rowIndex, color ->
            val colorWords = unassignedWords.filter { it.color == color }.sortedBy { it.id }
            colorWords.take(4).forEachIndexed { i, word ->
                result[rowIndex * 4 + i] = word
                unassignedWords.remove(word)
            }
        }

        // 2. Sort remaining words by ID and fill empty slots
        val remainingWords = unassignedWords.sortedBy { it.id }.toMutableList()
        for (i in result.indices) {
            if (result[i] == null && remainingWords.isNotEmpty()) {
                result[i] = remainingWords.removeAt(0)
            }
        }

        return result.map { it ?: GameWord(-1, "", WordColor.NONE) }
    }

    companion object {
        fun factory(repository: StateRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return GameViewModel(repository) as T
                }
            }
    }
}
