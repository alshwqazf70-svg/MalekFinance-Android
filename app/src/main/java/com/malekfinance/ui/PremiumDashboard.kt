package com.malekfinance.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.malekfinance.*
import java.math.BigInteger
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
internal fun PremiumDashboard(
    transactions: List<FinanceTransaction>, wallets: List<FinanceWallet>, transfers: List<FinanceTransfer>,
    modifier: Modifier = Modifier, hidden: Boolean, onHiddenChange: (Boolean) -> Unit, onVoice: () -> Unit, onTransactions: () -> Unit,
    onReports: () -> Unit, onMoney: () -> Unit,
    bills: List<FinanceBill> = emptyList(), incomes: List<FinanceRecurringIncomeRule> = emptyList(),
    expenses: List<FinanceRecurringExpenseRule> = emptyList(), budgets: List<FinanceBudget> = emptyList(),
    goals: List<FinanceSavingsGoal> = emptyList(), savings: List<FinanceSavingsEntry> = emptyList(),
    debts: List<FinanceDebt> = emptyList(), payments: List<FinanceDebtPayment> = emptyList(), onTool: (String) -> Unit = { onMoney() }
) {
    var currency by rememberSaveable { mutableStateOf("YER") }
    var reduction by rememberSaveable { mutableStateOf(20f) }
    var planning by rememberSaveable { mutableStateOf(false) }
    val now = rememberFinanceClock()
    val snapshot = remember(transactions, currency, now) { FinanceInsights.snapshot(transactions, currency, now) }
    val center = remember(transactions, currency, now, bills, incomes, expenses, budgets, goals, savings, debts, payments) {
        FinanceCommandCenter.snapshot(transactions, currency, now, bills, incomes, expenses, budgets, goals, savings, debts, payments)
    }
    val radar = remember(transactions, currency, now) { FinanceRadar.snapshot(transactions, currency, now) }
    val selectedWallets = wallets.filter { it.currencyCode == currency }
    val balances = remember(wallets, transactions, transfers, currency) {
        selectedWallets.associate { it.id to FinanceLedger.calculateBalance(it, transactions, transfers) }
    }
    val balance = balances.values.fold(BigInteger.ZERO, BigInteger::add)
    fun amount(value: BigInteger) = atelierMoney(value, currency, hidden)

    LazyColumn(modifier.fillMaxSize().testTag("atlas-home"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item(key = "welcome") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(SimpleDateFormat("EEEE، d MMMM", Locale("ar")).format(now), color = FinanceColors.TextSecondary, style = MaterialTheme.typography.labelLarge)
                    Text("أهلاً بمساحتك\nالجديدة.", style = MaterialTheme.typography.displaySmall)
                    Text("MK FINANCE · وضوح أكبر. احتمالات أوسع.", color = FinanceColors.TextSecondary)
                }
                FilledTonalIconButton(onClick = { onHiddenChange(!hidden) }, modifier = Modifier.size(48.dp)) {
                    Icon(if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (hidden) "إظهار مبالغ الرئيسية" else "إخفاء مبالغ الرئيسية", tint = FinanceColors.Primary)
                }
            }
        }
        item(key = "currencies") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("YER", "USD", "SAR", "AED")) { code ->
                    FilterChip(selected = currency == code, onClick = { currency = code }, label = { Text(code) },
                        leadingIcon = if (currency == code) ({ Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }) else null)
                }
            }
        }
        item(key = "launchpad") { HorizonLaunchpad(onVoice, onTool) }
        item(key = "hero") { AtelierHero(balance, currency, selectedWallets.size, hidden, snapshot.income, snapshot.expense) }
        item(key = "modes") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(selected = !planning, onClick = { planning = false }, label = { Text("نظرة شاملة") },
                    leadingIcon = { Icon(Icons.Default.Dashboard, null, Modifier.size(18.dp)) }, modifier = Modifier.weight(1f).testTag("atlas-overview-tab"))
                FilterChip(selected = planning, onClick = { planning = true }, label = { Text("مركز المتابعة") },
                    leadingIcon = { Icon(Icons.Default.EventNote, null, Modifier.size(18.dp)) }, modifier = Modifier.weight(1f).testTag("atlas-planning-tab"))
            }
        }
        if (!planning) item(key = "weekly-radar") { HorizonRadar(radar, hidden, onTransactions) }
        if (planning) {
            item(key = "agenda") { AtelierAgenda(center, wallets, hidden, now, onTool) }
            item(key = "plan") {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) { AtelierPlan(center, hidden, onTool) }
            }
        } else {
            item(key = "actions") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction("إضافة عملية", Icons.Default.Add, Modifier.weight(1f), onVoice)
                    QuickAction("التقارير", Icons.Default.Insights, Modifier.weight(1f), onReports)
                    QuickAction("المحافظ", Icons.Default.AccountBalanceWallet, Modifier.weight(1f), onMoney)
                }
            }
            item(key = "voice-entry") {
                Surface(onClick = onVoice, shape = RoundedCornerShape(23.dp), color = FinanceColors.PrimaryTint,
                    border = BorderStroke(1.dp, FinanceColors.Primary.copy(alpha = .3f))) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.Default.MicNone, null, Modifier.size(28.dp), tint = FinanceColors.Primary)
                        Column(Modifier.weight(1f)) {
                            Text("بصوتك، على طريقتك.", fontWeight = FontWeight.Bold, color = FinanceColors.Primary)
                            Text("افتح مساعدك · راجع قبل الحفظ", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Default.ChevronLeft, null, tint = FinanceColors.Primary)
                    }
                }
            }
            if (selectedWallets.isNotEmpty()) item(key = "wallets") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AtelierHeading("YOUR COLLECTION", "محافظك، في متناولك", Icons.Default.Wallet)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(selectedWallets, key = { it.id }) { wallet ->
                            Surface(onClick = { onTool("المحافظ") }, modifier = Modifier.width(240.dp), shape = RoundedCornerShape(22.dp),
                                color = FinanceColors.SurfaceElevated, border = BorderStroke(1.dp, FinanceColors.Divider)) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(if (hidden) "محفظة مخفية" else wallet.name, fontWeight = FontWeight.Bold)
                                    Text(amount(balances[wallet.id] ?: BigInteger.ZERO), style = MaterialTheme.typography.titleLarge)
                                    Text(when (wallet.walletType) { "BANK" -> "حساب بنكي"; "E_WALLET" -> "محفظة إلكترونية"; else -> "نقدية" } + " · " + currency,
                                        color = FinanceColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
            if (selectedWallets.isEmpty()) item(key = "onboarding") {
                AtelierCard {
                    AtelierEmpty("أول خطوة، أول وضوح", "أنشئ محفظة بعملة $currency وأدخل رصيدها الافتتاحي. لن نملأ لوحتك بأموال تجريبية.", Icons.Default.AccountBalanceWallet)
                    GoldFormButton(onClick = onMoney) { Text("إنشاء محفظة") }
                }
            }
            item(key = "comparison") {
                AtelierCard(Modifier.testTag("atlas-comparison")) {
                    AtelierHeading("A FAIRER COMPARISON", "شهرُك، تحت المجهر", Icons.Default.CompareArrows)
                    if (hidden) Text("التفاصيل المالية مخفية", color = FinanceColors.TextSecondary)
                    else {
                        Text("مصروف الشهر حتى الآن: " + amount(center.currentExpense), style = MaterialTheme.typography.titleMedium)
                        Text("الفترة المقابلة: " + amount(center.comparablePreviousExpense), color = FinanceColors.TextSecondary)
                        val difference = center.change
                        Text(when {
                            center.comparablePreviousExpense.signum() == 0 -> "لا يوجد إنفاق مسجل في الفترة المقابلة لحساب اتجاه موثوق."
                            difference.signum() > 0 -> "زيادة بمقدار " + amount(difference)
                            difference.signum() < 0 -> "أقل بمقدار " + amount(difference.abs())
                            else -> "الإنفاق مساوٍ للفترة المقابلة."
                        }, color = if (difference.signum() > 0 && center.comparablePreviousExpense.signum() > 0) FinanceColors.Warning else FinanceColors.Accent)
                        Text("من بداية الشهر السابق حتى " + SimpleDateFormat("d MMM، HH:mm", Locale("ar")).format(center.comparisonEndAt) +
                            ". المقارنة تخص السجلات، ولا تعني زيادة أو نقص دخلك.", style = MaterialTheme.typography.bodySmall, color = FinanceColors.TextSecondary)
                        Text("صافي دخل ومصروف الشهر: " + amount(snapshot.net), color = FinanceColors.Primary)
                    }
                }
            }
            item(key = "pulse") {
                AtelierCard {
                    AtelierHeading("MONEY PULSE", "نبض الإنفاق", Icons.Default.ShowChart)
                    Text("آخر ٧ أيام · $currency", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    if (hidden) Text("المخطط مخفي لحماية خصوصيتك", color = FinanceColors.TextSecondary)
                    else {
                        val max = snapshot.dailyExpenses.maxOrNull()?.max(BigInteger.ONE) ?: BigInteger.ONE
                        Row(Modifier.fillMaxWidth().height(132.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                            snapshot.dailyExpenses.forEachIndexed { index, value ->
                                val day = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, index - 6) }
                                val label = SimpleDateFormat("EEE", Locale("ar")).format(day.time)
                                Column(Modifier.weight(1f).semantics { contentDescription = "$label: ${FinanceMoney.format(value, currency)}" },
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.widthIn(max = 28.dp).fillMaxWidth().height((4 + atelierRatio(value, max) * 80).dp)
                                        .background(Brush.verticalGradient(listOf(if (index == 6) FinanceColors.Primary else FinanceColors.Accent,
                                            FinanceColors.Accent.copy(alpha = .28f))), RoundedCornerShape(8.dp)))
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = FinanceColors.TextSecondary, maxLines = 1)
                                }
                            }
                        }
                        if (snapshot.dailyExpenses.all { it == BigInteger.ZERO }) Text("لا توجد مصروفات مسجلة خلال هذه الأيام.", color = FinanceColors.TextSecondary)
                    }
                }
            }
            item(key = "categories") { AtelierCategoryChart(center, hidden) }
            item(key = "lab") {
                AtelierCard {
                    AtelierHeading("DESIGN YOUR TOMORROW", "مختبر المستقبل", Icons.Default.TipsAndUpdates)
                    Text("ماذا لو خفّضت إنفاقك ${reduction.toInt()}٪؟", style = MaterialTheme.typography.titleMedium)
                    Slider(value = reduction, onValueChange = { reduction = it }, valueRange = 0f..50f, steps = 9,
                        modifier = Modifier.semantics { contentDescription = "نسبة خفض الإنفاق الافتراضية" })
                    Text(amount(snapshot.monthlySavingScenario(reduction.toInt())), color = FinanceColors.Primary, style = MaterialTheme.typography.headlineMedium)
                    Text("وفر افتراضي خلال ٣٠ يوماً، بناءً على متوسط إنفاق أيام الشهر المنقضية. ليس توقعاً مضموناً، ولا ينقل أي أموال.",
                        color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
            item(key = "recent-heading") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("أحدث الحركات", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onTransactions) { Text("السجل الكامل") }
                }
            }
            val recent = transactions.filter { it.currencyCode == currency && it.createdAt <= now && it.amountMinor > 0 }.sortedByDescending { it.createdAt }.take(4)
            if (recent.isEmpty()) item(key = "empty-recent") {
                AtelierCard {
                    AtelierEmpty("قصتك المالية تبدأ من هنا", "أضف أول عملية بعملة $currency، ثم راقب الصورة تتضح.", Icons.Default.ReceiptLong)
                    TextButton(onClick = onVoice) { Text("إضافة أول عملية") }
                }
            }
            items(recent, key = { "transaction:${it.id}" }) { row ->
                val incoming = row.kind in listOf("INCOME", "DEBT_RECEIVED", "SAVINGS_WITHDRAWAL")
                Surface(onClick = onTransactions, shape = RoundedCornerShape(22.dp), color = FinanceColors.Surface) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Surface(shape = RoundedCornerShape(14.dp), color = (if (incoming) FinanceColors.Income else FinanceColors.Expense).copy(alpha = .10f)) {
                            Icon(if (incoming) Icons.Default.SouthWest else Icons.Default.NorthEast, null, Modifier.padding(12.dp), tint = if (incoming) FinanceColors.Income else FinanceColors.Expense)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (hidden) "عملية مخفية" else row.note.ifBlank { row.category }, fontWeight = FontWeight.SemiBold)
                            Text(if (hidden) "••••" else row.category + " · " + SimpleDateFormat("d MMM", Locale("ar")).format(row.createdAt),
                                color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                            Text((if (hidden) "" else if (incoming) "+ " else "− ") + amount(BigInteger.valueOf(row.amountMinor)),
                                color = if (incoming) FinanceColors.Income else FinanceColors.Expense, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item(key = "footer") {
            Text("MK FINANCE / أطلس\nقراءات محلية من سجلاتك · لا حفظ تلقائي", Modifier.fillMaxWidth().padding(vertical = 10.dp),
                style = MaterialTheme.typography.labelSmall, color = FinanceColors.TextSecondary)
        }
    }
}

@Composable
private fun QuickAction(title: String, icon: ImageVector, modifier: Modifier, action: () -> Unit) {
    Surface(onClick = action, modifier = modifier, shape = RoundedCornerShape(20.dp), color = FinanceColors.Surface,
        border = BorderStroke(1.dp, FinanceColors.Divider)) {
        Column(Modifier.padding(vertical = 18.dp, horizontal = 5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = FinanceColors.Primary)
            Text(title, style = MaterialTheme.typography.labelLarge)
        }
    }
}
