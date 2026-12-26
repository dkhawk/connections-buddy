package com.example.connectionsbuddy.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import kotlin.math.abs
import com.example.connectionsbuddy.data.CalibrationData
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

internal data class OcrTextBox<T>(
    val value: T,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val centerY: Double get() = (top + bottom) / 2.0
}

/**
 * Sorts OCR elements within a single grid cell into reading order (top-to-bottom lines,
 * left-to-right within each line) using each element's own line height rather than a fixed
 * fraction of the cell height.
 *
 * This avoids flipping tightly stacked centered words like "ZEBRA" over "STRIPES" into
 * "STRIPES ZEBRA" when the wider bottom line has a smaller `left` coordinate.
 */
internal fun <T> sortCellTextBoxes(boxes: List<OcrTextBox<T>>): List<T> {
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

class OcrExtractor(private val context: Context) {

    suspend fun getImageDimensions(imageUri: Uri): Pair<Int, Int>? = withContext(Dispatchers.IO) {
        try {
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.contentResolver.openInputStream(imageUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            val rawWidth = options.outWidth
            val rawHeight = options.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) {
                return@withContext null
            }

            val orientation = context.contentResolver.openInputStream(imageUri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90,
                ExifInterface.ORIENTATION_ROTATE_270,
                ExifInterface.ORIENTATION_TRANSPOSE,
                ExifInterface.ORIENTATION_TRANSVERSE -> rawHeight to rawWidth
                else -> rawWidth to rawHeight
            }
        } catch (e: Exception) {
            Log.e("OcrExtractor", "Failed to read image dimensions", e)
            null
        }
    }

    suspend fun cropAndSaveImage(imageUri: Uri, calibrationData: CalibrationData): Uri? = withContext(Dispatchers.IO) {
        val bitmap = loadBitmap(imageUri) ?: return@withContext null
        
        val width = bitmap.width
        val height = bitmap.height
        val region = calibrationData.getCropRegionForSize(width, height)
        
        val left = (region.leftRatio * width).toInt().coerceIn(0, (width - 1).coerceAtLeast(0))
        val top = (region.topRatio * height).toInt().coerceIn(0, (height - 1).coerceAtLeast(0))
        val right = (region.rightRatio * width).toInt().coerceIn(left + 1, width)
        val bottom = (region.bottomRatio * height).toInt().coerceIn(top + 1, height)
        
        val cropWidth = right - left
        val cropHeight = bottom - top
        
        if (cropWidth <= 0 || cropHeight <= 0) {
            Log.e("OcrExtractor", "Invalid crop dimensions: width=$cropWidth, height=$cropHeight")
            return@withContext null
        }
        
        val croppedBitmap = Bitmap.createBitmap(bitmap, left, top, cropWidth, cropHeight)
        
        return@withContext try {
            val file = File(context.cacheDir, "cropped_puzzle_${UUID.randomUUID()}.png")
            FileOutputStream(file).use { out ->
                croppedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            Uri.fromFile(file)
        } catch (e: Exception) {
            Log.e("OcrExtractor", "Failed to save cropped image", e)
            null
        }
    }

    /**
     * Slices a cropped 4x4 puzzle image into 16 individual cell PNG thumbnails saved under
     * `filesDir/puzzle_cells/<batchId>/` so they survive app restarts for resumed games.
     */
    suspend fun sliceGridCells(croppedImageUri: Uri): List<String> = withContext(Dispatchers.IO) {
        val bitmap = loadBitmap(croppedImageUri) ?: return@withContext emptyList()
        val cellWidth = bitmap.width / 4
        val cellHeight = bitmap.height / 4
        if (cellWidth <= 0 || cellHeight <= 0) return@withContext emptyList()

        val batchDir = File(context.filesDir, "puzzle_cells/${UUID.randomUUID()}")
        if (!batchDir.mkdirs() && !batchDir.exists()) return@withContext emptyList()

        val paths = mutableListOf<String>()
        for (row in 0 until 4) {
            for (col in 0 until 4) {
                val index = row * 4 + col
                val rawLeft = col * cellWidth
                val rawTop = row * cellHeight
                val rawRight = if (col == 3) bitmap.width else rawLeft + cellWidth
                val rawBottom = if (row == 3) bitmap.height else rawTop + cellHeight
                val rawCell = Bitmap.createBitmap(
                    bitmap,
                    rawLeft,
                    rawTop,
                    (rawRight - rawLeft).coerceAtLeast(1),
                    (rawBottom - rawTop).coerceAtLeast(1)
                )
                val trimmed = trimOuterWhiteBorder(rawCell)
                val outFile = File(batchDir, "cell_$index.png")
                try {
                    FileOutputStream(outFile).use { out ->
                        trimmed.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    paths += outFile.absolutePath
                } catch (e: Exception) {
                    Log.e("OcrExtractor", "Failed to save cell $index image", e)
                    paths += ""
                } finally {
                    if (trimmed !== rawCell) {
                        trimmed.recycle()
                    }
                    rawCell.recycle()
                }
            }
        }
        paths
    }

    /**
     * Deletes cell thumbnail batch directories that are no longer referenced by either the
     * active OCR review flow or the saved game state.
     */
    suspend fun cleanupUnusedCellDirectories(keepPaths: Collection<String>) = withContext(Dispatchers.IO) {
        val rootDir = File(context.filesDir, "puzzle_cells")
        if (!rootDir.exists()) return@withContext
        val keepDirs = keepPaths
            .filter { it.isNotBlank() }
            .mapNotNull { File(it).parentFile?.canonicalPath }
            .toSet()
        rootDir.listFiles()?.forEach { child ->
            if (child.isDirectory && child.canonicalPath !in keepDirs) {
                child.deleteRecursively()
            }
        }
    }

    private fun trimOuterWhiteBorder(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val maxTrimX = (width * 0.12f).toInt()
        val maxTrimY = (height * 0.12f).toInt()

        fun isMostlyWhiteRow(y: Int): Boolean {
            var whiteCount = 0
            val step = (width / 32).coerceAtLeast(1)
            var samples = 0
            var x = 0
            while (x < width) {
                val pixel = bitmap.getPixel(x, y)
                if (Color.red(pixel) >= 244 && Color.green(pixel) >= 244 && Color.blue(pixel) >= 244) {
                    whiteCount++
                }
                samples++
                x += step
            }
            return samples > 0 && whiteCount.toFloat() / samples >= 0.95f
        }

        fun isMostlyWhiteCol(x: Int): Boolean {
            var whiteCount = 0
            val step = (height / 32).coerceAtLeast(1)
            var samples = 0
            var y = 0
            while (y < height) {
                val pixel = bitmap.getPixel(x, y)
                if (Color.red(pixel) >= 244 && Color.green(pixel) >= 244 && Color.blue(pixel) >= 244) {
                    whiteCount++
                }
                samples++
                y += step
            }
            return samples > 0 && whiteCount.toFloat() / samples >= 0.95f
        }

        var top = 0
        while (top < maxTrimY && isMostlyWhiteRow(top)) top++
        var bottom = height - 1
        while (bottom > height - 1 - maxTrimY && bottom > top && isMostlyWhiteRow(bottom)) bottom--
        var left = 0
        while (left < maxTrimX && isMostlyWhiteCol(left)) left++
        var right = width - 1
        while (right > width - 1 - maxTrimX && right > left && isMostlyWhiteCol(right)) right--

        val cropW = right - left + 1
        val cropH = bottom - top + 1
        if (cropW <= 0 || cropH <= 0 || (cropW == width && cropH == height)) {
            return bitmap
        }
        return Bitmap.createBitmap(bitmap, left, top, cropW, cropH)
    }

    suspend fun extractWords(imageUri: Uri): List<String> = withContext(Dispatchers.IO) {
        val croppedBitmap = loadBitmap(imageUri) ?: return@withContext emptyList()
        
        Log.d("OcrExtractor", "Starting local ML Kit extraction for CROPPED URI: $imageUri")

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val image = InputImage.fromBitmap(croppedBitmap, 0)
        
        val words = mutableListOf<String>()
        try {
            val result = recognizer.process(image).await()
            Log.d("OcrExtractor", "Full ML Kit recognized text: \n'${result.text}'")

            val allElements = result.textBlocks.flatMap { it.lines }.flatMap { it.elements }
            Log.d("OcrExtractor", "Total elements found: ${allElements.size}")

            if (allElements.isEmpty()) {
                return@withContext List(16) { "" }
            }

            // Initialize 16 buckets for our 4x4 grid
            val buckets = Array(16) { mutableListOf<com.google.mlkit.vision.text.Text.Element>() }
            
            val cellWidth = croppedBitmap.width / 4.0
            val cellHeight = croppedBitmap.height / 4.0

            for (element in allElements) {
                val box = element.boundingBox ?: continue
                
                // Calculate the centroid of the bounding box
                val centroidX = (box.left + box.right) / 2.0
                val centroidY = (box.top + box.bottom) / 2.0
                
                // Determine the grid column and row (0-indexed, max 3)
                val col = (centroidX / cellWidth).toInt().coerceIn(0, 3)
                val row = (centroidY / cellHeight).toInt().coerceIn(0, 3)
                
                val bucketIndex = row * 4 + col
                buckets[bucketIndex].add(element)
            }

            Log.d("OcrExtractor", "Assigned elements to spatial bins.")

            // Process each bucket
            for (i in 0 until 16) {
                val bucketElements = buckets[i]
                
                if (bucketElements.isEmpty()) {
                    words.add("")
                    Log.d("OcrExtractor", "Bucket $i (Row ${i/4}, Col ${i%4}): Empty")
                    continue
                }
                
                val textBoxes = bucketElements.mapNotNull { element ->
                    val box = element.boundingBox ?: return@mapNotNull null
                    OcrTextBox(element, box.left, box.top, box.right, box.bottom)
                }
                val sortedBucket = sortCellTextBoxes(textBoxes)
                
                val cellText = sortedBucket.joinToString(" ") { it.text.trim().replace("\n", " ") }
                words.add(cellText)
                Log.d("OcrExtractor", "Bucket $i (Row ${i/4}, Col ${i%4}): '$cellText'")
            }
        } catch (e: Exception) {
            Log.e("OcrExtractor", "Failed to extract text with local ML Kit", e)
        }
        
        // Ensure exactly 16 words, padding with empty strings if necessary
        while (words.size < 16) {
            words.add("")
        }
        
        words.take(16)
    }

    suspend fun extractWordsGemini(imageUri: Uri, geminiApiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val croppedBitmap = loadBitmap(imageUri) ?: return@withContext Result.failure(Exception("Failed to load image."))
        
        val model = GenerativeModel(
            modelName = "gemini-2.5-flash",
            apiKey = geminiApiKey
        )
        
        val promptText = "Extract the 16 words from this NYT Connections puzzle. Return ONLY the 16 words, comma-separated, in order from top-left to bottom-right. The extracted text should be real words. If you are unsure about a word or it is illegible, write [UNSURE]. Do not include any conversational text, markdown formatting, or extra spaces. Example output: WORD1,WORD2,[UNSURE],WORD4..."
        
        try {
            val response = model.generateContent(
                content {
                    image(croppedBitmap)
                    text(promptText)
                }
            )
            val textOutput = response.text ?: ""
            val rawWords = textOutput.split(",").map { it.trim() }
            
            val words = rawWords.toMutableList()
            while (words.size < 16) {
                words.add("")
            }
            Result.success(words.take(16))
        } catch (e: Exception) {
            Log.e("OcrExtractor", "Gemini extraction failed", e)
            Result.failure(e)
        }
    }

    private fun loadBitmap(uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
        } catch (e: Exception) {
            null
        }
    }
}
