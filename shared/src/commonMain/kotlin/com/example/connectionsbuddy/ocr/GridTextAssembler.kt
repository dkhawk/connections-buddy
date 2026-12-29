package com.example.connectionsbuddy.ocr

import com.example.connectionsbuddy.data.CropRegion
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Platform-independent representation of a recognized OCR token with its bounding box.
 */
data class OcrTextBox<T>(
    val value: T,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val centerX: Double get() = (left + right) / 2.0
    val centerY: Double get() = (top + bottom) / 2.0
}

/**
 * Assigns OCR tokens into the 16 row-major cells of a 4x4 grid using each token's centroid.
 */
fun <T> bucketTextBoxesIntoGrid(
    boxes: List<OcrTextBox<T>>,
    imageWidth: Int,
    imageHeight: Int
): List<List<OcrTextBox<T>>> {
    val buckets = List(16) { mutableListOf<OcrTextBox<T>>() }
    if (imageWidth <= 0 || imageHeight <= 0) return buckets

    val cellWidth = imageWidth / 4.0
    val cellHeight = imageHeight / 4.0

    for (box in boxes) {
        val col = (box.centerX / cellWidth).toInt().coerceIn(0, 3)
        val row = (box.centerY / cellHeight).toInt().coerceIn(0, 3)
        buckets[row * 4 + col].add(box)
    }

    return buckets
}

/**
 * Sorts OCR elements within a single grid cell into reading order (top-to-bottom lines,
 * left-to-right within each line) using each element's own line height rather than a fixed
 * fraction of the cell height.
 *
 * This avoids flipping tightly stacked centered words like "ZEBRA" over "STRIPES" into
 * "STRIPES ZEBRA" when the wider bottom line has a smaller `left` coordinate.
 */
fun <T> sortCellTextBoxes(boxes: List<OcrTextBox<T>>): List<T> {
    if (boxes.size <= 1) return boxes.map { it.value }

    val byCenterY = boxes.sortedBy { it.centerY }
    val lines = mutableListOf<MutableList<OcrTextBox<T>>>()

    for (box in byCenterY) {
        val currentLine = lines.lastOrNull()
        if (currentLine == null) {
            lines.add(mutableListOf(box))
        } else {
            val lineCenterY = currentLine.map { it.centerY }.average()
            val lineAvgHeight = currentLine.map { it.height }.average()
            val sameLineThreshold = minOf(lineAvgHeight, box.height.toDouble()) * 0.5
            if (abs(box.centerY - lineCenterY) <= sameLineThreshold) {
                currentLine.add(box)
            } else {
                lines.add(mutableListOf(box))
            }
        }
    }

    return lines.flatMap { line -> line.sortedBy { it.left } }.map { it.value }
}

/**
 * Assembles the 16 cell strings (row-major) from raw OCR bounding boxes.
 */
fun assembleGridWords(
    boxes: List<OcrTextBox<String>>,
    imageWidth: Int,
    imageHeight: Int
): List<String> {
    if (boxes.isEmpty()) return List(16) { "" }
    return bucketTextBoxesIntoGrid(boxes, imageWidth, imageHeight).map { bucket ->
        sortCellTextBoxes(bucket)
            .joinToString(" ") { it.trim().replace("\n", " ") }
    }
}

private data class GridCellCluster(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val centerX: Double get() = (left + right) / 2.0
    val centerY: Double get() = (top + bottom) / 2.0
    val width: Int get() = (right - left).coerceAtLeast(1)
    val height: Int get() = (bottom - top).coerceAtLeast(1)
}

/**
 * Estimates a tight 4x4 puzzle [CropRegion] from OCR bounding boxes on a full screenshot.
 *
 * Designed to stay resilient against headers ("Create four groups of four!"), footers
 * ("Mistakes Remaining", Shuffle/Deselect/Submit), multi-line tiles ("ZEBRA" / "STRIPES"),
 * short outer-column words ("I", "UN"), and 1–4 missing/emoji tiles.
 *
 * Returns `null` if no plausible 4-row grid is found so callers can fall back to saved/default bounds.
 */
