package com.example.connectionsbuddy.ui.game

import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.GameState
import com.example.connectionsbuddy.platform.StateRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeStateRepository(
    initialGameState: GameState = GameState(),
    initialCalibration: CalibrationData = CalibrationData()
) : StateRepository {
    private val _calibration = MutableStateFlow(initialCalibration)
    private val _gameState = MutableStateFlow(initialGameState)

    override val calibrationData: Flow<CalibrationData> = _calibration
    override val gameState: Flow<GameState> = _gameState

    val latestGameState: GameState get() = _gameState.value

    override suspend fun updateCalibration(
        transform: (CalibrationData) -> CalibrationData
    ): CalibrationData {
        val next = transform(_calibration.value)
        _calibration.value = next
        return next
    }

    override suspend fun saveGameState(state: GameState) {
        _gameState.value = state
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: FakeStateRepository
    private lateinit var viewModel: GameViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeStateRepository()
        viewModel = GameViewModel(repository)
        viewModel.initialize(List(16) { "Word $it" })
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.hasInitialized)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testUpdateWordColor_limitsToFour() = runTest(testDispatcher) {
        val color = WordColor.PURPLE
        viewModel.updateWordColor(0, color)
        viewModel.updateWordColor(1, color)
        viewModel.updateWordColor(2, color)
        viewModel.updateWordColor(3, color)
        assertEquals(4, viewModel.words.count { it.color == color })

        viewModel.updateWordColor(4, color)
        assertEquals(4, viewModel.words.count { it.color == color })
        assertEquals(WordColor.NONE, viewModel.words.find { it.id == 4 }?.color)
    }

    @Test
    fun testUpdateWordColor_allowsToggleOffWhenAtLimit() = runTest(testDispatcher) {
        val color = WordColor.PURPLE
        viewModel.updateWordColor(0, color)
        viewModel.updateWordColor(1, color)
        viewModel.updateWordColor(2, color)
        viewModel.updateWordColor(3, color)

        viewModel.updateWordColor(0, WordColor.NONE)
        assertEquals(3, viewModel.words.count { it.color == color })
        assertEquals(WordColor.NONE, viewModel.words.find { it.id == 0 }?.color)

        viewModel.updateWordColor(4, color)
        assertEquals(4, viewModel.words.count { it.color == color })
    }

    @Test
    fun testComputeDragTargetIndex_accountsForRowStepAndBounds() {
        val rowStepPx = 220f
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
        assertEquals(0f, computeRowDisplacement(0, 0, 2, rowStepPx), 0.001f)
        assertEquals(-200f, computeRowDisplacement(1, 0, 2, rowStepPx), 0.001f)
        assertEquals(-200f, computeRowDisplacement(2, 0, 2, rowStepPx), 0.001f)
        assertEquals(0f, computeRowDisplacement(3, 0, 2, rowStepPx), 0.001f)

        assertEquals(0f, computeRowDisplacement(0, 3, 1, rowStepPx), 0.001f)
        assertEquals(200f, computeRowDisplacement(1, 3, 1, rowStepPx), 0.001f)
        assertEquals(200f, computeRowDisplacement(2, 3, 1, rowStepPx), 0.001f)
        assertEquals(0f, computeRowDisplacement(3, 3, 1, rowStepPx), 0.001f)

        assertEquals(0f, computeRowDisplacement(1, null, null, rowStepPx), 0.001f)
    }

    @Test
    fun testSwapRows_movesDraggedRowGroupToTargetPosition() = runTest(testDispatcher) {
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
    fun testImagePath_preservedAcrossColorSwapAndClearAndPersistence() = runTest(testDispatcher) {
        val repo = FakeStateRepository()
        val imageVm = GameViewModel(repo)
        val words = List(16) { if (it < 4) "" else "Word $it" }
        val images = List(16) { if (it < 4) "/tmp/cell_$it.png" else null }
        imageVm.initialize(words, images)
        advanceUntilIdle()
        assertTrue(imageVm.hasInitialized)

        (0..3).forEach { imageVm.updateWordColor(it, WordColor.PURPLE) }
        (4..7).forEach { imageVm.updateWordColor(it, WordColor.BLUE) }
        imageVm.swapRows(draggedIndex = 0, targetIndex = 1)
        advanceUntilIdle()

        val tile0 = imageVm.words.find { it.id == 0 }
        assertEquals("/tmp/cell_0.png", tile0?.imagePath)
        assertEquals(WordColor.BLUE, tile0?.color)
        assertEquals("/tmp/cell_0.png", repo.latestGameState.words.find { it.id == 0 }?.imagePath)

        imageVm.clearBoard()
        advanceUntilIdle()
        assertEquals("/tmp/cell_0.png", imageVm.words.find { it.id == 0 }?.imagePath)
        assertEquals(WordColor.NONE, imageVm.words.find { it.id == 0 }?.color)
    }
}
