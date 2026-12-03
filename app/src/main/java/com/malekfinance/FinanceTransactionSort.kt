package com.malekfinance

import java.text.Collator
import java.util.Locale

enum class FinanceTransactionSort(val label: String) {
    NEWEST("الأحدث أولاً"), OLDEST("الأقدم أولاً"),
    AMOUNT_DESC("المبلغ: الأكبر أولاً"), AMOUNT_ASC("المبلغ: الأصغر أولاً"),
    CATEGORY("التصنيف أبجدياً"), TYPE("نوع العملية")
}

/** Shared by journal, account book and exports. Stable ties; never subtract Long amounts. */
object FinanceTransactionOrdering {
    fun sort(rows: List<FinanceTransaction>, order: FinanceTransactionSort): List<FinanceTransaction> {
        val arabic = Collator.getInstance(Locale("ar"))
        val tie = compareByDescending<FinanceTransaction> { it.createdAt }.thenByDescending { it.id }
        val comparator = when (order) {
            FinanceTransactionSort.NEWEST -> tie
            FinanceTransactionSort.OLDEST -> compareBy<FinanceTransaction> { it.createdAt }.thenBy { it.id }
            // Currency groups precede amount ordering: no implied exchange-rate comparison.
            FinanceTransactionSort.AMOUNT_DESC -> compareBy<FinanceTransaction> { it.currencyCode }.thenByDescending { it.amountMinor }.then(tie)
            FinanceTransactionSort.AMOUNT_ASC -> compareBy<FinanceTransaction> { it.currencyCode }.thenBy { it.amountMinor }.then(tie)
            FinanceTransactionSort.CATEGORY -> Comparator<FinanceTransaction> { a, b -> arabic.compare(a.category, b.category) }.then(tie)
            FinanceTransactionSort.TYPE -> Comparator<FinanceTransaction> { a, b -> arabic.compare(FinanceTransactionLabels.arabic(a.kind), FinanceTransactionLabels.arabic(b.kind)) }.then(tie)
        }
        return rows.sortedWith(comparator)
    }
}
