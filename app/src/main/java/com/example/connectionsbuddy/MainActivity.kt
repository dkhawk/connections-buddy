package com.example.connectionsbuddy

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.connectionsbuddy.platform.AndroidExternalActions
import com.example.connectionsbuddy.platform.AndroidOcrEngine
import com.example.connectionsbuddy.platform.AndroidStateRepository
import com.example.connectionsbuddy.platform.AndroidWordChecker
import com.example.connectionsbuddy.ui.calibration.CalibrationScreen
import com.example.connectionsbuddy.ui.game.GameScreen
import com.example.connectionsbuddy.ui.game.GameViewModel
import com.example.connectionsbuddy.ui.home.HomeScreen
import com.example.connectionsbuddy.ui.ocr.ManualEditScreen
import com.example.connectionsbuddy.ui.ocr.OcrReviewScreen
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val incomingImageRef: String? =
            if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.toString()
            } else {
                null
            }

        setContent {
            ConnectionsBuddyTheme {
                val context = LocalContext.current
                val stateRepository = remember(context) { AndroidStateRepository(context) }
                val ocrEngine = remember(context) { AndroidOcrEngine(context) }
                val wordChecker = remember(context) { AndroidWordChecker(context) }
                val externalActions = remember(context) { AndroidExternalActions(context) }

                val initialData by stateRepository.calibrationData.collectAsState(initial = null)
                val initialGameState by stateRepository.gameState.collectAsState(initial = null)

                var currentImageRef by remember { mutableStateOf(incomingImageRef) }
                var croppedImageRef by remember { mutableStateOf<String?>(null) }
                var cellImagePaths by remember { mutableStateOf<List<String>>(emptyList()) }
                var selectedGameImagePaths by remember { mutableStateOf<List<String?>>(emptyList()) }
                var extractedWords by remember { mutableStateOf<List<String>?>(null) }
                var isExtracting by remember { mutableStateOf(false) }

                val scope = rememberCoroutineScope()
                val navController = rememberNavController()
                val snackbarHostState = remember { SnackbarHostState() }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { _ ->
                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") {
                            val photoPickerLauncher = rememberLauncherForActivityResult(
                                contract = ActivityResultContracts.PickVisualMedia(),
                                onResult = { uri ->
                                    if (uri != null) {
                                        currentImageRef = uri.toString()
                                        croppedImageRef = null
                                        cellImagePaths = emptyList()
                                        selectedGameImagePaths = emptyList()
                                        extractedWords = null
                                        navController.navigate("calibrate")
                                    }
                                }
                            )
                            val lastGameExists = initialGameState?.words?.isNotEmpty() == true

                            when {
                                currentImageRef == null -> {
                                    HomeScreen(
                                        hasPreviousGame = lastGameExists,
                                        appVersion = BuildConfig.VERSION_NAME,
                                        buildDate = BuildConfig.BUILD_DATE,
                                        onOpenImage = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onResumeGame = {
                                            navController.navigate("game/")
                                        }
                                    )
                                }
                                isExtracting -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator()
                                            Text("Extracting words...", modifier = Modifier.padding(top = 16.dp))
                                        }
                                    }
                                }
                                extractedWords != null -> {
                                    LaunchedEffect(Unit) {
                                        navController.navigate("review_ocr/${Uri.encode(extractedWords!!.joinToString("___"))}")
                                    }
                                }
                                else -> {
                                    LaunchedEffect(currentImageRef) {
                                        navController.navigate("calibrate")
                                    }
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Loading...")
                                    }
                                }
                            }
                        }

                        composable("calibrate") {
                            currentImageRef?.let { imageRef ->
                                CalibrationScreen(
                                    imageRef = imageRef,
                                    initialData = initialData,
                                    onLoadDimensions = { ocrEngine.getImageDimensions(it) },
                                    onSave = { cropRegion, imageWidth, imageHeight ->
                                        scope.launch {
                                            val newData = stateRepository.updateCalibration { current ->
                                                current.withCropRegionForSize(imageWidth, imageHeight, cropRegion)
                                            }

                                            isExtracting = true
                                            val croppedRef = ocrEngine.cropAndSaveImage(imageRef, newData) ?: imageRef
                                            croppedImageRef = croppedRef
                                            val slicedCells = ocrEngine.sliceGridCells(croppedRef)
                                            cellImagePaths = slicedCells
                                            selectedGameImagePaths = emptyList()
                                            val savedGameImagePaths = initialGameState?.words?.mapNotNull { it.imagePath }.orEmpty()
                                            ocrEngine.cleanupUnusedCellDirectories(slicedCells + savedGameImagePaths)

                                            val words = ocrEngine.extractWords(croppedRef)
                                            isExtracting = false
                                            extractedWords = words
                                            navController.navigate("review_ocr/${Uri.encode(words.joinToString("___"))}")
                                        }
                                    },
                                    onCancel = {
                                        currentImageRef = null
                                        croppedImageRef = null
                                        cellImagePaths = emptyList()
                                        selectedGameImagePaths = emptyList()
                                        extractedWords = null
                                        navController.popBackStack("home", inclusive = false)
                                    }
                                )
                            } ?: run {
                                LaunchedEffect(Unit) { navController.navigate("home") }
                            }
                        }

                        composable(
                            "review_ocr/{words}",
                            arguments = listOf(navArgument("words") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val wordsArg = backStackEntry.arguments?.getString("words")
                            val wordsList = if (wordsArg != null) Uri.decode(wordsArg).split("___") else emptyList()
                            OcrReviewScreen(
                                words = wordsList,
                                imageRef = croppedImageRef ?: currentImageRef,
                                cellImagePaths = cellImagePaths,
                                isExtracting = isExtracting,
                                onValidateWords = { words, skip -> wordChecker.validateWords(words, skip) },
                                onBack = { navController.popBackStack() },
                                onEditWords = { currentWords, activeImages ->
                                    selectedGameImagePaths = activeImages
                                    navController.navigate("edit_words/${Uri.encode(currentWords.joinToString("___"))}")
                                },
                                onContinueToGame = { finalWords, activeImages ->
                                    selectedGameImagePaths = activeImages
                                    navController.navigate("game/${Uri.encode(finalWords.joinToString("___"))}")
                                }
                            )
                        }

                        composable(
                            "edit_words/{words}",
                            arguments = listOf(navArgument("words") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val wordsArg = backStackEntry.arguments?.getString("words")
                            val wordsList = if (wordsArg != null) Uri.decode(wordsArg).split("___") else emptyList()
                            val displayRef = croppedImageRef ?: currentImageRef
                            displayRef?.let { imageRef ->
                                ManualEditScreen(
                                    imageRef = imageRef,
                                    initialWords = wordsList,
                                    onSave = { editedWords ->
                                        navController.popBackStack()
                                        navController.navigate("game/${Uri.encode(editedWords.joinToString("___"))}")
                                    },
                                    onCancel = {
                                        navController.popBackStack()
                                    }
                                )
                            } ?: run {
                                LaunchedEffect(Unit) { navController.navigate("home") }
                            }
                        }

                        composable(
                            "game/{words}",
                            arguments = listOf(navArgument("words") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val wordsArg = backStackEntry.arguments?.getString("words")
                            val wordsList = if (wordsArg != null && wordsArg.isNotEmpty()) Uri.decode(wordsArg).split("___") else emptyList()
                            val gameViewModel: GameViewModel = viewModel(
                                factory = GameViewModel.factory(stateRepository)
                            )
                            GameScreen(
                                extractedWords = wordsList,
                                viewModel = gameViewModel,
                                extractedImagePaths = selectedGameImagePaths,
                                onSearchWord = { externalActions.openWebSearch(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("game/") {
                            val gameViewModel: GameViewModel = viewModel(
                                factory = GameViewModel.factory(stateRepository)
                            )
                            GameScreen(
                                extractedWords = emptyList(),
                                viewModel = gameViewModel,
                                onSearchWord = { externalActions.openWebSearch(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
