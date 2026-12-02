package com.malekfinance

import java.math.BigInteger
import java.util.Calendar

/** Read-only, currency-isolated planning. Scheduled amounts never enter the cash ledger. */
data class FinanceAgendaItem(
    val key: String, val title: String, val amountMinor: Long, val dueAt: Long,
    val walletId: Long, val incoming: Boolean, val tool: String
)
data class FinanceBudgetPulse(val budget: FinanceBudget, val spent: BigInteger) {
    val remaining: BigInteger get() = BigInteger.valueOf(budget.limitMinor).subtract(spent)
    val usage: Int get() = FinanceBudgetPolicy.usagePercent(spent, budget.limitMinor)
}
data class FinanceGoalPulse(val goal: FinanceSavingsGoal, val saved: BigInteger) {
    val progress: Int get() = FinanceSavingsPolicy.progressPercent(saved, goal.targetMinor)
}
data class FinanceCategoryPulse(val name: String, val amount: BigInteger)
data class FinanceCommandSnapshot(
    val currency: String, val currentExpense: BigInteger, val comparablePreviousExpense: BigInteger,
    val comparisonEndAt: Long, val categories: List<FinanceCategoryPulse>,
    val agenda: List<FinanceAgendaItem>, val budgets: List<FinanceBudgetPulse>, val goals: List<FinanceGoalPulse>,
    val owedByMe: BigInteger, val owedToMe: BigInteger
) {
    val change: BigInteger get() = currentExpense.subtract(comparablePreviousExpense)
    val scheduledOut: BigInteger get() = agenda.filter { !it.incoming }.fold(BigInteger.ZERO) { sum, it -> sum + BigInteger.valueOf(it.amountMinor) }
    val scheduledIn: BigInteger get() = agenda.filter { it.incoming }.fold(BigInteger.ZERO) { sum, it -> sum + BigInteger.valueOf(it.amountMinor) }
}

object FinanceCommandCenter {
    fun snapshot(
        transactions: List<FinanceTransaction>, currency: String, now: Long,
        bills: List<FinanceBill> = emptyList(), incomes: List<FinanceRecurringIncomeRule> = emptyList(),
        expenses: List<FinanceRecurringExpenseRule> = emptyList(), budgets: List<FinanceBudget> = emptyList(),
        goals: List<FinanceSavingsGoal> = emptyList(), savings: List<FinanceSavingsEntry> = emptyList(),
        debts: List<FinanceDebt> = emptyList(), payments: List<FinanceDebtPayment> = emptyList()
    ): FinanceCommandSnapshot {
        val month = FinanceBudgetPolicy.monthWindow(now)
        val clock = Calendar.getInstance().apply { timeInMillis = now }
        val previousStart = Calendar.getInstance().apply { timeInMillis = month.startMillis; add(Calendar.MONTH, -1) }
        val comparableEnd = (previousStart.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, clock.get(Calendar.DAY_OF_MONTH).coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
            set(Calendar.HOUR_OF_DAY, clock.get(Calendar.HOUR_OF_DAY)); set(Calendar.MINUTE, clock.get(Calendar.MINUTE))
            set(Calendar.SECOND, clock.get(Calendar.SECOND)); set(Calendar.MILLISECOND, clock.get(Calendar.MILLISECOND))
        }.timeInMillis
        val valid = transactions.filter { it.currencyCode == currency && it.amountMinor > 0 && it.createdAt <= now }
        val current = valid.filter { it.kind == "EXPENSE" && it.createdAt >= month.startMillis }
        fun sum(rows: List<FinanceTransaction>) = rows.fold(BigInteger.ZERO) { total, row -> total + BigInteger.valueOf(row.amountMinor) }
        // Next seven local calendar dates, including today, plus overdue items.
        // Only each rule's next occurrence is shown; do not invent additional payments.
        val horizon = (clock.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 7)
        }.timeInMillis
        val agenda = buildList {
            bills.filter { it.isActive && it.currencyCode == currency && it.amountMinor > 0 && it.nextDueAt >= 0 && it.nextDueAt < horizon }.forEach {
                add(FinanceAgendaItem("bill:${it.id}", it.title, it.amountMinor, it.nextDueAt, it.walletId, false, "الفواتير"))
            }
            incomes.filter { it.isActive && it.currencyCode == currency && it.amountMinor > 0 && it.nextDueAt >= 0 && it.nextDueAt < horizon }.forEach {
                add(FinanceAgendaItem("income:${it.id}", it.title, it.amountMinor, it.nextDueAt, it.walletId, true, "الدخل المتكرر"))
            }
            expenses.filter { it.isActive && it.currencyCode == currency && it.amountMinor > 0 && it.nextDueAt >= 0 && it.nextDueAt < horizon }.forEach {
                add(FinanceAgendaItem("expense:${it.id}", it.title, it.amountMinor, it.nextDueAt, it.walletId, false, "المصروف المتكرر"))
            }
        }.sortedWith(compareBy<FinanceAgendaItem> { it.dueAt }.thenBy { it.key })
        val paymentGroups = payments.filter { it.createdAt <= now }.groupBy { it.debtId }
        fun outstanding(direction: String) = debts.filter { it.currencyCode == currency && it.debtType == direction && it.createdAt <= now }
            .fold(BigInteger.ZERO) { total, debt -> total + FinanceDebtPolicy.outstanding(debt.principalMinor, paymentGroups[debt.id].orEmpty()) }
        val savingsGroups = savings.filter { it.createdAt <= now }.groupBy { it.goalId }
        return FinanceCommandSnapshot(
            currency, sum(current), sum(valid.filter { it.kind == "EXPENSE" && it.createdAt >= previousStart.timeInMillis && it.createdAt <= comparableEnd }),
            comparableEnd,
            current.groupBy { it.category.ifBlank { "عام" } }.map { (name, rows) -> FinanceCategoryPulse(name, sum(rows)) }
                .sortedWith(compareByDescending<FinanceCategoryPulse> { it.amount }.thenBy { it.name }),
            agenda,
            budgets.filter { it.currencyCode == currency && it.periodKey == month.periodKey && it.limitMinor > 0 }
                .map { FinanceBudgetPulse(it, FinanceBudgetPolicy.calculateSpent(it, valid, month.startMillis, month.endExclusiveMillis)) }
                .sortedWith(compareByDescending<FinanceBudgetPulse> { it.usage }.thenBy { it.budget.id }),
            goals.filter { it.currencyCode == currency && it.targetMinor > 0 && it.createdAt <= now }
                .map { FinanceGoalPulse(it, FinanceSavingsPolicy.balance(savingsGroups[it.id].orEmpty())) }
                .sortedWith(compareBy<FinanceGoalPulse> { it.progress >= 100 }.thenByDescending { it.progress }.thenBy { it.goal.id }),
            outstanding("OWED_BY_ME"), outstanding("OWED_TO_ME")
        )
    }
}
