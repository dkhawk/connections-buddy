package com.example.connectionsbuddy.data

import kotlinx.serialization.Serializable
import kotlin.math.abs

@Serializable
data class CropRegion(
    val topRatio: Float = 0.2f,
    val bottomRatio: Float = 0.8f,
    val leftRatio: Float = 0.1f,
    val rightRatio: Float = 0.9f
)

@Serializable
data class ReminderSettings(
    val playReminderEnabled: Boolean = false,
    val playReminderHour: Int = 18,
    val playReminderMinute: Int = 0,
    val unfinishedReminderEnabled: Boolean = false,
    val unfinishedReminderHour: Int = 20,
    val unfinishedReminderMinute: Int = 0
)

fun formatReminderTime(hour: Int, minute: Int): String {
    val safeHour = hour.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    val period = if (safeHour >= 12) "PM" else "AM"
    val hour12 = when {
        safeHour == 0 -> 12
        safeHour > 12 -> safeHour - 12
        else -> safeHour
    }
    return "$hour12:${safeMinute.toString().padStart(2, '0')} $period"
}

@Serializable
data class CalibrationData(
    val topRatio: Float = 0.2f,
    val bottomRatio: Float = 0.8f,
    val leftRatio: Float = 0.1f,
    val rightRatio: Float = 0.9f,
    val profiles: Map<String, CropRegion> = emptyMap(),
    val lastSeenTutorialVersion: Int = 0,
    val resumeGameOnLaunch: Boolean = false,
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val lastImportedEpochDay: Long? = null,
    val lastCompletedEpochDay: Long? = null
) {
    /**
     * Returns true when the interactive tutorial should launch automatically (first run or after
     * [CURRENT_TUTORIAL_VERSION] is bumped).
     */
    fun shouldShowTutorial(currentVersion: Int = CURRENT_TUTORIAL_VERSION): Boolean =
        lastSeenTutorialVersion < currentVersion
    /**
     * Returns true when a user-confirmed crop profile already exists for the given screenshot
     * dimensions (exact `"widthxheight"` match or within 2% aspect ratio in [profiles]).
     */
    fun hasSavedProfileForSize(width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0 || profiles.isEmpty()) return false
        if (profiles.containsKey(profileKey(width, height))) return true

        val targetAspect = width.toFloat() / height.toFloat()
        return profiles.keys.any { key ->
            val parts = key.split("x")
            val w = parts.getOrNull(0)?.toIntOrNull()
            val h = parts.getOrNull(1)?.toIntOrNull()
            if (w != null && h != null && w > 0 && h > 0) {
                val aspect = w.toFloat() / h.toFloat()
                abs(aspect - targetAspect) / targetAspect < ASPECT_RATIO_MATCH_TOLERANCE
            } else {
                false
            }
        }
    }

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
     * [width] x [height], preserving all other saved profiles.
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

        /**
         * Bump this value whenever the tutorial or core workflow changes materially so existing
         * users see the updated walkthrough once on their next launch.
         */
        const val CURRENT_TUTORIAL_VERSION: Int = 2

        fun profileKey(width: Int, height: Int): String = "${width}x${height}"
    }
}
