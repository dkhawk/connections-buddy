@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.example.connectionsbuddy.platform

import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.Foundation.NSMakeRange
import platform.Foundation.NSNotFound
import platform.Foundation.NSThread
import platform.UIKit.UITextChecker

/**
 * Offline iOS spell checker using Apple's built-in `UITextChecker`.
 */
class IosWordChecker : WordChecker {

    private companion object {
        const val MAX_SUGGESTIONS = 3
        const val LANGUAGE = "en_US"
    }

    override suspend fun validateWords(
        words: List<String>,
        skipIndices: Set<Int>
    ): Map<Int, WordValidationIssue> =
        if (NSThread.isMainThread) {
            validateWordsOnMain(words, skipIndices)
        } else {
            withContext(Dispatchers.Main) {
                validateWordsOnMain(words, skipIndices)
            }
        }

    private fun validateWordsOnMain(
        words: List<String>,
        skipIndices: Set<Int>
    ): Map<Int, WordValidationIssue> {
        val checker = UITextChecker()
        val issues = mutableMapOf<Int, WordValidationIssue>()

        words.forEachIndexed { index, raw ->
            if (index in skipIndices) return@forEachIndexed
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                issues[index] = WordValidationIssue(index, raw, emptyList())
                return@forEachIndexed
            }

            val tokens = trimmed.split(Regex("[\\s\\-/]+"))
                .map { it.trim { ch -> !ch.isLetter() } }
                .filter { it.length >= 2 && it.all { ch -> ch.isLetter() } }

            val suggestions = mutableListOf<String>()
            var hasMisspelling = false

            for (token in tokens) {
                val lowercase = token.lowercase()
                val fullRange = NSMakeRange(0u, lowercase.length.toULong())
                val misspelled = checker.rangeOfMisspelledWordInString(
                    stringToCheck = lowercase,
                    range = fullRange,
                    startingAt = 0,
                    wrap = false,
                    language = LANGUAGE
                )

                val isMisspelled = misspelled.useContents { location } != NSNotFound.toULong()
                if (isMisspelled) {
                    hasMisspelling = true
                    val guesses = checker.guessesForWordRange(
                        range = misspelled,
                        inString = lowercase,
                        language = LANGUAGE
                    )
                    guesses?.take(MAX_SUGGESTIONS)?.forEach { rawGuess ->
                        val guess = (rawGuess as? String)?.trim().orEmpty()
                        if (guess.isNotEmpty()) {
                            suggestions += guess.uppercase()
                        }
                    }
                }
            }

            if (hasMisspelling) {
                issues[index] = WordValidationIssue(
                    index = index,
                    originalWord = raw,
                    suggestions = suggestions.distinct().take(MAX_SUGGESTIONS)
                )
            }
        }

        return issues
    }
}
