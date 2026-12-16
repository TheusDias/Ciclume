package com.example.escaladeplantes

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class ReminderPreferenceTest {
    @Test
    fun parsesCustomDurationsAndBothBoundaries() {
        for ((hours, minutes, total) in listOf(
            Triple("0", "0", 0), Triple("0", "10", 10), Triple("0", "45", 45),
            Triple("1", "15", 75), Triple("2", "30", 150), Triple("24", "0", 1440),
            Triple("168", "0", MAX_REMINDER_MINUTES)
        )) assertEquals(total, parseReminderMinutes(hours, minutes))
    }

    @Test
    fun rejectsEmptyNegativeAndOutOfRangeFields() {
        for ((hours, minutes) in listOf(
            "" to "0", "1" to "", "-1" to "0", "0" to "-1", "0" to "60",
            "168" to "1", "169" to "0", "9000000000" to "0", "1.5" to "0"
        )) assertNull(parseReminderMinutes(hours, minutes))
    }

    @Test
    fun distinguishesLegacyOffFromEnabledZeroAndReadsMalformedValuesSafely() {
        assertEquals(ReminderPreference(false, 0), ReminderPreference.fromStored(mapOf("lembrete_minutos" to 0)))
        assertEquals(ReminderPreference(true, 30), ReminderPreference.fromStored(mapOf("lembrete_minutos" to 30)))
        assertEquals(ReminderPreference(true, 0), ReminderPreference.fromStored(
            mapOf("lembrete_minutos" to 0, "lembrete_ativo" to true)
        ))
        assertEquals(ReminderPreference(false, 0), ReminderPreference.fromStored(
            mapOf("lembrete_minutos" to "30", "lembrete_ativo" to true)
        ))
        assertEquals(ReminderPreference(false, 30), ReminderPreference.fromStored(
            mapOf("lembrete_minutos" to 30, "lembrete_ativo" to "true")
        ))
    }

    @Test
    fun previewUsesMovedShiftAndElapsedTimeAcrossDst() {
        val reference = LocalDateTime.parse("2026-03-08T09:00")
        val moved = reference.plusHours(1)
        val config = ScheduleConfig(reference, zone = ZoneId.of("America/New_York"))
        val schedule = ShiftSchedule(config, ScheduleChanges(moves = mapOf(reference to moved)))
        val now = Instant.parse("2026-03-07T09:00:00Z")
        val preview = checkNotNull(reminderPreview(schedule, now, 1440))
        assertEquals(config.instant(moved), preview.shift)
        assertEquals(LocalDateTime.parse("2026-03-07T09:00"), config.local(preview.trigger))
        assertNull(reminderPreview(null, now, 0))
    }

    @Test
    fun maximumLeadProcessesManyConsecutiveShiftsWithoutRepeatsAfterAChange() {
        val now = Instant.parse("2026-12-16T08:00:00Z")
        val schedule = consecutiveSchedule(now)
        val first = planReminders(schedule, now, MAX_REMINDER_MINUTES, null, emptySet())
        assertEquals(169, first.due.size)
        assertEquals(now.plusSeconds(3600), first.trigger)
        val delivered = first.due.map { ReminderIdentity(it.id, it.start) }.toSet()
        val changed = planReminders(schedule, now, 75, null, delivered)
        assertTrue(changed.due.isEmpty())
        assertEquals(now.plusSeconds(169 * 3600L - 75 * 60L), changed.trigger)
        val late = planReminders(schedule, first.trigger.plusSeconds(60), MAX_REMINDER_MINUTES, first.trigger, delivered)
        assertEquals(listOf(now.plusSeconds(169 * 3600L)), late.due.map { it.start })
    }

    @Test
    fun zeroLeadRecoversOnlyWithinFifteenMinutes() {
        val start = Instant.parse("2026-12-16T08:00:00Z")
        val schedule = consecutiveSchedule(start)
        val initial = planReminders(schedule, start.minusSeconds(1), 0, null, emptySet())
        assertEquals(start, initial.trigger)
        assertEquals(listOf(start), planReminders(schedule, start.plusSeconds(900), 0, start, emptySet()).due.map { it.start })
        assertTrue(planReminders(schedule, start.plusSeconds(901), 0, start, emptySet()).due.isEmpty())
    }

    private fun consecutiveSchedule(start: Instant): ShiftSchedule = ShiftSchedule(
        ScheduleConfig(LocalDateTime.ofInstant(start, ZoneOffset.UTC), Regime.CUSTOM, Recurrence.Hours(1, 0), ZoneOffset.UTC),
        ScheduleChanges()
    )
}
