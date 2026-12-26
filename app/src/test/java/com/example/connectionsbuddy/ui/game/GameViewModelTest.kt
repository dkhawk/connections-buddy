package com.example.connectionsbuddy.ui.game

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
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
        // Idle main looper while waiting for DataStore coroutine to finish initialization
        val deadline = System.currentTimeMillis() + 5_000L
        while (!viewModel.hasInitialized && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue("GameViewModel failed to initialize in time", viewModel.hasInitialized)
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

    @Test
    fun testComputeDragTargetIndex_accountsForRowStepAndBounds() {
        val rowStepPx = 220f // e.g., 200px row + 20px gap
        assertEquals(0, computeDragTargetIndex(0, 0f, rowStepPx))
        assertEquals(0, computeDragTargetIndex(0, -500f, rowStepPx))
        assertEquals(1, computeDragTargetIndex(0, 180f, rowStepPx))
        assertEquals(2, computeDragTargetIndex(0, 440f, rowStepPx))
        assertEquals(3, computeDragTargetIndex(0, 1000f, rowStepPx))
        assertEquals(1, computeDragTargetIndex(3, -440f, rowStepPx))
    }

    @Test
    fun testComputeRowDisplacement_shiftsInterveningRowsOnly() {
        val rowStepPx = 200f
        // Dragging row 0 down to row 2 shifts rows 1 and 2 up by one step
        assertEquals(0f, computeRowDisplacement(0, 0, 2, rowStepPx), 0.001f)
        assertEquals(-200f, computeRowDisplacement(1, 0, 2, rowStepPx), 0.001f)
        assertEquals(-200f, computeRowDisplacement(2, 0, 2, rowStepPx), 0.001f)
        assertEquals(0f, computeRowDisplacement(3, 0, 2, rowStepPx), 0.001f)

        // Dragging row 3 up to row 1 shifts rows 1 and 2 down by one step
        assertEquals(0f, computeRowDisplacement(0, 3, 1, rowStepPx), 0.001f)
        assertEquals(200f, computeRowDisplacement(1, 3, 1, rowStepPx), 0.001f)
        assertEquals(200f, computeRowDisplacement(2, 3, 1, rowStepPx), 0.001f)
        assertEquals(0f, computeRowDisplacement(3, 3, 1, rowStepPx), 0.001f)

        // Not dragging returns 0 for all rows
        assertEquals(0f, computeRowDisplacement(1, null, null, rowStepPx), 0.001f)
    }

    @Test
    fun testSwapRows_movesDraggedRowGroupToTargetPosition() {
        (0..3).forEach { viewModel.updateWordColor(it, WordColor.PURPLE) }
        (4..7).forEach { viewModel.updateWordColor(it, WordColor.BLUE) }
        (8..11).forEach { viewModel.updateWordColor(it, WordColor.GREEN) }
        (12..15).forEach { viewModel.updateWordColor(it, WordColor.YELLOW) }

        viewModel.swapRows(draggedIndex = 0, targetIndex = 2)

        assertEquals(WordColor.PURPLE, viewModel.words.find { it.id == 4 }?.color)
        assertEquals(WordColor.BLUE, viewModel.words.find { it.id == 8 }?.color)
        assertEquals(WordColor.GREEN, viewModel.words.find { it.id == 0 }?.color)
        assertEquals(WordColor.YELLOW, viewModel.words.find { it.id == 12 }?.color)
    }

    @Test
    fun testImagePath_preservedAcrossColorSwapAndClear() {
        val imageVm = GameViewModel(context)
        val words = List(16) { if (it < 4) "" else "Word $it" }
        val images = List(16) { if (it < 4) "/tmp/cell_$it.png" else null }
        imageVm.initialize(words, images)
        val deadline = System.currentTimeMillis() + 5_000L
        while (!imageVm.hasInitialized && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue(imageVm.hasInitialized)

        (0..3).forEach { imageVm.updateWordColor(it, WordColor.PURPLE) }
        (4..7).forEach { imageVm.updateWordColor(it, WordColor.BLUE) }
        imageVm.swapRows(draggedIndex = 0, targetIndex = 1)

        val tile0 = imageVm.words.find { it.id == 0 }
        assertEquals("/tmp/cell_0.png", tile0?.imagePath)
        assertEquals(WordColor.BLUE, tile0?.color)

        imageVm.clearBoard()
        assertEquals("/tmp/cell_0.png", imageVm.words.find { it.id == 0 }?.imagePath)
        assertEquals(WordColor.NONE, imageVm.words.find { it.id == 0 }?.color)
    }
}