fun <T> detectGridCropRegion(
    boxes: List<OcrTextBox<T>>,
    imageWidth: Int,
    imageHeight: Int
): CropRegion? {
    if (boxes.size < 8 || imageWidth <= 0 || imageHeight <= 0) return null

    // 1. Filter obvious noise (tiny specks) and wide header/footer banners.
    val candidates = boxes.filter { box ->
        val w = box.right - box.left
        val h = box.bottom - box.top
        h >= imageHeight * 0.005 &&
            h <= imageHeight * 0.08 &&
            w >= imageWidth * 0.008 &&
            w <= imageWidth * 0.42
    }
    if (candidates.size < 8) return null

    // 2. Group boxes into horizontal row bands, merging vertically stacked words within a tile.
    val sortedByY = candidates.sortedBy { it.centerY }
    val rowBands = mutableListOf<MutableList<OcrTextBox<T>>>()
    for (box in sortedByY) {
        val prevBand = rowBands.lastOrNull()
        if (prevBand == null) {
            rowBands.add(mutableListOf(box))
        } else {
            val bandCenterY = prevBand.map { it.centerY }.average()
            val bandAvgHeight = prevBand.map { it.height.toDouble() }.average()
            // Allow ~2.2x line height so stacked two-line tiles stay in one row band
            // without merging separate Connections rows (whose vertical gap is typically 4–10x text height).
            val sameRowThreshold = max(bandAvgHeight, box.height.toDouble()) * 2.2
            if (abs(box.centerY - bandCenterY) <= sameRowThreshold) {
                prevBand.add(box)
            } else {
                rowBands.add(mutableListOf(box))
            }
        }
    }

    // 3. Merge horizontally overlapping/nearby tokens inside each row band into single cell clusters.
    // Allow rows with as few as 1 detected text box so emoji-heavy rows (e.g., 3 emojis + 1 word) stay intact.
    val cellClustersByRow = rowBands.mapNotNull { band ->
        val clusters = mergeIntoCells(band, imageWidth)
        if (clusters.size in 1..5) clusters else null
    }
    if (cellClustersByRow.size < 4) return null

    // 4. Score every 4-consecutive-row window to pick the most regular 4x4 grid.
    data class ScoredWindow(
        val rows: List<List<GridCellCluster>>,
        val score: Double,
        val region: CropRegion
    )

    var best: ScoredWindow? = null

    for (start in 0..cellClustersByRow.size - 4) {
        val window = cellClustersByRow.subList(start, start + 4)
        val rowCounts = window.map { it.size }
        if (rowCounts.any { it > 4 }) continue

        val rowCentersY = window.map { row -> row.map { it.centerY }.average() }
        val gaps = (0..2).map { i -> rowCentersY[i + 1] - rowCentersY[i] }
        val avgGap = gaps.average()
        if (avgGap < imageHeight * 0.04 || avgGap > imageHeight * 0.25) continue

        val maxGapDeviation = gaps.maxOf { abs(it - avgGap) } / avgGap
        if (maxGapDeviation > 0.30) continue

        val allCells = window.flatten()
        val cellCount = allCells.size
        if (cellCount < 10) continue

        // Estimate the 4 column centers from all cells in this window using 1D binning.
        val colSpacing = estimateColumnSpacing(allCells, imageWidth) ?: continue
        val minCenterX = allCells.minOf { it.centerX }
        val maxCenterX = allCells.maxOf { it.centerX }
        val gridWidth = (maxCenterX - minCenterX) + colSpacing
        val gridHeight = (rowCentersY.last() - rowCentersY.first()) + avgGap

        // Ensure inferred region spans a reasonable Connections grid proportion.
        if (gridWidth < imageWidth * 0.45 || gridWidth > imageWidth * 1.08) continue
        val aspect = gridWidth / gridHeight
        if (aspect < 0.55 || aspect > 2.2) continue

        // Derive symmetric padded bounds around row/column centers so short outer words
        // (e.g., "I", "UN") expand cleanly to cover the full tile card.
        val padX = colSpacing * 0.52
        val padY = avgGap * 0.52
        val leftPx = (minCenterX - padX).coerceIn(0.0, imageWidth.toDouble())
        val rightPx = (maxCenterX + padX).coerceIn(leftPx + 1.0, imageWidth.toDouble())
        val topPx = (rowCentersY.first() - padY).coerceIn(0.0, imageHeight.toDouble())
        val bottomPx = (rowCentersY.last() + padY).coerceIn(topPx + 1.0, imageHeight.toDouble())

        // Reward full 4x4 coverage (16 cells) and regular vertical spacing.
        val regularityScore = (1.0 - maxGapDeviation) * 40.0
        val coverageScore = cellCount * 6.0
        val balanceBonus = if (rowCounts.all { it == 4 }) 20.0 else 0.0
        // Slight penalty if outer-edge words didn't fill close to the full width
        val edgeWidthBonus = (min(rightPx - leftPx, imageWidth.toDouble()) / imageWidth.toDouble()) * 8.0
        val totalScore = regularityScore + coverageScore + balanceBonus + edgeWidthBonus

        val region = CropRegion(
            topRatio = (topPx / imageHeight).toFloat().coerceIn(0f, 1f),
            bottomRatio = (bottomPx / imageHeight).toFloat().coerceIn(0f, 1f),
            leftRatio = (leftPx / imageWidth).toFloat().coerceIn(0f, 1f),
            rightRatio = (rightPx / imageWidth).toFloat().coerceIn(0f, 1f)
        )

        if (best == null || totalScore > best.score) {
            best = ScoredWindow(window, totalScore, region)
        }
    }

    return best?.region
}

