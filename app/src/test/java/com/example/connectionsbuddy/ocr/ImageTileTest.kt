package com.example.connectionsbuddy.ocr

import com.example.connectionsbuddy.data.GameState
import com.example.connectionsbuddy.data.GameStateSerializer
import com.example.connectionsbuddy.data.SavedWord
import com.example.connectionsbuddy.ui.game.WordColor
import com.example.connectionsbuddy.ui.ocr.shouldUseImageByDefault
import com.squareup.moshi.Moshi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ImageTileTest {

    @Test
    fun shouldUseImageByDefault_detectsEmptyUnsureAndNonAlphanumeric() {
        val path = "/data/files/puzzle_cells/batch/cell_0.png"
        assertTrue(shouldUseImageByDefault("", path))
        assertTrue(shouldUseImageByDefault("   ", path))
        assertTrue(shouldUseImageByDefault("[UNSURE]", path))
        assertTrue(shouldUseImageByDefault("***", path))
        assertFalse(shouldUseImageByDefault("LITTLE", path))
        assertFalse(shouldUseImageByDefault("ZEBRA STRIPES", path))
        assertFalse(shouldUseImageByDefault("", null))
        assertFalse(shouldUseImageByDefault("", ""))
    }

    @Test
    fun gameStateSerializer_handlesLegacyJsonAndRoundTripsImagePath() = runTest {
        val moshi = Moshi.Builder().build()
        val serializer = GameStateSerializer(moshi)

        val legacyJson = """{"words":[{"id":0,"text":"SANTA","color":"NONE"}]}"""
        val loaded = serializer.readFrom(ByteArrayInputStream(legacyJson.toByteArray()))
        assertEquals(1, loaded.words.size)
        assertNull(loaded.words[0].imagePath)

        val stateWithImage = GameState(
            listOf(
                SavedWord(0, "", WordColor.PURPLE, "/files/cell_0.png"),
                SavedWord(1, "LITTLE", WordColor.NONE, null)
            )
        )
        val out = ByteArrayOutputStream()
        serializer.writeTo(stateWithImage, out)
        val reloaded = serializer.readFrom(ByteArrayInputStream(out.toByteArray()))

        assertEquals("/files/cell_0.png", reloaded.words[0].imagePath)
        assertEquals(WordColor.PURPLE, reloaded.words[0].color)
        assertNull(reloaded.words[1].imagePath)
        assertEquals("LITTLE", reloaded.words[1].text)
    }

    @Test
    fun sortCellTextBoxes_preservesTopToBottomOrderForTightlyStackedCenteredWords() {
        // Wider bottom word "STRIPES" has a smaller left X than centered "ZEBRA",
        // and the vertical gap is small (< cellHeight / 4) like real NYT Connections tiles.
        val boxes = listOf(
            OcrTextBox("STRIPES", left = 20, top = 128, right = 180, bottom = 158),
            OcrTextBox("ZEBRA", left = 45, top = 92, right = 155, bottom = 122)
        )
        assertEquals(listOf("ZEBRA", "STRIPES"), sortCellTextBoxes(boxes))
    }

    @Test
    fun sortCellTextBoxes_sortsSameLineLeftToRightWithMinorJitter() {
        val boxes = listOf(
            OcrTextBox("FOUR", left = 60, top = 140, right = 140, bottom = 165),
            OcrTextBox("THREE", left = 105, top = 98, right = 185, bottom = 123),
            OcrTextBox("TWO", left = 20, top = 95, right = 90, bottom = 120),
            OcrTextBox("ONE", left = 65, top = 50, right = 135, bottom = 75)
        )
        assertEquals(listOf("ONE", "TWO", "THREE", "FOUR"), sortCellTextBoxes(boxes))
    }
}
