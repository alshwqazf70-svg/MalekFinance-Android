package com.malekfinance.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.room.withTransaction
import com.malekfinance.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
internal fun FinanceAccountsSection(
    db: FinanceDb,
    accounts: List<FinanceAccount>,
    transactions: List<FinanceTransaction>,
    debts: List<FinanceDebt>,
    payments: List<FinanceDebtPayment>
) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf("YER") }
    var type by rememberSaveable { mutableStateOf("BUSINESS") }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var reassignmentDebtId by rememberSaveable { mutableStateOf<Long?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var accountSort by rememberSaveable { mutableStateOf(FinanceTransactionSort.NEWEST) }
    val selected = accounts.firstOrNull { it.id == selectedId } ?: accounts.firstOrNull()
    val rows = selected?.let { account -> FinanceTransactionOrdering.sort(transactions.filter { it.accountId == account.id && it.currencyCode == account.currencyCode && it.kind !in setOf("DEBT_RECEIVED", "DEBT_ISSUED") }, accountSort) }.orEmpty()
    val accountDebts = selected?.let { account -> debts.filter { it.accountId == account.id } }.orEmpty()
    val reassignmentDebt = debts.firstOrNull { it.id == reassignmentDebtId }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AtelierChapter("11 / ACCOUNT BOOK", "كل جهة لها حسابها", "البقالة، الصيدلية، الأشخاص، وأي محل أو جهة؛ لكل واحد كشف مستقل لا يختلط بغيره.", Icons.Default.AccountBox)
        FinanceSortControls(accountSort) { accountSort = it }
        AtelierFacts("الحسابات" to "${accounts.size}", "عمليات مرتبطة" to "${transactions.count { it.accountId != null }}", "حسابات مرتبطة بديون" to "${debts.map { it.accountId }.filter { it > 0 }.distinct().size}")
        GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("إنشاء حساب مستقل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(name, { name = it.take(120) }, modifier = Modifier.fillMaxWidth(), label = { Text("اسم الشخص أو المحل أو الجهة") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = type == "BUSINESS", onClick = { type = "BUSINESS" }, label = { Text("محل / جهة") })
                    FilterChip(selected = type == "PERSON", onClick = { type = "PERSON" }, label = { Text("شخص") })
                    FilterChip(selected = type == "ENTITY", onClick = { type = "ENTITY" }, label = { Text("أخرى") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("YER", "USD", "SAR", "AED").forEach { code ->
                        FilterChip(selected = currency == code, onClick = { currency = code }, label = { Text(code) })
                    }
                }
                GoldFormButton(enabled = !busy && name.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = {
                    busy = true
                    scope.launch {
                        runCatching { FinanceAccountOperations.getOrCreate(db, name, currency, type) }
                            .onSuccess { selectedId = it; name = ""; status = "تم إنشاء الحساب أو فتح الحساب الموجود بنفس الاسم والعملة." }
                            .onFailure { status = "تعذر إنشاء الحساب. تحقق من الاسم والعملة." }
                        busy = false
                    }
                }) { Text(if (busy) "جارٍ الحفظ…" else "إنشاء الحساب") }
            }
        }

        Text("الحسابات المسجلة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (accounts.isEmpty()) {
            FinanceAccountEmptyCard("لا توجد حسابات بعد", "أنشئ حساب البقالة أو أي شخص أو محل. ستظهر عملياته هنا عند ربطها بالحساب.")
        } else {
            accounts.forEach { account ->
                val count = transactions.count { it.accountId == account.id && it.kind !in setOf("DEBT_RECEIVED", "DEBT_ISSUED") } + debts.count { it.accountId == account.id }
                Surface(
                    onClick = { selectedId = account.id },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected?.id == account.id) FinanceColors.PrimaryTint else FinanceColors.Surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (selected?.id == account.id) FinanceColors.Primary else FinanceColors.Divider)
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(account.name, fontWeight = FontWeight.Bold)
                            Text("${account.currencyCode} • ${if (account.accountType == "PERSON") "شخص" else if (account.accountType == "BUSINESS") "محل / جهة" else "أخرى"}", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("$count سجل", color = FinanceColors.Primary)
                    }
                }
            }
        }

        if (selected != null) {
            HorizontalDivider(color = FinanceColors.Divider)
            Text("كشف حساب: ${selected.name}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("العملة: ${selected.currencyCode}. هذا الكشف يعرض فقط السجلات المرتبطة بهذا الحساب.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            if (rows.isEmpty() && accountDebts.isEmpty()) {
                FinanceAccountEmptyCard("لا توجد عمليات مرتبطة بعد", "اربط العملية بالحساب عند تسجيلها، أو سجّل ديناً باسم هذا الشخص.")
            }
            rows.forEach { tx ->
                GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(FinancePersonStatements.dateTime(tx.createdAt), color = FinanceColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                        Text(tx.note, fontWeight = FontWeight.SemiBold)
                        Text("${tx.category} • ${if (tx.kind == "INCOME" || tx.kind == "DEBT_RECEIVED") "دخل / وارد" else "مصروف / صادر"}", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Text((if (tx.kind in setOf("INCOME", "DEBT_RECEIVED", "SAVINGS_WITHDRAWAL")) "+" else "−") + FinanceMoney.format(java.math.BigInteger.valueOf(tx.amountMinor), tx.currencyCode), fontWeight = FontWeight.Bold)
                    }
                }
            }
            accountDebts.forEach { debt ->
                val paid = FinanceDebtPolicy.paidAmount(payments.filter { it.debtId == debt.id })
                val outstanding = FinanceDebtPolicy.outstanding(debt.principalMinor, payments.filter { it.debtId == debt.id })
                GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(FinancePersonStatements.dateTime(debt.createdAt), color = FinanceColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                        Text(debt.description.ifBlank { "دين / رصيد افتتاحي" }, fontWeight = FontWeight.SemiBold)
                        Text(if (debt.debtType == "OWED_BY_ME") "أنا مدين لهذا الحساب" else "لي مبلغ عند هذا الحساب", color = FinanceColors.TextSecondary)
                        Text("الأصل: ${FinanceMoney.format(java.math.BigInteger.valueOf(debt.principalMinor), debt.currencyCode)} • المسدد: ${FinanceMoney.format(paid, debt.currencyCode)}")
                        Text("المتبقي: ${FinanceMoney.format(outstanding, debt.currencyCode)}", color = FinanceColors.Primary)
                        TextButton(onClick = { reassignmentDebtId = debt.id }, enabled = !busy) {
                            Text("تصحيح الحساب")
                        }
                    }
                }
            }
        }
        reassignmentDebt?.let { debt ->
            val targets = accounts.filter { it.id != debt.accountId && it.currencyCode == debt.currencyCode }
            AlertDialog(
                onDismissRequest = { if (!busy) reassignmentDebtId = null },
                title = { Text("تصحيح حساب الدين") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("اختر الحساب الصحيح. سينتقل الدين وجميع حركات السداد المرتبطة به معاً، دون تغيير المبالغ أو التواريخ.")
                        if (targets.isEmpty()) {
                            Text("لا يوجد حساب آخر بهذه العملة. أنشئ الحساب الصحيح أولاً ثم أعد المحاولة.", color = FinanceColors.TextSecondary)
                        } else {
                            targets.forEach { target ->
                                TextButton(
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        busy = true
                                        scope.launch {
                                            runCatching { FinanceDebtOperations.reassignAccount(db, debt.id, target.id) }
                                                .onSuccess {
                                                    selectedId = target.id
                                                    reassignmentDebtId = null
                                                    status = "تم نقل الدين وجميع حركاته المرتبطة إلى حساب ${target.name}."
                                                }
                                                .onFailure { status = "تعذر نقل الدين. لم تتغير بياناته." }
                                            busy = false
                                        }
                                    }
                                ) {
                                    Text("${target.name} · ${FinanceExportData.accountType(target)} · ${target.currencyCode} #${target.id}")
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { reassignmentDebtId = null }, enabled = !busy) { Text("إغلاق") }
                }
            )
        }
        if (status.isNotBlank()) Text(status, color = FinanceColors.Primary)
    }
}

@Composable
private fun FinanceAccountEmptyCard(title: String, description: String) {
    GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(description, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
