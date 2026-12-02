package com.malekfinance

/** Stable Arabic labels for ledger transaction kinds in UI and exported reports. */
object FinanceTransactionLabels {
    fun arabic(kind: String): String = when (kind) {
        "INCOME" -> "دخل"
        "EXPENSE" -> "مصروف"
        "DEBT_ISSUED" -> "سلفة/دين دفعته"
        "DEBT_RECEIVED" -> "قرض/دين استلمته"
        "SAVINGS_CONTRIBUTION" -> "إيداع ادخار"
        "SAVINGS_WITHDRAWAL" -> "سحب من الادخار"
        else -> "عملية أخرى"
    }
}
