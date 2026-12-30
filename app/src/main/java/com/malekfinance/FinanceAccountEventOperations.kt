package com.malekfinance

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first

/** Database-derived deletion plans; callers must still obtain explicit user confirmation. */
object FinanceAccountEventOperations {
    data class Plan(
        val transactions: List<FinanceTransaction>,
        val debts: List<FinanceDebt>,
        val payments: List<FinanceDebtPayment>,
        val touchesSettlement: Boolean
    )

    suspend fun plan(db: FinanceDb, accountId: Long, currencyCode: String, keys: Set<String>): Plan =
        db.withTransaction { buildPlan(db, accountId, currencyCode, keys) }

    /** Re-read and delete inside one transaction: a stale UI plan is never trusted. */
    suspend fun delete(db: FinanceDb, accountId: Long, currencyCode: String, keys: Set<String>, expectedPlan: Plan? = null) =
        db.withTransaction {
            val plan = buildPlan(db, accountId, currencyCode, keys)
            if (expectedPlan != null) require(
                plan.transactions.toSet() == expectedPlan.transactions.toSet() &&
                    plan.debts.toSet() == expectedPlan.debts.toSet() &&
                    plan.payments.toSet() == expectedPlan.payments.toSet()
            ) { "Deletion plan changed; review it again" }
            plan.payments.forEach { check(db.debtPaymentDao().delete(it) == 1) }
            plan.transactions.forEach { check(db.dao().deleteCounted(it) == 1) }
            plan.debts.forEach { check(db.debtDao().delete(it) == 1) }
        }

    private suspend fun buildPlan(db: FinanceDb, accountId: Long, currencyCode: String, keys: Set<String>): Plan {
        require(keys.isNotEmpty()) { "No events selected" }
        val account = db.accountDao().findById(accountId) ?: error("Account not found")
        require(account.currencyCode == currencyCode) { "Account currency mismatch" }
        val allDebts = db.debtDao().observeAll().first()
        val allPayments = db.debtPaymentDao().observeAll().first()
        val allTransactions = db.dao().observe().first()
        val debtsById = allDebts.associateBy { it.id }
        val paymentsById = allPayments.associateBy { it.id }
        val transactionsById = allTransactions.associateBy { it.id }
        val debts = linkedMapOf<Long, FinanceDebt>()
        val payments = linkedMapOf<Long, FinanceDebtPayment>()
        val transactions = linkedMapOf<Long, FinanceTransaction>()
        val visited = mutableSetOf<Long>()
        var settlement = false

        fun verifyDebt(debt: FinanceDebt) {
            require(debt.accountId == accountId && debt.currencyCode == currencyCode) { "Debt account or currency mismatch" }
            require(debt.debtType in setOf("OWED_BY_ME", "OWED_TO_ME")) { "Invalid debt direction" }
        }
        fun addTransaction(tx: FinanceTransaction, debtId: Long? = null) {
            require(tx.accountId == accountId && tx.currencyCode == currencyCode) { "Transaction account or currency mismatch" }
            if (debtId != null) require(tx.debtId == debtId) { "Transaction debt mismatch" }
            require(tx.savingsGoalId == null && tx.billId == null && tx.recurringIncomeRuleId == null && tx.recurringExpenseRuleId == null) {
                "Transaction is owned by another feature"
            }
            transactions[tx.id] = tx
        }
        fun addPayment(payment: FinanceDebtPayment, debt: FinanceDebt) {
            verifyDebt(debt)
            require(payment.debtId == debt.id)
            val tx = transactionsById[payment.transactionId] ?: error("Payment transaction missing")
            addTransaction(tx, debt.id)
            require(tx.amountMinor == payment.amountMinor && tx.walletId == debt.walletId &&
                tx.kind == if (debt.debtType == "OWED_BY_ME") "EXPENSE" else "INCOME") {
                "Payment movement does not match debt"
            }
            payments[payment.id] = payment
        }
        fun excessRows(debt: FinanceDebt, timestamp: Long? = null): List<FinanceDebt> =
            allDebts.filter {
                it.description == "مبلغ زائد بعد تسوية الدين #${debt.id}" &&
                    (timestamp == null || it.createdAt == timestamp)
            }.onEach {
                verifyDebt(it)
                require(it.debtType != debt.debtType && it.walletId == debt.walletId && it.cashMovementRecorded) { "Invalid settlement counterpart" }
                require(allPayments.count { payment -> payment.debtId == debt.id && payment.createdAt == it.createdAt } == 1) {
                    "Settlement counterpart cannot be matched unambiguously"
                }
            }
        fun addDebtTree(debt: FinanceDebt) {
            verifyDebt(debt)
            if (!visited.add(debt.id)) return
            debts[debt.id] = debt
            allPayments.filter { it.debtId == debt.id }.forEach { addPayment(it, debt) }
            allTransactions.filter { it.debtId == debt.id }.forEach { addTransaction(it, debt.id) }
            excessRows(debt).forEach { addDebtTree(it) }
        }
        keys.forEach { key ->
            val pieces = key.split(':')
            require(pieces.size == 2 && pieces[1].toLongOrNull()?.let { it > 0 && it.toString() == pieces[1] } == true) { "Invalid event key" }
            val id = pieces[1].toLong()
            when (pieces[0]) {
                "transaction" -> {
                    val tx = transactionsById[id] ?: error("Transaction not found")
                    require(FinanceTransactionOperations.isOrdinary(tx)) { "Not an ordinary transaction" }
                    addTransaction(tx)
                }
                "debt" -> {
                    settlement = true
                    val debt = debtsById[id] ?: error("Debt not found")
                    val originalId = Regex("^مبلغ زائد بعد تسوية الدين #(\\d+)$")
                        .matchEntire(debt.description)?.groupValues?.get(1)?.toLongOrNull()
                    require(originalId == null || originalId !in debtsById) {
                        "Settlement counterpart must be deleted through its original debt or payment"
                    }
                    addDebtTree(debt)
                }
                "payment" -> {
                    settlement = true
                    val payment = paymentsById[id] ?: error("Payment not found")
                    val debt = debtsById[payment.debtId] ?: error("Payment debt missing")
                    addPayment(payment, debt)
                    excessRows(debt, payment.createdAt).forEach { addDebtTree(it) }
                }
                else -> error("Unknown event key")
            }
        }
        val ids = transactions.keys
        require(allPayments.none { it.transactionId in ids && it.id !in payments }) { "Transaction has another payment" }
        require(db.savingsEntryDao().observeAll().first().none { it.transactionId in ids }) { "Transaction has savings entry" }
        require(db.billPaymentDao().observeAll().first().none { it.transactionId in ids }) { "Transaction has bill payment" }
        require(db.recurringIncomeEntryDao().observeAll().first().none { it.transactionId in ids }) { "Transaction has recurring income entry" }
        require(db.recurringExpenseEntryDao().observeAll().first().none { it.transactionId in ids }) { "Transaction has recurring expense entry" }
        return Plan(transactions.values.toList(), debts.values.toList(), payments.values.toList(), settlement)
    }
}
