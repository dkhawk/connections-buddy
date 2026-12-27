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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.platform.ExternalActions
import com.example.connectionsbuddy.platform.OcrEngine
import com.example.connectionsbuddy.platform.StateRepository
import com.example.connectionsbuddy.platform.WordChecker
import com.example.connectionsbuddy.ui.calibration.CalibrationScreen
import com.example.connectionsbuddy.ui.game.GameScreen
import com.example.connectionsbuddy.ui.game.GameViewModel
import com.example.connectionsbuddy.ui.home.HomeScreen
import com.example.connectionsbuddy.ui.ocr.ManualEditScreen
import com.example.connectionsbuddy.ui.ocr.OcrReviewScreen
import com.example.connectionsbuddy.ui.tutorial.TutorialDemoScreen
import com.example.connectionsbuddy.ui.tutorial.TutorialImportStepsScreen
import kotlinx.coroutines.launch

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
    onBackHandlerChanged: ((Boolean, () -> Unit) -> Unit)? = null
) {
    val calibrationData by stateRepository.calibrationData.collectAsState(initial = null)
    val savedGameState by stateRepository.gameState.collectAsState(initial = null)

    val backStack = remember { mutableStateListOf<AppScreen>(AppScreen.Home) }
    var currentImageRef by remember { mutableStateOf<String?>(null) }
    var croppedImageRef by remember { mutableStateOf<String?>(null) }
    var cellImagePaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedGameImagePaths by remember { mutableStateOf<List<String?>>(emptyList()) }
    var isExtracting by remember { mutableStateOf(false) }
    var gameSessionCounter by remember { mutableStateOf(0) }
    var showHomeTutorial by remember { mutableStateOf(false) }
    var didCheckAutoTutorial by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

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

    LaunchedEffect(incomingImageRef) {
        if (!incomingImageRef.isNullOrBlank()) {
            showHomeTutorial = false
            didCheckAutoTutorial = true
            currentImageRef = incomingImageRef
            croppedImageRef = null
            cellImagePaths = emptyList()
            selectedGameImagePaths = emptyList()
            backStack.clear()
            backStack.add(AppScreen.Home)
            backStack.add(AppScreen.Calibrate)
            onClearIncomingImage()
        }
    }

    LaunchedEffect(calibrationData) {
        val data = calibrationData ?: return@LaunchedEffect
        if (!didCheckAutoTutorial && backStack.lastOrNull() == AppScreen.Home && incomingImageRef.isNullOrBlank()) {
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

    val currentScreen = backStack.lastOrNull() ?: AppScreen.Home
    val canGoBack = backStack.size > 1

    LaunchedEffect(canGoBack, showHomeTutorial) {
        onBackHandlerChanged?.invoke(canGoBack || showHomeTutorial) {
            if (showHomeTutorial) markTutorialSeen() else pop()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        when (val screen = currentScreen) {
            AppScreen.Home -> {
                val hasPreviousGame = savedGameState?.words?.isNotEmpty() == true
                HomeScreen(
                    hasPreviousGame = hasPreviousGame,
                    appVersion = appVersion,
                    buildDate = buildDate,
                    onOpenImage = onPickImage,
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
                    onDismissTutorial = { markTutorialSeen() }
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
                } else if (isExtracting) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Text("Extracting words...", modifier = Modifier.padding(top = 16.dp))
                        }
                    }
                } else {
                    CalibrationScreen(
                        imageRef = imageRef,
                        initialData = calibrationData,
                        onLoadDimensions = { ocrEngine.getImageDimensions(it) },
                        onSave = { cropRegion, imageWidth, imageHeight ->
                            scope.launch {
                                val updatedData = stateRepository.updateCalibration { current ->
                                    current.withCropRegionForSize(imageWidth, imageHeight, cropRegion)
                                }

                                isExtracting = true
                                val croppedRef = ocrEngine.cropAndSaveImage(imageRef, updatedData) ?: imageRef
                                croppedImageRef = croppedRef
                                val slicedCells = ocrEngine.sliceGridCells(croppedRef)
                                cellImagePaths = slicedCells
                                selectedGameImagePaths = emptyList()
                                val savedGameImagePaths = savedGameState?.words?.mapNotNull { it.imagePath }.orEmpty()
                                ocrEngine.cleanupUnusedCellDirectories(slicedCells + savedGameImagePaths)

                                val words = ocrEngine.extractWords(croppedRef)
                                isExtracting = false
                                backStack.add(AppScreen.ReviewOcr(words))
                            }
                        },
                        onCancel = {
                            currentImageRef = null
                            croppedImageRef = null
                            cellImagePaths = emptyList()
                            selectedGameImagePaths = emptyList()
                            popToHome()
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
                    onEditWords = { currentWords, activeImages ->
                        selectedGameImagePaths = activeImages
                        backStack.add(AppScreen.EditWords(currentWords))
                    },
                    onContinueToGame = { finalWords, activeImages ->
                        selectedGameImagePaths = activeImages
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
                    onBack = { pop() }
                )
            }
        }
    }
}
