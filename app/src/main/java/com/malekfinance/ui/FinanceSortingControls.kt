package com.malekfinance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.malekfinance.*

@Composable
internal fun FinanceSortControls(selected: FinanceTransactionSort, onSelect: (FinanceTransactionSort) -> Unit) {
    Text("ترتيب العمليات")
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(FinanceTransactionSort.values().toList()) { order ->
            FilterChip(selected = selected == order, onClick = { onSelect(order) }, label = { Text(order.label) })
        }
    }
    if (selected == FinanceTransactionSort.AMOUNT_ASC || selected == FinanceTransactionSort.AMOUNT_DESC) Text("تُجمع كل عملة مستقلة قبل ترتيب مبالغها؛ لا تُقارن عملات مختلفة.")
}

/** null = all, -1 = unlinked. Include type, currency and ID to disambiguate equal names. */
@Composable
internal fun FinanceAccountFilter(accounts: List<FinanceAccount>, selectedId: Long?, onSelect: (Long?) -> Unit) {
    Text("الحساب المرتبط")
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item { FilterChip(selected = selectedId == null, onClick = { onSelect(null) }, label = { Text("كل الحسابات") }) }
        item { FilterChip(selected = selectedId == -1L, onClick = { onSelect(-1L) }, label = { Text("دون حساب") }) }
        items(accounts, key = { it.id }) { account ->
            FilterChip(selected = selectedId == account.id, onClick = { onSelect(account.id) }, label = {
                Text("${account.name} · ${FinanceExportData.accountType(account)} · ${account.currencyCode} #${account.id}")
            })
        }
    }
}

@Composable
internal fun FinanceKindFilter(kinds: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    Text("نوع العملية")
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item { FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("كل الأنواع") }) }
        items(kinds.distinct().sorted()) { kind ->
            FilterChip(selected = selected == kind, onClick = { onSelect(kind) }, label = { Text(FinanceTransactionLabels.arabic(kind)) })
        }
    }
}

internal data class PendingFinanceExport(val wallet: FinanceWallet, val rows: List<FinanceTransaction>, val options: FinanceExportOptions)
