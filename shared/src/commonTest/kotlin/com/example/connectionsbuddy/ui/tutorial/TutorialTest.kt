package com.example.connectionsbuddy.ui.tutorial

import com.example.connectionsbuddy.data.AppJson
import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.CropRegion
import com.example.connectionsbuddy.ui.game.WordColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TutorialTest {

    @Test
    fun legacyCalibrationDataTriggersTutorial() {
        val legacyJson = """{"topRatio":0.2,"bottomRatio":0.8,"leftRatio":0.1,"rightRatio":0.9}"""
        val decoded = AppJson.decodeFromString(CalibrationData.serializer(), legacyJson)

        assertEquals(0, decoded.lastSeenTutorialVersion)
        assertTrue(decoded.shouldShowTutorial())
    }

    @Test
    fun tutorialTriggersWhenUpdatedFromOlderVersion() {
        val previousVersionSeen = CalibrationData(lastSeenTutorialVersion = 1)
        assertTrue(CalibrationData.CURRENT_TUTORIAL_VERSION >= 2)
        assertTrue(previousVersionSeen.shouldShowTutorial())
    }

    @Test
    fun tutorialTriggersOnlyWhenVersionBumped() {
        val seen = CalibrationData(lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION)

        assertFalse(seen.shouldShowTutorial())
        assertTrue(seen.shouldShowTutorial(CalibrationData.CURRENT_TUTORIAL_VERSION + 1))
    }

    @Test
    fun updatingCropRegionPreservesLastSeenTutorialVersion() {
        val seen = CalibrationData(lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION)
        val updated = seen.withCropRegionForSize(
            width = 1080,
            height = 2364,
            region = CropRegion(0.15f, 0.75f, 0.05f, 0.95f)
        )

        assertEquals(CalibrationData.CURRENT_TUTORIAL_VERSION, updated.lastSeenTutorialVersion)
        assertFalse(updated.shouldShowTutorial())
    }

    @Test
    fun ocrDemoFixesFlaggedSpellingAndImageTiles() {
        val initial = createInitialDemoOcrTiles()
        assertEquals(16, initial.size)
        assertEquals(2, initial.count { it.isFlagged })

        val spellingFixed = applyDemoSpellingFix(initial)
        assertEquals("BANANA", spellingFixed[1].text)
        assertFalse(spellingFixed[1].isFlagged)
        assertTrue(spellingFixed[1].isFixed)
        assertEquals(1, spellingFixed.count { it.isFlagged })

        val bothFixed = applyDemoImageFix(spellingFixed)
        assertTrue(bothFixed[5].isImageTile)
        assertFalse(bothFixed[5].isFlagged)
        assertTrue(bothFixed[5].isFixed)
        assertEquals(0, bothFixed.count { it.isFlagged })
    }

    @Test
    fun reassignDemoWordMovesTilesBetweenColorsAndEnforcesCap() {
        var words = createInitialDemoWords()
        listOf("HEART", "SPADE", "DIAMOND", "BASE").forEach {
            words = reassignDemoWord(words, it, WordColor.BLUE)
        }
        assertEquals(4, words.count { it.color == WordColor.BLUE })

        // Fifth tile cannot enter a full Blue group.
        val capped = reassignDemoWord(words, "CLUB", WordColor.BLUE)
        assertEquals(WordColor.NONE, capped.first { it.text == "CLUB" }.color)

        // Moving BASE straight from Blue -> Purple frees a Blue slot for CLUB.
        val moved = reassignDemoWord(words, "BASE", WordColor.PURPLE)
        assertEquals(WordColor.PURPLE, moved.first { it.text == "BASE" }.color)
        assertEquals(3, moved.count { it.color == WordColor.BLUE })

        val completedBlue = reassignDemoWord(moved, "CLUB", WordColor.BLUE)
        assertEquals(4, completedBlue.count { it.color == WordColor.BLUE })
        assertEquals(WordColor.BLUE, completedBlue.first { it.text == "CLUB" }.color)

        // Clearing returns tile to NONE.
        val cleared = reassignDemoWord(completedBlue, "CLUB", WordColor.NONE)
        assertEquals(WordColor.NONE, cleared.first { it.text == "CLUB" }.color)
    }

    @Test
    fun demoPuzzleContainsAll16UniqueWordsAcrossFourCategories() {
        val initial = createInitialDemoWords()
        val expected = DemoCategories.flatMap { it.words }.toSet()

        assertEquals(16, initial.size)
        assertEquals(16, initial.map { it.text }.toSet().size)
        assertEquals(expected, initial.map { it.text }.toSet())
        assertTrue(initial.all { it.color == WordColor.NONE })
    }

    @Test
    fun sortDemoWordsPlacesEachCategoryInItsRow() {
        val wordToColor = DemoCategories.flatMap { cat -> cat.words.map { it to cat.color } }.toMap()
        val assigned = createInitialDemoWords().map { it.copy(color = wordToColor.getValue(it.text)) }
        val sorted = sortDemoWords(assigned)

        assertTrue(sorted.subList(0, 4).all { it.color == WordColor.PURPLE })
        assertTrue(sorted.subList(4, 8).all { it.color == WordColor.BLUE })
        assertTrue(sorted.subList(8, 12).all { it.color == WordColor.GREEN })
        assertTrue(sorted.subList(12, 16).all { it.color == WordColor.YELLOW })
    }

    @Test
    fun swapDemoRowsIsReversible() {
        val wordToColor = DemoCategories.flatMap { cat -> cat.words.map { it to cat.color } }.toMap()
        val assigned = createInitialDemoWords().map { it.copy(color = wordToColor.getValue(it.text)) }

        val swapped = swapDemoRows(assigned, draggedIndex = 2, targetIndex = 3)
        val sortedSwapped = sortDemoWords(swapped)
        assertEquals(
            DemoCategories[3].words.toSet(),
            sortedSwapped.subList(8, 12).map { it.text }.toSet()
        )
        assertEquals(
            DemoCategories[2].words.toSet(),
            sortedSwapped.subList(12, 16).map { it.text }.toSet()
        )

        val restored = swapDemoRows(swapped, draggedIndex = 3, targetIndex = 2)
        assertEquals(assigned, restored)
    }
}
