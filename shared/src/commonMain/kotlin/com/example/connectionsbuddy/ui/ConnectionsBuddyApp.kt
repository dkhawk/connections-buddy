package com.example.connectionsbuddy.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.connectionsbuddy.data.AppJson
import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.GameState
import com.example.connectionsbuddy.platform.DailyPlayStatus
import com.example.connectionsbuddy.platform.ExternalActions
import com.example.connectionsbuddy.platform.NoOpReminderScheduler
import com.example.connectionsbuddy.platform.OcrEngine
import com.example.connectionsbuddy.platform.ReminderScheduler
import com.example.connectionsbuddy.platform.StateRepository
import com.example.connectionsbuddy.platform.WordChecker
import com.example.connectionsbuddy.platform.computeDailyPlayStatus
import com.example.connectionsbuddy.ui.calibration.CalibrationScreen
import com.example.connectionsbuddy.ui.game.GameScreen
import com.example.connectionsbuddy.ui.game.GameViewModel
import com.example.connectionsbuddy.ui.home.HomeScreen
import com.example.connectionsbuddy.ui.home.ReminderSettingsDialog
import com.example.connectionsbuddy.ui.ocr.ManualEditScreen
import com.example.connectionsbuddy.ui.ocr.OcrReviewScreen
import com.example.connectionsbuddy.ui.ocr.shouldUseImageByDefault
import com.example.connectionsbuddy.ui.tutorial.TutorialDemoScreen
import com.example.connectionsbuddy.ui.tutorial.TutorialImportStepsScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer

private sealed interface AppScreen {
    data object Home : AppScreen
    data object TutorialImport : AppScreen
    data object TutorialDemo : AppScreen
    data object Calibrate : AppScreen
    data class ReviewOcr(val words: List<String>) : AppScreen
    data class EditWords(val words: List<String>) : AppScreen
    data class Game(
        val extractedWords: List<String>,
        val extractedImagePaths: List<String?> = emptyList(),
        val sessionKey: Int = 0
    ) : AppScreen
}

private const val SCREEN_HOME = "HOME"
private const val SCREEN_TUTORIAL_IMPORT = "TUTORIAL_IMPORT"
private const val SCREEN_TUTORIAL_DEMO = "TUTORIAL_DEMO"
private const val SCREEN_CALIBRATE = "CALIBRATE"
private const val SCREEN_REVIEW_OCR = "REVIEW_OCR"
private const val SCREEN_EDIT_WORDS = "EDIT_WORDS"
private const val SCREEN_GAME = "GAME"

private fun AppScreen.toTag(): String = when (this) {
    AppScreen.Home -> SCREEN_HOME
    AppScreen.TutorialImport -> SCREEN_TUTORIAL_IMPORT
    AppScreen.TutorialDemo -> SCREEN_TUTORIAL_DEMO
    AppScreen.Calibrate -> SCREEN_CALIBRATE
    is AppScreen.ReviewOcr -> SCREEN_REVIEW_OCR
    is AppScreen.EditWords -> SCREEN_EDIT_WORDS
    is AppScreen.Game -> SCREEN_GAME
}

private val StringListSerializer = ListSerializer(String.serializer())
private val NullableStringListSerializer = ListSerializer(String.serializer().nullable)

private fun encodeStringList(list: List<String>): String =
    AppJson.encodeToString(StringListSerializer, list)

private fun decodeStringList(raw: String): List<String> =
    if (raw.isBlank()) emptyList() else runCatching {
        AppJson.decodeFromString(StringListSerializer, raw)
    }.getOrDefault(emptyList())

private fun encodeNullableStringList(list: List<String?>): String =
    AppJson.encodeToString(NullableStringListSerializer, list)

private fun decodeNullableStringList(raw: String): List<String?> =
    if (raw.isBlank()) emptyList() else runCatching {
        AppJson.decodeFromString(NullableStringListSerializer, raw)
    }.getOrDefault(emptyList())

