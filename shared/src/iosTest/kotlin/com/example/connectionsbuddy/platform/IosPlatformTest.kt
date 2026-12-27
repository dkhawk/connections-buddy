package com.example.connectionsbuddy.platform

import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.CropRegion
import com.example.connectionsbuddy.data.GameState
import com.example.connectionsbuddy.data.SavedWord
import com.example.connectionsbuddy.ui.game.WordColor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSDate
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.timeIntervalSince1970
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class IosPlatformTest {

    @Test
    fun stateRepositoryPersistsCalibrationAndGameState() = runBlocking {
        val tempDir = "${NSTemporaryDirectory()}cb_repo_test_${(NSDate().timeIntervalSince1970 * 1000).toLong()}"
        val repo = IosStateRepository(baseDir = tempDir)
        val updated = repo.updateCalibration { current ->
            current
                .withCropRegionForSize(1179, 2556, CropRegion(0.2f, 0.7f, 0.05f, 0.95f))
                .copy(lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION)
        }
        assertEquals(CalibrationData.CURRENT_TUTORIAL_VERSION, updated.lastSeenTutorialVersion)

        val testGame = GameState(
            words = listOf(SavedWord(0, "SNOW", WordColor.PURPLE))
        )
        repo.saveGameState(testGame)

        // Fresh repository instance reads back the persisted JSON from disk
        val reloaded = IosStateRepository(baseDir = tempDir)
        val loadedCalibration = reloaded.calibrationData.first()
        val loadedGame = reloaded.gameState.first()

        assertEquals(
            CropRegion(0.2f, 0.7f, 0.05f, 0.95f),
            loadedCalibration.getCropRegionForSize(1179, 2556),
            "Crop profile did not round-trip from JSON"
        )
        assertEquals(CalibrationData.CURRENT_TUTORIAL_VERSION, loadedCalibration.lastSeenTutorialVersion)
        assertEquals(1, loadedGame.words.size, "Expected 1 saved word, got ${loadedGame.words}")
        assertEquals("SNOW", loadedGame.words.first().text)
        assertEquals(WordColor.PURPLE, loadedGame.words.first().color)
    }

    @Test
    fun wordCheckerFlagsMisspellingsAndReturnsSuggestions() = runBlocking {
        val checker = IosWordChecker()
        val issues = checker.validateWords(
            words = listOf("APPLE", "BANNA", "CHERRY", ""),
            skipIndices = emptySet()
        )

        assertFalse(0 in issues, "APPLE should be valid")
        assertTrue(1 in issues, "BANNA should be flagged as misspelled (got $issues)")
        assertNotNull(issues[1])
        assertTrue(
            issues[1]!!.suggestions.isNotEmpty(),
            "Expected spelling suggestions for BANNA, got ${issues[1]!!.suggestions}"
        )
        assertFalse(2 in issues, "CHERRY should be valid")
        assertTrue(3 in issues, "Blank word should be flagged")
    }
}
