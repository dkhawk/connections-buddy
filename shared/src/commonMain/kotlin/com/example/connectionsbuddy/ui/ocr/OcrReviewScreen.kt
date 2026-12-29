package com.example.connectionsbuddy.ui.ocr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.connectionsbuddy.platform.WordValidationIssue
import com.example.connectionsbuddy.ui.components.AutoFittingWordText
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme

internal fun shouldUseImageByDefault(text: String, cellImagePath: String?): Boolean {
    if (cellImagePath.isNullOrBlank()) return false
    val trimmed = text.trim()
    return trimmed.isEmpty() ||
        trimmed.equals("[UNSURE]", ignoreCase = true) ||
        trimmed.none { it.isLetterOrDigit() }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OcrReviewScreen(
    words: List<String>,
    imageRef: String?,
    cellImagePaths: List<String> = emptyList(),
    isExtracting: Boolean = false,
    onValidateWords: suspend (List<String>, Set<Int>) -> Map<Int, WordValidationIssue> = { _, _ -> emptyMap() },
    onBack: () -> Unit = {},
    onRecrop: (() -> Unit)? = null,
    onEditWords: (List<String>, List<String?>) -> Unit,
    onContinueToGame: (List<String>, List<String?>) -> Unit
) {
    val currentWords = remember(words) { mutableStateListOf<String>().apply { addAll(words) } }
    val useImageFlags = remember(words, cellImagePaths) {
        mutableStateListOf<Boolean>().apply {
            for (i in words.indices) {
                add(shouldUseImageByDefault(words[i], cellImagePaths.getOrNull(i)))
            }
        }
    }
    var validationIssues by remember(words) { mutableStateOf<Map<Int, WordValidationIssue>>(emptyMap()) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editingText by remember { mutableStateOf("") }

    // Zoom/Pan State
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val wordsSnapshot = currentWords.toList()
    val imageIndicesSnapshot = useImageFlags.mapIndexedNotNull { index, useImage ->
        if (useImage && !cellImagePaths.getOrNull(index).isNullOrBlank()) index else null
    }.toSet()

    fun activeImagePaths(): List<String?> = List(currentWords.size) { index ->
        if (useImageFlags.getOrNull(index) == true) {
            cellImagePaths.getOrNull(index)?.takeIf { it.isNotBlank() }
        } else {
            null
        }
    }

    LaunchedEffect(wordsSnapshot, imageIndicesSnapshot) {
        validationIssues = onValidateWords(wordsSnapshot, imageIndicesSnapshot)
    }

    editingIndex?.let { index ->
        val issue = if (index in imageIndicesSnapshot) null else validationIssues[index]
        val cellPath = cellImagePaths.getOrNull(index)?.takeIf { it.isNotBlank() }
        val currentlyUsingImage = useImageFlags.getOrNull(index) == true && cellPath != null

        AlertDialog(
            onDismissRequest = { editingIndex = null },
            title = {
                Text(
                    when {
                        currentlyUsingImage -> "Image Tile"
                        issue != null -> "Fix Flagged Word"
                        else -> "Edit Word"
                    }
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (cellPath != null) {
                        Card(
                            modifier = Modifier.size(96.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9)),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            AsyncImage(
                                model = cellPath,
                                contentDescription = "Cropped tile image",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (index < useImageFlags.size) {
                                    useImageFlags[index] = !currentlyUsingImage
                                }
                                editingIndex = null
                            }
                        ) {
                            Text(if (currentlyUsingImage) "Switch to Text" else "Use Cropped Image")
                        }
                    }

                    if (!currentlyUsingImage) {
                        OutlinedTextField(
                            value = editingText,
                            onValueChange = { editingText = it },
                            label = { Text("Word") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (issue != null && issue.suggestions.isNotEmpty()) {
                            Text(
                                text = "Suggestions",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF718096),
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                issue.suggestions.forEach { suggestion ->
                                    SuggestionChip(
                                        onClick = {
                                            currentWords[index] = suggestion
                                            if (index < useImageFlags.size) {
                                                useImageFlags[index] = false
                                            }
                                            editingIndex = null
                                        },
                                        label = { Text(suggestion, fontWeight = FontWeight.Bold) }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (!currentlyUsingImage) {
                    TextButton(
                        onClick = {
                            currentWords[index] = editingText.trim()
                            if (index < useImageFlags.size) {
                                useImageFlags[index] = false
                            }
                            editingIndex = null
                        }
                    ) {
                        Text("Save")
                    }
                } else {
                    TextButton(onClick = { editingIndex = null }) {
                        Text("Done")
                    }
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            editingIndex = null
                            onEditWords(currentWords.toList(), activeImagePaths())
                        }
                    ) {
                        Text("Edit All")
                    }
                    if (!currentlyUsingImage) {
                        TextButton(onClick = { editingIndex = null }) {
                            Text("Cancel")
                        }
                    }
                }
            }
        )
    }

    Scaffold(
        containerColor = Color(0xFFF7F9FA),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Verify Words",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1A365D)
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF1A365D)
                        )
                    }
                },
                actions = {
                    if (onRecrop != null) {
                        IconButton(onClick = onRecrop) {
                            Icon(
                                imageVector = Icons.Outlined.Crop,
                                contentDescription = "Outline grid",
                                tint = Color(0xFF6A9BF1)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color(0xFFF7F9FA)
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Original Screenshot Section
                Text(
                    text = "ORIGINAL SCREENSHOT",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = Color(0xFF718096),
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Card(
                    modifier = Modifier
                        .size(160.dp)
                        .padding(bottom = 32.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE2E8F0)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (imageRef != null) {
                            AsyncImage(
                                model = imageRef,
                                contentDescription = "Puzzle Screenshot",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(Unit) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            scale = (scale * zoom).coerceIn(1f, 5f)
                                            offset += pan
                                        }
                                    }
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = offset.x
                                        translationY = offset.y
                                    }
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            // Placeholder icon/text if no image
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color(0xFFA0AEC0),
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }
                }

                // Word Grid
                val chunkedWords = currentWords.toList().chunked(4)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chunkedWords.forEachIndexed { rowIdx, rowWords ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowWords.forEachIndexed { colIdx, word ->
                                val wordIndex = rowIdx * 4 + colIdx
                                val isImageTile = wordIndex in imageIndicesSnapshot
                                val cellPath = if (isImageTile) {
                                    cellImagePaths.getOrNull(wordIndex)?.takeIf { it.isNotBlank() }
                                } else {
                                    null
                                }
                                val isFlagged = !isImageTile && validationIssues.containsKey(wordIndex)
                                val cardBg = if (isFlagged) Color(0xFFFEF2F2) else Color.White
                                val cardBorder = if (isFlagged) {
                                    BorderStroke(2.dp, Color(0xFFDC2626))
                                } else {
                                    BorderStroke(1.dp, Color(0xFFE2E8F0))
                                }
                                val textColor = if (isFlagged) Color(0xFF991B1B) else Color(0xFF1A365D)

                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(80.dp)
                                        .clickable {
                                            editingIndex = wordIndex
                                            editingText = word
                                        },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(containerColor = cardBg),
                                    border = cardBorder
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (cellPath != null) {
                                            AsyncImage(
                                                model = cellPath,
                                                contentDescription = "Cropped tile image",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(6.dp))
                                            )
                                        } else {
                                            if (isFlagged) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(16.dp)
                                                        .background(Color(0xFFDC2626), CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Warning,
                                                        contentDescription = "Possible OCR error",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                }
                                            }

                                            if (word.isBlank()) {
                                                Text(
                                                    text = "MISSING",
                                                    style = TextStyle(
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFDC2626),
                                                        textAlign = TextAlign.Center
                                                    )
                                                )
                                            } else {
                                                AutoFittingWordText(
                                                    text = word,
                                                    color = textColor,
                                                    style = TextStyle(
                                                        fontWeight = FontWeight.Black,
                                                        letterSpacing = 0.sp
                                                    ),
                                                    maxFontSize = 16.sp,
                                                    minFontSize = 9.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            // Add empty spacers if the row isn't full
                            if (rowWords.size < 4) {
                                repeat(4 - rowWords.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                val imageCount = imageIndicesSnapshot.size
                val issueCount = validationIssues.size
                val statusText = when {
                    issueCount == 1 -> "1 word may have an OCR error (highlighted). Tap it to fix or use its image."
                    issueCount > 1 -> "$issueCount words may have OCR errors (highlighted). Tap to fix or use their images."
                    imageCount > 0 -> "Non-word tiles use cropped images. Tap any tile to edit or switch between text and image."
                    else -> "Tap any word to correct inaccuracies or switch to its cropped image."
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (issueCount > 0) Color(0xFFB91C1C) else Color(0xFF718096),
                        fontWeight = if (issueCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(48.dp))

                // Bottom Action Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Edit All Words Button
                    OutlinedButton(
                        onClick = { onEditWords(currentWords.toList(), activeImagePaths()) },
                        modifier = Modifier
                            .weight(1f)
                            .height(72.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFF1A365D)
                        ),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Edit All", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Confirm & Start Button
                    Button(
                        onClick = { onContinueToGame(currentWords.toList(), activeImagePaths()) },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(72.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF6A9BF1),
                            contentColor = Color.White
                        ),
                        enabled = !isExtracting
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Confirm &\nStart",
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                            Spacer(Modifier.width(12.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                        }
                    }
                }
            }

            // Extraction Overlay
            if (isExtracting) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color.White)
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

@Preview(showBackground = true)
@Composable
fun OcrReviewScreenPreview() {
    ConnectionsBuddyTheme {
        OcrReviewScreen(
            words = List(16) { "WORD ${it + 1}" },
            imageRef = null,
            onEditWords = { _, _ -> },
            onContinueToGame = { _, _ -> }
        )
    }
}

