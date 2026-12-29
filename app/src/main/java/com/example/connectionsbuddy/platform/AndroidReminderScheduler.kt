package com.example.connectionsbuddy.platform

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.connectionsbuddy.MainActivity
import com.example.connectionsbuddy.R
import com.example.connectionsbuddy.data.ReminderSettings
import com.example.connectionsbuddy.data.calibrationDataStore
import com.example.connectionsbuddy.data.gameStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Calendar

class AndroidReminderScheduler(
    context: Context,
    private val requestPermission: ((onResult: (Boolean) -> Unit) -> Unit)? = null
) : ReminderScheduler {
    private val appContext = context.applicationContext

    override fun currentEpochDay(): Long = LocalDate.now().toEpochDay()

    override fun syncReminders(settings: ReminderSettings, status: DailyPlayStatus) {
        syncAlarms(appContext, settings, status)
    }

    override fun requestNotificationPermissionIfNeeded(onResult: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onResult(true)
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onResult(true)
            return
        }
        if (requestPermission != null) {
            requestPermission.invoke(onResult)
        } else {
            onResult(false)
        }
    }

    companion object {
        const val CHANNEL_ID = "streak_reminders"
        const val ACTION_PLAY_REMINDER = "com.example.connectionsbuddy.ACTION_PLAY_REMINDER"
        const val ACTION_UNFINISHED_REMINDER = "com.example.connectionsbuddy.ACTION_UNFINISHED_REMINDER"

        private const val REQUEST_PLAY_ALARM = 1001
        private const val REQUEST_UNFINISHED_ALARM = 1002
        const val NOTIFICATION_ID_PLAY = 2001
        const val NOTIFICATION_ID_UNFINISHED = 2002

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Streak Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily reminders to play or finish your Connections puzzle."
            }
            manager.createNotificationChannel(channel)
        }

        fun syncAlarms(
            context: Context,
            settings: ReminderSettings,
            status: DailyPlayStatus
        ) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                ?: return
            val notifications = NotificationManagerCompat.from(context)

            if (settings.playReminderEnabled) {
                if (status != DailyPlayStatus.NOT_PLAYED_TODAY) {
                    notifications.cancel(NOTIFICATION_ID_PLAY)
                }
                scheduleDailyAlarm(
                    context = context,
                    alarmManager = alarmManager,
                    requestCode = REQUEST_PLAY_ALARM,
                    action = ACTION_PLAY_REMINDER,
                    hour = settings.playReminderHour,
                    minute = settings.playReminderMinute,
                    forceTomorrow = status != DailyPlayStatus.NOT_PLAYED_TODAY
                )
            } else {
                cancelAlarm(context, alarmManager, REQUEST_PLAY_ALARM, ACTION_PLAY_REMINDER)
                notifications.cancel(NOTIFICATION_ID_PLAY)
            }

            if (settings.unfinishedReminderEnabled) {
                if (status == DailyPlayStatus.COMPLETED_TODAY) {
                    notifications.cancel(NOTIFICATION_ID_UNFINISHED)
                }
                scheduleDailyAlarm(
                    context = context,
                    alarmManager = alarmManager,
                    requestCode = REQUEST_UNFINISHED_ALARM,
                    action = ACTION_UNFINISHED_REMINDER,
                    hour = settings.unfinishedReminderHour,
                    minute = settings.unfinishedReminderMinute,
                    forceTomorrow = status == DailyPlayStatus.COMPLETED_TODAY
                )
            } else {
                cancelAlarm(context, alarmManager, REQUEST_UNFINISHED_ALARM, ACTION_UNFINISHED_REMINDER)
                notifications.cancel(NOTIFICATION_ID_UNFINISHED)
            }
        }

        internal fun nextTriggerTimeMillis(
            nowMillis: Long,
            hour: Int,
            minute: Int,
            forceTomorrow: Boolean
        ): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (forceTomorrow || cal.timeInMillis <= nowMillis + 1_000L) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }

        private fun scheduleDailyAlarm(
            context: Context,
            alarmManager: AlarmManager,
            requestCode: Int,
            action: String,
            hour: Int,
            minute: Int,
            forceTomorrow: Boolean
        ) {
            val pendingIntent = buildAlarmPendingIntent(context, requestCode, action)
            val triggerAt = nextTriggerTimeMillis(System.currentTimeMillis(), hour, minute, forceTomorrow)
            // Use inexact allow-while-idle alarm so we never require Play Store exact-alarm permissions.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }

        private fun cancelAlarm(
            context: Context,
            alarmManager: AlarmManager,
            requestCode: Int,
            action: String
        ) {
            val pendingIntent = buildAlarmPendingIntent(context, requestCode, action)
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }

        private fun buildAlarmPendingIntent(
            context: Context,
            requestCode: Int,
            action: String
        ): PendingIntent {
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        @SuppressLint("MissingPermission")
        internal fun postNotification(
            context: Context,
            notificationId: Int,
            title: String,
            body: String
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            val manager = NotificationManagerCompat.from(context)
            if (!manager.areNotificationsEnabled()) return
            ensureChannel(context)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build()

            manager.notify(notificationId, notification)
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != AndroidReminderScheduler.ACTION_PLAY_REMINDER &&
            action != AndroidReminderScheduler.ACTION_UNFINISHED_REMINDER
        ) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val calibration = appContext.calibrationDataStore.data.first()
                val gameState = appContext.gameStateStore.data.first()
                val today = LocalDate.now().toEpochDay()
                val status = computeDailyPlayStatus(calibration, gameState, today)
                val settings = calibration.reminderSettings

                when (action) {
                    AndroidReminderScheduler.ACTION_PLAY_REMINDER -> {
                        if (settings.playReminderEnabled && status == DailyPlayStatus.NOT_PLAYED_TODAY) {
                            AndroidReminderScheduler.postNotification(
                                context = appContext,
                                notificationId = AndroidReminderScheduler.NOTIFICATION_ID_PLAY,
                                title = "Haven't played Connections yet?",
                                body = "Keep your streak alive — open Connections Buddy to organize today's puzzle."
                            )
                        }
                    }

                    AndroidReminderScheduler.ACTION_UNFINISHED_REMINDER -> {
                        if (settings.unfinishedReminderEnabled && status == DailyPlayStatus.IN_PROGRESS) {
                            AndroidReminderScheduler.postNotification(
                                context = appContext,
                                notificationId = AndroidReminderScheduler.NOTIFICATION_ID_UNFINISHED,
                                title = "Unfinished puzzle waiting",
                                body = "You started a Connections puzzle — finish it before midnight to keep your streak!"
                            )
                        }
                    }
                }

                // Always reschedule for tomorrow (since the alarm just fired today).
                AndroidReminderScheduler.syncAlarms(
                    context = appContext,
                    settings = settings,
                    status = if (status == DailyPlayStatus.NOT_PLAYED_TODAY &&
                        action == AndroidReminderScheduler.ACTION_PLAY_REMINDER
                    ) {
                        DailyPlayStatus.COMPLETED_TODAY
                    } else if (action == AndroidReminderScheduler.ACTION_UNFINISHED_REMINDER) {
                        DailyPlayStatus.COMPLETED_TODAY
                    } else {
                        status
                    }
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val calibration = appContext.calibrationDataStore.data.first()
                val gameState = appContext.gameStateStore.data.first()
                val today = LocalDate.now().toEpochDay()
                val status = computeDailyPlayStatus(calibration, gameState, today)
                AndroidReminderScheduler.syncAlarms(appContext, calibration.reminderSettings, status)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
