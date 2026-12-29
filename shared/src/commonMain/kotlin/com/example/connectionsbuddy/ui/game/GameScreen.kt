package com.example.connectionsbuddy.ui.game

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.connectionsbuddy.ui.components.AutoFittingWordText
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

internal fun computeDragTargetIndex(
    draggedIndex: Int,
    dragOffsetY: Float,
    rowStepPx: Float,
    rowCount: Int = 4
): Int {
    if (rowStepPx <= 0f || rowCount <= 1) return draggedIndex
    val offsetRows = (dragOffsetY / rowStepPx).roundToInt()
    return (draggedIndex + offsetRows).coerceIn(0, rowCount - 1)
}

internal fun computeRowDisplacement(
    rowIndex: Int,
    draggedIndex: Int?,
    targetIndex: Int?,
    rowStepPx: Float
): Float {
    if (draggedIndex == null || targetIndex == null || rowIndex == draggedIndex) return 0f
    return when {
        draggedIndex < targetIndex && rowIndex in (draggedIndex + 1)..targetIndex -> -rowStepPx
        draggedIndex > targetIndex && rowIndex in targetIndex until draggedIndex -> rowStepPx
        else -> 0f
    }
}

@Serializable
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

    val accentColor: Color
        get() = when (this) {
            PURPLE -> Color(0xFF8B52C6)
            BLUE -> Color(0xFF2B8CC4)
            GREEN -> Color(0xFF2F8F5B)
            YELLOW -> Color(0xFFC98A1A)
            NONE -> Color(0xFF94A3B8)
        }
}