private fun <T> mergeIntoCells(
    band: List<OcrTextBox<T>>,
    imageWidth: Int
): List<GridCellCluster> {
    val sorted = band.sortedBy { it.left }
    val clusters = mutableListOf<GridCellCluster>()
    val horizontalMergeGap = imageWidth * 0.025

    for (box in sorted) {
        val last = clusters.lastOrNull()
        val overlapsOrClose = last != null &&
            box.left <= last.right + horizontalMergeGap &&
            // Never merge across more than a single tile width (~24% of grid width).
            (max(last.right, box.right) - min(last.left, box.left)) <= imageWidth * 0.24
        if (last != null && overlapsOrClose) {
            clusters[clusters.lastIndex] = GridCellCluster(
                left = min(last.left, box.left),
                top = min(last.top, box.top),
                right = max(last.right, box.right),
                bottom = max(last.bottom, box.bottom)
            )
        } else {
            clusters.add(GridCellCluster(box.left, box.top, box.right, box.bottom))
        }
    }
    return clusters
}

private fun estimateColumnSpacing(
    cells: List<GridCellCluster>,
    imageWidth: Int
): Double? {
    // Cluster cell X-centers into up to 4 column centers.
    val sortedX = cells.map { it.centerX }.sorted()
    val columnGroups = mutableListOf<MutableList<Double>>()
    val sameColumnThreshold = imageWidth * 0.11

    for (cx in sortedX) {
        val lastGroup = columnGroups.lastOrNull()
        if (lastGroup != null && abs(cx - lastGroup.average()) <= sameColumnThreshold) {
            lastGroup.add(cx)
        } else {
            columnGroups.add(mutableListOf(cx))
        }
    }

    if (columnGroups.size < 3 || columnGroups.size > 4) return null
    val colCenters = columnGroups.map { it.average() }
    val colGaps = (0 until colCenters.lastIndex).map { colCenters[it + 1] - colCenters[it] }
    if (colGaps.any { it <= imageWidth * 0.08 }) return null

    // For a 4-column grid, average gap gives accurate tile pitch even if one inner word is slightly off.
    val avgColGap = colGaps.average()
    val maxColDev = colGaps.maxOf { abs(it - avgColGap) } / avgColGap
    if (maxColDev > 0.35) return null
    return avgColGap
}
