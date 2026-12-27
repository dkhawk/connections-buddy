package com.example.connectionsbuddy.ui.tutorial

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.connectionsbuddy.ui.home.HomeScreen
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Lightweight JVM Compose UI tests (Robolectric, no emulator required) exercising the real
 * `commonMain` tutorial flow end-to-end.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TutorialComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeTutorialWalksAllStepsWithoutPreviousGame() {
        var startedImportSteps = false

        composeRule.setContent {
            ConnectionsBuddyTheme {
                HomeScreen(
                    hasPreviousGame = false,
                    appVersion = "1.1.0",
                    buildDate = "Dec 27, 2026",
                    onOpenImage = {},
                    onResumeGame = {},
                    showTutorial = true,
                    onStartDemoPuzzle = { startedImportSteps = true }
                )
            }
        }

        composeRule.onNodeWithText("1 / 4").assertIsDisplayed()
        composeRule.onNodeWithText("Welcome to Connections Buddy!").assertIsDisplayed()
        composeRule.onNodeWithText("Start Tour →").performClick()

        composeRule.onNodeWithText("2 / 4").assertIsDisplayed()
        composeRule.onNodeWithText("Two ways to import").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("3 / 4").assertIsDisplayed()
        composeRule.onNodeWithText("Open a puzzle screenshot").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("4 / 4").assertIsDisplayed()
        composeRule.onNodeWithText("Replay this tour anytime").assertIsDisplayed()
        composeRule.onNodeWithText("Screenshot Steps →").performClick()

        assertTrue(startedImportSteps)
    }

    @Test
    fun homeTutorialIncludesResumeStepAndSupportsSkip() {
        var dismissed = false

        composeRule.setContent {
            ConnectionsBuddyTheme {
                HomeScreen(
                    hasPreviousGame = true,
                    appVersion = "1.1.0",
                    buildDate = "Dec 27, 2026",
                    onOpenImage = {},
                    onResumeGame = {},
                    showTutorial = true,
                    onDismissTutorial = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithText("1 / 5").assertIsDisplayed()
        composeRule.onNodeWithText("Start Tour →").performClick()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("4 / 5").assertIsDisplayed()
        composeRule.onNodeWithText("Resume where you left off").assertIsDisplayed()
        assertFalse(dismissed)

        composeRule.onNodeWithText("Skip").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun importStepsWalkThroughCalibrationAndOcrFixes() {
        composeRule.mainClock.autoAdvance = false
        var continuedToDemo = false

        composeRule.setContent {
            ConnectionsBuddyTheme {
                TutorialImportStepsScreen(
                    onContinueToBoardDemo = { continuedToDemo = true },
                    onBackToHome = {},
                    onSkip = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)

        composeRule.onNodeWithText("1 / 3").assertIsDisplayed()
        composeRule.onNodeWithText("1. Calibrate the crop box").assertIsDisplayed()
        composeRule.onNodeWithText("1080 × 2364").assertIsDisplayed()
        composeRule.onNodeWithText("Fix OCR Errors →").performClick()
        composeRule.mainClock.advanceTimeBy(200)

        composeRule.onNodeWithText("2 / 3").assertIsDisplayed()
        composeRule.onNodeWithText("2. Fix spelling warnings").assertIsDisplayed()
        composeRule.onNodeWithText("Suggestion:").assertIsDisplayed()
        composeRule.onNodeWithText("BANANA").assertIsDisplayed()
        composeRule.onNodeWithText("Non-Word Tiles →").performClick()
        composeRule.mainClock.advanceTimeBy(200)

        composeRule.onNodeWithText("3 / 3").assertIsDisplayed()
        composeRule.onNodeWithText("3. Use cropped images for emojis").assertIsDisplayed()
        composeRule.onNodeWithText("Use Image").assertIsDisplayed()
        composeRule.onNodeWithText("Try Demo Puzzle →").performClick()
        composeRule.mainClock.advanceTimeBy(100)

        assertTrue(continuedToDemo)
    }

    @Test
    fun demoPuzzleNavigatesThroughFlexibleSolvingStepsToFinish() {
        composeRule.mainClock.autoAdvance = false
        var finished = false

        composeRule.setContent {
            ConnectionsBuddyTheme {
                TutorialDemoScreen(
                    appVersion = "1.1.0",
                    buildDate = "Dec 27, 2026",
                    onFinish = { finished = true },
                    onSkip = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)

        composeRule.onNodeWithText("1 / 5").assertIsDisplayed()
        composeRule.onNodeWithText("Solve in any order").assertIsDisplayed()
        composeRule.onNodeWithText("Assign Out of Order →").performClick()
        composeRule.mainClock.advanceTimeBy(100)

        composeRule.onNodeWithText("2 / 5").assertIsDisplayed()
        composeRule.onNodeWithText("Switch colors freely").assertIsDisplayed()
        composeRule.onNodeWithText("Move a Tile →").performClick()
        composeRule.mainClock.advanceTimeBy(100)

        composeRule.onNodeWithText("3 / 5").assertIsDisplayed()
        composeRule.onNodeWithText("Move tiles between colors").assertIsDisplayed()
        composeRule.onNodeWithText("Reorder Rows →").performClick()
        composeRule.mainClock.advanceTimeBy(100)

        composeRule.onNodeWithText("4 / 5").assertIsDisplayed()
        composeRule.onNodeWithText("Drag handles to reorder rows").assertIsDisplayed()
        composeRule.onNodeWithText("Finish Demo →").performClick()
        composeRule.mainClock.advanceTimeBy(100)

        composeRule.onNodeWithText("5 / 5").assertIsDisplayed()
        composeRule.onNodeWithText("You're ready to play!").assertIsDisplayed()
        composeRule.onNodeWithText("Version 1.1.0 · Built Dec 27, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.mainClock.advanceTimeBy(100)

        assertTrue(finished)
    }

    @Test
    fun demoPuzzleBackButtonReturnsToImportSteps() {
        composeRule.mainClock.autoAdvance = false
        var backedToImport = false

        composeRule.setContent {
            ConnectionsBuddyTheme {
                TutorialDemoScreen(
                    appVersion = "1.1.0",
                    buildDate = "Dec 27, 2026",
                    onFinish = {},
                    onBackToImportSteps = { backedToImport = true },
                    onSkip = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)

        composeRule.onNodeWithText("Back").performClick()
        composeRule.mainClock.advanceTimeBy(100)

        assertTrue(backedToImport)
    }
}
