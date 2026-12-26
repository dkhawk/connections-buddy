package com.example.connectionsbuddy.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
                
                // Sort elements in the bucket: top-to-bottom, then left-to-right
                // For multi-line text inside a single cell, Y matters more than X
                // We'll use a simple heuristic to sort by Y. If Y's are roughly the same, sort by X.
                val bucketRowTolerance = cellHeight / 4.0
                val sortedBucket = bucketElements.sortedWith(Comparator { e1, e2 ->
                    val yDiff = (e1.boundingBox?.top ?: 0) - (e2.boundingBox?.top ?: 0)
                    if (abs(yDiff) > bucketRowTolerance) {
                        yDiff
                    } else {
                        (e1.boundingBox?.left ?: 0) - (e2.boundingBox?.left ?: 0)
                    }
                })
                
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
