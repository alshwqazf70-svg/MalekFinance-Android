package com.malekfinance

import java.math.BigInteger
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceCommandCenterTest {
    private fun time(month: Int = Calendar.NOVEMBER, day: Int = 15, hour: Int = 12, year: Int = 2026): Long = Calendar.getInstance().apply {
        clear(); set(year, month, day, hour, 0, 0)
    }.timeInMillis
    private fun row(value: Long, at: Long = time(), currency: String = "YER", kind: String = "EXPENSE", category: String = "عام") =
        FinanceTransaction(amountMinor = value, note = "test", kind = kind, currencyCode = currency, createdAt = at, category = category)
    private fun bill(id: Long = 1, at: Long = time(), active: Boolean = true, currency: String = "YER") =
        FinanceBill(id = id, title = "فاتورة", categoryName = "عام", amountMinor = 100, currencyCode = currency,
            walletId = 1, frequency = "MONTHLY", anchorDay = 15, anchorMonth = 0, nextDueAt = at, isActive = active)

    @Test fun comparesOnlyMatchingElapsedPartOfPreviousMonth() {
        val rows = listOf(row(100), row(200, time(Calendar.OCTOBER, 15, 11)), row(999, time(Calendar.OCTOBER, 15, 13)),
            row(888, time(Calendar.OCTOBER, 30)), row(777, time(day = 16)), row(555, currency = "USD"))
        val result = FinanceCommandCenter.snapshot(rows, "YER", time())
        assertEquals(BigInteger.valueOf(100), result.currentExpense)
        assertEquals(BigInteger.valueOf(200), result.comparablePreviousExpense)
        assertEquals(BigInteger.valueOf(-100), result.change)
    }

    @Test fun previousMonthClampsToItsLastDayWithoutCalendarRollover() {
        val now = time(Calendar.MARCH, 31)
        val result = FinanceCommandCenter.snapshot(listOf(row(100, time(Calendar.FEBRUARY, 28, 11)), row(900, time(Calendar.FEBRUARY, 28, 13))), "YER", now)
        assertEquals(time(Calendar.FEBRUARY, 28), result.comparisonEndAt)
        assertEquals(BigInteger.valueOf(100), result.comparablePreviousExpense)
    }

    @Test fun januaryComparisonCrossesYearBoundary() {
        val result = FinanceCommandCenter.snapshot(listOf(row(300, time(Calendar.DECEMBER, 10, year = 2025))), "YER", time(Calendar.JANUARY, 15))
        assertEquals(BigInteger.valueOf(300), result.comparablePreviousExpense)
    }

    @Test fun agendaIncludesOverdueButExcludesInactiveOtherCurrencyAndHorizonBoundary() {
        val result = FinanceCommandCenter.snapshot(emptyList(), "YER", time(), bills = listOf(
            bill(1, time(day = 1)), bill(2, time(day = 21, hour = 23)), bill(3, time(day = 22, hour = 0)),
            bill(4, active = false), bill(5, currency = "USD")))
        assertEquals(listOf("bill:1", "bill:2"), result.agenda.map { it.key })
        assertEquals(BigInteger.valueOf(200), result.scheduledOut)
        assertEquals(BigInteger.ZERO, result.scheduledIn)
        assertEquals(BigInteger.ZERO, result.currentExpense)
    }

    @Test fun agendaSeparatesSourcesEvenWhenIdsMatchAndNeverGeneratesExtraOccurrences() {
        val income = FinanceRecurringIncomeRule(id = 1, title = "راتب", incomeType = "SALARY", amountMinor = 500,
            currencyCode = "YER", walletId = 1, frequency = "WEEKLY", anchorDay = 1, nextDueAt = time(day = 1))
        val expense = FinanceRecurringExpenseRule(id = 1, title = "إيجار", categoryName = "سكن", amountMinor = 200,
            currencyCode = "YER", walletId = 1, frequency = "MONTHLY", anchorDay = 15, nextDueAt = time())
        val result = FinanceCommandCenter.snapshot(emptyList(), "YER", time(), listOf(bill()), listOf(income), listOf(expense))
        assertEquals(3, result.agenda.size)
        assertEquals(3, result.agenda.map { it.key }.distinct().size)
        assertEquals(BigInteger.valueOf(500), result.scheduledIn)
        assertEquals(BigInteger.valueOf(300), result.scheduledOut)
    }

    @Test fun budgetsIgnoreFutureWrongCurrencyAndPreviousPeriod() {
        val key = FinanceBudgetPolicy.monthWindow(time()).periodKey
        val budget = FinanceBudget(1, "عام", "YER", key, 100)
        val result = FinanceCommandCenter.snapshot(listOf(row(150), row(900, time(day = 16))), "YER", time(),
            budgets = listOf(budget, budget.copy(id = 2, periodKey = "2026-10"), budget.copy(id = 3, currencyCode = "USD")))
        assertEquals(1, result.budgets.size)
        assertEquals(150, result.budgets.single().usage)
        assertEquals(BigInteger.valueOf(-50), result.budgets.single().remaining)
    }

    @Test fun goalProgressUsesNetEntriesAndIsolatesCurrency() {
        val goal = FinanceSavingsGoal(1, "سفر", 1000, "YER", 1, createdAt = 0)
        val entries = listOf(FinanceSavingsEntry(1, 1, 1, "CONTRIBUTION", 500, 0), FinanceSavingsEntry(2, 1, 2, "WITHDRAWAL", 100, 0),
            FinanceSavingsEntry(3, 1, 3, "CONTRIBUTION", 999, time(day = 16)))
        val result = FinanceCommandCenter.snapshot(emptyList(), "YER", time(), goals = listOf(goal, goal.copy(id = 2, currencyCode = "USD")), savings = entries)
        assertEquals(1, result.goals.size)
        assertEquals(BigInteger.valueOf(400), result.goals.single().saved)
        assertEquals(40, result.goals.single().progress)
    }

    @Test fun debtTotalsAreRemainingNotOriginalAndExcludeFuturePayments() {
        val debt = FinanceDebt(1, "أحمد", "", "OWED_BY_ME", 1000, "YER", 1, createdAt = 0)
        val result = FinanceCommandCenter.snapshot(emptyList(), "YER", time(), debts = listOf(debt, debt.copy(id = 2, debtType = "OWED_TO_ME", principalMinor = 300), debt.copy(id = 3, currencyCode = "USD")),
            payments = listOf(FinanceDebtPayment(1, 1, 1, 200, 0), FinanceDebtPayment(2, 1, 2, 900, time(day = 16))))
        assertEquals(BigInteger.valueOf(800), result.owedByMe)
        assertEquals(BigInteger.valueOf(300), result.owedToMe)
    }

    @Test fun categoriesAndTotalsNeverOverflowLongOrIncludeSpecialMovements() {
        val result = FinanceCommandCenter.snapshot(listOf(row(Long.MAX_VALUE), row(Long.MAX_VALUE), row(500, kind = "SAVINGS_CONTRIBUTION"), row(-100)), "YER", time())
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE) * BigInteger.TWO, result.currentExpense)
        assertEquals(result.currentExpense, result.categories.single().amount)
    }

    @Test fun emptyStateDoesNotFabricateScoresMoneyOrFutureIncome() {
        val result = FinanceCommandCenter.snapshot(emptyList(), "YER", time())
        assertEquals(BigInteger.ZERO, result.scheduledIn)
        assertEquals(BigInteger.ZERO, result.owedByMe)
        assertTrue(result.budgets.isEmpty() && result.goals.isEmpty() && result.categories.isEmpty() && result.agenda.isEmpty())
    }
}
