package com.example.connectionsbuddy.platform

import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.CropRegion
import com.example.connectionsbuddy.data.GameState
import com.example.connectionsbuddy.data.ReminderSettings
import kotlinx.coroutines.flow.Flow

enum class DailyPlayStatus {
    NOT_PLAYED_TODAY,
    IN_PROGRESS,
    COMPLETED_TODAY
}

fun computeDailyPlayStatus(
    calibration: CalibrationData,
    gameState: GameState,
    todayEpochDay: Long
): DailyPlayStatus = when {
    calibration.lastCompletedEpochDay == todayEpochDay -> DailyPlayStatus.COMPLETED_TODAY
    gameState.isInProgress() -> DailyPlayStatus.IN_PROGRESS
    gameState.isCompleted() && calibration.lastImportedEpochDay == todayEpochDay -> DailyPlayStatus.COMPLETED_TODAY
    calibration.lastImportedEpochDay == todayEpochDay -> DailyPlayStatus.IN_PROGRESS
    else -> DailyPlayStatus.NOT_PLAYED_TODAY
}

/**
 * Platform-specific local notification scheduler for daily "haven't played" and
 * "unfinished puzzle" streak reminders.
 */
interface ReminderScheduler {
    fun currentEpochDay(): Long = 0L
    fun syncReminders(settings: ReminderSettings, status: DailyPlayStatus) = Unit
    fun requestNotificationPermissionIfNeeded(onResult: (Boolean) -> Unit) {
        onResult(true)
    }
}

object NoOpReminderScheduler : ReminderScheduler

data class ImageDimensions(
    val width: Int,
    val height: Int
)

data class WordValidationIssue(
    val index: Int,
    val originalWord: String,
    val suggestions: List<String>
)

/**
 * Platform-specific OCR and image slicing boundary (ML Kit + Bitmap on Android,
 * Vision + UIImage/CGImage on iOS).
 */
interface OcrEngine {
    suspend fun getImageDimensions(imageRef: String): ImageDimensions?
    suspend fun detectGridRegion(imageRef: String): CropRegion? = null
    suspend fun cropAndSaveImage(imageRef: String, calibrationData: CalibrationData): String?
    suspend fun sliceGridCells(croppedImageRef: String): List<String>
    suspend fun cleanupUnusedCellDirectories(keepPaths: Collection<String>)
    suspend fun extractWords(croppedImageRef: String): List<String>
}

/**
 * Platform-specific offline spell-checker boundary (`SpellCheckerSession` on Android,
 * `UITextChecker` on iOS).
 */
interface WordChecker {
    suspend fun validateWords(
        words: List<String>,
        skipIndices: Set<Int> = emptySet()
    ): Map<Int, WordValidationIssue>
}

/**
 * Platform-specific persistence boundary (DataStore on Android, JSON files or Multiplatform
 * DataStore on iOS/Desktop/Web).
 */
interface StateRepository {
    val calibrationData: Flow<CalibrationData>
    val gameState: Flow<GameState>
    suspend fun updateCalibration(transform: (CalibrationData) -> CalibrationData): CalibrationData
    suspend fun saveGameState(state: GameState)
}

/**
 * Platform-specific external navigation actions (Intent on Android, `UIApplication.openURL` on iOS).
 */
interface ExternalActions {
    fun openWebSearch(query: String)

    /**
     * Opens the NYT Games app if installed, or falls back to NYT Connections in the browser.
     */
    fun openConnectionsGame() = Unit

    companion object {
        const val NYT_GAMES_ANDROID_PACKAGE = "com.nytimes.crossword"
        const val NYT_CONNECTIONS_URL = "https://www.nytimes.com/games/connections"
    }
}
