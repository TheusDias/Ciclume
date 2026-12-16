package com.example.escaladeplantes

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class ScheduleStabilityTest {
    private val ny = ZoneId.of("America/New_York")
    private val none = ScheduleChanges()

    @Test
    fun legacyUsesWallTimeForRegularMovedAndOldExtraAcrossDst() {
        for ((zone, startText, elapsed) in listOf(
            Triple(ny, "2026-03-07T19:00", 660L),
            Triple(ny, "2026-10-31T19:00", 780L),
            Triple(ZoneId.of("Australia/Lord_Howe"), "2026-10-03T19:00", 690L)
        )) {
            val start = LocalDateTime.parse(startText)
            val config = ScheduleConfig(start, zone = zone)
            val end = start.plusHours(12)
            val regular = ShiftSchedule(config, ScheduleChanges(extras = setOf(end)))
            val occurrence = checkNotNull(regular.originalOccurrence(start))
            assertEquals(end, config.local(occurrence.end))
            assertEquals(elapsed, Duration.between(occurrence.start, occurrence.end).toMinutes())
            assertFalse(regular.hasAdjustedConflict())
            val moved = ShiftSchedule(config, ScheduleChanges(moves = mapOf(start.minusDays(2) to start), daysOff = setOf(start)))
            assertEquals(end, moved.end(start))
            val extra = ShiftSchedule(config, ScheduleChanges(daysOff = setOf(start), extras = setOf(start)))
            assertEquals(end, extra.end(start))
            val elapsedExtra = ShiftSchedule(config, ScheduleChanges(daysOff = setOf(start), extras = setOf(start),
                extraMinutes = mapOf(start to 720)))
            assertEquals(720L, Duration.between(config.instant(start), config.instant(elapsedExtra.end(start))).toMinutes())
        }
        val march = ScheduleConfig(LocalDateTime.parse("2026-03-07T19:00"), zone = ny)
        assertEquals(MonthSummary(16, 185 * 60L), ShiftSchedule(march, none).summaryOf(YearMonth.of(2026, 3)))
    }

    @Test
    fun restorationChecksTheSecondInstantAndRejectsOverlap() {
        val config = ScheduleConfig(LocalDateTime.parse("2026-10-31T02:00"), Regime.CUSTOM, Recurrence.Hours(2, 22), ny)
        val original = ShiftSchedule(config, none).nextOccurrence(config.instant(config.reference))
        val extra = LocalDateTime.parse("2026-11-01T02:00")
        val changes = ScheduleChanges(extras = setOf(extra), extraMinutes = mapOf(extra to 60))
        val off = ShiftSchedule(config, changes.copy(daysOff = setOf(original.origin)))
        val moved = ShiftSchedule(config, changes.copy(moves = mapOf(original.origin to extra.plusHours(3))))
        assertEquals(Instant.parse("2026-11-01T06:00:00Z"), original.start)
        assertFalse(off.canRestore(original.origin, keepMove = true))
        assertFalse(moved.canRestore(original.origin, keepMove = false))
        assertTrue(ShiftSchedule(config, none).canRestore(original.origin, keepMove = false))
        assertFalse(moved.isAvailable(LocalDateTime.parse("2026-03-08T02:30")))
    }

    @Test
    fun reminderBatchCatchesUpAndDeduplicatesByOccurrenceAndStart() {
        val day = LocalDate.of(2026, 12, 16)
        val config = ScheduleConfig(day.atTime(19, 0), zone = ZoneOffset.UTC)
        val starts = (0..2L).map { day.atTime(8, 59).plusMinutes(it) }
        val schedule = ShiftSchedule(config, ScheduleChanges(extras = starts.toSet(), extraMinutes = starts.associateWith { 1L }))
        val initial = config.instant(day.atTime(8, 58, 59))
        val batch = planReminders(schedule, initial, 120, null, emptySet())
        assertEquals(starts.map(config::instant), batch.due.map { it.start })
        val first = batch.due.first()
        val delivered = setOf(ReminderIdentity(first.id, first.start))
        val late = initial.plusSeconds(140)
        assertEquals(starts.drop(1).map(config::instant),
            planReminders(schedule, late, 120, initial, delivered).due.map { it.start })
        assertTrue(planReminders(schedule, late, 120, null, delivered).due.isEmpty())
        assertTrue(planReminders(schedule, late.plusSeconds(900), 120, initial, delivered).due.isEmpty())
    }

    @Test
    fun repeatedAndRotatedDaysUseTheSameCycleKey() {
        val work = CycleDay.Work(LocalTime.of(8, 0), 480)
        val base = ScheduleConfig(LocalDate.of(2028, 2, 29).atStartOfDay(), Regime.CUSTOM,
            Recurrence.Days(listOf(work, CycleDay.Rest)), ZoneOffset.UTC)
        val rotated = base.copy(reference = base.reference.plusDays(1),
            recurrence = Recurrence.Days(listOf(CycleDay.Rest, work, CycleDay.Rest, work)))
        assertEquals(base.cycleId, rotated.cycleId)
        assertNotEquals(base.previousCycleId, rotated.previousCycleId)
    }

    @Test
    fun civilDateSkippedByApiaHasNoOccurrences() {
        val config = ScheduleConfig(LocalDateTime.parse("2011-12-29T19:00"), Regime.CUSTOM,
            Recurrence.Hours(54, 744), ZoneId.of("Pacific/Apia"))
        val schedule = ShiftSchedule(config, none)
        val skipped = LocalDate.of(2011, 12, 30)
        assertTrue(schedule.occurrencesOn(skipped).isEmpty())
        assertTrue(shareSchedule(schedule, YearMonth.from(skipped), true).contains("30/12/2011"))
    }

    @Test
    fun dayOffUsesTheActualCivilDayOfAnEntryAdjustedAcrossAGap() {
        val skipped = LocalDateTime.parse("2011-12-30T08:00")
        val config = ScheduleConfig(skipped, Regime.CUSTOM,
            Recurrence.Days(listOf(CycleDay.Work(LocalTime.of(8, 0), 60), CycleDay.Rest)), ZoneId.of("Pacific/Apia"))
        val schedule = ShiftSchedule(config, ScheduleChanges(daysOff = setOf(skipped)))
        assertTrue(schedule.daysOffOn(skipped.toLocalDate()).isEmpty())
        assertEquals(listOf(skipped), schedule.daysOffOn(skipped.toLocalDate().plusDays(1)))
    }

    @Test
    fun sharingDisambiguatesRepeatedLocalTimesAndMarksContinuation() {
        val hourly = ScheduleConfig(LocalDateTime.parse("2026-10-31T19:00"), Regime.CUSTOM, Recurrence.Hours(1, 0), ny)
        val november = YearMonth.of(2026, 11)
        val text = shareSchedule(ShiftSchedule(hourly, none), november, false)
        assertTrue(text.contains("America/New_York"))
        assertTrue(text.contains("01:00 (UTC-04:00)"))
        assertTrue(text.contains("01:00 (UTC-05:00)"))
        val long = hourly.copy(recurrence = Recurrence.Hours(54, 744))
        assertTrue(shareSchedule(ShiftSchedule(long, none), november, false).contains("continuação do mês anterior"))
    }

    @Test
    fun conflictingSavedMovesAreVisibleWithoutDoubleCountingHours() {
        val origin = LocalDateTime.parse("2026-03-07T19:00")
        val config = ScheduleConfig(origin, zone = ZoneOffset.UTC)
        val target = origin.plusHours(12)
        val schedule = ShiftSchedule(config, ScheduleChanges(moves = mapOf(origin to target, origin.plusDays(2) to target)))
        assertTrue(schedule.hasAdjustedConflict())
        assertEquals(2, schedule.occurrencesOn(target.toLocalDate()).size)
        assertEquals(ShiftSchedule(config, ScheduleChanges(moves = mapOf(origin to target), daysOff = setOf(origin.plusDays(2))))
            .summaryOf(YearMonth.from(origin)).minutes, schedule.summaryOf(YearMonth.from(origin)).minutes)
    }
}
