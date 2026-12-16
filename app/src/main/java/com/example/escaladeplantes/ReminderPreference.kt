package com.example.escaladeplantes

import java.time.Instant

internal const val MAX_REMINDER_MINUTES = 7 * 24 * 60

internal data class ReminderPreference(val enabled: Boolean, val minutes: Int) {
    companion object {
        fun fromStored(raw: Map<String, *>): ReminderPreference {
            val minutes = (raw["lembrete_minutos"] as? Int)?.takeIf { it in 0..MAX_REMINDER_MINUTES }
                ?: return ReminderPreference(false, 0)
            val enabled = when (val stored = raw["lembrete_ativo"]) {
                null -> minutes in 1..1440
                is Boolean -> stored
                else -> false
            }
            return ReminderPreference(enabled, minutes)
        }
    }
}

internal fun parseReminderMinutes(hours: String, minutes: String): Int? {
    if (!hours.all(Char::isDigit) || !minutes.all(Char::isDigit)) return null
    val h = hours.toIntOrNull()?.takeIf { it in 0..168 } ?: return null
    val m = minutes.toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    return (h * 60 + m).takeIf { it <= MAX_REMINDER_MINUTES }
}

internal fun reminderTime(start: Instant, minutes: Int): Instant = start.minusSeconds(minutes * 60L)

internal data class ReminderPreview(val shift: Instant, val trigger: Instant)

internal fun reminderPreview(schedule: ShiftSchedule?, now: Instant, minutes: Int): ReminderPreview? {
    val shift = schedule?.nextOccurrence(now.minusNanos(1)) ?: return null
    return ReminderPreview(shift.start, reminderTime(shift.start, minutes))
}
