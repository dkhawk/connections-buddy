package com.example.connectionsbuddy.ui.ocr

import android.net.Uri
import androidx.compose.foundation.layout.* 
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme
import androidx.compose.ui.tooling.preview.Preview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrReviewScreen(
    words: List<String>,
    imageUri: Uri?,
    initialCalibrationData: CalibrationData,
    isExtracting: Boolean = false,
    onRetryWithGemini: (Uri, CalibrationData) -> Unit,
    onEditWords: (List<String>) -> Unit,
    onContinueToGame: (List<String>) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Review OCR Results") }
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (words.isNotEmpty()) {
                    if (imageUri != null) {
                        AsyncImage(
                            model = imageUri,
                            contentDescription = "Cropped puzzle image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .padding(bottom = 16.dp),
                            contentScale = ContentScale.Fit
                        )
                    }

                    Text(
                        text = "Extracted Words:",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(words) { word ->
                            Card(modifier = Modifier.aspectRatio(1f)) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = word, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Button(onClick = { /* TODO: Implement retry with local */ }) {
                            Text("Retry with Local")
                        }
                        Button(onClick = {
                            if (imageUri != null) {
                                onRetryWithGemini(imageUri, initialCalibrationData)
                            }
                        }) {
                            Text("Retry with Gemini")
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Button(onClick = { onEditWords(words) }) {
                            Text("Edit Words")
                        }
                        Button(onClick = { onContinueToGame(words) }, enabled = !isExtracting) {
                            Text("Continue to Game")
                        }
                    }
                } else {
                    Text("No words extracted.")
                }

                if (isExtracting) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Extracting words...",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun OcrReviewScreenPreview() {
    ConnectionsBuddyTheme {
        OcrReviewScreen(
            words = List(16) { "WORD ${it + 1}" },
            imageUri = null,
            initialCalibrationData = CalibrationData(),
            onRetryWithGemini = { _, _ -> },
            onEditWords = { _ -> },
            onContinueToGame = { _ -> }
        )
    }
}
