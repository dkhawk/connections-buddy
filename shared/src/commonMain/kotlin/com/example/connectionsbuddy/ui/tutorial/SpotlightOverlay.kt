package com.example.connectionsbuddy.ui.tutorial

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val ScrimColor = Color(0xFF0F172A).copy(alpha = 0.72f)
private val HighlightRingColor = Color(0xFF93C5FD)
private val CalloutNavy = Color(0xFF1A365D)
private val CalloutMuted = Color(0xFF475569)
private val CalloutAccent = Color(0xFF6A9BF1)
private val CalloutBorder = Color(0xFFDBEAFE)

/**
 * Tracks root-relative bounds of UI elements tagged with [tutorialTarget] so [SpotlightOverlay]
 * can cut a spotlight window and point a callout arrow directly at them.
 */
class TutorialTargetRegistry {
    private val targets = mutableStateMapOf<String, Rect>()

    fun update(id: String, bounds: Rect) {
        if (!bounds.isEmpty) {
            targets[id] = bounds
        }
    }

    fun get(id: String?): Rect? = if (id != null) targets[id] else null
}

@Composable
fun rememberTutorialTargetRegistry(): TutorialTargetRegistry = remember { TutorialTargetRegistry() }

/**
 * Registers this composable's root bounds under [id] when [registry] is non-null.
 */
fun Modifier.tutorialTarget(registry: TutorialTargetRegistry?, id: String): Modifier {
    if (registry == null) return this
    return this.onGloballyPositioned { coords ->
        registry.update(id, coords.boundsInRoot())
    }
}

/**
 * Preferred vertical placement for a [SpotlightOverlay] callout card.
 */
enum class CalloutPlacement {
    AUTO,
    TOP,
    BOTTOM,
    CENTER
}

/**
 * Describes one coach-mark step in a [SpotlightOverlay] tour.
 */
data class TutorialStepSpec(
    val targetId: String?,
    val title: String,
    val description: String,
    val primaryLabel: String = "Next",
    val footerNote: String? = null,
    val spotlightPaddingDp: Float = 8f,
    val placement: CalloutPlacement = CalloutPlacement.AUTO,
    val dimBackground: Boolean = true,
    val allowBackgroundInteraction: Boolean = false
)

/**
 * Full-screen dimmed overlay with an animated rounded spotlight cutout and a callout popup card
 * whose triangular arrow points directly at the highlighted element.
 */
