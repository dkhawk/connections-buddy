package com.example.connectionsbuddy.ui.tutorial

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.connectionsbuddy.ui.components.AutoFittingWordText
import com.example.connectionsbuddy.ui.game.GameWord
import com.example.connectionsbuddy.ui.game.WordColor
import kotlinx.coroutines.delay

internal object TutorialTargetIds {
    const val HOME_IMPORT_CARD = "home_import_card"
    const val HOME_OPEN_IMAGE = "home_open_image"
    const val HOME_RESUME_GAME = "home_resume_game"
    const val HOME_HELP_ICON = "home_help_icon"

    const val DEMO_BOARD = "demo_board"
    const val DEMO_HANDLE_PURPLE = "demo_handle_0"
    const val DEMO_HANDLE_BLUE = "demo_handle_1"
    const val DEMO_HANDLE_GREEN = "demo_handle_2"
    const val DEMO_HANDLE_YELLOW = "demo_handle_3"
    const val DEMO_TOP_ROW = "demo_top_row"
}

internal data class DemoCategory(
    val color: WordColor,
    val title: String,
    val words: List<String>
)

internal val DemoCategories = listOf(
    DemoCategory(WordColor.PURPLE, "___ BALL", listOf("SNOW", "FIRE", "EYE", "BASE")),
    DemoCategory(WordColor.BLUE, "CARD SUITS", listOf("HEART", "SPADE", "CLUB", "DIAMOND")),
    DemoCategory(WordColor.GREEN, "KITCHEN UTENSILS", listOf("FORK", "SPOON", "WHISK", "TONGS")),
    DemoCategory(WordColor.YELLOW, "FRUITS", listOf("APPLE", "MANGO", "PEACH", "PLUM"))
)

private val DemoRowOrder = listOf(WordColor.PURPLE, WordColor.BLUE, WordColor.GREEN, WordColor.YELLOW)

/**
 * Deterministic shuffled starting layout for the tutorial's classic sample puzzle.
 */
internal fun createInitialDemoWords(): List<GameWord> {
    val shuffled = listOf(
        "HEART", "APPLE", "SNOW", "FORK",
        "SPOON", "FIRE", "MANGO", "SPADE",
        "CLUB", "TONGS", "EYE", "PEACH",
        "PLUM", "BASE", "DIAMOND", "WHISK"
    )
    return shuffled.mapIndexed { index, text -> GameWord(id = index, text = text, color = WordColor.NONE) }
}

/**
 * Reassigns [wordText] to [newColor], allowing direct moves between colors (or clearing when
 * tapping the tile with the same color active). Enforces the 4-tile-per-color cap.
 */
internal fun reassignDemoWord(
    words: List<GameWord>,
    wordText: String,
    newColor: WordColor
): List<GameWord> {
    if (newColor != WordColor.NONE) {
        val current = words.find { it.text == wordText } ?: return words
        if (current.color != newColor && words.count { it.color == newColor } >= 4) {
            return words
        }
    }
    return words.map { word ->
        if (word.text == wordText) word.copy(color = newColor) else word
    }
}

internal fun sortDemoWords(words: List<GameWord>, rowColors: List<WordColor> = DemoRowOrder): List<GameWord> {
    val result = MutableList<GameWord?>(16) { null }
    val remaining = words.toMutableList()
    rowColors.forEachIndexed { rowIndex, color ->
        val matching = remaining.filter { it.color == color }.sortedBy { it.id }
        matching.take(4).forEachIndexed { i, word ->
            result[rowIndex * 4 + i] = word
            remaining.remove(word)
        }
    }
    val unassigned = remaining.sortedBy { it.id }.toMutableList()
    for (i in result.indices) {
        if (result[i] == null && unassigned.isNotEmpty()) {
            result[i] = unassigned.removeAt(0)
        }
    }
    return result.map { it ?: GameWord(-1, "", WordColor.NONE) }
}

internal fun swapDemoRows(words: List<GameWord>, draggedIndex: Int, targetIndex: Int): List<GameWord> {
    if (draggedIndex == targetIndex) return words
    val colorIndices = (0..3).toMutableList()
    val moved = colorIndices.removeAt(draggedIndex)
    colorIndices.add(targetIndex, moved)
    return words.map { word ->
        val colorIdx = DemoRowOrder.indexOf(word.color)
        if (colorIdx != -1) {
            val newPos = colorIndices.indexOf(colorIdx)
            word.copy(color = DemoRowOrder[newPos])
        } else {
            word
        }
    }
}

