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

    fun updateSettings(value: ReminderPreference): Boolean = synchronized(rescheduleLock) {
        if (value != preferences.reminderSettings && !preferences.saveReminderSettings(value)) {
            return@synchronized false
        }
        reschedule()
        true
    }

    fun reschedule() = synchronized(rescheduleLock) {
        val pending = PendingIntent.getBroadcast(
            context, 0, Intent(context, ShiftReminderReceiver::class.java).setAction(ALARM_ACTION),
            PendingIntent.FLAG_IMMUTABLE
        )
        val settings = preferences.reminderSettings
        val schedule = preferences.schedule()
        val now = Instant.now()
        val records = preferences.reminderRecords.toMutableSet()
        var imported = false
        if (schedule?.config?.recurrence == Recurrence.Legacy12x36 && !preferences.legacyReminderImported) {
            preferences.lastNotified?.let { local ->
                val start = schedule.config.instant(local)
                if (records.none { it.start == start }) {
                    schedule.occurrenceStartingAt(start)?.let { records.add(it.reminderRecord()) }
                }
            }
            imported = true
        }
        val enabled = settings.enabled && schedule != null && canNotify()
        for (visible in notifications.activeNotifications.filter { it.id == NOTIFICATION_ID }) {
            val record = records.firstOrNull { it.tag == visible.tag }
            if (!enabled || record == null ||
                schedule?.occurrenceStartingAt(record.start)?.let { it.id == record.id } != true) {
                notifications.cancel(visible.tag, NOTIFICATION_ID)
            }
        }
        if (!enabled) {
            alarms.cancel(pending)
            if (imported || schedule?.let { preferences.reminderTrigger(it.config.cycleId) } != null) {
                preferences.saveReminderState(records, null, null, imported)
            }
            return@synchronized
        }
        val cycle = checkNotNull(schedule).config.cycleId
        val aliases = preferences.equivalentCycleIds(schedule.config)
        val delivered = records.asSequence().filter { it.id.substringBefore('|') in aliases }
            .map { ReminderIdentity(cycle + "|" + it.id.substringAfter('|'), it.start) }.toHashSet()
        val priorTrigger = preferences.reminderTrigger(cycle)
        val plan = planReminders(schedule, now, settings.minutes, priorTrigger, delivered)
        for (occurrence in plan.due) {
            val record = occurrence.reminderRecord()
            notify(record.tag, schedule.config.local(occurrence.start), moved = schedule.isMoved(occurrence))
            records.add(record)
        }
        val trigger = plan.trigger
        val saved = preferences.saveReminderState(records, cycle, trigger, imported)
        val alarmTime = (if (saved) trigger else minOf(trigger, now.plusSeconds(60))).toEpochMilli()
        if (canScheduleExactly()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmTime, pending)
                return@synchronized
            } catch (_: SecurityException) {
                // The permission may have been revoked since the check.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmTime, pending)
    }

    private fun notify(tag: String, start: LocalDateTime, moved: Boolean) {
        val openApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        notifications.notify(
            tag, NOTIFICATION_ID,
            NotificationCompat.Builder(context, REMINDER_CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentTitle(if (moved) "Plantão remarcado" else "Próximo plantão")
                .setContentText("Entrada em ${start.format(shiftDateFormat)} às ${start.format(shiftTimeFormat)}")
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .build()
        )
    }

    private companion object {
        val rescheduleLock = Any()
    }
}

class ShiftReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ALARM_ACTION, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> ShiftReminder(context).reschedule()
        }
    }
}


internal data class ReminderRecord(val id: String, val start: Instant, val end: Instant) {
    val tag: String get() = "$id|$start"
}

private fun ShiftOccurrence.reminderRecord() = ReminderRecord(id, start, end)

internal data class ReminderIdentity(val id: String, val start: Instant)
internal data class ReminderBatch(val due: List<ShiftOccurrence>, val trigger: Instant)

internal fun planReminders(
    schedule: ShiftSchedule,
    now: Instant,
    lead: Int,
    previousTrigger: Instant?,
    delivered: Set<ReminderIdentity>
): ReminderBatch {
    val leadSeconds = lead * 60L
    // Catch up only on a previously scheduled alarm and only for starts in the past 15 minutes.
    val from = if (previousTrigger != null && previousTrigger <= now)
        maxOf(previousTrigger, now.minusSeconds(15 * 60)) else now
    val dueThrough = now.plusSeconds(leadSeconds)
    fun undelivered(shift: ShiftOccurrence) = ReminderIdentity(shift.id, shift.start) !in delivered
    val due = schedule.occurrencesStartingBetween(from, dueThrough.plusNanos(1)).filter(::undelivered)
    val next = generateSequence(schedule.nextOccurrence(dueThrough)) { schedule.nextOccurrence(it.start) }
        .first(::undelivered)
    return ReminderBatch(due, reminderTime(next.start, lead))
}
