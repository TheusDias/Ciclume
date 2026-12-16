package com.example.escaladeplantes

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class FlexibleScheduleTest {
    private val reference = LocalDateTime.of(2028, 2, 29, 19, 0)
    private val utc = ZoneOffset.UTC

    private fun config(regime: Regime, rule: Recurrence = regime.template(reference.toLocalTime())) =
        ScheduleConfig(reference, regime, rule, utc)

    @Test
    fun hourlyPresetsAndCustomHonorElapsedTimeInBothDirections() {
        val cases = mapOf(Regime.H12_36 to (12L to 48L), Regime.H12_24 to (12L to 36L),
            Regime.H24_48 to (24L to 72L), Regime.H24_72 to (24L to 96L), Regime.CUSTOM to (7L to 17L))
        cases.forEach { (regime, values) ->
            val (work, cycle) = values
            val config = if (regime == Regime.CUSTOM) config(regime, Recurrence.Hours(7, 10)) else config(regime)
            val schedule = ShiftSchedule(config, ScheduleChanges())
            val start = reference.toInstant(utc)
            assertEquals(reference, schedule.nextAfter(reference.minusHours(cycle + 1).plusHours(1)))
            val next = schedule.nextOccurrence(start)
            assertEquals(cycle, Duration.between(start, next.start).toHours())
            assertEquals(work * 60, next.minutes)
            assertEquals(config.cycleId, config.copy(reference = reference.plusHours(cycle)).cycleId)
        }
    }

    @Test
    fun dayPresetsUseReferenceAsPositionOneWithoutDependingOnWeekday() {
        mapOf(Regime.D5_2 to (5 to 2), Regime.D6_1 to (6 to 1), Regime.D4_4 to (4 to 4), Regime.D2_2 to (2 to 2))
            .forEach { (regime, counts) ->
                val (work, rest) = counts
                val schedule = ShiftSchedule(config(regime), ScheduleChanges())
                assertEquals(reference, schedule.nextAfter(reference.minusMinutes(1)))
                for (offset in 0 until work) {
                    assertEquals(480L, schedule.occurrencesOn(reference.toLocalDate().plusDays(offset.toLong())).single { config(regime).local(it.start).toLocalDate() == reference.toLocalDate().plusDays(offset.toLong()) }.minutes)
                }
                assertEquals(reference.plusDays((work + rest).toLong()), schedule.nextAfter(reference.plusDays(work - 1L)))
            }
    }

    @Test
    fun customSequenceAlternatesDayAndNightAndPreservesDurationWhenMoved() {
        val day = CycleDay.Work(LocalTime.of(7, 0), 600)
        val night = CycleDay.Work(LocalTime.of(19, 0), 720)
        val rule = Recurrence.Days(listOf(day, day, night, night) + List(4) { CycleDay.Rest })
        val config = config(Regime.CUSTOM, rule)
        assertNull(config.validationError())
        val original = reference.plusDays(2)
        val moved = original.plusDays(3)
        val changes = ScheduleChanges(moves = mapOf(original to moved))
        val schedule = ShiftSchedule(config, changes)
        val occurrence = schedule.occurrencesOn(moved.toLocalDate()).single()
        assertEquals(720L, occurrence.minutes)
        assertEquals(original, occurrence.origin)
        assertTrue(schedule.isMoved(occurrence))
        assertEquals(600L, schedule.occurrencesOn(reference.toLocalDate()).single().minutes)
        assertEquals(occurrence.id, ShiftSchedule(config, ScheduleChanges()).occurrencesOn(original.toLocalDate()).single().id)
        val off = ShiftSchedule(config, changes.copy(daysOff = setOf(original)))
        assertTrue(off.occurrencesOn(moved.toLocalDate()).isEmpty())
        assertEquals(listOf(original), off.daysOffOn(moved.toLocalDate()))
        assertTrue(off.isAvailable(moved, minutes = off.originalMinutes(original)))
    }

    @Test
    fun longShiftsClipAtMonthAndYearBoundariesWithoutDoubleCounting() {
        val start = LocalDateTime.of(2027, 12, 31, 19, 0)
        val rule = Recurrence.Hours(54, 744)
        val schedule = ShiftSchedule(config(Regime.CUSTOM, rule).copy(reference = start), ScheduleChanges())
        assertEquals(MonthSummary(1, 300), schedule.summaryOf(YearMonth.of(2027, 12)))
        assertEquals(MonthSummary(0, 2940), schedule.summaryOf(YearMonth.of(2028, 1)))
        assertEquals(54L * 60, schedule.occurrencesOn(start.toLocalDate().plusDays(2)).single().minutes)
    }

    @Test
    fun extraDurationBlocksOverlapOnIntermediateDaysAndAppearsInShare() {
        val config = config(Regime.H24_72)
        val extra = reference.plusDays(1)
        val changes = ScheduleChanges(extras = setOf(extra), extraMinutes = mapOf(extra to 210))
        val schedule = ShiftSchedule(config, changes)
        assertEquals(210L, schedule.minutes(extra))
        assertFalse(schedule.isAvailable(extra.minusDays(1), minutes = 48 * 60))
        assertTrue(schedule.isAvailable(extra.plusMinutes(210), minutes = 60))
        assertEquals(0L, schedule.shortestNearbyGap(extra.plusMinutes(210), minutes = 60))
        val month = YearMonth.of(2028, 3)
        assertTrue(shareSchedule(schedule, month, false).contains("24×72"))
        assertTrue(shareSchedule(schedule, month, false).contains("01/03/2028 às 22:30 (extra)"))
        assertFalse(shareSchedule(schedule, month, true).contains("01/03/2028 —"))
    }

    @Test
    fun hourlyAndLocalDayCyclesHaveDifferentBehaviorAcrossDst() {
        val zone = ZoneId.of("America/New_York")
        val anchor = LocalDateTime.of(2026, 3, 7, 8, 0)
        val hourly = config(Regime.CUSTOM, Recurrence.Hours(8, 16)).copy(reference = anchor, zone = zone)
        val daily = hourly.copy(recurrence = Recurrence.Days(listOf(CycleDay.Work(LocalTime.of(8, 0), 480))))
        assertEquals(anchor.plusDays(1).plusHours(1), ShiftSchedule(hourly, ScheduleChanges()).nextAfter(anchor))
        assertEquals(anchor.plusDays(1), ShiftSchedule(daily, ScheduleChanges()).nextAfter(anchor))
        val fallback = LocalDateTime.of(2026, 11, 1, 0, 0)
        val rolling = hourly.copy(reference = fallback, recurrence = Recurrence.Hours(1, 0))
        val occurrences = ShiftSchedule(rolling, ScheduleChanges()).occurrencesOn(fallback.toLocalDate())
        assertEquals(25, occurrences.size)
        assertEquals(25, occurrences.map { it.id }.distinct().size)
        assertEquals(2, occurrences.count { rolling.local(it.start).hour == 1 })
    }

    @Test
    fun invalidInputsAndOverlapsAcrossCycleSeamAreRejected() {
        assertNotNull(config(Regime.CUSTOM, Recurrence.Hours(0, 0)).validationError())
        assertNotNull(config(Regime.CUSTOM, Recurrence.Days(List(32) { CycleDay.Rest })).validationError())
        assertNotNull(config(Regime.CUSTOM, Recurrence.Days(listOf(CycleDay.Rest))).validationError())
        val bad = Recurrence.Days(listOf(CycleDay.Work(LocalTime.of(7, 0), 480), CycleDay.Work(LocalTime.of(19, 0), 780)))
        assertNotNull(config(Regime.CUSTOM, bad).validationError())
        val dstConflict = config(Regime.CUSTOM, Recurrence.Days(listOf(CycleDay.Work(LocalTime.MIDNIGHT, 1440))))
            .copy(zone = ZoneId.of("America/New_York"))
        assertNotNull(dstConflict.validationError())
    }

    @Test
    fun reminderReplansAfterMoveExtraAndDayOffAndSkipsDeliveredOccurrences() {
        val config = config(Regime.H24_72)
        val start = config.instant(reference)
        val future = reference.plusDays(1)
        val extra = reference.plusMinutes(10)
        val changes = ScheduleChanges(moves = mapOf(reference.toInstant(utc).let { LocalDateTime.ofInstant(it, utc) } to future),
            extras = setOf(extra), extraMinutes = mapOf(extra to 60))
        val schedule = ShiftSchedule(config, changes)
        val first = planReminders(schedule, start.minusSeconds(60), 30, null, emptySet())
        val notified = first.due.single()
        assertEquals(config.instant(extra), notified.start)
        val delivered = setOf(ReminderIdentity(notified.id, notified.start))
        val second = planReminders(schedule, start, 30, first.trigger, delivered)
        assertTrue(second.due.isEmpty())
        assertEquals(config.instant(future).minusSeconds(1800), second.trigger)
        val off = ShiftSchedule(config, changes.copy(daysOff = setOf(reference)))
        assertTrue(planReminders(off, start, 30, first.trigger, delivered).trigger > second.trigger)
    }
}
