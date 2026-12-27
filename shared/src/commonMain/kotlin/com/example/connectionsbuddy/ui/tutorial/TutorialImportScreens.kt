package com.example.connectionsbuddy.ui.tutorial

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.connectionsbuddy.ui.components.AutoFittingWordText
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Navy = Color(0xFF1A365D)
private val AccentBlue = Color(0xFF6A9BF1)
private val ErrorRed = Color(0xFFD32F2F)
private val ErrorBg = Color(0xFFFFEBEE)
private val SuccessGreen = Color(0xFF2E7D32)
private val SuccessBg = Color(0xFFE8F5E9)
private val MutedText = Color(0xFF64748B)
private val CardBorder = Color(0xFFE2E8F0)

/**
 * Pure data representation of one tile in the simulated OCR review tutorial.
 */
internal data class DemoOcrTile(
    val text: String,
    val isFlagged: Boolean = false,
    val isImageTile: Boolean = false,
    val isFixed: Boolean = false
)

internal fun createInitialDemoOcrTiles(): List<DemoOcrTile> = listOf(
    DemoOcrTile("APPLE"),
    DemoOcrTile("BANNA", isFlagged = true),
    DemoOcrTile("CHERRY"),
    DemoOcrTile("DATE"),
    DemoOcrTile("SNOW"),
    DemoOcrTile("* *", isFlagged = true),
    DemoOcrTile("FIRE"),
    DemoOcrTile("EYE"),
    DemoOcrTile("HEART"),
    DemoOcrTile("SPADE"),
    DemoOcrTile("CLUB"),
    DemoOcrTile("DIAMOND"),
    DemoOcrTile("FORK"),
    DemoOcrTile("SPOON"),
    DemoOcrTile("WHISK"),
    DemoOcrTile("TONGS")
)

internal fun applyDemoSpellingFix(tiles: List<DemoOcrTile>): List<DemoOcrTile> =
    tiles.mapIndexed { idx, tile ->
        if (idx == 1) tile.copy(text = "BANANA", isFlagged = false, isFixed = true) else tile
    }

internal fun applyDemoImageFix(tiles: List<DemoOcrTile>): List<DemoOcrTile> =
    tiles.mapIndexed { idx, tile ->
        if (idx == 5) tile.copy(text = "", isFlagged = false, isImageTile = true, isFixed = true) else tile
    }

/**
 * Interactive walkthrough demonstrating the screenshot import steps before the board demo:
 * 1) Calibrating the green crop box around a 4x4 puzzle screenshot (saved per screen size)
 * 2) Fixing a flagged OCR typo using an offline spelling suggestion
 * 3) Switching a garbled non-word / emoji tile to its cropped screenshot image
 */
