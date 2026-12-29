package com.example.connectionsbuddy.platform

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.CropRegion
import com.example.connectionsbuddy.data.GameState
import com.example.connectionsbuddy.data.calibrationDataStore
import com.example.connectionsbuddy.data.gameStateStore
import com.example.connectionsbuddy.ocr.OcrExtractor
import com.example.connectionsbuddy.ocr.WordValidator
import kotlinx.coroutines.flow.Flow

class AndroidStateRepository(context: Context) : StateRepository {
    private val appContext = context.applicationContext
    private val calibrationStore = appContext.calibrationDataStore
    private val stateStore = appContext.gameStateStore

    override val calibrationData: Flow<CalibrationData> = calibrationStore.data
    override val gameState: Flow<GameState> = stateStore.data

    override suspend fun updateCalibration(
        transform: (CalibrationData) -> CalibrationData
    ): CalibrationData = calibrationStore.updateData(transform)

    override suspend fun saveGameState(state: GameState) {
        stateStore.updateData { state }
    }
}

class AndroidOcrEngine(context: Context) : OcrEngine {
    private val extractor = OcrExtractor(context.applicationContext)

    override suspend fun getImageDimensions(imageRef: String): ImageDimensions? {
        return extractor.getImageDimensions(Uri.parse(imageRef))?.let { (w, h) ->
            ImageDimensions(w, h)
        }
    }

    override suspend fun detectGridRegion(imageRef: String): CropRegion? =
        extractor.detectGridRegion(Uri.parse(imageRef))

    override suspend fun cropAndSaveImage(
        imageRef: String,
        calibrationData: CalibrationData
    ): String? = extractor.cropAndSaveImage(Uri.parse(imageRef), calibrationData)?.toString()

    override suspend fun sliceGridCells(croppedImageRef: String): List<String> =
        extractor.sliceGridCells(Uri.parse(croppedImageRef))

    override suspend fun cleanupUnusedCellDirectories(keepPaths: Collection<String>) =
        extractor.cleanupUnusedCellDirectories(keepPaths)

    override suspend fun extractWords(croppedImageRef: String): List<String> =
        extractor.extractWords(Uri.parse(croppedImageRef))
}

class AndroidWordChecker(context: Context) : WordChecker {
    private val appContext = context.applicationContext

    override suspend fun validateWords(
        words: List<String>,
        skipIndices: Set<Int>
    ): Map<Int, WordValidationIssue> = WordValidator.validateWords(appContext, words, skipIndices)
}

class AndroidExternalActions(private val context: Context) : ExternalActions {
    override fun openWebSearch(query: String) {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
        }
        context.startActivity(intent)
    }

    override fun openConnectionsGame() {
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(ExternalActions.NYT_GAMES_ANDROID_PACKAGE)
            ?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        if (launchIntent != null) {
            runCatching { context.startActivity(launchIntent) }
            return
        }
        val browserIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(ExternalActions.NYT_CONNECTIONS_URL)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(browserIntent) }
    }
}
