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
fun GameScreen(extractedWords: List<String>) {
    val context = LocalContext.current
    val gameStateStore = context.gameStateStore
    val initialGameState by gameStateStore.data.collectAsState(initial = null)
    val scope = rememberCoroutineScope()

    // 16 words, init state
    val words = remember {
        val list = mutableStateListOf<GameWord>()
        // Pad to ensure we have 16 empty strings initially to prevent layout jumps
        for (i in 0 until 16) {
            list.add(GameWord(i, ""))
        }
        list
    }

    // Initialize from args or DataStore exactly once
    var hasInitialized by remember { mutableStateOf(false) }

    LaunchedEffect(initialGameState, extractedWords) {
        if (!hasInitialized && initialGameState != null) {
            if (extractedWords.isNotEmpty()) {
                // New extraction overrides store
                words.clear()
                extractedWords.take(16).forEachIndexed { index, s ->
                    words.add(GameWord(index, s))
                }
                for (i in words.size until 16) {
                    words.add(GameWord(i, ""))
                }
            } else {
                // Load from DataStore
                val savedWords = initialGameState?.words
                if (savedWords != null && savedWords.size == 16) {
                    words.clear()
                    savedWords.forEach {
                        words.add(GameWord(it.id, it.text, it.color))
                    }
                }
            }
            hasInitialized = true
        }
    }

    // Save to DataStore on every change of `words`
    LaunchedEffect(words.toList()) {
        if (hasInitialized) {
            // Convert to SavedWord list
            val savedList = words.map { SavedWord(it.id, it.text, it.color) }
            gameStateStore.updateData { GameState(savedList) }
        }
    }

    // Active color for painting
    var activeColor by remember { mutableStateOf(WordColor.PURPLE) }
    
    // State for modal editing
    var editingWordId by remember { mutableStateOf<Int?>(null) }
    var editWordText by remember { mutableStateOf("") }
    
    // Dragging state for rows
    var draggingRowIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var measuredRowHeight by remember { mutableFloatStateOf(0f) }
    val rowColors = listOf(WordColor.PURPLE, WordColor.BLUE, WordColor.GREEN, WordColor.YELLOW)

    // Derived state for the padded/sorted list to respect color rows
    val sortedWords by remember(words) {
        derivedStateOf {
            val result = MutableList<GameWord?>(16) { null }
            val unassignedWords = words.toMutableList()

            // 1. Place colored words in their designated rows
            // Purple: indices 0-3
            val purples = unassignedWords.filter { it.color == WordColor.PURPLE }.sortedBy { it.id }
            purples.forEachIndexed { i, word -> 
                if (i < 4) {
                    result[i] = word
                    unassignedWords.remove(word)
                }
            }

            // Blue: indices 4-7
            val blues = unassignedWords.filter { it.color == WordColor.BLUE }.sortedBy { it.id }
            blues.forEachIndexed { i, word -> 
                if (i < 4) {
                    result[4 + i] = word
                    unassignedWords.remove(word)
                }
            }

            // Green: indices 8-11
            val greens = unassignedWords.filter { it.color == WordColor.GREEN }.sortedBy { it.id }
            greens.forEachIndexed { i, word -> 
                if (i < 4) {
                    result[8 + i] = word
                    unassignedWords.remove(word)
                }
            }

            // Yellow: indices 12-15
            val yellows = unassignedWords.filter { it.color == WordColor.YELLOW }.sortedBy { it.id }
            yellows.forEachIndexed { i, word -> 
                if (i < 4) {
                    result[12 + i] = word
                    unassignedWords.remove(word)
                }
            }

            // 2. Sort remaining (uncolored) words by ID and fill empty slots
            val remainingWords = unassignedWords.sortedBy { it.id }.toMutableList()
            for (i in result.indices) {
                if (result[i] == null && remainingWords.isNotEmpty()) {
                    result[i] = remainingWords.removeAt(0)
                }
            }

            // Fallback in case of over-selection (which shouldn't happen but keeps UI safe)
            result.mapIndexed { index, word -> 
                word ?: GameWord(-1, "", WordColor.NONE) 
            }
        }
    }

    var showClearConfirmation by remember { mutableStateOf(false) }

    if (showClearConfirmation) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("Clear Colors") },
            text = { Text("Are you sure you want to clear all color assignments? This cannot be undone.") },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        for (i in words.indices) {
                            words[i] = words[i].copy(color = WordColor.NONE)
                        }
                        showClearConfirmation = false
                    }
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showClearConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (editingWordId != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editingWordId = null },
            title = { Text("Edit Word") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = editWordText,
                    onValueChange = { editWordText = it },
                    label = { Text("Word Text") },
                    singleLine = true
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        val wordIndex = words.indexOfFirst { it.id == editingWordId }
                        if (wordIndex != -1) {
                            words[wordIndex] = words[wordIndex].copy(text = editWordText)
                        }
                        editingWordId = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { editingWordId = null }) {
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
                val rowColors = listOf(WordColor.PURPLE, WordColor.BLUE, WordColor.GREEN, WordColor.YELLOW)
                
                rowColors.forEachIndexed { rowIndex, rowColor ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                if (rowIndex == 0) {
                                    measuredRowHeight = coords.size.height.toFloat()
                                }
                            }
                            .graphicsLayer {
                                if (draggingRowIndex == rowIndex) {
                                    translationY = dragOffsetY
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
                                            draggingRowIndex = rowIndex
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            
                                            // Optional: visual feedback would go here
                                        },
                                        onDragEnd = {
                                            val draggedIndex = draggingRowIndex ?: return@detectDragGesturesAfterLongPress
                                            val rowHeight = if (measuredRowHeight > 0) measuredRowHeight else 250f
                                            val offsetRows = kotlin.math.round(dragOffsetY / rowHeight).toInt()
                                            val targetIndex = (draggedIndex + offsetRows).coerceIn(0, 3)
                                            
                                            if (targetIndex != draggedIndex) {
                                                // Perform the swap/move logic
                                                // Get the colors in their current order
                                                val currentColors = rowColors.toMutableList()
                                                
                                                // We want to move the WORDS from color at draggedIndex to color at targetIndex
                                                // This is equivalent to saying words with color A now get color B
                                                // and neighbors shift.
                                                
                                                val fromColor = rowColors[draggedIndex]
                                                val toColor = rowColors[targetIndex]
                                                
                                                // Create a mapping of old colors to new colors based on the move
                                                val colorIndices = (0..3).toMutableList()
                                                val movedIndex = colorIndices.removeAt(draggedIndex)
                                                colorIndices.add(targetIndex, movedIndex)
                                                
                                                // mapping[ColorAtPositionI] = ColorAtPositionI_AfterMove
                                                // No, it's simpler:
                                                // Words at color rowColors[i] should now be color rowColors[colorIndices[i]]? No.
                                                
                                                val newWords = words.map { word ->
                                                    val colorIdx = rowColors.indexOf(word.color)
                                                    if (colorIdx != -1) {
                                                        val newPos = colorIndices.indexOf(colorIdx)
                                                        word.copy(color = rowColors[newPos])
                                                    } else {
                                                        word
                                                    }
                                                }
                                                
                                                words.clear()
                                                words.addAll(newWords)
                                            }
                                            
                                            draggingRowIndex = null
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggingRowIndex = null
                                            dragOffsetY = 0f
                                        }
                                    )
                                },
                            tint = if (draggingRowIndex == rowIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )

                        // 4 Words for this row
                        val rowWords = sortedWords.chunked(4).getOrNull(rowIndex) ?: emptyList()
                        rowWords.forEach { word ->
                            WordCard(
                                word = word,
                                modifier = Modifier
                                    .weight(1f)
                                    .combinedClickable(
                                        onClick = {
                                            val newColor = if (word.color == activeColor) {
                                                WordColor.NONE
                                            } else {
                                                activeColor
                                            }
                                            val wordIndex = words.indexOfFirst { it.id == word.id }
                                            if (wordIndex != -1) {
                                                words[wordIndex] = word.copy(color = newColor)
                                            }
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
                val unassignedWords = sortedWords.drop(16)
                if (unassignedWords.isNotEmpty()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(unassignedWords) { word ->
                             WordCard(word = word, modifier = Modifier.fillMaxWidth()) // Basic display for overflow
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
                        ColorButton(WordColor.PURPLE, "PURPLE", activeColor == WordColor.PURPLE, Modifier.weight(1f)) {
                            activeColor = WordColor.PURPLE
                        }
                        Spacer(Modifier.size(8.dp))
                        ColorButton(WordColor.BLUE, "BLUE", activeColor == WordColor.BLUE, Modifier.weight(1f)) {
                            activeColor = WordColor.BLUE
                        }
                        Spacer(Modifier.size(8.dp))
                        ColorButton(WordColor.GREEN, "GREEN", activeColor == WordColor.GREEN, Modifier.weight(1f)) {
                            activeColor = WordColor.GREEN
                        }
                        Spacer(Modifier.size(8.dp))
                        ColorButton(WordColor.YELLOW, "YELLOW", activeColor == WordColor.YELLOW, Modifier.weight(1f)) {
                            activeColor = WordColor.YELLOW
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
            .aspectRatio(2f)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = word.text.uppercase(),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = textColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(4.dp)
        )
    }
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
        Modifier.border(4.dp, Color.Black, RoundedCornerShape(16.dp))
    } else {
        Modifier
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .then(borderModifier)
            .clickable(onClick = onClick)
            .background(color.color)
            .padding(vertical = 12.dp)
            .height(72.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            if (isActive) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            color = Color.Black,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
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