@Composable
fun TutorialImportStepsScreen(
    onContinueToBoardDemo: () -> Unit,
    onBackToHome: () -> Unit,
    onSkip: () -> Unit
) {
    val registry = rememberTutorialTargetRegistry()
    var stepIndex by remember { mutableIntStateOf(0) }
    var replayToken by remember { mutableIntStateOf(0) }

    val steps = remember {
        listOf(
            TutorialStepSpec(
                targetId = null,
                title = "1. Calibrate the crop box",
                description = "After sharing or opening a screenshot, drag the green box edges or corners around the 4×4 tiles. Your crop is saved separately for each screen size (like portrait vs. unfolded).",
                primaryLabel = "Fix OCR Errors →",
                placement = CalloutPlacement.BOTTOM,
                dimBackground = false
            ),
            TutorialStepSpec(
                targetId = null,
                title = "2. Fix spelling warnings",
                description = "Possible OCR errors appear with a red badge. Tap any flagged tile to pick a spelling suggestion (like BANNA → BANANA) or type the right word manually.",
                primaryLabel = "Non-Word Tiles →",
                placement = CalloutPlacement.BOTTOM,
                dimBackground = false
            ),
            TutorialStepSpec(
                targetId = null,
                title = "3. Use cropped images for emojis",
                description = "For emojis, symbols, or drawings that OCR can't read, tap the tile and choose Use Image. The cropped tile from your screenshot appears right on the board.",
                primaryLabel = "Try Demo Puzzle →",
                placement = CalloutPlacement.BOTTOM,
                dimBackground = false
            )
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = stepIndex == 0,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "importTutorialPhase"
        ) { isCalibration ->
            if (isCalibration) {
                SimulatedCalibrationView(replayToken = replayToken, onCancel = onSkip)
            } else {
                SimulatedOcrReviewView(
                    stepIndex = stepIndex,
                    replayToken = replayToken,
                    onBack = { stepIndex = 0 }
                )
            }
        }

        SpotlightOverlay(
            step = steps[stepIndex],
            stepIndex = stepIndex,
            totalSteps = steps.size,
            registry = registry,
            onNext = {
                if (stepIndex < steps.lastIndex) {
                    stepIndex++
                } else {
                    onContinueToBoardDemo()
                }
            },
            onBack = {
                if (stepIndex > 0) {
                    stepIndex--
                } else {
                    onBackToHome()
                }
            },
            onSkip = onSkip,
            secondaryActionLabel = "Replay",
            onSecondaryAction = { replayToken++ }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimulatedCalibrationView(
    replayToken: Int,
    onCancel: () -> Unit
) {
    var calibrated by remember { mutableStateOf(false) }

    LaunchedEffect(replayToken) {
        calibrated = false
        delay(550)
        calibrated = true
    }

    val topRatio by animateFloatAsState(
        targetValue = if (calibrated) 0.24f else 0.13f,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "calTop"
    )
    val bottomRatio by animateFloatAsState(
        targetValue = if (calibrated) 0.77f else 0.87f,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "calBottom"
    )
    val leftRatio by animateFloatAsState(
        targetValue = if (calibrated) 0.05f else 0.01f,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "calLeft"
    )
    val rightRatio by animateFloatAsState(
        targetValue = if (calibrated) 0.95f else 0.99f,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "calRight"
    )

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Calibrate Grid",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "1080 × 2364",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                },
                navigationIcon = {
                    TextButton(onClick = onCancel) {
                        Text("Cancel", color = Color(0xFFFF8A65))
                    }
                },
                actions = {
                    TextButton(onClick = {}) {
                        Text("Save", color = AccentBlue, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF111827))
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(bottom = 252.dp, top = 16.dp, start = 24.dp, end = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(0.56f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
            ) {
                // Stylized puzzle screenshot
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.weight(0.24f))
                    // Simulated 4x4 grid matching target crop region 0.24..0.77
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.53f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val rows = listOf(
                            listOf("APPLE", "BANNA", "CHERRY", "DATE"),
                            listOf("SNOW", "❄", "FIRE", "EYE"),
                            listOf("HEART", "SPADE", "CLUB", "DIAMOND"),
                            listOf("FORK", "SPOON", "WHISK", "TONGS")
                        )
                        rows.forEachIndexed { r, rowWords ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowWords.forEachIndexed { c, label ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xFFECEFE9)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (r == 1 && c == 1) {
                                            SnowflakeIcon(modifier = Modifier.size(16.dp))
                                        } else {
                                            Text(
                                                text = label,
                                                fontSize = 6.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF1F2937),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.weight(0.05f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 14.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(999.dp))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(0.18f))
                }

                // Animated green calibration overlay
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val left = leftRatio * size.width
                    val top = topRatio * size.height
                    val right = rightRatio * size.width
                    val bottom = bottomRatio * size.height
                    val rect = Rect(left, top, right, bottom)

                    val dimPath = Path().apply {
                        addRect(Rect(0f, 0f, size.width, size.height))
                        addRect(rect)
                        fillType = PathFillType.EvenOdd
                    }
                    drawPath(dimPath, Color.Black.copy(alpha = 0.5f))

                    drawRect(
                        color = Color(0xFF22C55E),
                        topLeft = Offset(left, top),
                        size = Size(right - left, bottom - top),
                        style = Stroke(width = 3.dp.toPx())
                    )

                    val handleR = 5.5.dp.toPx()
                    listOf(
                        Offset(left, top),
                        Offset(right, top),
                        Offset(left, bottom),
                        Offset(right, bottom),
                        Offset((left + right) / 2f, top),
                        Offset((left + right) / 2f, bottom),
                        Offset(left, (top + bottom) / 2f),
                        Offset(right, (top + bottom) / 2f)
                    ).forEach { center ->
                        drawCircle(Color.White, handleR, center)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimulatedOcrReviewView(
    stepIndex: Int,
    replayToken: Int,
    onBack: () -> Unit
) {
    var tiles by remember { mutableStateOf(createInitialDemoOcrTiles()) }
    var activeSuggestionHighlighted by remember { mutableStateOf(false) }

    LaunchedEffect(stepIndex, replayToken) {
        activeSuggestionHighlighted = false
        if (stepIndex == 1) {
            tiles = createInitialDemoOcrTiles()
            delay(500)
            activeSuggestionHighlighted = true
            delay(650)
            tiles = applyDemoSpellingFix(tiles)
            delay(200)
            activeSuggestionHighlighted = false
        } else {
            tiles = applyDemoSpellingFix(createInitialDemoOcrTiles())
            delay(500)
            activeSuggestionHighlighted = true
            delay(650)
            tiles = applyDemoImageFix(tiles)
            delay(200)
            activeSuggestionHighlighted = false
        }
    }

    val activeIndex = if (stepIndex == 1) 1 else 5
    val flaggedCount = tiles.count { it.isFlagged }

    Scaffold(
        containerColor = Color(0xFFF7F9FA),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Verify Words",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = Navy
                        )
                    )
                },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = AccentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF7F9FA))
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 248.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (flaggedCount > 0) {
                    "$flaggedCount possible OCR error${if (flaggedCount == 1) "" else "s"} — tap to fix"
                } else {
                    "All tiles look good!"
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (flaggedCount > 0) ErrorRed else SuccessGreen,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )

            // 4x4 simulated review grid
            Column(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tiles.chunked(4).forEachIndexed { rowIdx, rowTiles ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowTiles.forEachIndexed { colIdx, tile ->
                            val idx = rowIdx * 4 + colIdx
                            val isActive = idx == activeIndex
                            val bgColor = when {
                                tile.isFlagged -> ErrorBg
                                tile.isFixed -> SuccessBg
                                else -> Color.White
                            }
                            val borderColor = when {
                                isActive && activeSuggestionHighlighted -> AccentBlue
                                tile.isFlagged -> ErrorRed
                                tile.isFixed -> SuccessGreen
                                else -> CardBorder
                            }
                            val borderWidth = if (isActive || tile.isFlagged || tile.isFixed) 2.dp else 1.dp

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bgColor)
                                    .border(borderWidth, borderColor, RoundedCornerShape(10.dp))
                                    .padding(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (tile.isImageTile) {
                                        SnowflakeIcon(modifier = Modifier.size(34.dp))
                                    } else {
                                        AutoFittingWordText(
                                            text = tile.text,
                                            color = if (tile.isFlagged) ErrorRed else Navy,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = 0.sp
                                            ),
                                            maxFontSize = 15.sp,
                                            minFontSize = 9.sp
                                        )
                                    }
                                }
                                if (tile.isFlagged) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(ErrorRed),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = "OCR warning",
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                } else if (tile.isFixed) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(SuccessGreen),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Fixed",
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Inline simulated tile-fix action bar
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (stepIndex == 1) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = MutedText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Suggestion:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedText
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (activeSuggestionHighlighted) AccentBlue else Color(0xFFEBF2FE)
                                )
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "BANANA",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (activeSuggestionHighlighted) Color.White else AccentBlue,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = MutedText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Can't read symbol?",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedText
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (activeSuggestionHighlighted) AccentBlue else Color(0xFFEBF2FE)
                                )
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Use Image",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (activeSuggestionHighlighted) Color.White else AccentBlue,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Crisp cross-platform snowflake vector drawn on Canvas so the "Use Image" tile preview looks
 * identical across Android, iOS, Desktop, and Web without relying on system emoji fonts.
 */
@Composable
private fun SnowflakeIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.44f
        val stroke = (size.minDimension * 0.09f).coerceAtLeast(1.5f)
        val color = Color(0xFF38BDF8)

        for (i in 0 until 6) {
            val angle = i * PI / 3.0
            val end = Offset(
                x = center.x + (radius * cos(angle)).toFloat(),
                y = center.y + (radius * sin(angle)).toFloat()
            )
            drawLine(color = color, start = center, end = end, strokeWidth = stroke, cap = StrokeCap.Round)

            val branchStart = Offset(
                x = center.x + (radius * 0.58f * cos(angle)).toFloat(),
                y = center.y + (radius * 0.58f * sin(angle)).toFloat()
            )
            val branchLen = radius * 0.3f
            listOf(angle + PI / 4.0, angle - PI / 4.0).forEach { bAngle ->
                val bEnd = Offset(
                    x = branchStart.x + (branchLen * cos(bAngle)).toFloat(),
                    y = branchStart.y + (branchLen * sin(bAngle)).toFloat()
                )
                drawLine(color = color, start = branchStart, end = bEnd, strokeWidth = stroke * 0.75f, cap = StrokeCap.Round)
            }
        }
    }
}
