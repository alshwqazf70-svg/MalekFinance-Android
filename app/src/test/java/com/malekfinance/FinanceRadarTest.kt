package com.malekfinance

import java.math.BigInteger
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class FinanceRadarTest {
    private fun time(day: Int, hour: Int = 12, month: Int = Calendar.NOVEMBER): Long = FinanceTime.calendar().apply {
        clear(); set(2026, month, day, hour, 0, 0)
    }.timeInMillis
    private fun row(id: Long, at: Long, value: Long = 100, currency: String = "YER", kind: String = "EXPENSE") =
        FinanceTransaction(id = id, amountMinor = value, createdAt = at, currencyCode = currency, kind = kind, note = "سجل")
    @Test fun sevenLocalDatesAndMatchingPreviousCutoffAreExact() {
        val result = FinanceRadar.snapshot(listOf(row(1, time(9, 0)), row(2, time(15, 11)), row(3, time(15, 13)),
            row(4, time(2, 0)), row(5, time(8, 11)), row(6, time(8, 13))), "YER", time(15))
        assertEquals(time(9, 0), result.start)
        assertEquals(time(2, 0), result.previousStart)
        assertEquals(time(8), result.previousEnd)
        assertEquals(BigInteger.valueOf(200), result.expense)
        assertEquals(BigInteger.valueOf(200), result.previousExpense)
        assertEquals(2, result.recordedDays)
        assertEquals(2, result.recordCount)
        assertEquals(result.expense, result.dailyExpenses.fold(BigInteger.ZERO, BigInteger::add))
    }
    @Test fun yearAndMonthBoundariesUseCalendarsNotFixedMilliseconds() {
        val now = time(3, month = Calendar.JANUARY)
        val result = FinanceRadar.snapshot(emptyList(), "YER", now)
        val start = FinanceTime.calendar(result.start)
        assertEquals(2025, start.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, start.get(Calendar.MONTH))
        assertEquals(28, start.get(Calendar.DAY_OF_MONTH))
    }
    @Test fun currencyFutureInvalidAndSpecialMovementsDoNotInflateExpenses() {
        val result = FinanceRadar.snapshot(listOf(row(1, time(15)), row(2, time(15), currency = "USD"), row(3, time(16)),
            row(4, time(15), kind = "SAVINGS_CONTRIBUTION"), row(5, time(15), value = -50), row(6, time(15), kind = "INCOME", value = 400)), "YER", time(15))
        assertEquals(BigInteger.valueOf(100), result.expense)
        assertEquals(BigInteger.valueOf(400), result.income)
        assertEquals(3, result.recordCount)
        assertEquals(1L, result.biggestExpense!!.id)
    }
    @Test fun noLongOverflowAndNoFakeScoreInEmptySnapshot() {
        val result = FinanceRadar.snapshot(listOf(row(1,time(15),Long.MAX_VALUE),row(2,time(15),Long.MAX_VALUE)),"YER",time(15))
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(2)), result.expense)
        val empty = FinanceRadar.snapshot(emptyList(),"YER",time(15))
        assertEquals(0, empty.recordedDays)
        assertNull(empty.biggestExpense)
        assertEquals(List(7) { BigInteger.ZERO }, empty.dailyExpenses)
    }
}
