package com.example.connectionsbuddy.data

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class CalibrationData(
    val topRatio: Float = 0.2f,
    val bottomRatio: Float = 0.8f,
    val leftRatio: Float = 0.1f,
    val rightRatio: Float = 0.9f,
    val ocrMode: String = "LOCAL",
    val geminiApiKey: String = ""
)
