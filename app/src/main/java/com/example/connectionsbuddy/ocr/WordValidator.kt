package com.example.connectionsbuddy.ocr

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.textservice.SentenceSuggestionsInfo
import android.view.textservice.SpellCheckerSession
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import android.view.textservice.TextServicesManager
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class WordValidationIssue(
    val index: Int,
    val originalWord: String,
    val suggestions: List<String>
)

/**
 * Validates extracted OCR words using Android's built-in system spell checker service.
 * Returns a map from word index to [WordValidationIssue] for words that look empty or misspelled.
 */
object WordValidator {

    private const val VALIDATION_TIMEOUT_MS = 3_000L
    private const val MAX_SUGGESTIONS = 3

    internal fun isSuspiciousAttributes(attributes: Int): Boolean {
        val inDictionary = (attributes and SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY) != 0
        val looksLikeTypo = (attributes and SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO) != 0
        return looksLikeTypo || !inDictionary
    }

    suspend fun validateWords(
        context: Context,
        words: List<String>,
        skipIndices: Set<Int> = emptySet()
    ): Map<Int, WordValidationIssue> {
        val issues = mutableMapOf<Int, WordValidationIssue>()
        val tokensToCheck = mutableListOf<Pair<Int, String>>()

        words.forEachIndexed { index, raw ->
            if (index in skipIndices) return@forEachIndexed
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                issues[index] = WordValidationIssue(index, raw, emptyList())
                return@forEachIndexed
            }

            // Check each alphabetic token in lowercase so spell checkers don't skip ALL-CAPS words
            // as acronyms (e.g., "CLOCKVWISE" -> "clockvwise").
            val tokens = trimmed.split(Regex("[\\s\\-/]+"))
                .map { it.trim { ch -> !ch.isLetter() } }
                .filter { it.length >= 2 && it.all { ch -> ch.isLetter() } }

            tokens.forEach { token ->
                tokensToCheck += index to token.lowercase(Locale.US)
            }
        }

        if (tokensToCheck.isEmpty()) return issues

        val spellIssues = withTimeoutOrNull(VALIDATION_TIMEOUT_MS) {
            querySystemSpellChecker(context, tokensToCheck)
        } ?: emptyMap()

        spellIssues.forEach { (index, suggestions) ->
            val existing = issues[index]
            if (existing == null) {
                issues[index] = WordValidationIssue(
                    index = index,
                    originalWord = words.getOrElse(index) { "" },
                    suggestions = suggestions
                )
            } else {
                issues[index] = existing.copy(
                    suggestions = (existing.suggestions + suggestions).distinct().take(MAX_SUGGESTIONS)
                )
            }
        }

        return issues
    }

    private suspend fun querySystemSpellChecker(
        context: Context,
        tokensToCheck: List<Pair<Int, String>>
    ): Map<Int, List<String>> = suspendCancellableCoroutine { continuation ->
        val mainHandler = Handler(Looper.getMainLooper())
        var session: SpellCheckerSession? = null
        var resumed = false

        fun finish(result: Map<Int, List<String>>) {
            if (!resumed) {
                resumed = true
                try {
                    session?.close()
                } catch (_: Exception) {
                }
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }
        }

        continuation.invokeOnCancellation {
            mainHandler.post {
                try {
                    session?.close()
                } catch (_: Exception) {
                }
            }
        }

        mainHandler.post {
            try {
                val manager = context.getSystemService(Context.TEXT_SERVICES_MANAGER_SERVICE) as? TextServicesManager
                if (manager == null) {
                    finish(emptyMap())
                    return@post
                }

                val listener = object : SpellCheckerSession.SpellCheckerSessionListener {
                    override fun onGetSuggestions(results: Array<out SuggestionsInfo>?) {
                        // Not used when calling getSentenceSuggestions
                    }

                    override fun onGetSentenceSuggestions(results: Array<out SentenceSuggestionsInfo>?) {
                        val flagged = mutableMapOf<Int, MutableList<String>>()
                        results?.forEachIndexed { idx, sentenceInfo ->
                            if (idx >= tokensToCheck.size) return@forEachIndexed
                            val wordIndex = tokensToCheck[idx].first
                            for (i in 0 until sentenceInfo.suggestionsCount) {
                                val info = sentenceInfo.getSuggestionsInfoAt(i) ?: continue
                                if (isSuspiciousAttributes(info.suggestionsAttributes)) {
                                    val bucket = flagged.getOrPut(wordIndex) { mutableListOf() }
                                    for (s in 0 until info.suggestionsCount.coerceAtMost(MAX_SUGGESTIONS)) {
                                        val suggestion = info.getSuggestionAt(s)?.trim().orEmpty()
                                        if (suggestion.isNotEmpty()) {
                                            bucket += suggestion.uppercase(Locale.US)
                                        }
                                    }
                                }
                            }
                        }
                        finish(flagged.mapValues { it.value.distinct().take(MAX_SUGGESTIONS) })
                    }
                }

                session = manager.newSpellCheckerSession(
                    null,
                    Locale.US,
                    listener,
                    false
                )

                val activeSession = session
                if (activeSession == null) {
                    finish(emptyMap())
                    return@post
                }

                val textInfos = tokensToCheck.map { TextInfo(it.second) }.toTypedArray()
                activeSession.getSentenceSuggestions(textInfos, MAX_SUGGESTIONS)
            } catch (_: Exception) {
                finish(emptyMap())
            }
        }
    }
}
