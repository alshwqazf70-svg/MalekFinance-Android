package com.malekfinance

import java.math.BigInteger
import java.util.Calendar

/** Illustrative allocations only. Never authorize spending or schedule ledger mutations. */
object FinancePlanningGuide {
    data class BudgetPace(val remaining: BigInteger, val daysIncludingToday: Int, val dailyAllocation: BigInteger)
    fun budget(limit: Long, spent: BigInteger, now: Long): BudgetPace {
        require(limit > 0 && spent.signum() >= 0)
        val calendar = FinanceTime.calendar(now)
        val days = calendar.getActualMaximum(Calendar.DAY_OF_MONTH) - calendar.get(Calendar.DAY_OF_MONTH) + 1
        val remaining = BigInteger.valueOf(limit) - spent
        return BudgetPace(remaining, days, remaining.max(BigInteger.ZERO).divide(BigInteger.valueOf(days.toLong())))
    }
    fun monthlyGoalContribution(target: Long, saved: BigInteger, months: Int): BigInteger {
        require(target > 0 && months in 1..120)
        val remaining = (BigInteger.valueOf(target) - saved).max(BigInteger.ZERO)
        val divisor = BigInteger.valueOf(months.toLong())
        // Round UP to a whole minor currency unit, so the illustrative sum reaches target.
        return (remaining + divisor - BigInteger.ONE).divide(divisor)
    }
}
