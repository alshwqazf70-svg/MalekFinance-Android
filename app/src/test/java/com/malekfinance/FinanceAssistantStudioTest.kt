package com.malekfinance

import com.malekfinance.voice.VoiceTransactionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class FinanceAssistantStudioTest {
    @Test fun everyVisibleExampleMatchesTheUnchangedParser() {
        for (example in FinanceAssistantStudio.examples) {
            assertEquals(example.phrase, example.expected, VoiceTransactionParser.parse(example.phrase).command)
        }
    }
    @Test fun queryPreviewDoesNotPromiseMutation() {
        val preview = FinanceAssistantStudio.preview("كم رصيدي؟")!!
        assertFalse(preview.mutation)
        assertTrue(preview.detail.contains("دون إنشاء"))
    }
    @Test fun purchasePreviewRemainsADraftWithConfirmation() {
        val preview = FinanceAssistantStudio.preview("ألف حق قات عبده مهدي")!!
        assertTrue(preview.mutation)
        assertEquals("مسودة شراء بالدين", preview.title)
        assertTrue(preview.detail.contains("قبل أي حفظ"))
    }
    @Test fun blankInputHasNoInventedIntent() { assertNull(FinanceAssistantStudio.preview("   ")) }
    @Test fun sessionDeduplicatesTrimsLimitsAndDoesNotChangeOriginal() {
        val original = listOf("أ", "ب")
        assertEquals(listOf("ب", "أ"), FinanceAssistantStudio.rememberPhrase(original, " ب "))
        assertEquals(listOf("أ", "ب"), original)
        var history = emptyList<String>()
        repeat(20) { history = FinanceAssistantStudio.rememberPhrase(history, "$it") }
        assertEquals(6, history.size)
        assertEquals("19", history.first())
        assertEquals(history, FinanceAssistantStudio.rememberPhrase(history, "  "))
    }
}
