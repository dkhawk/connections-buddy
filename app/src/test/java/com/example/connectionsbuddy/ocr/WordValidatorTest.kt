package com.example.connectionsbuddy.ocr

import android.view.textservice.SuggestionsInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordValidatorTest {

    @Test
    fun isSuspiciousAttributes_flagsTyposAndOutOfDictionaryWords() {
        assertFalse(WordValidator.isSuspiciousAttributes(SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY))
        assertTrue(WordValidator.isSuspiciousAttributes(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO))
        assertTrue(
            WordValidator.isSuspiciousAttributes(
                SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY or SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO
            )
        )
        assertTrue(WordValidator.isSuspiciousAttributes(0))
    }
}
