package com.malekfinance.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.malekfinance.*
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Locale

internal fun atelierMoney(value: BigInteger, currency: String, hidden: Boolean): String =
    if (hidden) "••••••" else FinanceMoney.format(value, currency)

/** Ratios are presentation-only. No monetary calculation goes through floating point. */
internal fun atelierRatio(value: BigInteger, maximum: BigInteger): Float =
    if (maximum.signum() <= 0) 0f else BigDecimal(value.max(BigInteger.ZERO))
        .divide(BigDecimal(maximum), 5, RoundingMode.HALF_UP).coerceIn(BigDecimal.ZERO, BigDecimal.ONE).toFloat()

@Composable
internal fun AtelierCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = FinanceColors.Surface,
        border = BorderStroke(1.dp, FinanceColors.Divider.copy(alpha = .7f))) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun AtelierHeading(kicker: String, title: String, icon: ImageVector = Icons.Default.AutoAwesome) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(14.dp), color = FinanceColors.PrimaryTint) {
            Icon(icon, null, Modifier.padding(10.dp).size(22.dp), tint = FinanceColors.Primary)
        }
        Column(Modifier.weight(1f)) {
            Text(kicker, color = FinanceColors.Primary, style = MaterialTheme.typography.labelSmall)
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
internal fun AtelierEmpty(title: String, text: String, icon: ImageVector = Icons.Default.Spa) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = FinanceColors.Accent, modifier = Modifier.size(30.dp))
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(text, style = MaterialTheme.typography.bodySmall, color = FinanceColors.TextSecondary)
    }
}

