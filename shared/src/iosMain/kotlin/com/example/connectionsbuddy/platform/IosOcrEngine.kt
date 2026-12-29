@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.example.connectionsbuddy.platform

import com.example.connectionsbuddy.data.CalibrationData
import com.example.connectionsbuddy.data.CropRegion
import com.example.connectionsbuddy.ocr.OcrTextBox
import com.example.connectionsbuddy.ocr.assembleGridWords
import com.example.connectionsbuddy.ocr.detectGridCropRegion
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.useContents
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGImageCreateWithImageInRect
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageOrientation
import platform.UIKit.UIImagePNGRepresentation
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRecognizeTextRequest
import platform.Vision.VNRecognizedText
import platform.Vision.VNRecognizedTextObservation
import platform.Vision.VNRequestTextRecognitionLevelAccurate
import platform.Vision.VNRequestTextRecognitionLevelFast

/**
 * Native iOS implementation of [OcrEngine] using Apple Vision (`VNRecognizeTextRequest`)
 * and CoreGraphics / UIKit for lossless PNG cropping and 4x4 cell slicing.
 */
class IosOcrEngine : OcrEngine {

    private val documentsDir: String = (
        NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
            .firstOrNull() as? String
        ) ?: ""

    private val cellsRootDir: String = "$documentsDir/cells"

    override suspend fun getImageDimensions(imageRef: String): ImageDimensions? =
        withContext(Dispatchers.IO) {
            val image = loadUprightImage(imageRef) ?: return@withContext null
            val cgImage = image.CGImage
            if (cgImage != null) {
                val width = CGImageGetWidth(cgImage).toInt()
                val height = CGImageGetHeight(cgImage).toInt()
                if (width > 0 && height > 0) return@withContext ImageDimensions(width, height)
            }
            val (w, h) = image.size.useContents { (width * image.scale).toInt() to (height * image.scale).toInt() }
            if (w > 0 && h > 0) ImageDimensions(w, h) else null
        }

    override suspend fun detectGridRegion(imageRef: String): CropRegion? =
        withContext(Dispatchers.IO) {
            val image = loadUprightImage(imageRef) ?: return@withContext null
            val cgImage = image.CGImage ?: return@withContext null
            val width = CGImageGetWidth(cgImage).toInt()
            val height = CGImageGetHeight(cgImage).toInt()
            if (width <= 0 || height <= 0) return@withContext null

            val results = performTextRecognition(cgImage, VNRequestTextRecognitionLevelAccurate, cpuOnly = false)
                ?: performTextRecognition(cgImage, VNRequestTextRecognitionLevelAccurate, cpuOnly = true)
                ?: performTextRecognition(cgImage, VNRequestTextRecognitionLevelFast, cpuOnly = true)
                ?: return@withContext null

            val boxes = results.mapNotNull { rawObs ->
                val observation = rawObs as? VNRecognizedTextObservation ?: return@mapNotNull null
                val topCandidate = observation.topCandidates(1u).firstOrNull() as? VNRecognizedText
                    ?: return@mapNotNull null
                val text = topCandidate.string.trim()
                if (text.isEmpty()) return@mapNotNull null

                val (left, top, right, bottom) = observation.boundingBox.useContents {
                    listOf(
                        (origin.x * width).toInt(),
                        ((1.0 - (origin.y + size.height)) * height).toInt(),
                        ((origin.x + size.width) * width).toInt(),
                        ((1.0 - origin.y) * height).toInt()
                    )
                }
                OcrTextBox(text, left, top, right, bottom)
            }
            detectGridCropRegion(boxes, width, height)
        }

