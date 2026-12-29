package com.example.connectionsbuddy.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.GameState
import com.example.connectionsbuddy.data.ReminderSettings
import com.example.connectionsbuddy.data.SavedWord
import com.example.connectionsbuddy.platform.DailyPlayStatus
import com.example.connectionsbuddy.platform.ExternalActions
import com.example.connectionsbuddy.platform.ImageDimensions
import com.example.connectionsbuddy.platform.OcrEngine
import com.example.connectionsbuddy.platform.ReminderScheduler
import com.example.connectionsbuddy.platform.StateRepository
import com.example.connectionsbuddy.platform.WordChecker
import com.example.connectionsbuddy.platform.WordValidationIssue
import com.example.connectionsbuddy.ui.game.WordColor
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ReminderSettingsComposeTest {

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

    private class FakeScheduler(
        private val today: Long = 20_800L,
        private val grantPermission: Boolean = true
    ) : ReminderScheduler {
        var permissionRequests = 0
        var lastSettings: ReminderSettings? = null
        var lastStatus: DailyPlayStatus? = null

        override fun currentEpochDay(): Long = today

        override fun syncReminders(settings: ReminderSettings, status: DailyPlayStatus) {
            lastSettings = settings
            lastStatus = status
        }

        override fun requestNotificationPermissionIfNeeded(onResult: (Boolean) -> Unit) {
            permissionRequests++
            onResult(grantPermission)
        }
    }

    private val noOpOcr = object : OcrEngine {
        override suspend fun getImageDimensions(imageRef: String): ImageDimensions? = null
        override suspend fun cropAndSaveImage(imageRef: String, calibrationData: CalibrationData): String? = null
        override suspend fun sliceGridCells(croppedImageRef: String): List<String> = emptyList()
        override suspend fun cleanupUnusedCellDirectories(keepPaths: Collection<String>) = Unit
        override suspend fun extractWords(croppedImageRef: String): List<String> = emptyList()
    }

    private val noOpWordChecker = object : WordChecker {
        override suspend fun validateWords(
            words: List<String>,
            skipIndices: Set<Int>
        ): Map<Int, WordValidationIssue> = emptyMap()
    }

    private val noOpExternalActions = object : ExternalActions {
        override fun openWebSearch(query: String) = Unit
    }

    private fun completedGame(): GameState = GameState(
        words = (0 until 16).map { idx ->
            val color = when (idx / 4) {
                0 -> WordColor.PURPLE
                1 -> WordColor.BLUE
                2 -> WordColor.GREEN
                else -> WordColor.YELLOW
            }
            SavedWord(idx, "WORD$idx", color)
        }
    )

    @Test
    fun settingsDialog_togglesRemindersAdjustsTimesAndSyncsScheduler() {
        val repo = FakeStateRepo()
        val scheduler = FakeScheduler(today = 20_800L, grantPermission = true)

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = repo,
                    ocrEngine = noOpOcr,
                    wordChecker = noOpWordChecker,
                    externalActions = noOpExternalActions,
                    reminderScheduler = scheduler,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = null,
                    onPickImage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Reminder settings").performClick()
        composeRule.onNodeWithText("Streak Reminders").assertIsDisplayed()
        composeRule.onNodeWithText("Today: Not played today").assertIsDisplayed()

        // Enable daily play reminder (defaults to 6:00 PM), step to 5:30 PM, then tap 5:00 PM chip.
        composeRule.onNodeWithContentDescription("Toggle daily play reminder").performClick()
        composeRule.waitForIdle()
        assertEquals(1, scheduler.permissionRequests)
        // Shown both in the time display and as the selected preset chip.
        composeRule.onAllNodesWithText("6:00 PM").assertCountEquals(2)
        composeRule.onAllNodesWithText("6:00 PM").onFirst().assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Earlier play reminder time").performClick()
        composeRule.waitForIdle()
        assertEquals(17, repo.calibrationFlow.value.reminderSettings.playReminderHour)
        assertEquals(30, repo.calibrationFlow.value.reminderSettings.playReminderMinute)

        composeRule.onNodeWithText("5:00 PM").performClick()
        composeRule.waitForIdle()

        // Enable unfinished puzzle reminder (defaults to 8:00 PM), bump to 8:30 PM.
        composeRule.onNodeWithContentDescription("Toggle unfinished puzzle reminder").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("8:00 PM").assertCountEquals(2)
        composeRule.onNodeWithContentDescription("Later unfinished reminder time").performClick()
        composeRule.waitForIdle()

        val saved = repo.calibrationFlow.value.reminderSettings
        assertTrue(saved.playReminderEnabled)
        assertEquals(17, saved.playReminderHour)
        assertEquals(0, saved.playReminderMinute)
        assertTrue(saved.unfinishedReminderEnabled)
        assertEquals(20, saved.unfinishedReminderHour)
        assertEquals(30, saved.unfinishedReminderMinute)
        assertEquals(saved, scheduler.lastSettings)
        assertEquals(DailyPlayStatus.NOT_PLAYED_TODAY, scheduler.lastStatus)

        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Open Image").assertIsDisplayed()
    }

    @Test
    fun settingsDialog_permissionDeniedShowsWarningAndKeepsToggleOff() {
        val repo = FakeStateRepo()
        val scheduler = FakeScheduler(grantPermission = false)

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = repo,
                    ocrEngine = noOpOcr,
                    wordChecker = noOpWordChecker,
                    externalActions = noOpExternalActions,
                    reminderScheduler = scheduler,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = null,
                    onPickImage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Reminder settings").performClick()
        composeRule.onNodeWithContentDescription("Toggle daily play reminder").performClick()
        composeRule.waitForIdle()

        assertFalse(repo.calibrationFlow.value.reminderSettings.playReminderEnabled)
        composeRule.onNodeWithText(
            "Notifications are blocked. Enable them in system settings to receive reminders."
        ).assertIsDisplayed()
    }

    @Test
    fun completedPuzzleDoesNotAutoResumeOnColdStartAndShowsCompletedToday() {
        val today = 20_800L
        val repo = FakeStateRepo(
            initialCalibration = CalibrationData(
                lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION,
                resumeGameOnLaunch = true,
                lastImportedEpochDay = today,
                lastCompletedEpochDay = today
            ),
            initialGame = completedGame()
        )
        val scheduler = FakeScheduler(today = today)

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = repo,
                    ocrEngine = noOpOcr,
                    wordChecker = noOpWordChecker,
                    externalActions = noOpExternalActions,
                    reminderScheduler = scheduler,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = null,
                    onPickImage = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Should stay on Home rather than auto-resuming a completed board.
        composeRule.onNodeWithText("Open Image").assertIsDisplayed()
        assertEquals(DailyPlayStatus.COMPLETED_TODAY, scheduler.lastStatus)

        composeRule.onNodeWithContentDescription("Reminder settings").performClick()
        composeRule.onNodeWithText("Today: Completed today").assertIsDisplayed()
    }

    @Test
    fun completingGameStampsCompletedEpochDayAndSyncsScheduler() {
        val today = 20_800L
        val inProgress = GameState(
            words = (0 until 16).map { idx ->
                SavedWord(idx, "WORD$idx", WordColor.NONE)
            }
        )
        val repo = FakeStateRepo(
            initialCalibration = CalibrationData(
                lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION
            ),
            initialGame = inProgress
        )
        val scheduler = FakeScheduler(today = today)

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = repo,
                    ocrEngine = noOpOcr,
                    wordChecker = noOpWordChecker,
                    externalActions = noOpExternalActions,
                    reminderScheduler = scheduler,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = null,
                    onPickImage = {}
                )
            }
        }

        composeRule.waitForIdle()
        assertEquals(DailyPlayStatus.IN_PROGRESS, scheduler.lastStatus)

        // Transition saved game from in-progress to completed.
        repo.gameFlow.value = completedGame()
        composeRule.waitForIdle()

        assertEquals(today, repo.calibrationFlow.value.lastCompletedEpochDay)
        assertEquals(DailyPlayStatus.COMPLETED_TODAY, scheduler.lastStatus)
    }

    @Test
    fun yesterdayCompletedPuzzleDoesNotStampTodayOnColdStart() {
        val today = 20_800L
        val yesterday = today - 1
        val repo = FakeStateRepo(
            initialCalibration = CalibrationData(
                lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION,
                lastImportedEpochDay = yesterday,
                lastCompletedEpochDay = yesterday
            ),
            initialGame = completedGame()
        )
        val scheduler = FakeScheduler(today = today)

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = repo,
                    ocrEngine = noOpOcr,
                    wordChecker = noOpWordChecker,
                    externalActions = noOpExternalActions,
                    reminderScheduler = scheduler,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = null,
                    onPickImage = {}
                )
            }
        }

        composeRule.waitForIdle()
        assertEquals(yesterday, repo.calibrationFlow.value.lastCompletedEpochDay)
        assertEquals(DailyPlayStatus.NOT_PLAYED_TODAY, scheduler.lastStatus)
    }

    @Test
    fun settingsButtonIsAccessibleDirectlyFromResumedGameScreen() {
        val today = 20_800L
        val inProgress = GameState(
            words = (0 until 16).map { idx ->
                SavedWord(idx, "WORD$idx", WordColor.NONE)
            }
        )
        val repo = FakeStateRepo(
            initialCalibration = CalibrationData(
                lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION,
                resumeGameOnLaunch = true
            ),
            initialGame = inProgress
        )
        val scheduler = FakeScheduler(today = today, grantPermission = true)

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = repo,
                    ocrEngine = noOpOcr,
                    wordChecker = noOpWordChecker,
                    externalActions = noOpExternalActions,
                    reminderScheduler = scheduler,
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = null,
                    onPickImage = {}
                )
            }
        }

        // Cold launch drops directly onto GameScreen.
        composeRule.waitUntil(timeoutMillis = 3_000) {
            try {
                composeRule.onNodeWithText("WORD0").assertIsDisplayed()
                true
            } catch (_: Throwable) {
                false
            }
        }
        composeRule.onNodeWithText("Clear Board").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reminder settings").assertIsDisplayed().performClick()

        composeRule.onNodeWithText("Streak Reminders").assertIsDisplayed()
        composeRule.onNodeWithText("Today: Puzzle in progress").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Toggle unfinished puzzle reminder").performClick()
        composeRule.waitForIdle()
        assertTrue(repo.calibrationFlow.value.reminderSettings.unfinishedReminderEnabled)
    }

    @Test
    fun shareAScreenshotRowLaunchesConnectionsGame() {
        var openedConnections = 0
        val externalActions = object : ExternalActions {
            override fun openWebSearch(query: String) = Unit
            override fun openConnectionsGame() {
                openedConnections++
            }
        }

        composeRule.setContent {
            ConnectionsBuddyTheme {
                ConnectionsBuddyApp(
                    stateRepository = FakeStateRepo(),
                    ocrEngine = noOpOcr,
                    wordChecker = noOpWordChecker,
                    externalActions = externalActions,
                    reminderScheduler = FakeScheduler(),
                    appVersion = "1.2.0",
                    buildDate = "Dec 29, 2026",
                    incomingImageRef = null,
                    onPickImage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Share a screenshot").performClick()
        assertEquals(1, openedConnections)
    }
}
