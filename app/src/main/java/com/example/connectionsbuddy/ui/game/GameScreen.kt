package com.example.connectionsbuddy.ui.game

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.connectionsbuddy.data.GameState
import com.example.connectionsbuddy.data.SavedWord
import com.example.connectionsbuddy.data.gameStateStore
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme
import kotlinx.coroutines.launch
import androidx.compose.material3.ExperimentalMaterial3Api

enum class WordColor(val color: Color) {
    NONE(Color(0xFFE5E0D8)),
    PURPLE(Color(0xFFB39DDB)),
    BLUE(Color(0xFF90CAF9)),
    GREEN(Color(0xFFA5D6A7)),
    YELLOW(Color(0xFFFFF59D));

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
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { Text("Connections Buddy") }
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

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                viewModel.rowColors.forEachIndexed { rowIndex, rowColor ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Drag Handle
                        Icon(
                            imageVector = Icons.Default.DragHandle,
                            contentDescription = "Move Row",
                            modifier = Modifier
                                .size(32.dp)
                                .padding(4.dp)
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
                            tint = if (viewModel.draggingRowIndex == rowIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )

                        // 4 Words for this row
                        val rowWords = sortedWordsByColor.chunked(4).getOrNull(rowIndex) ?: emptyList()
                        rowWords.forEach { word ->
                            WordCard(
                                word = word,
                                modifier = Modifier
                                    .weight(1f)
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
                
                // Unassigned words grid (if any)
                val unassignedWords = sortedWordsByColor.drop(16)
                if (unassignedWords.isNotEmpty()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(unassignedWords) { word ->
                             WordCard(word = word, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp),
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        viewModel.rowColors.forEach { color ->
                            ColorButton(
                                color = color,
                                label = color.name,
                                isActive = viewModel.activeColor == color,
                                modifier = Modifier.weight(1f)
                            ) {
                                viewModel.activeColor = color
                            }
                            if (color != viewModel.rowColors.last()) {
                                Spacer(Modifier.size(8.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    androidx.compose.material3.OutlinedButton(
                        onClick = { showClearConfirmation = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Clear Board")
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
    val bgColor = word.color.color
    val textColor = Color.Black

    Box(
        modifier = modifier
            .aspectRatio(1.5f) // Taller buttons
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        AutoResizingText(
            text = word.text.uppercase(),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold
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

@Composable
fun ColorButton(
    color: WordColor,
    label: String,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val borderModifier = if (isActive) {
        Modifier.border(3.dp, Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
    } else {
        Modifier
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .then(borderModifier)
            .clickable(onClick = onClick)
            .background(color.color)
            .padding(vertical = 8.dp)
            .height(64.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            if (isActive) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            color = Color.Black.copy(alpha = 0.7f),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp
            )
        )
    }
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
