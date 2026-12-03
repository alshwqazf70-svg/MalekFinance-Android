package com.malekfinance.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.malekfinance.*
import java.math.BigInteger
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
internal fun HorizonLaunchpad(onAssistant: () -> Unit, onTool: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(onClick = onAssistant, color = FinanceColors.PrimaryTint, shape = RoundedCornerShape(26.dp), modifier = Modifier.weight(1f)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.AutoAwesome, null, tint = FinanceColors.PrimaryLight, modifier = Modifier.size(30.dp))
                Text("استوديو المساعد", color = FinanceColors.TextPrimary, fontWeight = FontWeight.Bold)
                Text("صوت · كتابة · أفكار", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Icon(Icons.Default.ArrowBack, null, tint = FinanceColors.PrimaryLight)
            }
        }
        Surface(onClick = { onTool("الادخار") }, color = FinanceColors.Surface, border = BorderStroke(1.dp, FinanceColors.Divider),
            shape = RoundedCornerShape(26.dp), modifier = Modifier.weight(1f)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.Flag, null, tint = FinanceColors.Primary, modifier = Modifier.size(30.dp))
                Text("اصنع مساحتك", color = FinanceColors.TextPrimary, fontWeight = FontWeight.Bold)
                Text("ادخار يقرّب أحلامك", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Icon(Icons.Default.ArrowBack, null, tint = FinanceColors.Primary)
            }
        }
    }
}

@Composable
internal fun HorizonRadar(radar: FinanceRadarSnapshot, hidden: Boolean, onRecords: () -> Unit) {
    AtelierCard(Modifier.testTag("horizon-radar")) {
        AtelierHeading("MK FINANCE / رادار الأسبوع", "رادار الأسبوع", Icons.Default.Radar)
        if (hidden) Text("تفاصيل الرادار مخفية", color = FinanceColors.TextSecondary)
        else if (radar.recordCount == 0) {
            AtelierEmpty("الوضوح يبدأ بسجل", "لا توجد سجلات بهذه العملة خلال آخر ٧ أيام. لن نملأ الرادار بأرقام تخمينية.")
        } else {
            Text("${radar.recordCount} سجل · ${radar.recordedDays} أيام بها تسجيل", color = FinanceColors.TextSecondary)
            Text(FinanceMoney.format(radar.expense, radar.currency), color = FinanceColors.TextPrimary, style = MaterialTheme.typography.headlineLarge)
            Text("مصروف مسجل خلال آخر ٧ أيام حتى الآن", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            val maximum = radar.dailyExpenses.maxOrNull()?.max(BigInteger.ONE) ?: BigInteger.ONE
            Row(Modifier.fillMaxWidth().height(66.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                radar.dailyExpenses.forEach { value ->
                    Box(Modifier.weight(1f).height((4 + atelierRatio(value, maximum) * 60).dp)
                        .background(FinanceColors.Primary.copy(alpha = if (value.signum() > 0) .8f else .12f), RoundedCornerShape(8.dp)))
                }
            }
            Text(when {
                radar.previousExpense.signum() == 0 -> "لا مصروف مسجل بالفترة السابقة المقابلة؛ لا نسبة تغيير موثوقة."
                radar.change.signum() > 0 -> "أعلى بمقدار " + FinanceMoney.format(radar.change, radar.currency)
                radar.change.signum() < 0 -> "أقل بمقدار " + FinanceMoney.format(radar.change.abs(), radar.currency)
                else -> "المصروف مساوٍ للفترة السابقة المقابلة."
            }, color = FinanceColors.Primary, style = MaterialTheme.typography.bodyMedium)
            val formatter = SimpleDateFormat("d MMM، HH:mm", Locale("ar"))
            Text("المقارنة: " + formatter.format(radar.previousStart) + " — " + formatter.format(radar.previousEnd) +
                ". حسب توقيت الجهاز؛ هذه سجلات وليست مقياساً لجودة قراراتك.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            radar.biggestExpense?.let { largest ->
                HorizontalDivider(color = FinanceColors.Divider)
                Text("أكبر مصروف هذا الأسبوع", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                Text(largest.note.ifBlank { largest.category }, fontWeight = FontWeight.Bold)
                Text(FinanceMoney.format(largest.amountMinor, radar.currency), color = FinanceColors.Expense)
            }
        }
        TextButton(onClick = onRecords) { Text("افتح السجلات وافهم التفاصيل") }
    }
}
