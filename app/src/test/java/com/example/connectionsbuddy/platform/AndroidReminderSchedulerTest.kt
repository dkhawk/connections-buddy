package com.example.connectionsbuddy.platform

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class AndroidReminderSchedulerTest {

    private fun millisFor(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun nextTriggerTimeMillis_schedulesTodayWhenFuture() {
        val now = millisFor(2026, Calendar.DECEMBER, 29, 14, 0)
        val expected = millisFor(2026, Calendar.DECEMBER, 29, 18, 0)
        assertEquals(expected, AndroidReminderScheduler.nextTriggerTimeMillis(now, 18, 0, false))
    }

    @Test
    fun nextTriggerTimeMillis_rollsToTomorrowWhenPast() {
        val now = millisFor(2026, Calendar.DECEMBER, 29, 19, 30)
        val expected = millisFor(2026, Calendar.DECEMBER, 30, 18, 0)
        assertEquals(expected, AndroidReminderScheduler.nextTriggerTimeMillis(now, 18, 0, false))
    }

    @Test
    fun nextTriggerTimeMillis_forceTomorrowSkipsTodayEvenWhenFuture() {
        val now = millisFor(2026, Calendar.DECEMBER, 29, 10, 0)
        val expected = millisFor(2026, Calendar.DECEMBER, 30, 20, 0)
        assertEquals(expected, AndroidReminderScheduler.nextTriggerTimeMillis(now, 20, 0, true))
    }
}
