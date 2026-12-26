package com.example.connectionsbuddy.data

import com.squareup.moshi.JsonClass
import kotlin.math.abs

@JsonClass(generateAdapter = true)
data class CropRegion(
    val topRatio: Float = 0.2f,
    val bottomRatio: Float = 0.8f,
    val leftRatio: Float = 0.1f,
    val rightRatio: Float = 0.9f
)

@JsonClass(generateAdapter = true)
data class CalibrationData(
    val topRatio: Float = 0.2f,
    val bottomRatio: Float = 0.8f,
    val leftRatio: Float = 0.1f,
    val rightRatio: Float = 0.9f,
    val ocrMode: String = "LOCAL",
    val geminiApiKey: String = "",
    val profiles: Map<String, CropRegion> = emptyMap()
) {
    /**
     * Returns the saved [CropRegion] for the given screenshot dimensions.
     *
     * Prefers an exact `"widthxheight"` match (e.g., Pixel Fold outer `"1080x2424"` vs inner
     * `"2076x2152"`). Falls back to a saved profile within 2% aspect ratio (e.g., a resized copy
     * of the same screenshot), and finally to the legacy top/bottom/left/right fields.
     */
    fun getCropRegionForSize(width: Int, height: Int): CropRegion {
        if (width <= 0 || height <= 0) {
            return CropRegion(topRatio, bottomRatio, leftRatio, rightRatio)
        }

        profiles[profileKey(width, height)]?.let { return it }

        val targetAspect = width.toFloat() / height.toFloat()
        val aspectMatch = profiles.entries
            .mapNotNull { (key, region) ->
                val parts = key.split("x")
                val w = parts.getOrNull(0)?.toIntOrNull()
                val h = parts.getOrNull(1)?.toIntOrNull()
                if (w != null && h != null && w > 0 && h > 0) {
                    val aspect = w.toFloat() / h.toFloat()
                    val relativeDiff = abs(aspect - targetAspect) / targetAspect
                    if (relativeDiff < ASPECT_RATIO_MATCH_TOLERANCE) relativeDiff to region else null
                } else {
                    null
                }
            }
            .minByOrNull { it.first }

        return aspectMatch?.second ?: CropRegion(topRatio, bottomRatio, leftRatio, rightRatio)
    }

    /**
     * Returns a copy of this [CalibrationData] with [region] stored under the profile key for
     * [width] x [height], preserving [ocrMode], [geminiApiKey], and all other saved profiles.
     */
    fun withCropRegionForSize(width: Int, height: Int, region: CropRegion): CalibrationData {
        if (width <= 0 || height <= 0) {
            return copy(
                topRatio = region.topRatio,
                bottomRatio = region.bottomRatio,
                leftRatio = region.leftRatio,
                rightRatio = region.rightRatio
            )
        }
        return copy(
            topRatio = region.topRatio,
            bottomRatio = region.bottomRatio,
            leftRatio = region.leftRatio,
            rightRatio = region.rightRatio,
            profiles = profiles + (profileKey(width, height) to region)
        )
    }

    companion object {
        private const val ASPECT_RATIO_MATCH_TOLERANCE = 0.02f

        fun profileKey(width: Int, height: Int): String = "${width}x${height}"
    }
}
