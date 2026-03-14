package com.example.connectionsbuddy.ui.game

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class GameViewModelTest {

    private lateinit var viewModel: GameViewModel
    private lateinit var context: Application

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        viewModel = GameViewModel(context)
        
        // Initialize with default words
        val words = List(16) { "Word $it" }
        viewModel.initialize(words)
        // Wait for initialization (simple approach for test)
        while (!viewModel.hasInitialized) {
            Thread.sleep(10)
        }
    }

    @Test
    fun testUpdateWordColor_limitsToFour() {
        // Given a color and 4 words assigned to it
        val color = WordColor.PURPLE
        viewModel.updateWordColor(0, color)
        viewModel.updateWordColor(1, color)
        viewModel.updateWordColor(2, color)
        viewModel.updateWordColor(3, color)

        // Then 4 words should have the color
        assertEquals(4, viewModel.words.count { it.color == color })

        // When trying to assign a 5th word to the same color
        viewModel.updateWordColor(4, color)

        // Then the count should still be 4
        assertEquals(4, viewModel.words.count { it.color == color })
        assertEquals(WordColor.NONE, viewModel.words.find { it.id == 4 }?.color)
    }

    @Test
    fun testUpdateWordColor_allowsToggleOffWhenAtLimit() {
        // Given a color and 4 words assigned to it
        val color = WordColor.PURPLE
        viewModel.updateWordColor(0, color)
        viewModel.updateWordColor(1, color)
        viewModel.updateWordColor(2, color)
        viewModel.updateWordColor(3, color)

        // When toggling one of them off
        viewModel.updateWordColor(0, WordColor.NONE)

        // Then it should work
        assertEquals(3, viewModel.words.count { it.color == color })
        assertEquals(WordColor.NONE, viewModel.words.find { it.id == 0 }?.color)
        
        // And now we can add another one
        viewModel.updateWordColor(4, color)
        assertEquals(4, viewModel.words.count { it.color == color })
    }
}