    override suspend fun cropAndSaveImage(
        imageRef: String,
        calibrationData: CalibrationData
    ): String? = withContext(Dispatchers.IO) {
        val image = loadUprightImage(imageRef) ?: return@withContext null
        val cgImage = image.CGImage ?: return@withContext null
        val width = CGImageGetWidth(cgImage).toInt()
        val height = CGImageGetHeight(cgImage).toInt()
        if (width <= 0 || height <= 0) return@withContext null

        val region = calibrationData.getCropRegionForSize(width, height)
        val x = (region.leftRatio.coerceIn(0f, 1f) * width).toDouble()
        val y = (region.topRatio.coerceIn(0f, 1f) * height).toDouble()
        val cropW = ((region.rightRatio.coerceIn(0f, 1f) - region.leftRatio.coerceIn(0f, 1f)) * width)
            .toDouble()
            .coerceAtLeast(1.0)
        val cropH = ((region.bottomRatio.coerceIn(0f, 1f) - region.topRatio.coerceIn(0f, 1f)) * height)
            .toDouble()
            .coerceAtLeast(1.0)

        val croppedRef = CGImageCreateWithImageInRect(
            cgImage,
            CGRectMake(x, y, cropW, cropH)
        ) ?: return@withContext null

        try {
            val fm = NSFileManager.defaultManager
            if (documentsDir.isNotBlank() && !fm.fileExistsAtPath(documentsDir)) {
                fm.createDirectoryAtPath(
                    path = documentsDir,
                    withIntermediateDirectories = true,
                    attributes = null,
                    error = null
                )
            }
            val croppedImage = UIImage.imageWithCGImage(croppedRef)
            val pngData = UIImagePNGRepresentation(croppedImage) ?: return@withContext null
            val outPath = "$documentsDir/cropped_grid.png"
            val written = pngData.writeToFile(outPath, atomically = true)
            if (written) NSURL.fileURLWithPath(outPath).absoluteString else null
        } finally {
            CGImageRelease(croppedRef)
        }
    }

    override suspend fun sliceGridCells(croppedImageRef: String): List<String> =
        withContext(Dispatchers.IO) {
            val image = loadUprightImage(croppedImageRef) ?: return@withContext List(16) { "" }
            val cgImage = image.CGImage ?: return@withContext List(16) { "" }
            val width = CGImageGetWidth(cgImage).toDouble()
            val height = CGImageGetHeight(cgImage).toDouble()
            if (width <= 0.0 || height <= 0.0) return@withContext List(16) { "" }

            val sessionDir = "$cellsRootDir/${(NSDate().timeIntervalSince1970 * 1000.0).toLong()}"
            NSFileManager.defaultManager.createDirectoryAtPath(
                path = sessionDir,
                withIntermediateDirectories = true,
                attributes = null,
                error = null
            )

            val cellW = width / 4.0
            val cellH = height / 4.0
            val paths = mutableListOf<String>()

            for (row in 0 until 4) {
                for (col in 0 until 4) {
                    val cellRect = CGRectMake(col * cellW, row * cellH, cellW, cellH)
                    val cellCg = CGImageCreateWithImageInRect(cgImage, cellRect)
                    if (cellCg == null) {
                        paths.add("")
                        continue
                    }
                    try {
                        val cellImage = UIImage.imageWithCGImage(cellCg)
                        val pngData = UIImagePNGRepresentation(cellImage)
                        val cellPath = "$sessionDir/cell_${row * 4 + col}.png"
                        if (pngData != null && pngData.writeToFile(cellPath, atomically = true)) {
                            paths.add(NSURL.fileURLWithPath(cellPath).absoluteString ?: "")
                        } else {
                            paths.add("")
                        }
                    } finally {
                        CGImageRelease(cellCg)
                    }
                }
            }
            paths
        }

    override suspend fun cleanupUnusedCellDirectories(keepPaths: Collection<String>) {
        withContext(Dispatchers.IO) {
            val fm = NSFileManager.defaultManager
            if (!fm.fileExistsAtPath(cellsRootDir)) return@withContext

            val keepDirs = keepPaths
                .mapNotNull { resolveFilePath(it) }
                .mapNotNull { path ->
                    val lastSlash = path.lastIndexOf('/')
                    if (lastSlash > 0) path.substring(0, lastSlash) else null
                }
                .toSet()

            val entries = fm.contentsOfDirectoryAtPath(cellsRootDir, null) ?: return@withContext
            entries.forEach { entry ->
                val name = entry as? String ?: return@forEach
                val fullPath = "$cellsRootDir/$name"
                if (fullPath !in keepDirs) {
                    fm.removeItemAtPath(fullPath, null)
                }
            }
        }
    }

