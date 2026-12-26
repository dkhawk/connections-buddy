package com.example.connectionsbuddy

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.calibrationDataStore
import com.example.connectionsbuddy.data.gameStateStore
import com.example.connectionsbuddy.ocr.OcrExtractor
import com.example.connectionsbuddy.ui.calibration.CalibrationScreen
import com.example.connectionsbuddy.ui.game.GameScreen
import com.example.connectionsbuddy.ui.ocr.ManualEditScreen
import com.example.connectionsbuddy.ui.ocr.OcrReviewScreen
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // Handle incoming intent
        val imageUri: Uri? = if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            null
        }

        setContent {
            ConnectionsBuddyTheme {
                val calibrationDataStore = this.calibrationDataStore
                val initialData by calibrationDataStore.data.collectAsState(initial = null)
                
                val gameStateStore = this.gameStateStore
                val initialGameState by gameStateStore.data.collectAsState(initial = null)
                
                var currentImageUri by remember { mutableStateOf(imageUri) }
                var croppedImageUri by remember { mutableStateOf<Uri?>(null) }
                var showCalibration by remember { mutableStateOf(currentImageUri != null) }
                var extractedWords by remember { mutableStateOf<List<String>?>(null) }
                var isExtracting by remember { mutableStateOf(false) }
                var showSettings by remember { mutableStateOf(false) }
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val navController = rememberNavController()
                val snackbarHostState = remember { SnackbarHostState() }

                if (showSettings) {
                    val currentSettings = initialData ?: CalibrationData()
                    var selectedMode by remember { mutableStateOf(currentSettings.ocrMode) }
                    var apiKey by remember { mutableStateOf(currentSettings.geminiApiKey) }
                    var apiKeyVisible by remember { mutableStateOf(false) }

                    AlertDialog(
                        onDismissRequest = { showSettings = false },
                        title = { Text("Settings") },
                        text = {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = selectedMode == "LOCAL",
                                        onClick = { selectedMode = "LOCAL" }
                                    )
                                    Text("Local ML Kit")
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = selectedMode == "GEMINI",
                                        onClick = { selectedMode = "GEMINI" }
                                    )
                                    Text("Gemini API (Flash)")
                                }
                                if (selectedMode == "GEMINI") {
                                    Spacer(modifier = Modifier.height(16.dp))
                                    OutlinedTextField(
                                        value = apiKey,
                                        onValueChange = { apiKey = it },
                                        label = { Text("Gemini API Key") },
                                        modifier = Modifier.fillMaxWidth(),
                                        visualTransformation = if (apiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            val image = if (apiKeyVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                                            val description = if (apiKeyVisible) "Hide API Key" else "Show API Key"
                                            IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                                                Icon(imageVector = image, contentDescription = description)
                                            }
                                        }
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                scope.launch {
                                    calibrationDataStore.updateData {
                                        it.copy(ocrMode = selectedMode, geminiApiKey = apiKey)
                                    }
                                    showSettings = false
                                }
                            }) {
                                Text("Save")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showSettings = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") {
                            Scaffold(
                                topBar = {
                                    TopAppBar(
                                        title = { Text("Connections Buddy") },
                                        actions = {
                                            IconButton(onClick = { showSettings = true }) {
                                                Icon(Icons.Default.Settings, contentDescription = "Settings")
                                            }
                                        }
                                    )
                                }
                            ) { homePadding ->
                                Box(modifier = Modifier.fillMaxSize().padding(homePadding)) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(16.dp)
                                            .verticalScroll(rememberScrollState()),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        if (currentImageUri == null) {
                                            Text("Please share a Connections screenshot to this app.")
                                            Spacer(modifier = Modifier.height(16.dp))
                                            val photoPickerLauncher = rememberLauncherForActivityResult(
                                                contract = ActivityResultContracts.PickVisualMedia(),
                                                onResult = { uri ->
                                                    if (uri != null) {
                                                        currentImageUri = uri
                                                        croppedImageUri = null
                                                        extractedWords = null
                                                        navController.navigate("calibrate")
                                                    }
                                                }
                                            )
                                            Button(onClick = {
                                                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            }) {
                                                Text("Load Image")
                                            }
                                            
                                            val lastGameExists = initialGameState?.words?.isNotEmpty() == true
                                            if (lastGameExists) {
                                                Spacer(modifier = Modifier.height(16.dp))
                                                OutlinedButton(
                                                    onClick = {
                                                        navController.navigate("game/")
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth(0.8f)
                                                        .height(56.dp)
                                                ) {
                                                    Text("Resume Previous Game")
                                                }
                                            }
                                        } else if (isExtracting) {
                                            CircularProgressIndicator()
                                            Text("Extracting words...", modifier = Modifier.padding(top = 16.dp))
                                        } else if (extractedWords != null) {
                                            LaunchedEffect(Unit) {
                                                navController.navigate("review_ocr/${Uri.encode(extractedWords!!.joinToString("___"))}")
                                            }
                                        } else {
                                            LaunchedEffect(currentImageUri) {
                                                navController.navigate("calibrate")
                                            }
                                            Text("Loading...")
                                        }
                                    }
                                }
                            }
                        }

                        composable("calibrate") {
                            currentImageUri?.let { uri ->
                                CalibrationScreen(
                                    imageUri = uri,
                                    initialData = initialData,
                                    onSave = { cropRegion, imageWidth, imageHeight ->
                                        scope.launch {
                                            val newData = calibrationDataStore.updateData { current ->
                                                current.withCropRegionForSize(imageWidth, imageHeight, cropRegion)
                                            }
                                            if (newData.ocrMode == "GEMINI" && newData.geminiApiKey.isBlank()) {
                                                scope.launch { snackbarHostState.showSnackbar("Please enter a Gemini API Key to continue") }
                                                showSettings = true
                                                return@launch
                                            }
                                            
                                            isExtracting = true
                                            val extractor = OcrExtractor(context)
                                            val croppedUri = extractor.cropAndSaveImage(uri, newData) ?: uri
                                            croppedImageUri = croppedUri // Save cropped version separately
                                            
                                            val result = if (newData.ocrMode == "GEMINI") {
                                                extractor.extractWordsGemini(croppedUri, newData.geminiApiKey)
                                            } else {
                                                Result.success(extractor.extractWords(croppedUri))
                                            }
                                            isExtracting = false
                                            result.onSuccess { words ->
                                                extractedWords = words
                                                navController.navigate("review_ocr/${Uri.encode(words.joinToString("___"))}")
                                            }.onFailure { error ->
                                                scope.launch { snackbarHostState.showSnackbar(error.message ?: "Extraction failed") }
                                                // If failed from calibrate screen, we don't have previous words to keep, so just go home or stay
                                            }
                                        }
                                    },
                                    onCancel = {
                                        // Clear image and go back to home
                                        currentImageUri = null
                                        croppedImageUri = null
                                        extractedWords = null
                                        navController.popBackStack("home", inclusive = false)
                                    }
                                )
                            } ?: run {
                                // If URI is null, go back home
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
                                imageUri = croppedImageUri ?: currentImageUri,
                                initialCalibrationData = initialData ?: CalibrationData(),
                                isExtracting = isExtracting,
                                onBack = { navController.popBackStack() },
                                onRetryWithGemini = { updatedImageUri, updatedCalibrationData ->
                                    scope.launch {
                                        if (updatedCalibrationData.geminiApiKey.isBlank()) {
                                            scope.launch { snackbarHostState.showSnackbar("Please enter a Gemini API Key to continue") }
                                            showSettings = true
                                            return@launch
                                        }
                                        
                                        isExtracting = true
                                        val extractor = OcrExtractor(context)
                                        val result = extractor.extractWordsGemini(updatedImageUri, updatedCalibrationData.geminiApiKey)
                                        isExtracting = false
                                        result.onSuccess { words ->
                                            extractedWords = words
                                            navController.popBackStack()
                                            navController.navigate("review_ocr/${Uri.encode(words.joinToString("___"))}")
                                        }.onFailure { error ->
                                            scope.launch { snackbarHostState.showSnackbar(error.message ?: "Gemini extraction failed") }
                                        }
                                    }
                                },
                                onEditWords = { currentWords ->
                                    navController.navigate("edit_words/${Uri.encode(currentWords.joinToString("___"))}")
                                },
                                onContinueToGame = { finalWords ->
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
                            val displayUri = croppedImageUri ?: currentImageUri
                            displayUri?.let { uri ->
                                ManualEditScreen(
                                    imageUri = uri,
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
                            GameScreen(
                                extractedWords = wordsList,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        
                        composable("game/") {
                            // Route for resuming game with empty extraction input
                            GameScreen(
                                extractedWords = emptyList(),
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
