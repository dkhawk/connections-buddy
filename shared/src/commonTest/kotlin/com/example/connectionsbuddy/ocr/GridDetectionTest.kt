package com.example.connectionsbuddy.ocr

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GridDetectionTest {

    private fun wordBox(
        text: String,
        cx: Int,
        cy: Int,
        w: Int = 110,
        h: Int = 34
    ): OcrTextBox<String> = OcrTextBox(
        value = text,
        left = cx - w / 2,
        top = cy - h / 2,
        right = cx + w / 2,
        bottom = cy + h / 2
    )

    @Test
    fun detectsPortraitConnectionsGridIgnoringHeaderAndFooter() {
        val width = 1080
        val height = 2364
        // Grid occupies y=600..1560 (4 rows of 240px) and x=40..1040 (4 cols of 250px)
        val colCenters = listOf(165, 415, 665, 915)
        val rowCenters = listOf(720, 960, 1200, 1440)
        val boxes = mutableListOf(
            // Wide header banner
            OcrTextBox("Create four groups of four!", 120, 480, 960, 520),
            // Footer
            OcrTextBox("Mistakes Remaining:", 180, 1650, 700, 1690),
            wordBox("Shuffle", 260, 1780, 120, 40),
            wordBox("Deselect All", 540, 1780, 190, 40),
            wordBox("Submit", 820, 1780, 120, 40)
        )
        rowCenters.forEachIndexed { r, cy ->
            colCenters.forEachIndexed { c, cx ->
                // Mix in a narrow word on an outer edge ("I" / "UN") to verify symmetric padding.
                val w = if (r == 0 && c == 0) 24 else 110
                boxes += wordBox("W$r$c", cx, cy, w = w)
            }
        }

        val region = detectGridCropRegion(boxes, width, height)
        assertNotNull(region)
        assertTrue(region.topRatio in 0.22f..0.28f, "topRatio=${region.topRatio}")
        assertTrue(region.bottomRatio in 0.63f..0.69f, "bottomRatio=${region.bottomRatio}")
        assertTrue(region.leftRatio in 0.0f..0.06f, "leftRatio=${region.leftRatio}")
        assertTrue(region.rightRatio in 0.94f..1.0f, "rightRatio=${region.rightRatio}")
    }

    @Test
    fun detectsUnfoldedFoldableGridWithMultiLineAndMissingEmojiTiles() {
        val width = 2076
        val height = 2152
        // Centered unfolded grid: x=318..1758 (col step 360), y=460..1380 (row step 230)
        val colCenters = listOf(498, 858, 1218, 1578)
        val rowCenters = listOf(575, 805, 1035, 1265)
        val boxes = mutableListOf(
            OcrTextBox("Create four groups of four!", 600, 320, 1480, 360)
        )

        rowCenters.forEachIndexed { r, cy ->
            colCenters.forEachIndexed { c, cx ->
                when {
                    // Simulate 3 emoji tiles missing OCR text completely
                    r == 0 && c in 0..2 -> Unit
                    // Simulate stacked two-line tile: ZEBRA over STRIPES
                    r == 2 && c == 1 -> {
                        boxes += wordBox("ZEBRA", cx, cy - 22, w = 130, h = 34)
                        boxes += wordBox("STRIPES", cx, cy + 22, w = 160, h = 34)
                    }
                    else -> boxes += wordBox("TILE$r$c", cx, cy, w = 130, h = 36)
                }
            }
        }

        val region = detectGridCropRegion(boxes, width, height)
        assertNotNull(region)
        assertTrue(region.leftRatio in 0.12f..0.18f, "leftRatio=${region.leftRatio}")
        assertTrue(region.rightRatio in 0.82f..0.88f, "rightRatio=${region.rightRatio}")
        assertTrue(region.topRatio in 0.19f..0.24f, "topRatio=${region.topRatio}")
        assertTrue(region.bottomRatio in 0.61f..0.67f, "bottomRatio=${region.bottomRatio}")
    }

    @Test
    fun returnsNullForNonGridScreenshots() {
        val sparse = listOf(
            wordBox("HELLO", 200, 300),
            wordBox("WORLD", 500, 900),
            wordBox("TEST", 800, 1500)
        )
        assertNull(detectGridCropRegion(sparse, 1080, 2364))
        assertNull(detectGridCropRegion(emptyList<OcrTextBox<String>>(), 1080, 2364))
    }
}
