package com.malekfinance

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class FinanceReportAnalyticsTest {
    private fun time(day: Int, month: Int = Calendar.JUNE, year: Int = 2026): Long =
        Calendar.getInstance(FinanceTime.timeZone()).apply { clear(); set(year, month, day, 12, 0, 0) }.timeInMillis

    @Test
    fun monthlyTimelineSeparatesIncomeExpenseAndCurrency() {
        val rows = listOf(
            FinanceTransaction(amountMinor = 10_000, kind = "INCOME", note = "salary", walletId = 1, currencyCode = "YER", createdAt = time(10)),
            FinanceTransaction(amountMinor = 2_500, kind = "EXPENSE", note = "food", walletId = 1, currencyCode = "YER", createdAt = time(11)),
            FinanceTransaction(amountMinor = 99_000, kind = "EXPENSE", note = "other wallet", walletId = 2, currencyCode = "YER", createdAt = time(11)),
            FinanceTransaction(amountMinor = 88_000, kind = "INCOME", note = "other currency", walletId = 1, currencyCode = "USD", createdAt = time(11)),
            FinanceTransaction(amountMinor = 7_000, kind = "EXPENSE", note = "future dated", walletId = 1, currencyCode = "YER", createdAt = time(21))
        )
        val timeline = FinanceReportAnalytics.timeline(rows, 1, "YER", FinanceReportRange.MONTHLY, time(20))
        val currentMonth = timeline.last()
        assertEquals("10000", currentMonth.incomeMinor.toString())
        assertEquals("2500", currentMonth.expenseMinor.toString())
        assertEquals(12, timeline.size)
    }

    @Test
    fun reportsExcludeDebtPrincipalAndSavingsMovementsFromIncomeExpenseTotals() {
        val rows = listOf(
            FinanceTransaction(amountMinor = 1_000, kind = "INCOME", note = "دخل", walletId = 1, currencyCode = "YER", createdAt = time(10)),
            FinanceTransaction(amountMinor = 300, kind = "EXPENSE", note = "مصروف", walletId = 1, currencyCode = "YER", createdAt = time(10)),
            FinanceTransaction(amountMinor = 5_000, kind = "DEBT_RECEIVED", note = "قرض مستلم", walletId = 1, currencyCode = "YER", createdAt = time(10)),
            FinanceTransaction(amountMinor = 2_000, kind = "DEBT_ISSUED", note = "سلفة", walletId = 1, currencyCode = "YER", createdAt = time(10)),
            FinanceTransaction(amountMinor = 400, kind = "SAVINGS_CONTRIBUTION", note = "ادخار", walletId = 1, currencyCode = "YER", createdAt = time(10)),
            FinanceTransaction(amountMinor = 100, kind = "SAVINGS_WITHDRAWAL", note = "سحب ادخار", walletId = 1, currencyCode = "YER", createdAt = time(10))
        )
        val result = FinanceReportAnalytics.customRange(rows, 1, "YER", time(1), time(30))
        assertEquals("1000", result.incomeMinor.toString())
        assertEquals("300", result.expenseMinor.toString())
    }

    @Test
    fun categoryBreakdownGroupsOnlyPositiveExpensesForCurrentRange() {
        val rows = listOf(
            FinanceTransaction(amountMinor = 1_000, kind = "EXPENSE", note = "a", category = "طعام", walletId = 1, currencyCode = "YER", createdAt = time(4)),
            FinanceTransaction(amountMinor = 2_000, kind = "EXPENSE", note = "b", category = "طعام", walletId = 1, currencyCode = "YER", createdAt = time(5)),
            FinanceTransaction(amountMinor = 3_000, kind = "EXPENSE", note = "c", category = "نقل", walletId = 1, currencyCode = "YER", createdAt = time(6)),
            FinanceTransaction(amountMinor = 9_000, kind = "INCOME", note = "not expense", category = "راتب", walletId = 1, currencyCode = "YER", createdAt = time(6))
        )
        val result = FinanceReportAnalytics.categoryBreakdown(rows, 1, "YER", FinanceReportRange.MONTHLY, time(20))
        assertEquals("طعام", result.first().category)
        assertEquals("3000", result.first().amountMinor.toString())
        assertEquals(2, result.size)
    }

    @Test
    fun yearlyTimelineContainsFiveYearsAndDoesNotMixWallets() {
        val rows = listOf(
            FinanceTransaction(amountMinor = 1_000, kind = "INCOME", note = "this year", walletId = 1, currencyCode = "YER", createdAt = time(5)),
            FinanceTransaction(amountMinor = 9_000, kind = "INCOME", note = "other wallet", walletId = 3, currencyCode = "YER", createdAt = time(5))
        )
        val timeline = FinanceReportAnalytics.timeline(rows, 1, "YER", FinanceReportRange.YEARLY, time(20))
        assertEquals(5, timeline.size)
        assertEquals("1000", timeline.last().incomeMinor.toString())
    }
    @Test
    fun customDateRangeIncludesStartAndExcludesDayAfterEnd() {
        val start = time(10)
        val endExclusive = time(13)
        val rows = listOf(
            FinanceTransaction(amountMinor = 1_000, kind = "EXPENSE", note = "start", category = "طعام", walletId = 1, currencyCode = "YER", createdAt = time(10)),
            FinanceTransaction(amountMinor = 2_000, kind = "INCOME", note = "middle", walletId = 1, currencyCode = "YER", createdAt = time(11)),
            FinanceTransaction(amountMinor = 3_000, kind = "EXPENSE", note = "end", category = "نقل", walletId = 1, currencyCode = "YER", createdAt = time(12)),
            FinanceTransaction(amountMinor = 9_000, kind = "EXPENSE", note = "outside", walletId = 1, currencyCode = "YER", createdAt = time(13))
        )
        val result = FinanceReportAnalytics.customRange(rows, 1, "YER", start, endExclusive)
        assertEquals("4000", result.expenseMinor.toString())
        assertEquals("2000", result.incomeMinor.toString())
        assertEquals(2, FinanceReportAnalytics.customCategoryBreakdown(rows, 1, "YER", start, endExclusive).size)
    }

    @Test
    fun quickPeriodWindowHasInclusiveStartAndExclusiveFutureSafeEnd() {
        val now = time(20)
        val (start, end) = FinanceReportAnalytics.periodWindow(FinanceReportRange.MONTHLY, now)
        val calendar = Calendar.getInstance(FinanceTime.timeZone()).apply { timeInMillis = start }
        assertEquals(1, calendar.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, calendar.get(Calendar.HOUR_OF_DAY))
        assertEquals(true, end > now)
        assertEquals(true, end <= now + 1L)
    }

}
