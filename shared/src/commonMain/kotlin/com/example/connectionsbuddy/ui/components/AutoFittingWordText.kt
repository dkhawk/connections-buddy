package com.example.connectionsbuddy.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.math.floor

private data class FittedTextConfig(
    val style: TextStyle,
    val maxLines: Int,
    val softWrap: Boolean
)

/**
 * Renders a word or short phrase inside a grid card, automatically scaling and hyphenating
 * so it fits cleanly without mid-word orphan breaks (e.g., "MASSAG / E") or clipping.
 */
@Composable
fun AutoFittingWordText(
    text: String,
    color: Color,
    style: TextStyle,
    maxFontSize: TextUnit,
    minFontSize: TextUnit = 9.sp,
    modifier: Modifier = Modifier
) {
    val displayText = text.trim().uppercase()
    if (displayText.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val maxWidthPx = with(density) { maxWidth.toPx() }.let { floor(it).toInt() }.coerceAtLeast(1)
        val maxHeightPx = with(density) { maxHeight.toPx() }.let { floor(it).toInt() }.coerceAtLeast(1)

        val fitted = remember(displayText, maxWidthPx, maxHeightPx, style, maxFontSize, minFontSize) {
            val isSingleWord = displayText.none { it.isWhitespace() || it == '-' }
            val stepSp = 0.5f
            val maxSp = maxFontSize.value
            val minSp = minFontSize.value.coerceAtMost(maxSp)
            val hyphenatedBaseStyle = style.copy(
                hyphens = Hyphens.Auto,
                lineBreak = LineBreak.Heading,
                localeList = LocaleList("en-US")
            )

            fun fitsSingleLine(fontSizeSp: Float): Boolean {
                val result = textMeasurer.measure(
                    text = displayText,
                    style = style.copy(fontSize = fontSizeSp.sp, hyphens = Hyphens.None),
                    softWrap = false,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxWidthPx, maxHeight = maxHeightPx)
                )
                return !result.hasVisualOverflow
            }

            fun fitsTwoLinesCleanly(
                fontSizeSp: Float,
                candidateStyle: TextStyle,
                requireHyphenOnSplit: Boolean
            ): Boolean {
                val result = textMeasurer.measure(
                    text = displayText,
                    style = candidateStyle.copy(fontSize = fontSizeSp.sp),
                    softWrap = true,
                    maxLines = 2,
                    constraints = Constraints(maxWidth = maxWidthPx, maxHeight = maxHeightPx)
                )
                if (result.hasVisualOverflow || result.lineCount > 2) return false
                // Avoid ugly 1-character orphan lines like "MASSAG / E"
                for (line in 0 until result.lineCount) {
                    val lineLen = result.getLineEnd(line, visibleEnd = true) - result.getLineStart(line)
                    if (lineLen < 2 && displayText.length > 2) return false
                }
                // For a single unhyphenated word, reject raw mid-word breaks without a hyphen (e.g. "BOYF / RIEND")
                if (requireHyphenOnSplit && result.lineCount == 2) {
                    val line0End = result.getLineEnd(0, visibleEnd = true)
                    val line0Text = displayText.substring(0, line0End)
                    val plainLine0Width = textMeasurer.measure(
                        text = line0Text,
                        style = candidateStyle.copy(fontSize = fontSizeSp.sp, hyphens = Hyphens.None),
                        softWrap = false,
                        maxLines = 1
                    ).size.width
                    val renderedLine0Width = result.getLineRight(0) - result.getLineLeft(0)
                    // A visible hyphen adds noticeable width beyond the raw substring
                    if (renderedLine0Width <= plainLine0Width + 2f) {
                        return false
                    }
                }
                return true
            }

            fun findLargestSingleLine(floorSp: Float): Float? {
                var size = maxSp
                while (size >= floorSp - 0.01f) {
                    if (fitsSingleLine(size)) return size
                    size -= stepSp
                }
                return null
            }

            fun findLargestTwoLine(
                candidateStyle: TextStyle,
                floorSp: Float,
                requireHyphenOnSplit: Boolean
            ): Float? {
                var size = maxSp
                while (size >= floorSp - 0.01f) {
                    if (fitsTwoLinesCleanly(size, candidateStyle, requireHyphenOnSplit)) return size
                    size -= stepSp
                }
                return null
            }

            if (isSingleWord) {
                // 1) Prefer keeping the whole word on 1 line down to a comfortable floor
                val singleLineComfortFloor = (maxSp * 0.72f).coerceAtLeast(minSp)
                val singleLineSize = findLargestSingleLine(singleLineComfortFloor)
                if (singleLineSize != null) {
                    FittedTextConfig(
                        style = style.copy(
                            fontSize = singleLineSize.sp,
                            hyphens = Hyphens.None
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                } else {
                    // 2) For longer words (e.g. ULTRASOUND, INSPIRATIONAL), allow 2-line wrap ONLY if Android hyphenates it
                    val twoLineFloor = (maxSp * 0.65f).coerceAtLeast(minSp)
                    val twoLineSize = findLargestTwoLine(hyphenatedBaseStyle, twoLineFloor, requireHyphenOnSplit = true)
                    if (twoLineSize != null) {
                        FittedTextConfig(
                            style = hyphenatedBaseStyle.copy(
                                fontSize = twoLineSize.sp,
                                lineHeight = (twoLineSize * 1.15f).sp
                            ),
                            maxLines = 2,
                            softWrap = true
                        )
                    } else {
                        // 3) Final fallback: scale down on 1 line to guarantee no clipping or unhyphenated mid-word break
                        val fallbackSingle = findLargestSingleLine(minSp) ?: minSp
                        FittedTextConfig(
                            style = style.copy(
                                fontSize = fallbackSingle.sp,
                                hyphens = Hyphens.None
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            } else {
                // Multi-word or already hyphenated: wrap cleanly up to 2 lines and scale to fit
                val twoLineSize = findLargestTwoLine(hyphenatedBaseStyle, minSp, requireHyphenOnSplit = false)
                if (twoLineSize != null) {
                    FittedTextConfig(
                        style = hyphenatedBaseStyle.copy(
                            fontSize = twoLineSize.sp,
                            lineHeight = (twoLineSize * 1.15f).sp
                        ),
                        maxLines = 2,
                        softWrap = true
                    )
                } else {
                    FittedTextConfig(
                        style = hyphenatedBaseStyle.copy(
                            fontSize = minSp.sp,
                            lineHeight = (minSp * 1.15f).sp
                        ),
                        maxLines = 2,
                        softWrap = true
                    )
                }
            }
        }

        Text(
            text = displayText,
            color = color,
            style = fitted.style,
            textAlign = TextAlign.Center,
            softWrap = fitted.softWrap,
            maxLines = fitted.maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}