/**
 * Shared Compose Multiplatform root composable hosting the entire Connections Buddy workflow.
 * Platform shells (Android, iOS, Desktop, Web) only need to provide the four service interfaces,
 * version metadata, and an image picker trigger.
 */
@Composable
fun ConnectionsBuddyApp(
    stateRepository: StateRepository,
    ocrEngine: OcrEngine,
    wordChecker: WordChecker,
    externalActions: ExternalActions,
    appVersion: String,
    buildDate: String,
    incomingImageRef: String?,
    onClearIncomingImage: () -> Unit = {},
    onPickImage: () -> Unit,
    onBackHandlerChanged: ((Boolean, () -> Unit) -> Unit)? = null,
    reminderScheduler: ReminderScheduler = NoOpReminderScheduler
) {
    val calibrationData by stateRepository.calibrationData.collectAsState(initial = null)
    val savedGameState by stateRepository.gameState.collectAsState(initial = null)

    // Persist active navigation mode & transient import refs across configuration changes and
    // background process recreation (e.g., folding/unfolding or switching back from NYT Games).
    var savedScreenTag by rememberSaveable { mutableStateOf(SCREEN_HOME) }
    var currentImageRef by rememberSaveable { mutableStateOf<String?>(null) }
    var croppedImageRef by rememberSaveable { mutableStateOf<String?>(null) }
    var cellImagePathsJson by rememberSaveable { mutableStateOf("") }
    var selectedGameImagePathsJson by rememberSaveable { mutableStateOf("") }
    var reviewWordsJson by rememberSaveable { mutableStateOf("") }
    var gameSessionCounter by rememberSaveable { mutableStateOf(0) }
    var showHomeTutorial by rememberSaveable { mutableStateOf(false) }
    var didCheckAutoTutorial by rememberSaveable { mutableStateOf(false) }
    var didCheckAutoResume by rememberSaveable { mutableStateOf(false) }
    var sawInProgressGame by rememberSaveable { mutableStateOf(false) }
    var notificationPermissionDenied by remember { mutableStateOf(false) }
    var showSettingsDialog by rememberSaveable { mutableStateOf(false) }

    val cellImagePaths = remember(cellImagePathsJson) { decodeStringList(cellImagePathsJson) }
    val selectedGameImagePaths = remember(selectedGameImagePathsJson) { decodeNullableStringList(selectedGameImagePathsJson) }

    val backStack = remember {
        mutableStateListOf<AppScreen>().apply {
            add(AppScreen.Home)
            val restoredReviewWords = decodeStringList(reviewWordsJson)
            when (savedScreenTag) {
                SCREEN_GAME -> add(AppScreen.Game(emptyList(), emptyList(), gameSessionCounter))
                SCREEN_REVIEW_OCR -> if (restoredReviewWords.isNotEmpty()) {
                    add(AppScreen.ReviewOcr(restoredReviewWords))
                }
                SCREEN_EDIT_WORDS -> if (restoredReviewWords.isNotEmpty() && (croppedImageRef ?: currentImageRef) != null) {
                    add(AppScreen.EditWords(restoredReviewWords))
                }
                SCREEN_CALIBRATE -> if (currentImageRef != null) {
                    add(AppScreen.Calibrate)
                }
                SCREEN_TUTORIAL_IMPORT -> add(AppScreen.TutorialImport)
                SCREEN_TUTORIAL_DEMO -> {
                    add(AppScreen.TutorialImport)
                    add(AppScreen.TutorialDemo)
                }
            }
        }
    }

    var isExtracting by remember { mutableStateOf(false) }
    var extractingMessage by remember { mutableStateOf("Extracting words...") }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    fun setResumeGameOnLaunch(enabled: Boolean) {
        scope.launch {
            stateRepository.updateCalibration { current ->
                if (current.resumeGameOnLaunch != enabled) {
                    current.copy(resumeGameOnLaunch = enabled)
                } else {
                    current
                }
            }
        }
    }

    val currentScreen = backStack.lastOrNull() ?: AppScreen.Home
    LaunchedEffect(currentScreen) {
        savedScreenTag = currentScreen.toTag()
        if (currentScreen is AppScreen.ReviewOcr) {
            reviewWordsJson = encodeStringList(currentScreen.words)
        } else if (currentScreen is AppScreen.EditWords) {
            reviewWordsJson = encodeStringList(currentScreen.words)
        } else if (currentScreen is AppScreen.Game) {
            didCheckAutoResume = true
            setResumeGameOnLaunch(true)
        }
    }

    fun markTutorialSeen() {
        showHomeTutorial = false
        scope.launch {
            stateRepository.updateCalibration { current ->
                if (current.lastSeenTutorialVersion < CalibrationData.CURRENT_TUTORIAL_VERSION) {
                    current.copy(lastSeenTutorialVersion = CalibrationData.CURRENT_TUTORIAL_VERSION)
                } else {
                    current
                }
            }
        }
    }

    suspend fun runExtractionAndRoute(
        imageRef: String,
        calibration: CalibrationData,
        allowAutoSkipReview: Boolean
    ) {
        isExtracting = true
        extractingMessage = if (allowAutoSkipReview) "Importing puzzle..." else "Extracting words..."

        val croppedRef = ocrEngine.cropAndSaveImage(imageRef, calibration) ?: imageRef
        croppedImageRef = croppedRef
        val slicedCells = ocrEngine.sliceGridCells(croppedRef)
        cellImagePathsJson = encodeStringList(slicedCells)
        selectedGameImagePathsJson = ""

        val savedGameImagePaths = savedGameState?.words?.mapNotNull { it.imagePath }.orEmpty()
        ocrEngine.cleanupUnusedCellDirectories(slicedCells + savedGameImagePaths)

        val words = ocrEngine.extractWords(croppedRef)
        val today = reminderScheduler.currentEpochDay()
        stateRepository.updateCalibration { current ->
            if (current.lastImportedEpochDay != today) {
                current.copy(lastImportedEpochDay = today)
            } else {
                current
            }
        }

        if (allowAutoSkipReview) {
            val autoImagePaths = List(words.size) { index ->
                val cellPath = slicedCells.getOrNull(index)
                if (shouldUseImageByDefault(words[index], cellPath)) {
                    cellPath?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
            val skipIndices = autoImagePaths.mapIndexedNotNull { idx, path ->
                if (path != null) idx else null
            }.toSet()
            val issues = wordChecker.validateWords(words, skipIndices)
            isExtracting = false

            if (issues.isEmpty()) {
                selectedGameImagePathsJson = encodeNullableStringList(autoImagePaths)
                gameSessionCounter++
                backStack.clear()
                backStack.add(AppScreen.Home)
                backStack.add(
                    AppScreen.Game(
                        extractedWords = words,
                        extractedImagePaths = autoImagePaths,
                        sessionKey = gameSessionCounter
                    )
                )
                scope.launch {
                    snackbarHostState.showSnackbar("Puzzle imported! Tap the crop icon to adjust if needed.")
                }
                return
            }
        } else {
            isExtracting = false
        }

        reviewWordsJson = encodeStringList(words)
        backStack.add(AppScreen.ReviewOcr(words))
    }

    LaunchedEffect(incomingImageRef) {
        val imageRef = incomingImageRef
        if (!imageRef.isNullOrBlank()) {
            showHomeTutorial = false
            didCheckAutoTutorial = true
            didCheckAutoResume = true
            currentImageRef = imageRef
            croppedImageRef = null
            cellImagePathsJson = ""
            selectedGameImagePathsJson = ""
            reviewWordsJson = ""
            backStack.clear()
            backStack.add(AppScreen.Home)
            // Clear incomingImageRef synchronously, then run the suspend import work in `scope`
            // so clearing the trigger never cancels getImageDimensions / OCR mid-flight.
            onClearIncomingImage()

            scope.launch {
                isExtracting = true
                extractingMessage = "Reading image..."
                val currentCalibration = calibrationData ?: stateRepository.calibrationData.first()
                val dims = ocrEngine.getImageDimensions(imageRef)
                val hasKnownBox = dims != null && currentCalibration.hasSavedProfileForSize(dims.width, dims.height)

                if (hasKnownBox) {
                    runExtractionAndRoute(
                        imageRef = imageRef,
                        calibration = currentCalibration,
                        allowAutoSkipReview = true
                    )
                } else {
                    isExtracting = false
                    backStack.add(AppScreen.Calibrate)
                }
            }
        }
    }

    LaunchedEffect(calibrationData, savedGameState) {
        val data = calibrationData ?: return@LaunchedEffect
        val game = savedGameState ?: return@LaunchedEffect
        val today = reminderScheduler.currentEpochDay()

        if (game.isInProgress()) {
            sawInProgressGame = true
        } else if (
            game.isCompleted() &&
            data.lastCompletedEpochDay != today &&
            (sawInProgressGame || (backStack.lastOrNull() is AppScreen.Game && data.lastImportedEpochDay == today))
        ) {
            sawInProgressGame = false
            stateRepository.updateCalibration { current ->
                if (current.lastCompletedEpochDay != today) {
                    current.copy(lastCompletedEpochDay = today)
                } else {
                    current
                }
            }
        }

        val dailyStatus = computeDailyPlayStatus(data, game, today)
        reminderScheduler.syncReminders(data.reminderSettings, dailyStatus)

        if (!didCheckAutoResume && backStack.lastOrNull() == AppScreen.Home && incomingImageRef.isNullOrBlank() && !isExtracting) {
            didCheckAutoResume = true
            // Only auto-resume an unfinished puzzle; completed boards return to Home.
            if (data.resumeGameOnLaunch && game.isInProgress() && !data.shouldShowTutorial()) {
                gameSessionCounter++
                backStack.add(
                    AppScreen.Game(
                        extractedWords = emptyList(),
                        extractedImagePaths = emptyList(),
                        sessionKey = gameSessionCounter
                    )
                )
                return@LaunchedEffect
            }
        }
        if (!didCheckAutoTutorial && backStack.lastOrNull() == AppScreen.Home && incomingImageRef.isNullOrBlank() && !isExtracting) {
            didCheckAutoTutorial = true
            if (data.shouldShowTutorial()) {
                showHomeTutorial = true
            }
        }
    }

    fun pop() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun popToHome() {
        backStack.clear()
        backStack.add(AppScreen.Home)
    }

    fun openCalibrationForCurrentImage() {
        if (currentImageRef.isNullOrBlank()) return
        if (backStack.lastOrNull() != AppScreen.Calibrate) {
            backStack.add(AppScreen.Calibrate)
        }
    }

    val canGoBack = backStack.size > 1

    LaunchedEffect(canGoBack, showHomeTutorial) {
        onBackHandlerChanged?.invoke(canGoBack || showHomeTutorial) {
            when {
                showHomeTutorial -> markTutorialSeen()
                backStack.lastOrNull() is AppScreen.Game -> {
                    setResumeGameOnLaunch(false)
                    popToHome()
                }
                else -> pop()
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        if (isExtracting) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(extractingMessage, modifier = Modifier.padding(top = 16.dp))
                }
            }
        } else when (val screen = currentScreen) {
            AppScreen.Home -> {
                val hasPreviousGame = savedGameState?.words?.isNotEmpty() == true
                val activeCalibration = calibrationData ?: CalibrationData()
                val activeGame = savedGameState ?: GameState()
                val dailyStatus = computeDailyPlayStatus(
                    calibration = activeCalibration,
                    gameState = activeGame,
                    todayEpochDay = reminderScheduler.currentEpochDay()
                )
                HomeScreen(
                    hasPreviousGame = hasPreviousGame,
                    appVersion = appVersion,
                    buildDate = buildDate,
                    onOpenImage = onPickImage,
                    onOpenConnectionsGame = { externalActions.openConnectionsGame() },
                    onResumeGame = {
                        gameSessionCounter++
                        backStack.add(
                            AppScreen.Game(
                                extractedWords = emptyList(),
                                extractedImagePaths = emptyList(),
                                sessionKey = gameSessionCounter
                            )
                        )
                    },
                    showTutorial = showHomeTutorial,
                    onStartTutorial = { showHomeTutorial = true },
                    onStartDemoPuzzle = {
                        showHomeTutorial = false
                        backStack.add(AppScreen.TutorialImport)
                    },
                    onDismissTutorial = { markTutorialSeen() },
                    reminderSettings = activeCalibration.reminderSettings,
                    dailyPlayStatus = dailyStatus,
                    notificationPermissionDenied = notificationPermissionDenied,
                    onOpenSettings = { showSettingsDialog = true }
                )
            }

            AppScreen.TutorialImport -> {
                TutorialImportStepsScreen(
                    onContinueToBoardDemo = {
                        backStack.add(AppScreen.TutorialDemo)
                    },
                    onBackToHome = {
                        popToHome()
                        showHomeTutorial = true
                    },
                    onSkip = {
                        markTutorialSeen()
                        popToHome()
                    }
                )
            }

            AppScreen.TutorialDemo -> {
                TutorialDemoScreen(
                    appVersion = appVersion,
                    buildDate = buildDate,
                    onFinish = {
                        markTutorialSeen()
                        popToHome()
                    },
                    onBackToImportSteps = { pop() },
                    onSkip = {
                        markTutorialSeen()
                        popToHome()
                    }
                )
            }

            AppScreen.Calibrate -> {
                val imageRef = currentImageRef
                if (imageRef == null) {
                    LaunchedEffect(Unit) { popToHome() }
                } else {
                    CalibrationScreen(
                        imageRef = imageRef,
                        initialData = calibrationData,
                        onLoadDimensions = { ocrEngine.getImageDimensions(it) },
                        onAutoDetectRegion = { ocrEngine.detectGridRegion(it) },
                        onSave = { cropRegion, imageWidth, imageHeight ->
                            scope.launch {
                                val updatedData = stateRepository.updateCalibration { current ->
                                    current.withCropRegionForSize(imageWidth, imageHeight, cropRegion)
                                }
                                runExtractionAndRoute(
                                    imageRef = imageRef,
                                    calibration = updatedData,
                                    allowAutoSkipReview = false
                                )
                            }
                        },
                        onCancel = {
                            if (backStack.size > 2) {
                                pop()
                            } else {
                                currentImageRef = null
                                croppedImageRef = null
                                cellImagePathsJson = ""
                                selectedGameImagePathsJson = ""
                                reviewWordsJson = ""
                                popToHome()
                            }
                        }
                    )
                }
            }

            is AppScreen.ReviewOcr -> {
                OcrReviewScreen(
                    words = screen.words,
                    imageRef = croppedImageRef ?: currentImageRef,
                    cellImagePaths = cellImagePaths,
                    isExtracting = isExtracting,
                    onValidateWords = { words, skip -> wordChecker.validateWords(words, skip) },
                    onBack = { pop() },
                    onRecrop = if (!currentImageRef.isNullOrBlank()) {
                        { openCalibrationForCurrentImage() }
                    } else {
                        null
                    },
                    onEditWords = { currentWords, activeImages ->
                        selectedGameImagePathsJson = encodeNullableStringList(activeImages)
                        backStack.add(AppScreen.EditWords(currentWords))
                    },
                    onContinueToGame = { finalWords, activeImages ->
                        selectedGameImagePathsJson = encodeNullableStringList(activeImages)
                        gameSessionCounter++
                        backStack.add(
                            AppScreen.Game(
                                extractedWords = finalWords,
                                extractedImagePaths = activeImages,
                                sessionKey = gameSessionCounter
                            )
                        )
                    }
                )
            }

            is AppScreen.EditWords -> {
                val displayRef = croppedImageRef ?: currentImageRef
                if (displayRef == null) {
                    LaunchedEffect(Unit) { popToHome() }
                } else {
                    ManualEditScreen(
                        imageRef = displayRef,
                        initialWords = screen.words,
                        onSave = { editedWords ->
                            pop()
                            gameSessionCounter++
                            backStack.add(
                                AppScreen.Game(
                                    extractedWords = editedWords,
                                    extractedImagePaths = selectedGameImagePaths,
                                    sessionKey = gameSessionCounter
                                )
                            )
                        },
                        onCancel = { pop() }
                    )
                }
            }

            is AppScreen.Game -> {
                val gameViewModel = remember(screen.sessionKey, stateRepository) {
                    GameViewModel(stateRepository)
                }
                GameScreen(
                    extractedWords = screen.extractedWords,
                    viewModel = gameViewModel,
                    extractedImagePaths = screen.extractedImagePaths,
                    onSearchWord = { externalActions.openWebSearch(it) },
                    onRecrop = if (!currentImageRef.isNullOrBlank()) {
                        { openCalibrationForCurrentImage() }
                    } else {
                        null
                    },
                    onOpenSettings = { showSettingsDialog = true },
                    onBack = {
                        // Leaving the board via Back returns to Home and stops auto-resuming
                        // straight into this board until the user opens/imports a game again.
                        setResumeGameOnLaunch(false)
                        popToHome()
                    }
                )
            }
        }

        if (showSettingsDialog) {
            val activeCalibration = calibrationData ?: CalibrationData()
            val activeGame = savedGameState ?: GameState()
            val dailyStatus = computeDailyPlayStatus(
                calibration = activeCalibration,
                gameState = activeGame,
                todayEpochDay = reminderScheduler.currentEpochDay()
            )
            val currentSettings = activeCalibration.reminderSettings

            fun updateSettings(transform: (com.example.connectionsbuddy.data.ReminderSettings) -> com.example.connectionsbuddy.data.ReminderSettings) {
                scope.launch {
                    stateRepository.updateCalibration { current ->
                        current.copy(reminderSettings = transform(current.reminderSettings))
                    }
                }
            }

            ReminderSettingsDialog(
                settings = currentSettings,
                dailyStatus = dailyStatus,
                appVersion = appVersion,
                buildDate = buildDate,
                permissionDenied = notificationPermissionDenied,
                onTogglePlayReminder = { enabled ->
                    if (enabled) {
                        reminderScheduler.requestNotificationPermissionIfNeeded { granted ->
                            notificationPermissionDenied = !granted
                            if (granted) {
                                updateSettings { it.copy(playReminderEnabled = true) }
                            }
                        }
                    } else {
                        updateSettings { it.copy(playReminderEnabled = false) }
                    }
                },
                onChangePlayTime = { hour, minute ->
                    updateSettings { it.copy(playReminderHour = hour, playReminderMinute = minute) }
                },
                onToggleUnfinishedReminder = { enabled ->
                    if (enabled) {
                        reminderScheduler.requestNotificationPermissionIfNeeded { granted ->
                            notificationPermissionDenied = !granted
                            if (granted) {
                                updateSettings { it.copy(unfinishedReminderEnabled = true) }
                            }
                        }
                    } else {
                        updateSettings { it.copy(unfinishedReminderEnabled = false) }
                    }
                },
                onChangeUnfinishedTime = { hour, minute ->
                    updateSettings {
                        it.copy(unfinishedReminderHour = hour, unfinishedReminderMinute = minute)
                    }
                },
                onDismiss = { showSettingsDialog = false }
            )
        }
    }
}
