package com.malekfinance

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceTimeTest {
    @Test
    fun yemenTimeUsesThreeHoursAheadOfUtc() {
        val utc = TimeZone.getTimeZone("UTC")
        val instant = Calendar.getInstance(utc).apply {
            clear()
            set(2026, Calendar.DECEMBER, 1, 21, 0, 0)
        }.timeInMillis
        val sanaa = FinanceTime.calendar(instant)
        assertEquals(2026, sanaa.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, sanaa.get(Calendar.MONTH))
        assertEquals(2, sanaa.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, sanaa.get(Calendar.HOUR_OF_DAY))
        assertEquals("Asia/Aden", FinanceTime.ZONE_ID)
        assertEquals("توقيت صنعاء", FinanceTime.DISPLAY_NAME)
    }

    @Test
    fun displayedDatesIgnoreDeviceTimezone() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertTrue(FinancePersonStatements.dateTime(0L).contains("1970-01-01 03:00:00"))
            assertEquals(3, FinanceTime.calendar(0L).get(Calendar.HOUR_OF_DAY))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun reportDayBoundaryUsesSanaaEvenWhenDeviceTimezoneIsUtc() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val instant = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(2026, Calendar.DECEMBER, 1, 21, 30, 0)
            }.timeInMillis
            val (start, end) = FinanceReportAnalytics.periodWindow(FinanceReportRange.DAILY, instant)
            val localStart = FinanceTime.calendar(start)
            assertEquals(2, localStart.get(Calendar.DAY_OF_MONTH))
            assertEquals(0, localStart.get(Calendar.HOUR_OF_DAY))
            assertEquals(instant - 30L * 60L * 1000L, start)
            assertEquals(instant + 1L, end)
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun localBillDatesRoundTripInSanaaTimezone() {
        val parsed = FinanceBillPolicy.parseLocalDate("2026-12-02") ?: error("date should parse")
        assertEquals("2026-12-02", FinanceBillPolicy.formatLocalDate(parsed))
        assertEquals(9, FinanceTime.calendar(parsed).get(Calendar.HOUR_OF_DAY))
    }
}
