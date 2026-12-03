package com.malekfinance

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.malekfinance.ui.AssistantStudio
import com.malekfinance.ui.FinanceAtmosphere
import com.malekfinance.ui.FinanceColors
import com.malekfinance.ui.FinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test

/** Compile in CI; actual UI execution is for a physical device only. No emulator. */
class HorizonStudioUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun exampleOnlyFillsEditorAndReviewInvokesExactlyOneCallback() {
        var command = mutableStateOf("")
        var reviews = 0
        var microphones = 0
        rule.setContent {
            FinanceTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AssistantStudio(command.value, { command.value = it }, true, false, true,
                        "جاهز", "", { microphones++ }, { reviews++ })
                }
            }
        }
        rule.onNodeWithText("مكتبة الأوامر").performScrollTo().performClick()
        rule.onNodeWithText("مصروف يومي").performScrollTo().performClick()
        rule.onNodeWithTag("speech-command").assertTextContains("صرفت ألف وخمسمية ريال بنزين")
        rule.runOnIdle { assertEquals(0, reviews); assertEquals(0, microphones) }
        rule.onNodeWithText("مراجعة العبارة").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(1, reviews) }
        rule.onNodeWithText("الجلسة").performScrollTo().performClick()
        rule.onNodeWithText("مسح سجل الجلسة").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(1, reviews); assertEquals(0, microphones) }
    }

    @Test fun daylightAndInkChangeCanvasSurfaceAndTextNotOnlyTint() {
        var light by mutableStateOf(true)
        var canvas = Color.Transparent
        var surface = Color.Transparent
        var text = Color.Transparent
        rule.setContent {
            FinanceTheme(if (light) FinanceAtmosphere.DAYLIGHT else FinanceAtmosphere.INK) {
                canvas = FinanceColors.Background
                surface = FinanceColors.Surface
                text = FinanceColors.TextPrimary
            }
        }
        rule.waitForIdle()
        val daylight = Triple(canvas,surface,text)
        rule.runOnIdle { light = false }
        rule.waitForIdle()
        assertNotEquals(daylight.first, canvas)
        assertNotEquals(daylight.second, surface)
        assertNotEquals(daylight.third, text)
    }
}
