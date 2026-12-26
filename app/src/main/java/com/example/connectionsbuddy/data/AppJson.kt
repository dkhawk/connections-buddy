package com.example.connectionsbuddy.data

import kotlinx.serialization.json.Json

/**
 * Shared JSON configuration for multiplatform persistence.
 * `ignoreUnknownKeys` preserves backwards compatibility with legacy `calibration.json` files
 * that contained removed fields such as `ocrMode` or `geminiApiKey`.
 */
val AppJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
