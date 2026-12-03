package com.malekfinance

import java.math.BigInteger

/** Options are immutable so the saved file can use the exact preview the user approved. */
data class FinanceExportOptions(
    val sort: FinanceTransactionSort = FinanceTransactionSort.NEWEST,
    val accounts: List<FinanceAccount> = emptyList(),
    val scopeDescription: String = "كل السجلات المرسلة للتصدير",
    val startInclusive: Long? = null,
    val endExclusive: Long? = null,
    val generatedAt: Long = System.currentTimeMillis()
)
data class FinanceExportSnapshot(
    val rows: List<FinanceTransaction>, val income: BigInteger, val expense: BigInteger,
    val firstDate: Long?, val lastDate: Long?
) { val net: BigInteger get() = income - expense }

object FinanceExportData {
    fun snapshot(wallet: FinanceWallet, rows: List<FinanceTransaction>, sort: FinanceTransactionSort): FinanceExportSnapshot {
        val matching = FinanceTransactionOrdering.sort(rows.filter { it.walletId == wallet.id && it.currencyCode == wallet.currencyCode }, sort)
        fun total(kind: String) = matching.filter { it.kind == kind && it.amountMinor > 0 }.fold(BigInteger.ZERO) { sum, row -> sum + BigInteger.valueOf(row.amountMinor) }
        return FinanceExportSnapshot(matching, total("INCOME"), total("EXPENSE"), matching.minOfOrNull { it.createdAt }, matching.maxOfOrNull { it.createdAt })
    }
    /** Resolve only the exact identity and currency, never a guessed/same-name account. */
    fun account(row: FinanceTransaction, accounts: List<FinanceAccount>): FinanceAccount? =
        row.accountId?.let { id -> accounts.firstOrNull { it.id == id && it.currencyCode == row.currencyCode } }
    fun accountLabel(row: FinanceTransaction, accounts: List<FinanceAccount>): String =
        account(row, accounts)?.name ?: if (row.accountId == null) "دون حساب" else "حساب #${row.accountId}"
    fun accountType(account: FinanceAccount?): String = when(account?.accountType) {
        "PERSON" -> "شخص"; "BUSINESS" -> "محل / جهة"; "ENTITY" -> "أخرى"; else -> "—"
    }
}