@Composable
internal fun AtelierHero(balance: BigInteger, currency: String, walletCount: Int, hidden: Boolean,
    income: BigInteger, expense: BigInteger) {
    val primary = FinanceColors.Primary
    val accent = FinanceColors.Accent
    Surface(shape = RoundedCornerShape(32.dp), border = BorderStroke(1.dp, primary.copy(alpha = .35f)), color = FinanceColors.Surface) {
        Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF203D43), FinanceColors.Surface, Color(0xFF232A25))))) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .12f), Color.Transparent), center = Offset(size.width, 0f), radius = size.width), size.width, Offset(size.width, 0f))
                listOf(.46f, .62f, .78f).forEach { r ->
                    drawCircle(primary.copy(alpha = .11f), size.width * r, Offset(size.width * .9f, size.height * .12f), style = Stroke(1.dp.toPx()))
                }
            }
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("أطلس / ATLAS", color = primary, style = MaterialTheme.typography.labelLarge)
                    Icon(Icons.Default.AccountBalanceWallet, null, tint = primary)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("النقد المتاح في محافظك", color = FinanceColors.TextSecondary)
                    Text(atelierMoney(balance, currency, hidden), style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.testTag("atlas-balance"))
                    Text("$walletCount محافظ · $currency فقط · بعد حجز الادخار", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider(color = primary.copy(alpha = .18f))
                // A wrapping column avoids clipped amounts at large font scales.
                Text("حركة الشهر الحالي", style = MaterialTheme.typography.labelLarge, color = primary)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("↙ دخل", color = FinanceColors.Income, style = MaterialTheme.typography.labelLarge)
                        Text(atelierMoney(income, currency, hidden), fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("↗ مصروف", color = FinanceColors.Expense, style = MaterialTheme.typography.labelLarge)
                        Text(atelierMoney(expense, currency, hidden), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AtelierCategoryChart(snapshot: FinanceCommandSnapshot, hidden: Boolean) {
    val colors = listOf(FinanceColors.Primary, FinanceColors.Accent, Color(0xFF87BFE4), Color(0xFFE8AD90))
    AtelierCard(Modifier.testTag("atlas-category-card")) {
        AtelierHeading("SPENDING MAP", "أين تذهب أموالك؟", Icons.Default.DonutLarge)
        if (hidden) Text("التفاصيل المالية مخفية", color = FinanceColors.TextSecondary)
        else if (snapshot.categories.isEmpty()) AtelierEmpty("مساحة لبداية جديدة", "ستظهر خريطة التصنيفات عند تسجيل مصروفات هذا الشهر.")
        else {
            val slices = snapshot.categories.take(3).map { it.name to it.amount }.toMutableList()
            val rest = snapshot.categories.drop(3).fold(BigInteger.ZERO) { sum, it -> sum + it.amount }
            if (rest.signum() > 0) slices.add("بقية التصنيفات" to rest)
            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(158.dp).semantics { contentDescription = "توزيع مصروفات الشهر حسب التصنيف؛ القيم موضحة نصياً أسفل المخطط" }) {
                    var start = -90f
                    slices.forEachIndexed { index, (_, value) ->
                        val sweep = atelierRatio(value, snapshot.currentExpense) * 360f
                        drawArc(colors[index], start + .8f, (sweep - 1.6f).coerceAtLeast(0f), false, style = Stroke(17.dp.toPx()))
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("هذا الشهر", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                    Text("${snapshot.categories.size}", style = MaterialTheme.typography.headlineMedium)
                    Text("تصنيفات إنفاق", style = MaterialTheme.typography.labelSmall)
                }
            }
            slices.forEachIndexed { index, (name, value) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(8.dp).background(colors[index], CircleShape))
                    Column(Modifier.weight(1f)) {
                        Text(name, fontWeight = FontWeight.Medium)
                        Text(FinanceMoney.format(value, snapshot.currency), color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${(atelierRatio(value, snapshot.currentExpense) * 100).toInt()}٪", color = colors[index])
                }
            }
        }
    }
}

@Composable
internal fun AtelierAgenda(snapshot: FinanceCommandSnapshot, wallets: List<FinanceWallet>, hidden: Boolean, now: Long, onTool: (String) -> Unit) {
    AtelierCard(Modifier.testTag("atlas-agenda")) {
        AtelierHeading("NEXT / 07", "أفق الاستحقاقات", Icons.Default.EventNote)
        Text("الاستحقاق التالي لكل سجل خلال ٧ أيام، مع المتأخرات. ليس خصماً أو دخلاً مؤكداً.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        if (hidden) Text("التفاصيل المالية مخفية", color = FinanceColors.TextSecondary)
        else if (snapshot.agenda.isEmpty()) AtelierEmpty("أفقك هادئ", "لا توجد استحقاقات نشطة ضمن هذه النافذة. يمكنك تنظيم الفواتير والدخل المتكرر من قسم مالي.", Icons.Default.CheckCircleOutline)
        else {
            Text("صادر مجدول: " + FinanceMoney.format(snapshot.scheduledOut, snapshot.currency), color = FinanceColors.Expense)
            Text("وارد مجدول: " + FinanceMoney.format(snapshot.scheduledIn, snapshot.currency), color = FinanceColors.Income)
            snapshot.agenda.take(8).forEach { item ->
                Surface(onClick = { onTool(item.tool) }, shape = RoundedCornerShape(18.dp), color = FinanceColors.SurfaceElevated) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (item.incoming) Icons.Default.SouthWest else Icons.Default.Event, null,
                            tint = if (item.incoming) FinanceColors.Income else FinanceColors.Primary)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.title, fontWeight = FontWeight.SemiBold)
                            Text(SimpleDateFormat("EEE، d MMM", Locale("ar")).format(item.dueAt) +
                                (if (item.dueAt < now) " · حان الموعد" else " · قادم"), color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                            Text(wallets.firstOrNull { it.id == item.walletId }?.name ?: "المحفظة غير موجودة", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                            Text(FinanceMoney.format(item.amountMinor, snapshot.currency), color = if (item.incoming) FinanceColors.Income else FinanceColors.Expense)
                        }
                        Icon(Icons.Default.ChevronLeft, "فتح " + item.tool, tint = FinanceColors.TextSecondary)
                    }
                }
            }
            if (snapshot.agenda.size > 8) Text("تُعرض أول ٨ استحقاقات؛ الإجمالي يشمل القائمة كاملة.", style = MaterialTheme.typography.bodySmall, color = FinanceColors.TextSecondary)
        }
        TextButton(onClick = { onTool("الفواتير") }) { Text("إدارة الفواتير") }
    }
}

@Composable
internal fun AtelierPlan(snapshot: FinanceCommandSnapshot, hidden: Boolean, onTool: (String) -> Unit) {
    AtelierCard(Modifier.testTag("atlas-budgets")) {
        AtelierHeading("SPEND WITH INTENT", "حدودك… بوضوح", Icons.Default.Tune)
        Text("ميزانيات الشهر الحالي · " + snapshot.currency, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        if (hidden) Text("التفاصيل المالية مخفية")
        else if (snapshot.budgets.isEmpty()) AtelierEmpty("امنح إنفاقك حدوداً", "أنشئ ميزانية لتصنيف محدد؛ سنعرض الاستهلاك والمتبقي هنا.", Icons.Default.Tune)
        else snapshot.budgets.take(4).forEach { pulse ->
            val tint = if (pulse.usage >= 100) FinanceColors.Expense else if (pulse.usage >= 80) FinanceColors.Warning else FinanceColors.Accent
            Text(pulse.budget.categoryName + " · ${pulse.usage}٪", fontWeight = FontWeight.SemiBold, color = tint)
            LinearProgressIndicator(progress = { atelierRatio(pulse.spent, BigInteger.valueOf(pulse.budget.limitMinor)) },
                modifier = Modifier.fillMaxWidth().height(7.dp), color = tint, trackColor = FinanceColors.SurfaceElevated)
            Text((if (pulse.remaining.signum() < 0) "تجاوز بمقدار " else "المتبقي ") + FinanceMoney.format(pulse.remaining.abs(), snapshot.currency), style = MaterialTheme.typography.bodySmall, color = FinanceColors.TextSecondary)
        }
        TextButton(onClick = { onTool("الميزانيات") }) { Text("إدارة الميزانيات") }
    }
    AtelierCard(Modifier.testTag("atlas-goals")) {
        AtelierHeading("MAKE ROOM FOR MORE", "طموحك يتقدّم", Icons.Default.Flag)
        if (hidden) Text("التفاصيل المالية مخفية")
        else if (snapshot.goals.isEmpty()) AtelierEmpty("كل هدف يبدأ بخطوة", "أنشئ هدف ادخار مرتبطاً بمحفظة. لا نعدّ المال المحجوز مصروفاً.", Icons.Default.Flag)
        else snapshot.goals.take(4).forEach { pulse ->
            Text(pulse.goal.name + if (pulse.progress >= 100) " · اكتمل" else " · ${pulse.progress}٪", fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(progress = { atelierRatio(pulse.saved, BigInteger.valueOf(pulse.goal.targetMinor)) },
                modifier = Modifier.fillMaxWidth().height(7.dp), color = FinanceColors.Primary, trackColor = FinanceColors.SurfaceElevated)
            Text(FinanceMoney.format(pulse.saved, snapshot.currency) + " من " + FinanceMoney.format(pulse.goal.targetMinor, snapshot.currency),
                color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = { onTool("الادخار") }) { Text("إدارة أهداف الادخار") }
    }
    AtelierCard(Modifier.testTag("atlas-obligations")) {
        AtelierHeading("THE BIGGER PICTURE", "لك… وعليك", Icons.Default.SwapHoriz)
        Text("المتبقي من الديون المسجلة فقط؛ ليس تقديراً لصافي الثروة.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        Text("مستحق لك: " + atelierMoney(snapshot.owedToMe, snapshot.currency, hidden), color = FinanceColors.Income)
        Text("مستحق عليك: " + atelierMoney(snapshot.owedByMe, snapshot.currency, hidden), color = FinanceColors.Expense)
        TextButton(onClick = { onTool("الديون") }) { Text("فتح دفتر الأشخاص") }
    }
}
