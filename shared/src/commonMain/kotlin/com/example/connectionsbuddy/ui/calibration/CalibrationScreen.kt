package com.example.connectionsbuddy.ui.calibration

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.CropRegion
import com.example.connectionsbuddy.platform.ImageDimensions
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class CropEdge {
    TOP, BOTTOM, LEFT, RIGHT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    imageRef: String,
    initialData: CalibrationData?,
    onLoadDimensions: suspend (String) -> ImageDimensions?,
    onAutoDetectRegion: (suspend (String) -> CropRegion?)? = null,
    onSave: (CropRegion, Int, Int) -> Unit,
    onCancel: () -> Unit
) {
    var imageDimensions by remember(imageRef) { mutableStateOf<Pair<Int, Int>?>(null) }
    var imageAspectRatio by remember(imageRef) { mutableStateOf<Float?>(null) }
    var hasAppliedInitialRegion by remember(imageRef) { mutableStateOf(false) }
    var isAutoDetecting by remember(imageRef) { mutableStateOf(false) }
    var autoDetectedBadge by remember(imageRef) { mutableStateOf(false) }
    var autoDetectFailed by remember(imageRef) { mutableStateOf(false) }

    var topRatio by remember(imageRef) { mutableFloatStateOf(0.2f) }
    var bottomRatio by remember(imageRef) { mutableFloatStateOf(0.8f) }
    var leftRatio by remember(imageRef) { mutableFloatStateOf(0.1f) }
    var rightRatio by remember(imageRef) { mutableFloatStateOf(0.9f) }

    val scope = rememberCoroutineScope()

    fun applyRegion(region: CropRegion) {
        topRatio = region.topRatio
        bottomRatio = region.bottomRatio
        leftRatio = region.leftRatio
        rightRatio = region.rightRatio
    }

    LaunchedEffect(imageRef) {
        val dims = onLoadDimensions(imageRef)
        if (dims != null && dims.width > 0 && dims.height > 0) {
            imageDimensions = dims.width to dims.height
            imageAspectRatio = dims.width.toFloat() / dims.height.toFloat()
        }
    }

    LaunchedEffect(imageRef, initialData, imageDimensions) {
        if (!hasAppliedInitialRegion && initialData != null && imageDimensions != null) {
            val (width, height) = imageDimensions!!
            val hasSaved = initialData.hasSavedProfileForSize(width, height)
            if (hasSaved) {
                applyRegion(initialData.getCropRegionForSize(width, height))
                autoDetectedBadge = false
            } else {
                // Start from legacy/default bounds, then immediately try auto-detecting the 4x4 grid.
                applyRegion(initialData.getCropRegionForSize(width, height))
                if (onAutoDetectRegion != null) {
                    isAutoDetecting = true
                    val detected = onAutoDetectRegion(imageRef)
                    isAutoDetecting = false
                    if (detected != null) {
                        applyRegion(detected)
                        autoDetectedBadge = true
                        autoDetectFailed = false
                    } else {
                        autoDetectFailed = true
                    }
                }
            }
            hasAppliedInitialRegion = true
        }
    }

    val isReady = hasAppliedInitialRegion && imageDimensions != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Calibrate Grid")
                        imageDimensions?.let { (width, height) ->
                            Text(
                                text = when {
                                    isAutoDetecting -> "$width × $height · Finding grid…"
                                    autoDetectedBadge -> "$width × $height · Auto-fitted"
                                    autoDetectFailed -> "$width × $height · Drag edges to fit"
                                    else -> "$width × $height"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    TextButton(onClick = onCancel) { Text("Cancel") }
                },
                actions = {
                    if (onAutoDetectRegion != null) {
                        IconButton(
                            enabled = isReady && !isAutoDetecting,
                            onClick = {
                                scope.launch {
                                    isAutoDetecting = true
                                    autoDetectFailed = false
                                    val detected = onAutoDetectRegion(imageRef)
                                    isAutoDetecting = false
                                    if (detected != null) {
                                        applyRegion(detected)
                                        autoDetectedBadge = true
                                    } else {
                                        autoDetectedBadge = false
                                        autoDetectFailed = true
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CropFree,
                                contentDescription = "Auto-fit grid"
                            )
                        }
                    }
                    TextButton(
                        enabled = isReady && !isAutoDetecting,
                        onClick = {
                            val dims = imageDimensions ?: return@TextButton
                            onSave(
                                CropRegion(
                                    topRatio = topRatio,
                                    bottomRatio = bottomRatio,
                                    leftRatio = leftRatio,
                                    rightRatio = rightRatio
                                ),
                                dims.first,
                                dims.second
                            )
                        }
                    ) {
                        Text("Save")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = if (imageAspectRatio != null) {
                    Modifier.aspectRatio(imageAspectRatio!!)
                } else {
                    Modifier.fillMaxSize()
                }
            ) {
                AsyncImage(
                    model = imageRef,
                    contentDescription = "Puzzle Screenshot",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        if (imageDimensions == null) {
                            val size = state.painter.intrinsicSize
                            if (size.width > 0 && size.height > 0) {
                                val w = size.width.toInt()
                                val h = size.height.toInt()
                                imageDimensions = w to h
                                imageAspectRatio = size.width / size.height
                            }
                        }
                    }
                )

                if (isReady && imageAspectRatio != null) {
                    // The bounding box overlay
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(imageRef) {
                                var activeEdges: Set<CropEdge> = emptySet()
                                val minSpan = 0.05f
                                val grabThreshold = 0.08f

                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        val width = size.width
                                        val height = size.height
                                        val xRatio = startOffset.x / width
                                        val yRatio = startOffset.y / height

                                        val distTop = abs(yRatio - topRatio)
                                        val distBottom = abs(yRatio - bottomRatio)
                                        val distLeft = abs(xRatio - leftRatio)
                                        val distRight = abs(xRatio - rightRatio)

                                        val selected = mutableSetOf<CropEdge>()
                                        val nearVertical = minOf(distTop, distBottom)
                                        val nearHorizontal = minOf(distLeft, distRight)

                                        if (nearVertical <= grabThreshold) {
                                            selected += if (distTop <= distBottom) CropEdge.TOP else CropEdge.BOTTOM
                                        }
                                        if (nearHorizontal <= grabThreshold) {
                                            selected += if (distLeft <= distRight) CropEdge.LEFT else CropEdge.RIGHT
                                        }
                                        if (selected.isEmpty()) {
                                            val closest = listOf(
                                                distTop to CropEdge.TOP,
                                                distBottom to CropEdge.BOTTOM,
                                                distLeft to CropEdge.LEFT,
                                                distRight to CropEdge.RIGHT
                                            ).minBy { it.first }.second
                                            selected += closest
                                        }
                                        activeEdges = selected
                                    },
                                    onDragEnd = { activeEdges = emptySet() },
                                    onDragCancel = { activeEdges = emptySet() },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val width = size.width
                                        val height = size.height
                                        val dyRatio = dragAmount.y / height
                                        val dxRatio = dragAmount.x / width

                                        if (CropEdge.TOP in activeEdges) {
                                            topRatio = (topRatio + dyRatio).coerceIn(0f, bottomRatio - minSpan)
                                        }
                                        if (CropEdge.BOTTOM in activeEdges) {
                                            bottomRatio = (bottomRatio + dyRatio).coerceIn(topRatio + minSpan, 1f)
                                        }
                                        if (CropEdge.LEFT in activeEdges) {
                                            leftRatio = (leftRatio + dxRatio).coerceIn(0f, rightRatio - minSpan)
                                        }
                                        if (CropEdge.RIGHT in activeEdges) {
                                            rightRatio = (rightRatio + dxRatio).coerceIn(leftRatio + minSpan, 1f)
                                        }
                                    }
                                )
                            }
                    ) {
                        val width = size.width
                        val height = size.height

                        val left = leftRatio * width
                        val top = topRatio * height
                        val right = rightRatio * width
                        val bottom = bottomRatio * height

                        val rect = Rect(left, top, right, bottom)

                        // Draw semi-transparent background outside the rect
                        val path = Path().apply {
                            addRect(Rect(0f, 0f, width, height))
                            addRect(rect)
                            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                        }
                        drawPath(path, Color.Black.copy(alpha = 0.5f))

                        // Draw bounding box
                        drawRect(
                            color = Color.Green,
                            topLeft = Offset(left, top),
                            size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
                            style = Stroke(width = 4.dp.toPx())
                        )

                        // Draw corner handles
                        val handleRadius = 8.dp.toPx()
                        val handleColor = Color.White
                        drawCircle(handleColor, handleRadius, Offset(left, top))
                        drawCircle(handleColor, handleRadius, Offset(right, top))
                        drawCircle(handleColor, handleRadius, Offset(left, bottom))
                        drawCircle(handleColor, handleRadius, Offset(right, bottom))

                        // Draw edge handles
                        drawCircle(handleColor, handleRadius, Offset((left + right) / 2, top))
                        drawCircle(handleColor, handleRadius, Offset((left + right) / 2, bottom))
                        drawCircle(handleColor, handleRadius, Offset(left, (top + bottom) / 2))
                        drawCircle(handleColor, handleRadius, Offset(right, (top + bottom) / 2))
                    }
                }
            }

            if (!isReady) {
                CircularProgressIndicator(color = Color.White)
            }
        }
    }
}
