package com.example.connectionsbuddy.data

import com.squareup.moshi.Moshi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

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
        var data = CalibrationData(ocrMode = "GEMINI", geminiApiKey = "secret-key")

        data = data.withCropRegionForSize(1080, 2424, portraitRegion)
        data = data.withCropRegionForSize(2076, 2152, unfoldedRegion)

        assertEquals(portraitRegion, data.getCropRegionForSize(1080, 2424))
        assertEquals(unfoldedRegion, data.getCropRegionForSize(2076, 2152))
        // Alternating back and forth always resolves identically
        assertEquals(portraitRegion, data.getCropRegionForSize(1080, 2424))
        assertEquals(unfoldedRegion, data.getCropRegionForSize(2076, 2152))
        // Settings are preserved across profile saves
        assertEquals("GEMINI", data.ocrMode)
        assertEquals("secret-key", data.geminiApiKey)
    }

    @Test
    fun aspectRatioFallback_matchesScaledSameOrientationOnly() {
        val data = CalibrationData()
            .withCropRegionForSize(1080, 2424, portraitRegion)
            .withCropRegionForSize(2076, 2152, unfoldedRegion)

        // 342x768 is a scaled copy of 1080x2424 (~0.05% aspect ratio diff)
        assertEquals(portraitRegion, data.getCropRegionForSize(342, 768))

        // 2152x2076 (rotated unfolded) differs by >7% and falls back to legacy/default rather than unfolded portrait
        val rotatedMatch = data.profiles[CalibrationData.profileKey(2152, 2076)]
        assertEquals(null, rotatedMatch)
        // Updating 2152x2076 does not disturb 1080x2424 or 2076x2152
        val rotatedRegion = CropRegion(0.15f, 0.70f, 0.20f, 0.80f)
        val updated = data.withCropRegionForSize(2152, 2076, rotatedRegion)
        assertEquals(portraitRegion, updated.getCropRegionForSize(1080, 2424))
        assertEquals(unfoldedRegion, updated.getCropRegionForSize(2076, 2152))
        assertEquals(rotatedRegion, updated.getCropRegionForSize(2152, 2076))
    }

    @Test
    fun serializer_readsLegacyJsonWithoutProfilesAndRoundTripsProfiles() = runTest {
        val moshi = Moshi.Builder().build()
        val serializer = CalibrationDataSerializer(moshi)

        val legacyJson = """
            {"topRatio":0.17,"bottomRatio":0.60,"leftRatio":0.02,"rightRatio":0.98,"ocrMode":"GEMINI","geminiApiKey":"abc123"}
        """.trimIndent()
        val loaded = serializer.readFrom(ByteArrayInputStream(legacyJson.toByteArray()))
        assertEquals("GEMINI", loaded.ocrMode)
        assertEquals("abc123", loaded.geminiApiKey)
        assertEquals(portraitRegion, loaded.getCropRegionForSize(1080, 2424))

        val withProfiles = loaded
            .withCropRegionForSize(1080, 2424, portraitRegion)
            .withCropRegionForSize(2076, 2152, unfoldedRegion)
        val out = ByteArrayOutputStream()
        serializer.writeTo(withProfiles, out)
        val reloaded = serializer.readFrom(ByteArrayInputStream(out.toByteArray()))

        assertEquals(portraitRegion, reloaded.getCropRegionForSize(1080, 2424))
        assertEquals(unfoldedRegion, reloaded.getCropRegionForSize(2076, 2152))
        assertEquals("GEMINI", reloaded.ocrMode)
        assertEquals("abc123", reloaded.geminiApiKey)
    }
}
