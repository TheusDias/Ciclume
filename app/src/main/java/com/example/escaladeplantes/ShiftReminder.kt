package com.example.escaladeplantes

import android.Manifest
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
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal const val REMINDER_CHANNEL = "plantao_lembretes"
private const val NOTIFICATION_ID = 1
private const val ALARM_ACTION = "com.example.escaladeplantes.REMIND_SHIFT"

internal class ShiftReminder(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val preferences = SchedulePreferences(context)

    init {
        notifications.createNotificationChannel(
            NotificationChannel(REMINDER_CHANNEL, "Lembretes de plantão", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    fun canNotify(): Boolean =
        canNotifyAtAppLevel() &&
            notifications.getNotificationChannel(REMINDER_CHANNEL).importance != NotificationManager.IMPORTANCE_NONE

    fun canNotifyAtAppLevel(): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            notifications.areNotificationsEnabled()

    fun canScheduleExactly(): Boolean =
        Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    fun isChannelSilent(): Boolean =
        notifications.getNotificationChannel(REMINDER_CHANNEL).let { it.sound == null && !it.shouldVibrate() }

    fun reschedule() {
        val pending = PendingIntent.getBroadcast(
            context, 0, Intent(context, ShiftReminderReceiver::class.java).setAction(ALARM_ACTION),
            PendingIntent.FLAG_IMMUTABLE
        )
        alarms.cancel(pending)
        val minutes = preferences.reminderMinutes
        val schedule = preferences.schedule()
        val lastNotified = preferences.lastNotified
        val staleNotification = lastNotified != null && schedule?.hasShift(lastNotified) != true
        if (minutes <= 0 || staleNotification) {
            notifications.cancel(NOTIFICATION_ID)
        }
        if (staleNotification) preferences.lastNotified = null
        if (minutes <= 0 || schedule == null || !canNotify()) return

        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        var start = schedule.nextReminderShift(
            LocalDateTime.ofInstant(now, zone), lastNotified.takeUnless { staleNotification }
        )
        if (start.atZone(zone).toInstant() <= now) start = schedule.nextAfter(start)
        val leadMinutes = minutes.toLong()
        var trigger = start.atZone(zone).toInstant().minus(leadMinutes, ChronoUnit.MINUTES)

        // A shift moved into the reminder window needs its notification now.
        if (trigger <= now) {
            notify(start, moved = schedule.originalStart(start) != start)
            preferences.lastNotified = start
            start = schedule.nextAfter(start)
            trigger = start.atZone(zone).toInstant().minus(leadMinutes, ChronoUnit.MINUTES)
        }

        val alarmTime = trigger.toEpochMilli()
        if (canScheduleExactly()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmTime, pending)
                return
            } catch (_: SecurityException) {
                // The permission may have been revoked since the check.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmTime, pending)
    }

    private fun notify(start: LocalDateTime, moved: Boolean) {
        val openApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        notifications.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, REMINDER_CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentTitle(if (moved) "Plantão remarcado" else "Próximo plantão")
                .setContentText("Entrada em ${start.format(shiftDateFormat)} às ${start.format(shiftTimeFormat)}")
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
        )
    }
}

class ShiftReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ShiftReminder(context).reschedule()
    }
}