data class GameWord(
    val id: Int,
    val text: String,
    var color: WordColor = WordColor.NONE,
    val imagePath: String? = null
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    extractedWords: List<String>,
    viewModel: GameViewModel,
    extractedImagePaths: List<String?> = emptyList(),
    onSearchWord: (String) -> Unit = {},
    onRecrop: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onBack: () -> Unit = {}
) {
    // Initialize exactly once
    LaunchedEffect(extractedWords, extractedImagePaths) {
        viewModel.initialize(extractedWords, extractedImagePaths)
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
            TopAppBar(
                title = {
                    Text(
                        "Connections Buddy",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1A365D)
                        )
                    )
                },
                navigationIcon = {
                    TextButton(
                        onClick = onBack,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                modifier = Modifier.size(20.dp),
                                tint = Color(0xFF6A9BF1)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text("Back", color = Color(0xFF6A9BF1), fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                actions = {
                    if (onRecrop != null) {
                        IconButton(
                            onClick = onRecrop,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Crop,
                                contentDescription = "Outline grid",
                                tint = Color(0xFF6A9BF1)
                            )
                        }
                    }
                    if (onOpenSettings != null) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Reminder settings",
                                tint = Color(0xFF6A9BF1)
                            )
                        }
                    }
                    TextButton(
                        onClick = { showClearConfirmation = true },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            if (onRecrop != null) "Clear" else "Clear Board",
                            color = Color(0xFF6A9BF1),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFF7F9FA)
                )
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isLandscape = maxWidth > maxHeight

            GameBoard(
                viewModel = viewModel,
                sortedWordsByColor = sortedWordsByColor,
                onEditWord = { word ->
                    editWordText = word.text
                    editingWordId = word.id
                },
                onSearchWord = { word ->
                    if (word.imagePath == null && word.text.isNotBlank()) {
                        onSearchWord(word.text)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 10.dp,
                        end = 12.dp,
                        top = if (isLandscape) 8.dp else 12.dp,
                        bottom = if (isLandscape) 12.dp else 20.dp
                    )
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameBoard(
    viewModel: GameViewModel,
    sortedWordsByColor: List<GameWord>,
    onEditWord: (GameWord) -> Unit,
    onSearchWord: (GameWord) -> Unit,
    modifier: Modifier = Modifier
) {
    val rowSpacing = 12.dp
    val rowSpacingPx = with(LocalDensity.current) { rowSpacing.toPx() }
    val rowCount = viewModel.rowColors.size
    val rowStepPx = (if (viewModel.measuredRowHeight > 0f) viewModel.measuredRowHeight else 250f) + rowSpacingPx
    val draggedIndex = viewModel.draggingRowIndex
    val targetIndex = draggedIndex?.let {
        computeDragTargetIndex(it, viewModel.dragOffsetY, rowStepPx, rowCount)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(rowSpacing)
    ) {
        viewModel.rowColors.forEachIndexed { rowIndex, rowColor ->
            val isDragging = draggedIndex == rowIndex
            val siblingDisplacementTarget = computeRowDisplacement(
                rowIndex = rowIndex,
                draggedIndex = draggedIndex,
                targetIndex = targetIndex,
                rowStepPx = rowStepPx
            )
            val animatedSiblingOffset by animateFloatAsState(
                targetValue = siblingDisplacementTarget,
                animationSpec = if (draggedIndex != null) {
                    spring(stiffness = Spring.StiffnessMediumLow)
                } else {
                    snap()
                },
                label = "rowDisplacement"
            )
            val rowTranslationY = if (isDragging) viewModel.dragOffsetY else animatedSiblingOffset

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .zIndex(if (isDragging) 1f else 0f)
                    .onGloballyPositioned { coords ->
                        if (rowIndex == 0) {
                            viewModel.measuredRowHeight = coords.size.height.toFloat()
                        }
                    }
                    .graphicsLayer {
                        translationY = rowTranslationY
                        if (isDragging) {
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DragHandle(
                    rowIndex = rowIndex,
                    rowColor = rowColor,
                    isActiveColor = viewModel.activeColor == rowColor,
                    isDragging = isDragging,
                    rowSpacingPx = rowSpacingPx,
                    rowCount = rowCount,
                    viewModel = viewModel
                )

                val rowWords = sortedWordsByColor.chunked(4).getOrNull(rowIndex) ?: emptyList()
                rowWords.forEach { word ->
                    WordCard(
                        word = word,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .combinedClickable(
                                onClick = {
                                    val newColor = if (word.color == viewModel.activeColor) WordColor.NONE else viewModel.activeColor
                                    viewModel.updateWordColor(word.id, newColor)
                                },
                                onDoubleClick = { onEditWord(word) },
                                onLongClick = { onSearchWord(word) }
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun DragHandle(
    rowIndex: Int,
    rowColor: WordColor,
    isActiveColor: Boolean,
    isDragging: Boolean,
    rowSpacingPx: Float,
    rowCount: Int,
    viewModel: GameViewModel
) {
    val haptic = LocalHapticFeedback.current
    val currentRowSpacingPx by rememberUpdatedState(rowSpacingPx)
    val currentRowCount by rememberUpdatedState(rowCount)
    val emphasized = isActiveColor || isDragging
    val handleBg = if (emphasized) rowColor.color else rowColor.color.copy(alpha = 0.35f)
    val borderColor = if (emphasized) rowColor.accentColor else rowColor.accentColor.copy(alpha = 0.35f)
    val dotColor = if (emphasized) rowColor.accentColor else rowColor.accentColor.copy(alpha = 0.6f)
    val borderWidth = if (emphasized) 2.5.dp else 1.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(44.dp)
            .fillMaxHeight()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(handleBg)
            .border(
                width = borderWidth,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable {
                viewModel.activeColor = rowColor
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            .pointerInput(rowIndex) {
                var lastTargetIndex = rowIndex
                detectVerticalDragGestures(
                    onDragStart = {
                        viewModel.draggingRowIndex = rowIndex
                        viewModel.dragOffsetY = 0f
                        lastTargetIndex = rowIndex
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val rowStepPx = (if (viewModel.measuredRowHeight > 0f) viewModel.measuredRowHeight else 250f) + currentRowSpacingPx
                        val minOffset = -rowIndex * rowStepPx
                        val maxOffset = (currentRowCount - 1 - rowIndex) * rowStepPx
                        viewModel.dragOffsetY = (viewModel.dragOffsetY + dragAmount).coerceIn(minOffset, maxOffset)

                        val newTarget = computeDragTargetIndex(rowIndex, viewModel.dragOffsetY, rowStepPx, currentRowCount)
                        if (newTarget != lastTargetIndex) {
                            lastTargetIndex = newTarget
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = {
                        val draggedIndex = viewModel.draggingRowIndex ?: return@detectVerticalDragGestures
                        val rowStepPx = (if (viewModel.measuredRowHeight > 0f) viewModel.measuredRowHeight else 250f) + currentRowSpacingPx
                        val targetIndex = computeDragTargetIndex(draggedIndex, viewModel.dragOffsetY, rowStepPx, currentRowCount)
                        viewModel.swapRows(draggedIndex, targetIndex)
                        viewModel.draggingRowIndex = null
                        viewModel.dragOffsetY = 0f
                    },
                    onDragCancel = {
                        viewModel.draggingRowIndex = null
                        viewModel.dragOffsetY = 0f
                    }
                )
            }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(4.5.dp).background(dotColor, CircleShape))
                    Box(modifier = Modifier.size(4.5.dp).background(dotColor, CircleShape))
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

    val imageRef = word.imagePath?.takeIf { it.isNotBlank() }
    val cardPadding = if (imageRef != null) {
        if (isUnassigned) 2.dp else 7.dp
    } else {
        4.dp
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(
                if (isUnassigned) Modifier.border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
                else Modifier
            )
            .padding(cardPadding),
        contentAlignment = Alignment.Center
    ) {
        if (imageRef != null) {
            AsyncImage(
                model = imageRef,
                contentDescription = word.text.ifBlank { "Puzzle tile image" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
            )
        } else {
            AutoFittingWordText(
                text = word.text,
                color = textColor,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.sp
                ),
                maxFontSize = 22.sp,
                minFontSize = 10.sp
            )
        }
    }
}

@Preview
@Composable
fun GameScreenPreview() {
    ConnectionsBuddyTheme {
        val fakeRepo = object : com.example.connectionsbuddy.platform.StateRepository {
            override val calibrationData = kotlinx.coroutines.flow.emptyFlow<com.example.connectionsbuddy.data.CalibrationData>()
            override val gameState = kotlinx.coroutines.flow.emptyFlow<com.example.connectionsbuddy.data.GameState>()
            override suspend fun updateCalibration(transform: (com.example.connectionsbuddy.data.CalibrationData) -> com.example.connectionsbuddy.data.CalibrationData) = transform(com.example.connectionsbuddy.data.CalibrationData())
            override suspend fun saveGameState(state: com.example.connectionsbuddy.data.GameState) = Unit
        }
        GameScreen(
            extractedWords = List(16) { "WORD ${it + 1}" },
            viewModel = GameViewModel(fakeRepo)
        )
    }
}
