package com.example.connectionsbuddy.data

import com.example.connectionsbuddy.platform.DailyPlayStatus
import com.example.connectionsbuddy.platform.computeDailyPlayStatus
import com.example.connectionsbuddy.ui.game.WordColor
import com.example.connectionsbuddy.ui.home.shiftReminderTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StreakReminderTest {

    private fun boardWithColors(colors: List<WordColor>): GameState = GameState(
        words = colors.mapIndexed { idx, color ->
            SavedWord(id = idx, text = "WORD$idx", color = color)
        }
    )

    private fun completedBoard(): GameState = boardWithColors(
        List(4) { WordColor.PURPLE } +
            List(4) { WordColor.BLUE } +
            List(4) { WordColor.GREEN } +
            List(4) { WordColor.YELLOW }
    )

    private fun uncoloredBoard(): GameState = boardWithColors(List(16) { WordColor.NONE })

    private fun partialBoard(): GameState = boardWithColors(
        List(4) { WordColor.PURPLE } +
            List(4) { WordColor.BLUE } +
            List(8) { WordColor.NONE }
    )

    @Test
    fun gameState_completionAndInProgressDetection() {
        val empty = GameState()
        assertFalse(empty.hasBoard())
        assertFalse(empty.isInProgress())
        assertFalse(empty.isCompleted())

        val blankBoard = GameState(List(16) { SavedWord(it, "", WordColor.NONE) })
        assertFalse(blankBoard.hasBoard())
        assertFalse(blankBoard.isInProgress())
        assertFalse(blankBoard.isCompleted())

        val uncolored = uncoloredBoard()
        assertTrue(uncolored.hasBoard())
        assertTrue(uncolored.isInProgress())
        assertFalse(uncolored.isCompleted())

        val partial = partialBoard()
        assertTrue(partial.isInProgress())
        assertFalse(partial.isCompleted())

        val unbalanced = boardWithColors(
            List(5) { WordColor.PURPLE } +
                List(3) { WordColor.BLUE } +
                List(4) { WordColor.GREEN } +
                List(4) { WordColor.YELLOW }
        )
        assertTrue(unbalanced.isInProgress())
        assertFalse(unbalanced.isCompleted())

        val completed = completedBoard()
        assertTrue(completed.hasBoard())
        assertFalse(completed.isInProgress())
        assertTrue(completed.isCompleted())
    }

    @Test
    fun formatReminderTime_handlesAllHoursAndMinutes() {
        assertEquals("12:00 AM", formatReminderTime(0, 0))
        assertEquals("12:30 AM", formatReminderTime(0, 30))
        assertEquals("9:05 AM", formatReminderTime(9, 5))
        assertEquals("12:00 PM", formatReminderTime(12, 0))
        assertEquals("12:30 PM", formatReminderTime(12, 30))
        assertEquals("6:00 PM", formatReminderTime(18, 0))
        assertEquals("8:00 PM", formatReminderTime(20, 0))
        assertEquals("11:59 PM", formatReminderTime(23, 59))
    }

    @Test
    fun shiftReminderTime_wrapsAroundMidnight() {
        assertEquals(23 to 30, shiftReminderTime(0, 0, -30))
        assertEquals(0 to 0, shiftReminderTime(23, 30, 30))
        assertEquals(17 to 30, shiftReminderTime(18, 0, -30))
        assertEquals(20 to 30, shiftReminderTime(20, 0, 30))
    }

    @Test
    fun computeDailyPlayStatus_coversAllTransitions() {
        val today = 20_800L
        val yesterday = today - 1

        // No game played yet
        assertEquals(
            DailyPlayStatus.NOT_PLAYED_TODAY,
            computeDailyPlayStatus(CalibrationData(), GameState(), today)
        )

        // Completed yesterday, nothing started today
        assertEquals(
            DailyPlayStatus.NOT_PLAYED_TODAY,
            computeDailyPlayStatus(
                CalibrationData(lastImportedEpochDay = yesterday, lastCompletedEpochDay = yesterday),
                completedBoard(),
                today
            )
        )

        // Started yesterday, still unfinished today
        assertEquals(
            DailyPlayStatus.IN_PROGRESS,
            computeDailyPlayStatus(
                CalibrationData(lastImportedEpochDay = yesterday),
                partialBoard(),
                today
            )
        )

        // Imported today, board not saved yet
        assertEquals(
            DailyPlayStatus.IN_PROGRESS,
            computeDailyPlayStatus(
                CalibrationData(lastImportedEpochDay = today),
                GameState(),
                today
            )
        )

        // Completed today (both by board + import day, and by explicit epoch day stamp)
        assertEquals(
            DailyPlayStatus.COMPLETED_TODAY,
            computeDailyPlayStatus(
                CalibrationData(lastImportedEpochDay = today),
                completedBoard(),
                today
            )
        )
        assertEquals(
            DailyPlayStatus.COMPLETED_TODAY,
            computeDailyPlayStatus(
                CalibrationData(lastCompletedEpochDay = today),
                uncoloredBoard(),
                today
            )
        )
    }

    @Test
    fun calibrationData_decodesLegacyJsonWithoutReminderFieldsAndRoundTrips() {
        val legacyJson = """{"topRatio":0.2,"bottomRatio":0.8,"leftRatio":0.1,"rightRatio":0.9}"""
        val decoded = AppJson.decodeFromString(CalibrationData.serializer(), legacyJson)

        assertFalse(decoded.reminderSettings.playReminderEnabled)
        assertEquals(18, decoded.reminderSettings.playReminderHour)
        assertEquals(0, decoded.reminderSettings.playReminderMinute)
        assertFalse(decoded.reminderSettings.unfinishedReminderEnabled)
        assertEquals(20, decoded.reminderSettings.unfinishedReminderHour)
        assertEquals(0, decoded.reminderSettings.unfinishedReminderMinute)
        assertNull(decoded.lastImportedEpochDay)
        assertNull(decoded.lastCompletedEpochDay)

        val updated = decoded.copy(
            reminderSettings = ReminderSettings(
                playReminderEnabled = true,
                playReminderHour = 17,
                playReminderMinute = 30,
                unfinishedReminderEnabled = true,
                unfinishedReminderHour = 21,
                unfinishedReminderMinute = 0
            ),
            lastImportedEpochDay = 20_800L,
            lastCompletedEpochDay = 20_800L
        )
        val roundTripped = AppJson.decodeFromString(
            CalibrationData.serializer(),
            AppJson.encodeToString(CalibrationData.serializer(), updated)
        )
        assertEquals(updated, roundTripped)
    }
}
