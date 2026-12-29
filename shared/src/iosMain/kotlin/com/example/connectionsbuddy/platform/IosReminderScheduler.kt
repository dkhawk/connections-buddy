@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.example.connectionsbuddy.platform

import com.example.connectionsbuddy.data.ReminderSettings
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.NSTimeZone
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.timeZoneForSecondsFromGMT
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.math.floor

/**
 * iOS local notification scheduler using `UNUserNotificationCenter`.
 * Schedules a rolling 7-day window of calendar triggers so today's reminder can be suppressed
 * cleanly when the user has already played or finished without losing future days.
 */
class IosReminderScheduler : ReminderScheduler {
    private val center: UNUserNotificationCenter
        get() = UNUserNotificationCenter.currentNotificationCenter()

    override fun currentEpochDay(): Long {
        val localCalendar = NSCalendar.currentCalendar
        val localParts = localCalendar.components(
            unitFlags = NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay,
            fromDate = NSDate()
        )
        val utcCalendar = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian).apply {
            timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0)
        }
        val utcDate = utcCalendar.dateFromComponents(localParts) ?: return 0L
        return floor(utcDate.timeIntervalSince1970 / SECONDS_PER_DAY).toLong()
    }

    override fun requestNotificationPermissionIfNeeded(onResult: (Boolean) -> Unit) {
        center.requestAuthorizationWithOptions(
            options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound
        ) { granted, _ ->
            onResult(granted)
        }
    }

    override fun syncReminders(settings: ReminderSettings, status: DailyPlayStatus) {
        val allIds = buildList {
            for (day in 0 until ROLLING_DAYS) {
                add(requestId(PLAY_PREFIX, day))
                add(requestId(UNFINISHED_PREFIX, day))
            }
        }
        center.removePendingNotificationRequestsWithIdentifiers(allIds)

        val todayDeliveredIds = buildList {
            if (!settings.playReminderEnabled || status != DailyPlayStatus.NOT_PLAYED_TODAY) {
                add(requestId(PLAY_PREFIX, 0))
            }
            if (!settings.unfinishedReminderEnabled || status == DailyPlayStatus.COMPLETED_TODAY) {
                add(requestId(UNFINISHED_PREFIX, 0))
            }
        }
        if (todayDeliveredIds.isNotEmpty()) {
            center.removeDeliveredNotificationsWithIdentifiers(todayDeliveredIds)
        }

        if (settings.playReminderEnabled) {
            scheduleRollingWindow(
                prefix = PLAY_PREFIX,
                title = "Haven't played Connections yet?",
                body = "Keep your streak alive — open Connections Buddy to organize today's puzzle.",
                hour = settings.playReminderHour,
                minute = settings.playReminderMinute,
                skipToday = status != DailyPlayStatus.NOT_PLAYED_TODAY
            )
        }

        if (settings.unfinishedReminderEnabled) {
            scheduleRollingWindow(
                prefix = UNFINISHED_PREFIX,
                title = "Unfinished puzzle waiting",
                body = "You started a Connections puzzle — finish it before midnight to keep your streak!",
                hour = settings.unfinishedReminderHour,
                minute = settings.unfinishedReminderMinute,
                skipToday = status == DailyPlayStatus.COMPLETED_TODAY
            )
        }
    }

    private fun scheduleRollingWindow(
        prefix: String,
        title: String,
        body: String,
        hour: Int,
        minute: Int,
        skipToday: Boolean
    ) {
        val calendar = NSCalendar.currentCalendar
        val now = NSDate()
        val startDay = if (skipToday) 1 else 0

        for (dayOffset in startDay until ROLLING_DAYS) {
            val offsetParts = NSDateComponents().apply { day = dayOffset.toLong() }
            val targetDate = calendar.dateByAddingComponents(offsetParts, toDate = now, options = 0u)
                ?: continue
            val components = calendar.components(
                unitFlags = NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay,
                fromDate = targetDate
            ).apply {
                this.hour = hour.coerceIn(0, 23).toLong()
                this.minute = minute.coerceIn(0, 59).toLong()
            }

            // Skip past times on day 0
            val scheduledDate = calendar.dateFromComponents(components) ?: continue
            if (scheduledDate.timeIntervalSince1970 <= now.timeIntervalSince1970 + 1.0) continue

            val content = UNMutableNotificationContent().apply {
                setTitle(title)
                setBody(body)
                setSound(UNNotificationSound.defaultSound)
            }
            val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(
                dateComponents = components,
                repeats = false
            )
            val request = UNNotificationRequest.requestWithIdentifier(
                identifier = requestId(prefix, dayOffset),
                content = content,
                trigger = trigger
            )
            center.addNotificationRequest(request, withCompletionHandler = null)
        }
    }

    private fun requestId(prefix: String, dayOffset: Int): String = "${prefix}_$dayOffset"

    private companion object {
        const val SECONDS_PER_DAY = 86_400.0
        const val ROLLING_DAYS = 7
        const val PLAY_PREFIX = "connections_buddy_play"
        const val UNFINISHED_PREFIX = "connections_buddy_unfinished"
    }
}
