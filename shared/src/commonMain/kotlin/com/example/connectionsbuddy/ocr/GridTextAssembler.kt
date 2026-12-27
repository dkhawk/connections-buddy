package com.example.connectionsbuddy.ocr

import kotlin.math.abs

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
