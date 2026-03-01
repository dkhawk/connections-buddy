package com.example.connectionsbuddy.ui.calibration

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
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
import coil.compose.AsyncImage
import com.example.connectionsbuddy.data.CalibrationData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    imageUri: Uri,
    initialData: CalibrationData,
    onSave: (CalibrationData) -> Unit,
    onCancel: () -> Unit
) {
    var topRatio by remember { mutableFloatStateOf(initialData.topRatio) }
    var bottomRatio by remember { mutableFloatStateOf(initialData.bottomRatio) }
    var leftRatio by remember { mutableFloatStateOf(initialData.leftRatio) }
    var rightRatio by remember { mutableFloatStateOf(initialData.rightRatio) }
    var imageAspectRatio by remember { mutableStateOf<Float?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calibrate Grid") },
                navigationIcon = {
                    TextButton(onClick = onCancel) { Text("Cancel") }
                },
                actions = {
                    TextButton(
                        onClick = {
                            onSave(
                                CalibrationData(
                                    topRatio = topRatio,
                                    bottomRatio = bottomRatio,
                                    leftRatio = leftRatio,
                                    rightRatio = rightRatio
                                )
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
                    model = imageUri,
                    contentDescription = "Puzzle Screenshot",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        val size = state.painter.intrinsicSize
                        if (size.width > 0 && size.height > 0) {
                            imageAspectRatio = size.width / size.height
                        }
                    }
                )

                if (imageAspectRatio != null) {
                    // The bounding box overlay
                    Canvas(
                        modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val width = size.width
                            val height = size.height
                            
                            val xRatio = change.position.x / width
                            val yRatio = change.position.y / height
                            
                            // Determine which edge is being dragged based on proximity
                            val threshold = 0.1f // 10% of screen
                            val distTop = Math.abs(yRatio - topRatio)
                            val distBottom = Math.abs(yRatio - bottomRatio)
                            val distLeft = Math.abs(xRatio - leftRatio)
                            val distRight = Math.abs(xRatio - rightRatio)
                            
                            val minDist = minOf(distTop, distBottom, distLeft, distRight)
                            
                            val dyRatio = dragAmount.y / height
                            val dxRatio = dragAmount.x / width

                            if (minDist == distTop) {
                                topRatio = (topRatio + dyRatio).coerceIn(0f, bottomRatio - 0.05f)
                            } else if (minDist == distBottom) {
                                bottomRatio = (bottomRatio + dyRatio).coerceIn(topRatio + 0.05f, 1f)
                            } else if (minDist == distLeft) {
                                leftRatio = (leftRatio + dxRatio).coerceIn(0f, rightRatio - 0.05f)
                            } else if (minDist == distRight) {
                                rightRatio = (rightRatio + dxRatio).coerceIn(leftRatio + 0.05f, 1f)
                            }
                        }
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

                // Draw handles
                val handleRadius = 8.dp.toPx()
                val handleColor = Color.White
                drawCircle(handleColor, handleRadius, Offset(left, top))
                drawCircle(handleColor, handleRadius, Offset(right, top))
                drawCircle(handleColor, handleRadius, Offset(left, bottom))
                drawCircle(handleColor, handleRadius, Offset(right, bottom))
                
                // Draw edge handles
                drawCircle(handleColor, handleRadius, Offset((left+right)/2, top))
                drawCircle(handleColor, handleRadius, Offset((left+right)/2, bottom))
                drawCircle(handleColor, handleRadius, Offset(left, (top+bottom)/2))
                drawCircle(handleColor, handleRadius, Offset(right, (top+bottom)/2))
            }
                }
            }
        }
    }
}
