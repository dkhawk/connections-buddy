@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.example.connectionsbuddy.platform

import com.example.connectionsbuddy.data.AppJson
import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.GameState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

/**
 * iOS JSON file-backed implementation of [StateRepository] storing state in `NSDocumentDirectory`.
 */
class IosStateRepository(
    baseDir: String? = null
) : StateRepository {
    private val mutex = Mutex()
    private val documentsDir: String = baseDir ?: (
        NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
            .firstOrNull() as? String
        ) ?: ""

    private val calibrationPath: String = "$documentsDir/calibration_data.json"
    private val gameStatePath: String = "$documentsDir/game_state.json"

    private val _calibrationData = MutableStateFlow(
        readJson(calibrationPath, CalibrationData.serializer(), CalibrationData())
    )
    private val _gameState = MutableStateFlow(
        readJson(gameStatePath, GameState.serializer(), GameState())
    )

    override val calibrationData: Flow<CalibrationData> = _calibrationData.asStateFlow()
    override val gameState: Flow<GameState> = _gameState.asStateFlow()

    override suspend fun updateCalibration(
        transform: (CalibrationData) -> CalibrationData
    ): CalibrationData = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = transform(_calibrationData.value)
            _calibrationData.value = updated
            writeJson(calibrationPath, CalibrationData.serializer(), updated)
            updated
        }
    }

    override suspend fun saveGameState(state: GameState) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                _gameState.value = state
                writeJson(gameStatePath, GameState.serializer(), state)
            }
        }
    }

    private fun <T> readJson(path: String, serializer: KSerializer<T>, defaultValue: T): T {
        if (path.isBlank()) return defaultValue
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return defaultValue
        return try {
            val raw = NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)
                ?: return defaultValue
            AppJson.decodeFromString(serializer, raw)
        } catch (_: Throwable) {
            defaultValue
        }
    }

    private fun <T> writeJson(path: String, serializer: KSerializer<T>, value: T) {
        if (path.isBlank()) return
        try {
            val fm = NSFileManager.defaultManager
            if (documentsDir.isNotBlank() && !fm.fileExistsAtPath(documentsDir)) {
                fm.createDirectoryAtPath(
                    path = documentsDir,
                    withIntermediateDirectories = true,
                    attributes = null,
                    error = null
                )
            }
            val encoded = AppJson.encodeToString(serializer, value)
            val nsString = NSString.create(string = encoded)
            nsString.writeToFile(
                path = path,
                atomically = true,
                encoding = NSUTF8StringEncoding,
                error = null
            )
        } catch (_: Throwable) {
            // Best-effort persistence
        }
    }
}
