package com.malekfinance.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.malekfinance.*
import java.math.BigInteger

@Composable
internal fun HorizonGoalPlanner(goal: FinanceSavingsGoal, saved: BigInteger) {
    var expanded by rememberSaveable(goal.id) { mutableStateOf(false) }
    var months by rememberSaveable(goal.id) { mutableStateOf(6) }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "إغلاق مخطط الوصول" else "كيف أصل إلى هذا الهدف؟") }
    if (expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("اختر مدة افتراضية، وسنقسّم المتبقي فقط.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(1, 3, 6, 12, 24)) { count ->
                    FilterChip(selected = months == count, onClick = { months = count }, label = { Text("$count شهر") })
                }
            }
            Text(FinanceMoney.format(FinancePlanningGuide.monthlyGoalContribution(goal.targetMinor, saved, months), goal.currencyCode) + " / شهرياً",
                color = FinanceColors.Primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("تقسيم حسابي دون عوائد أو تضخم. ليس خصماً تلقائياً ولا تذكيراً مجدولاً. المساهمة الفعلية تحتاج تأكيدك ورصيداً كافياً.",
                color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun HorizonBudgetPace(limit: Long, spent: BigInteger, currency: String, now: Long) {
    val pace = FinancePlanningGuide.budget(limit, spent.max(BigInteger.ZERO), now)
    Surface(shape = MaterialTheme.shapes.medium, color = FinanceColors.PrimaryTint) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("بوصلة بقية الشهر", color = FinanceColors.Primary, fontWeight = FontWeight.Bold)
            Text(if (pace.remaining.signum() < 0) "تجاوزت الحد؛ لا مساحة متبقية في هذه الميزانية."
                else FinanceMoney.format(pace.dailyAllocation, currency) + " يومياً · على ${pace.daysIncludingToday} أيام تشمل اليوم",
                color = FinanceColors.TextPrimary)
            Text("توزيع افتراضي لمتبقي الحد، وليس مالاً متاحاً أو إذناً بالإنفاق. تحقق من رصيد المحفظة والتزاماتك.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
