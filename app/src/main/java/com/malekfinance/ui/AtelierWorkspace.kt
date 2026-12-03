package com.malekfinance.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.malekfinance.*
import java.math.BigInteger

internal data class AtelierTool(val title: String, val subtitle: String, val icon: ImageVector)
internal val atelierTools = listOf(
    AtelierTool("المحافظ", "نقدك، منظّماً", Icons.Default.AccountBalanceWallet),
    AtelierTool("التحويلات", "بين مساحاتك", Icons.Default.SwapHoriz),
    AtelierTool("الميزانيات", "أنفق بوعي", Icons.Default.Tune),
    AtelierTool("الحسابات", "كل جهة في دفترها", Icons.Default.AccountBox),
    AtelierTool("الديون", "لك… وعليك", Icons.Default.PeopleAlt),
    AtelierTool("الادخار", "اقترب من حلمك", Icons.Default.Flag),
    AtelierTool("الفواتير", "كل موعد في مكانه", Icons.Default.EventNote),
    AtelierTool("الدخل المتكرر", "نظّم مصادر دخلك", Icons.Default.TrendingUp),
    AtelierTool("المصروف المتكرر", "التزاماتك الدورية", Icons.Default.Repeat),
    AtelierTool("التصنيفات", "تفاصيل تشبهك", Icons.Default.Category)
)

/** Shared visual language across every workspace; decoration never encodes fake data. */
@Composable
internal fun AtelierChapter(kicker: String, title: String, description: String, icon: ImageVector) {
    val primary = FinanceColors.Primary
    val accent = FinanceColors.Accent
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        color = FinanceColors.Surface, border = BorderStroke(1.dp, primary.copy(alpha = .23f))) {
        Box(Modifier.background(Brush.linearGradient(listOf(FinanceColors.SurfaceElevated, FinanceColors.Surface)))) {
            Canvas(Modifier.matchParentSize()) {
                listOf(.35f, .52f, .70f).forEach { radius ->
                    drawCircle(accent.copy(alpha = .07f), size.width * radius, Offset(0f, size.height), style = Stroke(1.dp.toPx()))
                }
            }
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(kicker, color = primary, style = MaterialTheme.typography.labelSmall)
                    Icon(icon, null, tint = accent, modifier = Modifier.size(28.dp))
                }
                Text(title, style = MaterialTheme.typography.headlineMedium)
                Text(description, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.width(44.dp).height(3.dp).background(primary, RoundedCornerShape(2.dp)))
            }
        }
    }
}

@Composable
internal fun AtelierFacts(vararg facts: Pair<String, String>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        items(facts.toList()) { (label, value) ->
            Surface(modifier = Modifier.width(156.dp), shape = RoundedCornerShape(20.dp), color = FinanceColors.SurfaceElevated) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                    Text(value, color = FinanceColors.Primary, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

@Composable
internal fun AtelierToolDirectory(current: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        atelierTools.chunked(3).forEach { tools ->
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                tools.forEach { tool ->
                    val active = current == tool.title
                    Surface(onClick = { onSelect(tool.title) },
                        modifier = Modifier.weight(1f).testTag("atlas-tool-${tool.title}").semantics { selected = active },
                        shape = RoundedCornerShape(20.dp), color = if (active) FinanceColors.PrimaryTint else FinanceColors.Surface,
                        border = BorderStroke(1.dp, if (active) FinanceColors.Primary.copy(alpha = .5f) else FinanceColors.Divider)) {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(tool.icon, null, tint = if (active) FinanceColors.Primary else FinanceColors.TextSecondary)
                            Text(tool.title, style = MaterialTheme.typography.labelLarge)
                            Text(tool.subtitle, style = MaterialTheme.typography.labelSmall, color = FinanceColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AtelierJournalTotals(rows: List<FinanceTransaction>) {
    val totals = FinanceJournal.totals(rows)
    if (totals.isNotEmpty()) AtelierCard {
        AtelierHeading("THE SELECTED PICTURE", "حصيلة النتائج", Icons.Default.Insights)
        Text("الدخل والمصروف فقط؛ التحويل والادخار وأصل الدين ليست ربحاً أو خسارة.", style = MaterialTheme.typography.bodySmall, color = FinanceColors.TextSecondary)
        totals.forEach { total ->
            HorizontalDivider(color = FinanceColors.Divider)
            Text("${total.currency} · ${total.count} سجل", color = FinanceColors.Primary, style = MaterialTheme.typography.labelLarge)
            Text("دخل: " + FinanceMoney.format(total.income, total.currency), color = FinanceColors.Income)
            Text("مصروف: " + FinanceMoney.format(total.expense, total.currency), color = FinanceColors.Expense)
            Text("الصافي: " + FinanceMoney.format(total.net, total.currency), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun AtelierWalletCard(wallet: FinanceWallet, balance: BigInteger, recordCount: Int) {
    val primary = FinanceColors.Primary
    Surface(shape = RoundedCornerShape(26.dp), border = BorderStroke(1.dp, primary.copy(alpha = .28f)), color = FinanceColors.Surface) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(FinanceColors.SurfaceElevated, FinanceColors.Surface))).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Icon(Icons.Default.AccountBalanceWallet, null, tint = primary)
                Text(wallet.currencyCode, style = MaterialTheme.typography.labelLarge, color = primary)
            }
            Text(wallet.name, style = MaterialTheme.typography.titleLarge)
            Text(FinanceMoney.format(balance, wallet.currencyCode), style = MaterialTheme.typography.headlineMedium)
            Text("الرصيد المتاح بعد حجز الادخار", style = MaterialTheme.typography.bodySmall, color = FinanceColors.TextSecondary)
            HorizontalDivider(color = FinanceColors.Divider)
            Text("$recordCount عملية · " + when(wallet.walletType) { "BANK" -> "حساب بنكي"; "E_WALLET" -> "محفظة إلكترونية"; else -> "نقدية" },
                style = MaterialTheme.typography.labelMedium, color = FinanceColors.TextSecondary)
            Text("الافتتاحي: " + FinanceMoney.format(wallet.openingBalanceMinor, wallet.currencyCode), color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
