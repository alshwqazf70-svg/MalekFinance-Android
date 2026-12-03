package com.malekfinance

import java.math.BigInteger

/** Read-only UI projection. Never changes ledger rules or persisted records. */
data class FinanceAccountEvent(
    val key: String, val timestamp: Long, val description: String, val amountMinor: Long,
    val credit: Boolean, val purchase: Boolean, val payment: Boolean, val debtId: Long? = null
)
data class FinanceAccountPosition(val owedToMe: BigInteger, val owedByMe: BigInteger) {
    val net: BigInteger get() = owedToMe - owedByMe
}
object FinanceAccountStatement {
    fun position(debts: List<FinanceDebt>, payments: List<FinanceDebtPayment>, currency: String, accountId: Long? = null, asOf: Long = Long.MAX_VALUE): FinanceAccountPosition {
        val matching = debts.filter { it.currencyCode == currency && (accountId == null || it.accountId == accountId) && it.createdAt <= asOf }
        val paymentsByDebt = payments.filter { it.createdAt <= asOf }.groupBy { it.debtId }
        var mine = BigInteger.ZERO; var theirs = BigInteger.ZERO
        matching.forEach { debt ->
            val remaining = FinanceDebtPolicy.outstanding(debt.principalMinor, paymentsByDebt[debt.id].orEmpty())
            when (debt.debtType) { "OWED_TO_ME" -> mine += remaining; "OWED_BY_ME" -> theirs += remaining }
        }
        return FinanceAccountPosition(mine, theirs)
    }
    fun events(account: FinanceAccount, transactions: List<FinanceTransaction>, debts: List<FinanceDebt>, payments: List<FinanceDebtPayment>): List<FinanceAccountEvent> {
        val ownDebts = debts.filter { it.accountId == account.id && it.currencyCode == account.currencyCode }.associateBy { it.id }
        val ownPayments = payments.filter { it.debtId in ownDebts }
        val paymentTransactionIds = ownPayments.map { it.transactionId }.toSet()
        val events = mutableListOf<FinanceAccountEvent>()
        ownDebts.values.forEach { debt ->
            events += FinanceAccountEvent("debt:${debt.id}",debt.createdAt,debt.description.ifBlank { if(debt.debtType=="OWED_BY_ME") "دين مستحق للحساب" else "دين مستحق لي" },debt.principalMinor,debt.debtType=="OWED_TO_ME",!debt.cashMovementRecorded && debt.debtType=="OWED_BY_ME" && debt.description.startsWith("شراء آجل:"),false,debt.id)
        }
        ownPayments.forEach { payment ->
            val debt = ownDebts.getValue(payment.debtId)
            events += FinanceAccountEvent("payment:${payment.id}",payment.createdAt,if(debt.debtType=="OWED_BY_ME") "سداد دين" else "تحصيل دين",payment.amountMinor,debt.debtType=="OWED_BY_ME",false,true,debt.id)
        }
        transactions.filter { it.accountId==account.id && it.currencyCode==account.currencyCode && it.id !in paymentTransactionIds && it.debtId == null }
            .forEach { tx -> events += FinanceAccountEvent("transaction:${tx.id}",tx.createdAt,tx.note.ifBlank { tx.category },tx.amountMinor,tx.kind in setOf("INCOME","SAVINGS_WITHDRAWAL","DEBT_RECEIVED"),tx.kind=="EXPENSE",false) }
        return events.sortedWith(compareByDescending<FinanceAccountEvent> { it.timestamp }.thenBy { it.key })
    }
}