    override suspend fun extractWords(croppedImageRef: String): List<String> =
        withContext(Dispatchers.IO) {
            val image = loadUprightImage(croppedImageRef) ?: return@withContext List(16) { "" }
            val cgImage = image.CGImage ?: return@withContext List(16) { "" }
            val width = CGImageGetWidth(cgImage).toInt()
            val height = CGImageGetHeight(cgImage).toInt()
            if (width <= 0 || height <= 0) return@withContext List(16) { "" }

            val results = performTextRecognition(cgImage, VNRequestTextRecognitionLevelAccurate, cpuOnly = false)
                ?: performTextRecognition(cgImage, VNRequestTextRecognitionLevelAccurate, cpuOnly = true)
                ?: performTextRecognition(cgImage, VNRequestTextRecognitionLevelFast, cpuOnly = true)
                ?: return@withContext List(16) { "" }

            val boxes = mutableListOf<OcrTextBox<String>>()

            results.forEach { rawObs ->
                val observation = rawObs as? VNRecognizedTextObservation ?: return@forEach
                val topCandidate = observation.topCandidates(1u).firstOrNull() as? VNRecognizedText
                    ?: return@forEach
                val text = topCandidate.string.trim()
                if (text.isEmpty()) return@forEach

                // Apple Vision boundingBox is normalized with origin at BOTTOM-LEFT.
                val rect = observation.boundingBox
                val (left, top, right, bottom) = rect.useContents {
                    val l = (origin.x * width).toInt()
                    val r = ((origin.x + size.width) * width).toInt()
                    val t = ((1.0 - (origin.y + size.height)) * height).toInt()
                    val b = ((1.0 - origin.y) * height).toInt()
                    listOf(l, t, r, b)
                }

                boxes.add(
                    OcrTextBox(
                        value = text,
                        left = left,
                        top = top,
                        right = right,
                        bottom = bottom
                    )
                )
            }

            assembleGridWords(boxes, width, height)
        }

    private fun performTextRecognition(
        cgImage: CGImageRef,
        level: Long,
        cpuOnly: Boolean
    ): List<*>? = memScoped {
        val request = VNRecognizeTextRequest()
        request.recognitionLevel = level
        request.usesLanguageCorrection = false
        request.usesCPUOnly = cpuOnly

        val errorPtr = alloc<ObjCObjectVar<NSError?>>()
        val handler = VNImageRequestHandler(cGImage = cgImage, options = emptyMap<Any?, Any?>())
        val performed = handler.performRequests(listOf(request), error = errorPtr.ptr)
        val results = request.results
        if (performed && !results.isNullOrEmpty()) {
            results
        } else {
            null
        }
    }

    private fun resolveFilePath(imageRef: String): String? {
        if (imageRef.isBlank()) return null
        return if (imageRef.startsWith("file://")) {
            NSURL.URLWithString(imageRef)?.path
        } else {
            imageRef
        }
    }

    private fun loadUprightImage(imageRef: String): UIImage? {
        val path = resolveFilePath(imageRef) ?: return null
        val image = UIImage.imageWithContentsOfFile(path) ?: return null
        if (image.imageOrientation == UIImageOrientation.UIImageOrientationUp) {
            return image
        }
        return normalizeOrientation(image)
    }

    private fun normalizeOrientation(image: UIImage): UIImage {
        val size = image.size
        UIGraphicsBeginImageContextWithOptions(size, false, 1.0)
        val drawRect = size.useContents { CGRectMake(0.0, 0.0, width, height) }
        image.drawInRect(drawRect)
        val normalized = UIGraphicsGetImageFromCurrentImageContext()
        UIGraphicsEndImageContext()
        return normalized ?: image
    }
}
