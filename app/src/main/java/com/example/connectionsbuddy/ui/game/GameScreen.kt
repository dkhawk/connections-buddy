package com.example.connectionsbuddy.ui.game

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme

enum class WordColor(val color: Color) {
    NONE(Color(0xFFFFFFFF)),
    PURPLE(Color(0xFFD7B4F3)),
    BLUE(Color(0xFF92D2F2)),
    GREEN(Color(0xFFA0E6BA)),
    YELLOW(Color(0xFFFFD384));

    val sortOrder: Int
        get() = when (this) {
            PURPLE -> 1
            BLUE -> 2
            GREEN -> 3
            YELLOW -> 4
            NONE -> 5
        }
}

data class GameWord(val id: Int, val text: String, var color: WordColor = WordColor.NONE)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    extractedWords: List<String>,
    onBack: () -> Unit = {},
    viewModel: GameViewModel = viewModel()
) {
    val context = LocalContext.current
    
    // Initialize exactly once
    LaunchedEffect(extractedWords) {
        viewModel.initialize(extractedWords)
    }

    val sortedWordsByColor = viewModel.getSortedWords()
    
    var editingWordId by remember { mutableStateOf<Int?>(null) }
    var editWordText by remember { mutableStateOf("") }
    var showClearConfirmation by remember { mutableStateOf(false) }

    if (editingWordId != null) {
        AlertDialog(
            onDismissRequest = { editingWordId = null },
            title = { Text("Edit Word") },
            text = {
                OutlinedTextField(
                    value = editWordText,
                    onValueChange = { editWordText = it },
                    label = { Text("Word Text") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editingWordId?.let { id ->
                            viewModel.updateWordText(id, editWordText)
                        }
                        editingWordId = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingWordId = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("Clear Colors") },
            text = { Text("Are you sure you want to clear all color assignments? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearBoard()
                        showClearConfirmation = false
                    }
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFFF7F9FA),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Connections Buddy",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1A365D)
                        )
                    )
                },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                modifier = Modifier.size(20.dp),
                                tint = Color(0xFF6A9BF1)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Back", color = Color(0xFF6A9BF1), fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                actions = {
                    TextButton(onClick = { showClearConfirmation = true }) {
                        Text("Clear Board", color = Color(0xFF6A9BF1), fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color(0xFFF7F9FA)
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                "4X4 GAME BOARD",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                    color = Color(0xFF1A365D).copy(alpha = 0.6f)
                )
            )
            
            Text(
                "Select 4 words to group into a category",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color(0xFF1A365D).copy(alpha = 0.4f)
                ),
                modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                viewModel.rowColors.forEachIndexed { rowIndex, rowColor ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f) // Distribute vertical space
                            .onGloballyPositioned { coords ->
                                if (rowIndex == 0) {
                                    viewModel.measuredRowHeight = coords.size.height.toFloat()
                                }
                            }
                            .graphicsLayer {
                                if (viewModel.draggingRowIndex == rowIndex) {
                                    translationY = viewModel.dragOffsetY
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Drag Handle (Dots)
                        Column(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .pointerInput(Unit) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { offset ->
                                            viewModel.draggingRowIndex = rowIndex
                                            viewModel.dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            viewModel.dragOffsetY += dragAmount.y
                                        },
                                        onDragEnd = {
                                            val draggedIndex = viewModel.draggingRowIndex ?: return@detectDragGesturesAfterLongPress
                                            val rowHeight = if (viewModel.measuredRowHeight > 0) viewModel.measuredRowHeight else 250f
                                            val offsetRows = kotlin.math.round(viewModel.dragOffsetY / rowHeight).toInt()
                                            val targetIndex = (draggedIndex + offsetRows).coerceIn(0, 3)
                                            
                                            viewModel.swapRows(draggedIndex, targetIndex)
                                            
                                            viewModel.draggingRowIndex = null
                                            viewModel.dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            viewModel.draggingRowIndex = null
                                            viewModel.dragOffsetY = 0f
                                        }
                                    )
                                },
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            repeat(3) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(3.dp)
                                            .background(Color(0xFFD1DDE6), CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(3.dp)
                                            .background(Color(0xFFD1DDE6), CircleShape)
                                    )
                                }
                            }
                        }

                        // 4 Words for this row
                        val rowWords = sortedWordsByColor.chunked(4).getOrNull(rowIndex) ?: emptyList()
                        rowWords.forEach { word ->
                            WordCard(
                                word = word,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight() // Fill available height in the row
                                    .combinedClickable(
                                        onClick = {
                                            val newColor = if (word.color == viewModel.activeColor) {
                                                WordColor.NONE
                                            } else {
                                                viewModel.activeColor
                                            }
                                            viewModel.updateWordColor(word.id, newColor)
                                        },
                                        onDoubleClick = {
                                            editWordText = word.text
                                            editingWordId = word.id
                                        },
                                        onLongClick = {
                                            val intent = android.content.Intent(android.content.Intent.ACTION_WEB_SEARCH).apply {
                                                putExtra(android.app.SearchManager.QUERY, word.text)
                                            }
                                            context.startActivity(intent)
                                        }
                                    )
                            )
                        }
                    }
                }
            }

            // Bottom Area (Active Category)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp), // Slightly reduced padding
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "ACTIVE CATEGORY",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        letterSpacing = 1.sp,
                        color = Color(0xFF1A365D).copy(alpha = 0.4f)
                    )
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val colorsToDisplay = listOf(WordColor.PURPLE, WordColor.BLUE, WordColor.GREEN, WordColor.YELLOW)
                    
                    colorsToDisplay.forEachIndexed { index, color ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.activeColor = color }
                        ) {
                            if (viewModel.activeColor == color) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .border(2.5.dp, Color(0xFF6A9BF1), CircleShape)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(color.color, CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WordCard(
    word: GameWord,
    modifier: Modifier = Modifier
) {
    val isUnassigned = word.color == WordColor.NONE
    val bgColor = word.color.color
    val borderColor = if (isUnassigned) Color(0xFFE8F1F8) else Color.Transparent
    val textColor = Color(0xFF1A365D)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(
                if (isUnassigned) Modifier.border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
                else Modifier
            )
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        AutoResizingText(
            text = word.text.uppercase(),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 22.sp, // Significantly larger for accessibility
                fontWeight = FontWeight.Black, // Heavier weight for better visibility
                letterSpacing = 0.sp
            ),
            color = textColor
        )
    }
}

@Composable
fun AutoResizingText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    var resizedTextStyle by remember { mutableStateOf(style) }
    var shouldDraw by remember { mutableStateOf(false) }

    Text(
        text = text,
        color = color,
        modifier = modifier.drawWithContent {
            if (shouldDraw) {
                drawContent()
            }
        },
        softWrap = true,
        maxLines = 2,
        onTextLayout = { result ->
            if (result.didOverflowHeight) {
                resizedTextStyle = resizedTextStyle.copy(
                    fontSize = resizedTextStyle.fontSize * 0.95
                )
            } else {
                shouldDraw = true
            }
        },
        style = resizedTextStyle,
        textAlign = TextAlign.Center
    )
}

@Preview
@Composable
fun GameScreenPreview() {
    ConnectionsBuddyTheme {
        GameScreen(
            List(16) { "WORD ${it + 1}" }
        )
    }
}
