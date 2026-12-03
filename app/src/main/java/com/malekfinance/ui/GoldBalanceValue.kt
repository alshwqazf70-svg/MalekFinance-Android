package com.malekfinance.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigInteger

/** Full exact number on its own LTR line, currency outside it, no ellipsis/abbreviation.
 * Fit within a readable font range; exceptionally large values remain horizontally scrollable.
 */
@Composable
internal fun GoldBalanceValue(amount: BigInteger, currency: String, modifier: Modifier = Modifier,
                              hidden: Boolean = false, color: Color = GoldTokens.Cream, large: Boolean = false) {
    val number = remember(amount, hidden) { if (hidden) "••••••" else goldNumber(amount) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val base = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, textDirection = TextDirection.Ltr)
    Column(modifier.fillMaxWidth().clearAndSetSemantics {
        contentDescription = if (hidden) "الرصيد مخفي" else goldMoney(amount, currency)
    }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = with(density) { maxWidth.roundToPx() }
            val sizes = if (large) (36 downTo 22 step 2) else (26 downTo 18 step 2)
            val font = sizes.firstOrNull { size ->
                measurer.measure(number, base.copy(fontSize = size.sp), softWrap = false).size.width <= width
            } ?: sizes.last
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    Text(number, Modifier.horizontalScroll(rememberScrollState()), color = color,
                        style = base.copy(fontSize = font.sp), maxLines = 1, softWrap = false)
                }
            }
        }
        if (!hidden) Text(goldCurrencyName(currency), color = FinanceColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
    }
}

internal fun goldCurrencyName(code: String): String = when (code) {
    "YER" -> "ريال يمني · YER"
    "SAR" -> "ريال سعودي · SAR"
    "AED" -> "درهم إماراتي · AED"
    "USD" -> "دولار أمريكي · USD"
    else -> code
}

internal fun goldPositionLabel(net: BigInteger): String = when (net.signum()) {
    1 -> "صافي المستحق لك"
    -1 -> "صافي المستحق عليك"
    else -> "الحساب متوازن"
}
