package com.example.connectionsbuddy.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CalibrationDataTest {

    private val portraitRegion = CropRegion(
        topRatio = 0.17f,
        bottomRatio = 0.60f,
        leftRatio = 0.02f,
        rightRatio = 0.98f
    )
    private val unfoldedRegion = CropRegion(
        topRatio = 0.19f,
        bottomRatio = 0.58f,
        leftRatio = 0.13f,
        rightRatio = 0.87f
    )

    @Test
    fun alternatePortraitAndUnfolded_preservesEachProfileIndependently() {
        var data = CalibrationData()

        data = data.withCropRegionForSize(1080, 2424, portraitRegion)
        data = data.withCropRegionForSize(2076, 2152, unfoldedRegion)

        assertEquals(portraitRegion, data.getCropRegionForSize(1080, 2424))
        assertEquals(unfoldedRegion, data.getCropRegionForSize(2076, 2152))
        assertEquals(portraitRegion, data.getCropRegionForSize(1080, 2424))
        assertEquals(unfoldedRegion, data.getCropRegionForSize(2076, 2152))
    }

    @Test
    fun aspectRatioFallback_matchesScaledSameOrientationOnly() {
        val data = CalibrationData()
            .withCropRegionForSize(1080, 2424, portraitRegion)
            .withCropRegionForSize(2076, 2152, unfoldedRegion)

        assertEquals(portraitRegion, data.getCropRegionForSize(342, 768))

        assertNull(data.profiles[CalibrationData.profileKey(2152, 2076)])
        val rotatedRegion = CropRegion(0.15f, 0.70f, 0.20f, 0.80f)
        val updated = data.withCropRegionForSize(2152, 2076, rotatedRegion)
        assertEquals(portraitRegion, updated.getCropRegionForSize(1080, 2424))
        assertEquals(unfoldedRegion, updated.getCropRegionForSize(2076, 2152))
        assertEquals(rotatedRegion, updated.getCropRegionForSize(2152, 2076))
    }

    @Test
    fun appJson_readsLegacyJsonWithRemovedFieldsAndRoundTripsProfiles() {
        val legacyJson = """
            {"topRatio":0.17,"bottomRatio":0.60,"leftRatio":0.02,"rightRatio":0.98,"ocrMode":"LOCAL","geminiApiKey":""}
        """.trimIndent()
        val loaded = AppJson.decodeFromString(CalibrationData.serializer(), legacyJson)
        assertEquals(portraitRegion, loaded.getCropRegionForSize(1080, 2424))

        val withProfiles = loaded
            .withCropRegionForSize(1080, 2424, portraitRegion)
            .withCropRegionForSize(2076, 2152, unfoldedRegion)
        val encoded = AppJson.encodeToString(CalibrationData.serializer(), withProfiles)
        val reloaded = AppJson.decodeFromString(CalibrationData.serializer(), encoded)

        assertEquals(portraitRegion, reloaded.getCropRegionForSize(1080, 2424))
        assertEquals(unfoldedRegion, reloaded.getCropRegionForSize(2076, 2152))
    }

    @Test
    fun hasSavedProfileForSize_checksProfilesAndAspectMatchOnly() {
        val empty = CalibrationData()
        assertFalse(empty.hasSavedProfileForSize(1080, 2424))
        assertFalse(empty.hasSavedProfileForSize(0, 0))

        val withPortrait = empty.withCropRegionForSize(1080, 2424, portraitRegion)
        assertTrue(withPortrait.hasSavedProfileForSize(1080, 2424))
        assertTrue(withPortrait.hasSavedProfileForSize(342, 768))
        assertFalse(withPortrait.hasSavedProfileForSize(2076, 2152))
    }
}
