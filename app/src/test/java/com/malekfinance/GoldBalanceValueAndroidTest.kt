package com.malekfinance

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.malekfinance.ui.*
import java.math.BigInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ar-rYE-w320dp-h640dp-hdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoldBalanceValueAndroidTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun hugeNegativeBalanceAtLargeFontKeepsExactNumberInOneScrollableLine() {
        val amount=BigInteger("-922337203685477580707")
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density.density,1.6f)) {
                GoldFinanceTheme { Box(Modifier.width(130.dp)) { GoldBalanceValue(amount,"YER",large=true) } }
            }
        }
        compose.onNodeWithContentDescription(goldMoney(amount,"YER")).assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(goldNumber(amount),useUnmergedTree=true)
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1,layouts.single().lineCount)
        // A constrained viewport may report width overflow; it must expose the full
        // single-line value through a genuinely non-zero horizontal scroll range.
        val scroller=compose.onNode(hasScrollAction(),useUnmergedTree=true).assertExists()
        val range=scroller.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange]
        assertTrue("Long amount must be scrollable, not clipped",range.maxValue()>0f)
    }
    @Test fun hiddenBalanceOmitsBothDigitsAndCurrencyFromVisualAndAccessibleContent() {
        compose.setContent { GoldFinanceTheme { GoldBalanceValue(BigInteger.valueOf(12345),"USD",hidden=true) } }
        compose.onNodeWithContentDescription("الرصيد مخفي").assertIsDisplayed()
        compose.onAllNodesWithText("123.45",substring=true,useUnmergedTree=true).assertCountEquals(0)
        compose.onAllNodesWithText("USD",substring=true,useUnmergedTree=true).assertCountEquals(0)
    }
}
