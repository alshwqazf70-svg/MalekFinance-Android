package com.malekfinance

import java.math.BigInteger
import java.util.Calendar

/** A record-based comparison, not a score, forecast or claim about unrecorded activity. */
data class FinanceRadarSnapshot(
    val currency: String, val start: Long, val previousStart: Long, val previousEnd: Long,
    val expense: BigInteger, val previousExpense: BigInteger, val income: BigInteger,
    val recordedDays: Int, val recordCount: Int, val biggestExpense: FinanceTransaction?,
    val dailyExpenses: List<BigInteger>
) {
    val change: BigInteger get() = expense - previousExpense
}
object FinanceRadar {
    fun snapshot(rows: List<FinanceTransaction>, currency: String, now: Long): FinanceRadarSnapshot {
        val clock = FinanceTime.calendar(now)
        val start = (clock.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        val previousStart = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -7) }
        val previousEnd = (clock.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis
        val valid = rows.filter { it.currencyCode == currency && it.amountMinor > 0 && it.createdAt <= now }
        val current = valid.filter { it.createdAt >= start.timeInMillis }
        fun sum(rows: List<FinanceTransaction>, kind: String) = rows.filter { it.kind == kind }
            .fold(BigInteger.ZERO) { total, row -> total + BigInteger.valueOf(row.amountMinor) }
        val daily = (0..6).map { offset ->
            val from = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            val to = (from.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            sum(current.filter { it.createdAt >= from.timeInMillis && it.createdAt < to.timeInMillis }, "EXPENSE")
        }
        val recordedDays = current.map { row -> FinanceTime.calendar(row.createdAt).let { it.get(Calendar.YEAR) to it.get(Calendar.DAY_OF_YEAR) } }.distinct().size
        return FinanceRadarSnapshot(currency, start.timeInMillis, previousStart.timeInMillis, previousEnd,
            sum(current, "EXPENSE"), sum(valid.filter { it.createdAt >= previousStart.timeInMillis && it.createdAt <= previousEnd }, "EXPENSE"),
            sum(current, "INCOME"), recordedDays, current.size,
            current.filter { it.kind == "EXPENSE" }.sortedWith(compareByDescending<FinanceTransaction> { it.amountMinor }.thenByDescending { it.createdAt }.thenBy { it.id }).firstOrNull(), daily)
    }
}
