package com.malekfinance

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceTimeTest {
    @Test
    fun financeCalendarUsesCurrentDeviceTimezone() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertEquals(0, FinanceTime.calendar(0L).get(Calendar.HOUR_OF_DAY))
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+05:00"))
            val local = FinanceTime.calendar(0L)
            assertEquals(5, local.get(Calendar.HOUR_OF_DAY))
            assertEquals("GMT+05:00", FinanceTime.timeZone().id)
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun reportDayBoundaryFollowsDeviceTimezone() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+05:00"))
            val instant = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(2026, Calendar.DECEMBER, 1, 21, 30, 0)
            }.timeInMillis
            val (start, end) = FinanceReportAnalytics.periodWindow(FinanceReportRange.DAILY, instant)
            val localStart = FinanceTime.calendar(start)
            assertEquals(2, localStart.get(Calendar.DAY_OF_MONTH))
            assertEquals(0, localStart.get(Calendar.HOUR_OF_DAY))
            assertEquals(0, localStart.get(Calendar.MINUTE))
            assertEquals(instant + 1L, end)
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun localBillDatesRoundTripUsingDeviceTimezone() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+05:00"))
            val parsed = FinanceBillPolicy.parseLocalDate("2026-12-02") ?: error("date should parse")
            assertEquals("2026-12-02", FinanceBillPolicy.formatLocalDate(parsed))
            assertEquals(9, FinanceTime.calendar(parsed).get(Calendar.HOUR_OF_DAY))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun statementDateFormattingFollowsDeviceTimezone() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertTrue(FinancePersonStatements.dateTime(0L).contains("1970-01-01 00:00:00"))
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+05:00"))
            assertTrue(FinancePersonStatements.dateTime(0L).contains("1970-01-01 05:00:00"))
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
