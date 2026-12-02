package com.malekfinance

import java.util.Calendar
import java.util.TimeZone

/**
 * MK Finance uses Yemen's civil time consistently, regardless of the device timezone.
 * IANA has one timezone identifier for Yemen (Asia/Aden), shared by Sana'a and Aden.
 */
object FinanceTime {
    const val ZONE_ID = "Asia/Aden"
    const val DISPLAY_NAME = "توقيت صنعاء"

    fun timeZone(): TimeZone = TimeZone.getTimeZone(ZONE_ID)

    fun calendar(): Calendar = Calendar.getInstance(timeZone())

    fun calendar(atMillis: Long): Calendar = calendar().apply { timeInMillis = atMillis }
}
