package com.malekfinance

import java.math.BigInteger
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class FinancePlanningGuideTest {
    private fun time(day: Int, month: Int = Calendar.NOVEMBER, year: Int = 2026) = FinanceTime.calendar().apply {
        clear(); set(year, month, day, 12, 0, 0)
    }.timeInMillis
    @Test fun budgetIncludesTodayAndNeverOverallocatesMinorUnits() {
        val pace = FinancePlanningGuide.budget(1000, BigInteger.valueOf(99), time(28))
        assertEquals(3, pace.daysIncludingToday)
        assertEquals(BigInteger.valueOf(300), pace.dailyAllocation)
    }
    @Test fun monthEndAndLeapDayAreCalendarBased() {
        assertEquals(1, FinancePlanningGuide.budget(100,BigInteger.ZERO,time(29,Calendar.FEBRUARY,2028)).daysIncludingToday)
        assertEquals(2, FinancePlanningGuide.budget(100,BigInteger.ZERO,time(28,Calendar.FEBRUARY,2028)).daysIncludingToday)
    }
    @Test fun exceededBudgetHasNoNegativeDailyAllowance() {
        val pace = FinancePlanningGuide.budget(100,BigInteger.valueOf(Long.MAX_VALUE),time(1))
        assertEquals(BigInteger.ZERO,pace.dailyAllocation)
        assertEquals(BigInteger.valueOf(100)-BigInteger.valueOf(Long.MAX_VALUE),pace.remaining)
    }
    @Test fun goalRoundsUpAndSubtractsCurrentSavings() {
        assertEquals(BigInteger.valueOf(34),FinancePlanningGuide.monthlyGoalContribution(200,BigInteger.valueOf(100),3))
        assertEquals(BigInteger.ZERO,FinancePlanningGuide.monthlyGoalContribution(100,BigInteger.valueOf(200),12))
    }
    @Test(expected = IllegalArgumentException::class) fun zeroMonthsCannotProduceInfiniteOrFakeContribution() {
        FinancePlanningGuide.monthlyGoalContribution(100,BigInteger.ZERO,0)
    }
}