/**
 * Self-contained interactive tutorial simulation using an in-memory classic Connections puzzle.
 * Demonstrates:
 * - Solving colors in any order (starting with Yellow -> Green, not Purple first)
 * - Switching active colors freely
 * - Moving a tile directly from one color to another (`BASE`: Blue -> Purple)
 * - Reordering rows via drag handles
 *
 * Never touches the user's real saved [com.example.connectionsbuddy.data.GameState].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialDemoScreen(
    appVersion: String,
    buildDate: String,
    onFinish: () -> Unit,
    onBackToImportSteps: (() -> Unit)? = null,
    onSkip: () -> Unit
) {
    val registry = rememberTutorialTargetRegistry()
    val demoWords = remember { mutableStateListOf<GameWord>().apply { addAll(createInitialDemoWords()) } }
    var activeColor by remember { mutableStateOf(WordColor.YELLOW) }
    var pulsedWordText by remember { mutableStateOf<String?>(null) }
    var demoStepIndex by remember { mutableIntStateOf(0) }
    var replayToken by remember { mutableIntStateOf(0) }
    var draggingRowIndex by remember { mutableStateOf<Int?>(null) }
    var dragShiftY by remember { mutableStateOf(0f) }
    var showCategoryLabels by remember { mutableStateOf(false) }
    var statusCaption by remember { mutableStateOf<String?>(null) }

    val steps = remember(appVersion, buildDate) {
        listOf(
            TutorialStepSpec(
                targetId = TutorialTargetIds.DEMO_HANDLE_YELLOW,
                title = "Solve in any order",
                description = "Tap any color handle on the left to switch active colors anytime. You don't have to start with Purple—here we spotted Fruits first, so we start with Yellow.",
                primaryLabel = "Assign Out of Order →"
            ),
            TutorialStepSpec(
                targetId = null,
                title = "Switch colors freely",
                description = "Watch Yellow (Fruits) fill in first, then switch straight to Green (Kitchen Utensils). Solve whichever group clicks first!",
                primaryLabel = "Move a Tile →",
                placement = CalloutPlacement.BOTTOM,
                dimBackground = false
            ),
            TutorialStepSpec(
                targetId = null,
                title = "Move tiles between colors",
                description = "Switch colors and tap a colored tile to move it—watch BASE move from Blue to Purple. Tap with the same color to clear it.",
                primaryLabel = "Reorder Rows →",
                placement = CalloutPlacement.BOTTOM,
                dimBackground = false
            ),
            TutorialStepSpec(
                targetId = TutorialTargetIds.DEMO_HANDLE_GREEN,
                title = "Drag handles to reorder rows",
                description = "Grab any grip handle on the left and drag up or down to swap entire rows—great for putting groups into reverse rainbow order.",
                primaryLabel = "Finish Demo →"
            ),
            TutorialStepSpec(
                targetId = null,
                title = "You're ready to play!",
                description = "Double-tap any tile to edit text, or long-press to search the web. Tap ? on Home anytime to replay this full walkthrough.",
                primaryLabel = "Done",
                footerNote = "Version $appVersion · Built $buildDate",
                placement = CalloutPlacement.BOTTOM,
                dimBackground = false
            )
        )
    }

    val step = steps[demoStepIndex]

    fun resetBoardToInitial() {
        demoWords.clear()
        demoWords.addAll(createInitialDemoWords())
        activeColor = WordColor.YELLOW
        pulsedWordText = null
        draggingRowIndex = null
        dragShiftY = 0f
        showCategoryLabels = false
        statusCaption = null
    }

    fun assignCategoryImmediately(category: DemoCategory) {
        var updated = demoWords.toList()
        category.words.forEach { wordText ->
            updated = reassignDemoWord(updated, wordText, category.color)
        }
        demoWords.clear()
        demoWords.addAll(updated)
    }

    suspend fun animateAssign(wordText: String, color: WordColor, preDelayMs: Long = 220, postDelayMs: Long = 160) {
        pulsedWordText = wordText
        delay(preDelayMs)
        val updated = reassignDemoWord(demoWords.toList(), wordText, color)
        demoWords.clear()
        demoWords.addAll(updated)
        delay(postDelayMs)
        pulsedWordText = null
    }

    // Drive the live simulation for each tutorial step.
    LaunchedEffect(demoStepIndex, replayToken) {
        pulsedWordText = null
        draggingRowIndex = null
        dragShiftY = 0f
        statusCaption = null

        when (demoStepIndex) {
            0 -> {
                resetBoardToInitial()
                activeColor = WordColor.YELLOW
            }

            1 -> {
                // Solve Yellow first, then switch directly to Green (skipping Blue & Purple).
                resetBoardToInitial()
                activeColor = WordColor.YELLOW
                statusCaption = "Starting with Yellow (FRUITS)"
                delay(350)
                DemoCategories[3].words.forEach { animateAssign(it, WordColor.YELLOW) }
                delay(400)
                activeColor = WordColor.GREEN
                statusCaption = "Switching straight to Green (KITCHEN UTENSILS)"
                delay(400)
                DemoCategories[2].words.forEach { animateAssign(it, WordColor.GREEN) }
                statusCaption = "2 groups done — in any order!"
            }

            2 -> {
                // Start with Yellow & Green solved, mistakenly assign BASE to Blue,
                // then switch to Purple and move BASE straight from Blue -> Purple!
                resetBoardToInitial()
                assignCategoryImmediately(DemoCategories[3]) // Yellow
                assignCategoryImmediately(DemoCategories[2]) // Green

                activeColor = WordColor.BLUE
                statusCaption = "Assigning Blue..."
                delay(300)
                animateAssign("HEART", WordColor.BLUE, preDelayMs = 170, postDelayMs = 110)
                animateAssign("SPADE", WordColor.BLUE, preDelayMs = 170, postDelayMs = 110)
                animateAssign("DIAMOND", WordColor.BLUE, preDelayMs = 170, postDelayMs = 110)
                statusCaption = "Oops! Putting BASE in Blue..."
                animateAssign("BASE", WordColor.BLUE, preDelayMs = 260, postDelayMs = 550)

                // Now switch active color to Purple and tap BASE right out of Blue!
                activeColor = WordColor.PURPLE
                statusCaption = "Switch to Purple & tap BASE to move it!"
                delay(450)
                animateAssign("BASE", WordColor.PURPLE, preDelayMs = 380, postDelayMs = 450)

                // Finish Blue with CLUB, then finish Purple
                activeColor = WordColor.BLUE
                statusCaption = "Open slot in Blue — add CLUB"
                delay(300)
                animateAssign("CLUB", WordColor.BLUE, preDelayMs = 240, postDelayMs = 250)

                activeColor = WordColor.PURPLE
                statusCaption = "Finish Purple (___ BALL)"
                delay(280)
                listOf("SNOW", "FIRE", "EYE").forEach {
                    animateAssign(it, WordColor.PURPLE, preDelayMs = 160, postDelayMs = 110)
                }
                showCategoryLabels = true
                statusCaption = "All 4 groups solved!"
            }

            3 -> {
                resetBoardToInitial()
                DemoCategories.forEach { assignCategoryImmediately(it) }
                showCategoryLabels = false
                activeColor = WordColor.GREEN
                statusCaption = "Swapping Green ↔ Yellow rows..."
                delay(550)
                draggingRowIndex = 2
                dragShiftY = 180f
                delay(420)
                val swapped = swapDemoRows(demoWords.toList(), 2, 3)
                demoWords.clear()
                demoWords.addAll(swapped)
                draggingRowIndex = null
                dragShiftY = 0f
                delay(750)
                draggingRowIndex = 3
                dragShiftY = -180f
                delay(420)
                val restored = swapDemoRows(demoWords.toList(), 3, 2)
                demoWords.clear()
                demoWords.addAll(restored)
                draggingRowIndex = null
                dragShiftY = 0f
                activeColor = WordColor.PURPLE
                showCategoryLabels = true
                statusCaption = null
            }

            4 -> {
                resetBoardToInitial()
                DemoCategories.forEach { assignCategoryImmediately(it) }
                activeColor = WordColor.PURPLE
                showCategoryLabels = true
                statusCaption = null
            }
        }
    }

    val sortedWords = sortDemoWords(demoWords)

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color(0xFFF7F9FA),
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = "Demo Puzzle",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1A365D)
                            )
                        )
                    },
                    navigationIcon = {
                        TextButton(onClick = onSkip) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Exit demo",
                                    modifier = Modifier.size(20.dp),
                                    tint = Color(0xFF6A9BF1)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Exit", color = Color(0xFF6A9BF1), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    },
                    actions = {
                        TextButton(onClick = { replayToken++ }) {
                            Text("Replay", color = Color(0xFF6A9BF1), fontWeight = FontWeight.SemiBold)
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
                val bottomReserved = when {
                    step.placement == CalloutPlacement.BOTTOM && !isLandscape -> 244.dp
                    step.placement == CalloutPlacement.BOTTOM && isLandscape -> 196.dp
                    isLandscape -> 12.dp
                    else -> 20.dp
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 10.dp,
                            end = 12.dp,
                            top = if (isLandscape) 4.dp else 6.dp,
                            bottom = bottomReserved
                        )
                ) {
                    // Live narration badge for out-of-order / move-tile steps
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !statusCaption.isNullOrBlank(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(activeColor.color.copy(alpha = 0.45f))
                                    .border(1.dp, activeColor.accentColor.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = statusCaption.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color(0xFF1A365D),
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .tutorialTarget(registry, TutorialTargetIds.DEMO_BOARD),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DemoRowOrder.forEachIndexed { rowIndex, rowColor ->
                            val isDragging = draggingRowIndex == rowIndex
                            val animatedShiftY by animateFloatAsState(
                                targetValue = if (isDragging) dragShiftY else 0f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "demoDragY"
                            )
                            val rowWords = sortedWords.chunked(4).getOrNull(rowIndex) ?: emptyList()
                            val rowCategory = DemoCategories.getOrNull(rowIndex)
                            val handleTargetId = when (rowIndex) {
                                0 -> TutorialTargetIds.DEMO_HANDLE_PURPLE
                                1 -> TutorialTargetIds.DEMO_HANDLE_BLUE
                                2 -> TutorialTargetIds.DEMO_HANDLE_GREEN
                                else -> TutorialTargetIds.DEMO_HANDLE_YELLOW
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .graphicsLayer {
                                        translationY = animatedShiftY
                                        if (isDragging) {
                                            scaleX = 1.02f
                                            scaleY = 1.02f
                                        }
                                    }
                                    .then(
                                        if (rowIndex == 0) {
                                            Modifier.tutorialTarget(registry, TutorialTargetIds.DEMO_TOP_ROW)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DemoDragHandle(
                                    rowColor = rowColor,
                                    isEmphasized = activeColor == rowColor || isDragging,
                                    modifier = Modifier
                                        .tutorialTarget(if (isDragging) null else registry, handleTargetId)
                                        .clickable { activeColor = rowColor }
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowWords.forEach { word ->
                                            DemoWordTile(
                                                word = word,
                                                isPulsed = pulsedWordText == word.text,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .clickable {
                                                        val targetColor = if (word.color == activeColor) {
                                                            WordColor.NONE
                                                        } else {
                                                            activeColor
                                                        }
                                                        val updated = reassignDemoWord(
                                                            demoWords.toList(),
                                                            word.text,
                                                            targetColor
                                                        )
                                                        demoWords.clear()
                                                        demoWords.addAll(updated)
                                                    }
                                            )
                                        }
                                    }

                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showCategoryLabels && rowCategory != null && rowWords.all { it.color == rowColor },
                                        enter = fadeIn(),
                                        exit = fadeOut(),
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(top = 6.dp)
                                    ) {
                                        rowCategory?.let { category ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(Color.White.copy(alpha = 0.88f))
                                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = category.title,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = rowColor.accentColor,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        letterSpacing = 0.6.sp
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SpotlightOverlay(
            step = step,
            stepIndex = demoStepIndex,
            totalSteps = steps.size,
            registry = registry,
            onNext = {
                if (demoStepIndex < steps.lastIndex) {
                    demoStepIndex++
                } else {
                    onFinish()
                }
            },
            onBack = if (demoStepIndex > 0) {
                { demoStepIndex -= 1 }
            } else {
                onBackToImportSteps
            },
            onSkip = onSkip,
            secondaryActionLabel = if (demoStepIndex in 1..3) "Replay" else null,
            onSecondaryAction = if (demoStepIndex in 1..3) {
                { replayToken++ }
            } else {
                null
            }
        )
    }
}

@Composable
private fun DemoDragHandle(
    rowColor: WordColor,
    isEmphasized: Boolean,
    modifier: Modifier = Modifier
) {
    val handleBg = if (isEmphasized) rowColor.color else rowColor.color.copy(alpha = 0.35f)
    val borderColor = if (isEmphasized) rowColor.accentColor else rowColor.accentColor.copy(alpha = 0.35f)
    val dotColor = if (isEmphasized) rowColor.accentColor else rowColor.accentColor.copy(alpha = 0.6f)
    val borderWidth = if (isEmphasized) 2.5.dp else 1.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .width(44.dp)
            .fillMaxHeight()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(handleBg)
            .border(width = borderWidth, color = borderColor, shape = RoundedCornerShape(12.dp))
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
private fun DemoWordTile(
    word: GameWord,
    isPulsed: Boolean,
    modifier: Modifier = Modifier
) {
    val isUnassigned = word.color == WordColor.NONE
    val scale by animateFloatAsState(
        targetValue = if (isPulsed) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "demoTileScale"
    )
    val borderColor = when {
        isPulsed -> Color(0xFF6A9BF1)
        isUnassigned -> Color(0xFFE8F1F8)
        else -> Color.Transparent
    }
    val borderWidth = if (isPulsed) 2.5.dp else 1.5.dp

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(word.color.color)
            .then(
                if (isUnassigned || isPulsed) {
                    Modifier.border(borderWidth, borderColor, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        AutoFittingWordText(
            text = word.text,
            color = Color(0xFF1A365D),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = 0.sp
            ),
            maxFontSize = 22.sp,
            minFontSize = 10.sp
        )
    }
}
