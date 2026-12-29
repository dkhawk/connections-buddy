package com.example.connectionsbuddy.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.CropRegion
import com.example.connectionsbuddy.data.GameState
import com.example.connectionsbuddy.platform.ExternalActions
import com.example.connectionsbuddy.platform.ImageDimensions
import com.example.connectionsbuddy.platform.OcrEngine
import com.example.connectionsbuddy.platform.StateRepository
import com.example.connectionsbuddy.platform.WordChecker
import com.example.connectionsbuddy.platform.WordValidationIssue
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Lightweight JVM Compose UI tests (Robolectric) covering smart auto-import routing,
 * re-crop navigation, and state restoration across activity recreation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class SmartImportComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeStateRepo(
        initialCalibration: CalibrationData = CalibrationData(
            lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION
        ),
        initialGame: GameState = GameState()
    ) : StateRepository {
        val calibrationFlow = MutableStateFlow(initialCalibration)
        val gameFlow = MutableStateFlow(initialGame)

        override val calibrationData: Flow<CalibrationData> = calibrationFlow
        override val gameState: Flow<GameState> = gameFlow

        override suspend fun updateCalibration(transform: (CalibrationData) -> CalibrationData): CalibrationData {
            val updated = transform(calibrationFlow.value)
            calibrationFlow.value = updated
            return updated
        }

        override suspend fun saveGameState(state: GameState) {
            gameFlow.value = state
        }
    }

    private class FakeOcrEngine(
        private val dims: ImageDimensions = ImageDimensions(1080, 2364),
        private val extractedWords: List<String> = List(16) { "WORD${it + 1}" }
    ) : OcrEngine {
        override suspend fun getImageDimensions(imageRef: String): ImageDimensions = dims
        override suspend fun cropAndSaveImage(imageRef: String, calibrationData: CalibrationData): String = "file:///cropped.png"
        override suspend fun sliceGridCells(croppedImageRef: String): List<String> = List(16) { "file:///cell_$it.png" }
        override suspend fun cleanupUnusedCellDirectories(keepPaths: Collection<String>) = Unit
        override suspend fun extractWords(croppedImageRef: String): List<String> = extractedWords
    }

    private class FakeWordChecker(
        private val issues: Map<Int, WordValidationIssue> = emptyMap()
    ) : WordChecker {
        override suspend fun validateWords(words: List<String>, skipIndices: Set<Int>): Map<Int, WordValidationIssue> =
            issues.filterKeys { it !in skipIndices }
    }

    private val noOpExternalActions = object : ExternalActions {
        override fun openWebSearch(query: String) = Unit
    }

    @Test
    fun knownProfileWithCleanOcrSkipsCalibrationAndReviewAndGoesStraightToGame() {
        val savedCalibration = CalibrationData(
            lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION
        ).withCropRegionForSize(1080, 2364, CropRegion(0.2f, 0.7f, 0.05f, 0.95f))

        val words = listOf(
            "APPLE", "MANGO", "PEACH", "PLUM",
            "FORK", "SPOON", "WHISK", "TONGS",
            "HEART", "SPADE", "CLUB", "DIAMOND",
            "SNOW", "FIRE", "EYE", "BASE"
        )

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = FakeStateRepo(savedCalibration),
                    ocrEngine = FakeOcrEngine(extractedWords = words),
                    wordChecker = FakeWordChecker(emptyMap()),
                    externalActions = noOpExternalActions,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = "content://test/puzzle.png",
                    onPickImage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("APPLE").assertIsDisplayed()
        composeRule.onNodeWithText("BASE").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Outline grid").assertIsDisplayed()

        // Tapping the Outline grid button lets the user re-open calibration anytime.
        composeRule.onNodeWithContentDescription("Outline grid").performClick()
        composeRule.onNodeWithText("Calibrate Grid").assertIsDisplayed()
    }

    @Test
    fun knownProfileWithFlaggedWordOpensReviewAndAllowsRecrop() {
        val savedCalibration = CalibrationData(
            lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION
        ).withCropRegionForSize(1080, 2364, CropRegion(0.2f, 0.7f, 0.05f, 0.95f))

        val words = listOf(
            "APPLE", "BANNA", "PEACH", "PLUM",
            "FORK", "SPOON", "WHISK", "TONGS",
            "HEART", "SPADE", "CLUB", "DIAMOND",
            "SNOW", "FIRE", "EYE", "BASE"
        )

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = FakeStateRepo(savedCalibration),
                    ocrEngine = FakeOcrEngine(extractedWords = words),
                    wordChecker = FakeWordChecker(
                        mapOf(1 to WordValidationIssue(1, "BANNA", listOf("BANANA")))
                    ),
                    externalActions = noOpExternalActions,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = "content://test/puzzle.png",
                    onPickImage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Verify Words").assertIsDisplayed()
        composeRule.onNodeWithText("BANNA").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Outline grid").performClick()
        composeRule.onNodeWithText("Calibrate Grid").assertIsDisplayed()
    }

    @Test
    fun unknownScreenSizeOpensCalibrationWithAutoFit() {
        val autoFitOcr = object : OcrEngine {
            override suspend fun getImageDimensions(imageRef: String): ImageDimensions = ImageDimensions(2076, 2152)
            override suspend fun detectGridRegion(imageRef: String): CropRegion = CropRegion(0.21f, 0.64f, 0.15f, 0.85f)
            override suspend fun cropAndSaveImage(imageRef: String, calibrationData: CalibrationData): String = "file:///cropped.png"
            override suspend fun sliceGridCells(croppedImageRef: String): List<String> = List(16) { "file:///cell_$it.png" }
            override suspend fun cleanupUnusedCellDirectories(keepPaths: Collection<String>) = Unit
            override suspend fun extractWords(croppedImageRef: String): List<String> = List(16) { "WORD$it" }
        }

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = FakeStateRepo(),
                    ocrEngine = autoFitOcr,
                    wordChecker = FakeWordChecker(),
                    externalActions = noOpExternalActions,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = "content://test/unfolded.png",
                    onPickImage = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            try {
                composeRule.onNodeWithText("2076 × 2152 · Auto-fitted").assertIsDisplayed()
                true
            } catch (_: Throwable) {
                false
            }
        }
        composeRule.onNodeWithText("Calibrate Grid").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Auto-fit grid").assertIsDisplayed()
    }

    @Test
    fun clearingIncomingImageRefDoesNotCancelAsyncImport() {
        val savedCalibration = CalibrationData(
            lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION
        ).withCropRegionForSize(1080, 2364, CropRegion(0.2f, 0.7f, 0.05f, 0.95f))

        val words = listOf(
            "APPLE", "MANGO", "PEACH", "PLUM",
            "FORK", "SPOON", "WHISK", "TONGS",
            "HEART", "SPADE", "CLUB", "DIAMOND",
            "SNOW", "FIRE", "EYE", "BASE"
        )

        val slowOcr = object : OcrEngine {
            override suspend fun getImageDimensions(imageRef: String): ImageDimensions {
                kotlinx.coroutines.delay(50)
                return ImageDimensions(1080, 2364)
            }
            override suspend fun cropAndSaveImage(imageRef: String, calibrationData: CalibrationData): String = "file:///cropped.png"
            override suspend fun sliceGridCells(croppedImageRef: String): List<String> = List(16) { "file:///cell_$it.png" }
            override suspend fun cleanupUnusedCellDirectories(keepPaths: Collection<String>) = Unit
            override suspend fun extractWords(croppedImageRef: String): List<String> = words
        }

        composeRule.setContent {
            ConnectionsBuddyTheme {
                var incoming by remember { mutableStateOf<String?>("content://test/picked.png") }
                ConnectionsBuddyApp(
                    stateRepository = FakeStateRepo(savedCalibration),
                    ocrEngine = slowOcr,
                    wordChecker = FakeWordChecker(emptyMap()),
                    externalActions = noOpExternalActions,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = incoming,
                    onClearIncomingImage = { incoming = null },
                    onPickImage = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            try {
                composeRule.onNodeWithText("APPLE").assertIsDisplayed()
                true
            } catch (_: Throwable) {
                false
            }
        }
        composeRule.onNodeWithText("APPLE").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Outline grid").assertIsDisplayed()
    }

    @Test
    fun stateRestorationKeepsUserInGameModeInsteadOfResettingToCalibrate() {
        val savedCalibration = CalibrationData(
            lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION
        ).withCropRegionForSize(1080, 2364, CropRegion(0.2f, 0.7f, 0.05f, 0.95f))

        val words = listOf(
            "APPLE", "MANGO", "PEACH", "PLUM",
            "FORK", "SPOON", "WHISK", "TONGS",
            "HEART", "SPADE", "CLUB", "DIAMOND",
            "SNOW", "FIRE", "EYE", "BASE"
        )

        val repo = FakeStateRepo(
            initialCalibration = savedCalibration,
            initialGame = GameState(
                words = words.mapIndexed { idx, text ->
                    com.example.connectionsbuddy.data.SavedWord(idx, text, com.example.connectionsbuddy.ui.game.WordColor.NONE)
                }
            )
        )
        val restorationTester = StateRestorationTester(composeRule)

        restorationTester.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = repo,
                    ocrEngine = FakeOcrEngine(extractedWords = words),
                    wordChecker = FakeWordChecker(emptyMap()),
                    externalActions = noOpExternalActions,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = null,
                    onPickImage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Resume Previous Game").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            try {
                composeRule.onNodeWithText("APPLE").assertIsDisplayed()
                true
            } catch (_: Throwable) {
                false
            }
        }

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            try {
                composeRule.onNodeWithText("APPLE").assertIsDisplayed()
                true
            } catch (_: Throwable) {
                false
            }
        }

        // Must stay on GameScreen, NOT return to Home or Calibrate Grid.
        composeRule.onNodeWithText("APPLE").assertIsDisplayed()
        composeRule.onNodeWithText("Clear Board").assertIsDisplayed()
    }

    @Test
    fun coldStartResumesActiveSolveAndBackClearsAutoResumeFlag() {
        val words = listOf(
            "APPLE", "MANGO", "PEACH", "PLUM",
            "FORK", "SPOON", "WHISK", "TONGS",
            "HEART", "SPADE", "CLUB", "DIAMOND",
            "SNOW", "FIRE", "EYE", "BASE"
        )
        val repo = FakeStateRepo(
            initialCalibration = CalibrationData(
                lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION,
                resumeGameOnLaunch = true
            ),
            initialGame = GameState(
                words = words.mapIndexed { idx, text ->
                    com.example.connectionsbuddy.data.SavedWord(idx, text, com.example.connectionsbuddy.ui.game.WordColor.NONE)
                }
            )
        )

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = repo,
                    ocrEngine = FakeOcrEngine(extractedWords = words),
                    wordChecker = FakeWordChecker(emptyMap()),
                    externalActions = noOpExternalActions,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = null,
                    onPickImage = {}
                )
            }
        }

        // Cold launch drops straight back into the solve in progress.
        composeRule.waitUntil(timeoutMillis = 3_000) {
            try {
                composeRule.onNodeWithText("APPLE").assertIsDisplayed()
                true
            } catch (_: Throwable) {
                false
            }
        }
        composeRule.onNodeWithText("Clear Board").assertIsDisplayed()

        // Pressing Back goes to Home and clears resumeGameOnLaunch.
        composeRule.onNodeWithText("Back").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            try {
                composeRule.onNodeWithText("Open Image").assertIsDisplayed()
                true
            } catch (_: Throwable) {
                false
            }
        }
        org.junit.Assert.assertFalse(repo.calibrationFlow.value.resumeGameOnLaunch)
    }
}