@Composable
fun SpotlightOverlay(
    step: TutorialStepSpec,
    stepIndex: Int,
    totalSteps: Int,
    registry: TutorialTargetRegistry,
    onNext: () -> Unit,
    onBack: (() -> Unit)? = null,
    onSkip: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val rawTarget = registry.get(step.targetId)
    val padPx = with(density) { step.spotlightPaddingDp.dp.toPx() }
    val cornerRadiusPx = with(density) { 16.dp.toPx() }
    val arrowHeightDp = 12.dp
    val arrowHalfWidthDp = 11.dp
    val gapDp = 10.dp
    val sideMarginDp = 16.dp

    val hasTarget = rawTarget != null && !rawTarget.isEmpty

    // Smoothly animate spotlight cutout between targets.
    val targetLeft by animateFloatAsState(
        targetValue = (rawTarget?.left ?: 0f) - padPx,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "spotlightLeft"
    )
    val targetTop by animateFloatAsState(
        targetValue = (rawTarget?.top ?: 0f) - padPx,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "spotlightTop"
    )
    val targetRight by animateFloatAsState(
        targetValue = (rawTarget?.right ?: 0f) + padPx,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "spotlightRight"
    )
    val targetBottom by animateFloatAsState(
        targetValue = (rawTarget?.bottom ?: 0f) + padPx,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "spotlightBottom"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (step.allowBackgroundInteraction) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { /* Absorb stray taps behind overlay */ }
                    }
                }
            )
    ) {
        val overlayWidthPx = with(density) { maxWidth.toPx() }
        val overlayHeightPx = with(density) { maxHeight.toPx() }
        val rootOffset = remember { mutableStateMapOf<String, Offset>() }

        // Dimmed scrim with transparent spotlight cutout
        if (step.dimBackground) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        val origin = coords.boundsInRoot().topLeft
                        rootOffset["origin"] = origin
                    }
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            ) {
                drawRect(color = ScrimColor)
                if (hasTarget) {
                    val origin = rootOffset["origin"] ?: Offset.Zero
                    val left = (targetLeft - origin.x).coerceAtLeast(0f)
                    val top = (targetTop - origin.y).coerceAtLeast(0f)
                    val right = (targetRight - origin.x).coerceAtMost(size.width)
                    val bottom = (targetBottom - origin.y).coerceAtMost(size.height)
                    if (right > left && bottom > top) {
                        val topLeft = Offset(left, top)
                        val cutoutSize = Size(right - left, bottom - top)
                        drawRoundRect(
                            color = Color.Transparent,
                            topLeft = topLeft,
                            size = cutoutSize,
                            cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                            blendMode = BlendMode.Clear
                        )
                        drawRoundRect(
                            color = HighlightRingColor,
                            topLeft = topLeft,
                            size = cutoutSize,
                            cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }
            }
        }

        val origin = rootOffset["origin"] ?: Offset.Zero
        val localTop = (targetTop - origin.y).coerceAtLeast(0f)
        val localBottom = (targetBottom - origin.y).coerceAtMost(overlayHeightPx)
        val localCenterX = ((targetLeft + targetRight) / 2f) - origin.x

        val spaceBelow = overlayHeightPx - localBottom
        val spaceAbove = localTop
        val placeBelow = when (step.placement) {
            CalloutPlacement.TOP -> true
            CalloutPlacement.BOTTOM -> false
            CalloutPlacement.CENTER -> false
            CalloutPlacement.AUTO -> hasTarget && (spaceBelow >= spaceAbove)
        }

        val arrowHeightPx = with(density) { arrowHeightDp.toPx() }
        val gapPx = with(density) { gapDp.toPx() }
        val sideMarginPx = with(density) { sideMarginDp.toPx() }
        val cardWidthPx = (overlayWidthPx - sideMarginPx * 2f).coerceAtMost(with(density) { 420.dp.toPx() })
        val cardLeftPx = ((overlayWidthPx - cardWidthPx) / 2f).coerceAtLeast(sideMarginPx)

        val cardModifier = when {
            step.placement == CalloutPlacement.BOTTOM && !hasTarget -> {
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = sideMarginDp, vertical = 16.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            }
            step.placement == CalloutPlacement.TOP && !hasTarget -> {
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = sideMarginDp, vertical = 20.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            }
            !hasTarget || step.placement == CalloutPlacement.CENTER -> {
                Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = sideMarginDp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            }
            placeBelow -> {
                val yPx = (localBottom + gapPx).coerceIn(
                    with(density) { 24.dp.toPx() },
                    (overlayHeightPx - with(density) { 180.dp.toPx() }).coerceAtLeast(0f)
                )
                Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, yPx.roundToInt()) }
                    .padding(horizontal = sideMarginDp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            }
            else -> {
                val bottomOffsetPx = (overlayHeightPx - localTop + gapPx).coerceIn(
                    with(density) { 24.dp.toPx() },
                    (overlayHeightPx - with(density) { 180.dp.toPx() }).coerceAtLeast(0f)
                )
                Modifier
                    .align(Alignment.BottomCenter)
                    .offset { IntOffset(0, -bottomOffsetPx.roundToInt()) }
                    .padding(horizontal = sideMarginDp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            }
        }

        Column(
            modifier = cardModifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (hasTarget && placeBelow) {
                PointerTriangle(
                    pointsUp = true,
                    arrowXInCard = (localCenterX - cardLeftPx),
                    cardWidthPx = cardWidthPx,
                    heightDp = arrowHeightDp,
                    halfWidthDp = arrowHalfWidthDp
                )
            }

            CalloutCard(
                step = step,
                stepIndex = stepIndex,
                totalSteps = totalSteps,
                onNext = onNext,
                onBack = onBack,
                onSkip = onSkip,
                secondaryActionLabel = secondaryActionLabel,
                onSecondaryAction = onSecondaryAction
            )

            if (hasTarget && !placeBelow) {
                PointerTriangle(
                    pointsUp = false,
                    arrowXInCard = (localCenterX - cardLeftPx),
                    cardWidthPx = cardWidthPx,
                    heightDp = arrowHeightDp,
                    halfWidthDp = arrowHalfWidthDp
                )
            }
        }
    }
}

@Composable
private fun PointerTriangle(
    pointsUp: Boolean,
    arrowXInCard: Float,
    cardWidthPx: Float,
    heightDp: androidx.compose.ui.unit.Dp,
    halfWidthDp: androidx.compose.ui.unit.Dp
) {
    val density = LocalDensity.current
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp)
    ) {
        val halfW = with(density) { halfWidthDp.toPx() }
        val minX = with(density) { 24.dp.toPx() } + halfW
        val maxX = (size.width - with(density) { 24.dp.toPx() } - halfW).coerceAtLeast(minX)
        val clampedX = arrowXInCard.coerceIn(minX, maxX)

        val path = Path().apply {
            if (pointsUp) {
                moveTo(clampedX, 0f)
                lineTo(clampedX - halfW, size.height)
                lineTo(clampedX + halfW, size.height)
            } else {
                moveTo(clampedX - halfW, 0f)
                lineTo(clampedX + halfW, 0f)
                lineTo(clampedX, size.height)
            }
            close()
        }
        drawPath(path = path, color = Color.White)
    }
}

@Composable
private fun CalloutCard(
    step: TutorialStepSpec,
    stepIndex: Int,
    totalSteps: Int,
    onNext: () -> Unit,
    onBack: (() -> Unit)?,
    onSkip: () -> Unit,
    secondaryActionLabel: String?,
    onSecondaryAction: (() -> Unit)?
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, CalloutBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFFEBF2FE), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${stepIndex + 1} / $totalSteps",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = CalloutAccent,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.height(30.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = CalloutMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            Text(
                text = step.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = CalloutNavy,
                    fontWeight = FontWeight.ExtraBold
                )
            )

            Text(
                text = step.description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = CalloutMuted,
                    lineHeight = 19.sp,
                    fontSize = 13.5.sp
                )
            )

            if (!step.footerNote.isNullOrBlank()) {
                Text(
                    text = step.footerNote,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = CalloutMuted.copy(alpha = 0.75f)
                    )
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onBack != null) {
                        TextButton(onClick = onBack) {
                            Text(
                                text = "Back",
                                color = CalloutMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        TextButton(onClick = onSecondaryAction) {
                            Text(
                                text = secondaryActionLabel,
                                color = CalloutAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Button(
                    onClick = onNext,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CalloutAccent,
                        contentColor = Color.White
                    )
                ) {
                    Text(step.primaryLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
