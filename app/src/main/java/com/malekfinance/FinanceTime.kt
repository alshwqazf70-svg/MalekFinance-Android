package com.malekfinance

import java.util.Calendar
import java.util.TimeZone

/**
 * Uses the Android device's current timezone. No fixed city or region is imposed.
 * The timezone is read when needed so changes in device settings are respected.
 */
object FinanceTime {
    /** Current device timezone ID, retained for statement metadata and compatibility. */
    val ZONE_ID: String get() = timeZone().id
    const val DISPLAY_NAME = "التوقيت المحلي"

    fun timeZone(): TimeZone = TimeZone.getDefault()

    fun calendar(): Calendar = Calendar.getInstance(timeZone())

    fun calendar(atMillis: Long): Calendar = calendar().apply { timeInMillis = atMillis }
}
