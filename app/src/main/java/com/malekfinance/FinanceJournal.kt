package com.malekfinance

import java.math.BigDecimal
import java.math.BigInteger

/** Read-only journal projection. Never mutates records or combines currencies. */
data class FinanceJournalQuery(
    val text: String = "", val kind: String? = null, val category: String? = null,
    val currency: String? = null, val startInclusive: Long? = null,
    val endExclusive: Long? = null, val newestFirst: Boolean = true,
    val sort: FinanceTransactionSort? = null, val accountId: Long? = null, val unlinkedOnly: Boolean = false,
    val walletId: Long? = null
)
data class FinanceJournalTotal(val currency: String, val count: Int, val income: BigInteger, val expense: BigInteger) {
    val net: BigInteger get() = income - expense
}
object FinanceJournal {
    private fun normalize(text: String): String = buildString {
        text.trim().forEach { character ->
            append(when (character) {
                in '٠'..'٩' -> '0' + (character - '٠')
                in '۰'..'۹' -> '0' + (character - '۰')
                '٫' -> '.'
                '٬' -> return@forEach
                else -> character
            })
        }
    }
    fun filter(rows: List<FinanceTransaction>, query: FinanceJournalQuery): List<FinanceTransaction> {
        val text = normalize(query.text)
        val filtered = rows.filter { row ->
            (query.kind == null || row.kind == query.kind) &&
                (query.category == null || row.category == query.category) &&
                (query.currency == null || row.currencyCode == query.currency) &&
                (query.walletId == null || row.walletId == query.walletId) &&
                (query.accountId == null || row.accountId == query.accountId) &&
                (!query.unlinkedOnly || row.accountId == null) &&
                (query.startInclusive == null || row.createdAt >= query.startInclusive) &&
                (query.endExclusive == null || row.createdAt < query.endExclusive) &&
                (text.isEmpty() || normalize(row.note).contains(text, true) || normalize(row.category).contains(text, true) ||
                    BigDecimal.valueOf(row.amountMinor, 2).toPlainString().contains(text))
        }
        return FinanceTransactionOrdering.sort(filtered, query.sort ?: if (query.newestFirst) FinanceTransactionSort.NEWEST else FinanceTransactionSort.OLDEST)
    }
    /** Cash-neutral movements (savings/credit) are not income or expense. */
    fun totals(rows: List<FinanceTransaction>): List<FinanceJournalTotal> = rows.groupBy { it.currencyCode }.toSortedMap().map { (currency, group) ->
        fun sum(kind: String) = group.filter { it.kind == kind && it.amountMinor > 0 }
            .fold(BigInteger.ZERO) { sum, row -> sum + BigInteger.valueOf(row.amountMinor) }
        FinanceJournalTotal(currency, group.size, sum("INCOME"), sum("EXPENSE"))
    }
}
