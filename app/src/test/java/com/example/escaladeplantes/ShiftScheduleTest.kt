package com.example.escaladeplantes

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftScheduleTest {
    @Test
    fun shortIntervalWarnsWithoutBlockingAnExtraOnAnOvernightExitDay() {
        val original = LocalDateTime.of(2026, 11, 30, 19, 0)
        val extra = original.plusHours(16)
        val schedule = ShiftSchedule(original, ScheduleChanges())
        val withExtra = ShiftSchedule(original, ScheduleChanges(extras = setOf(extra)))

        assertTrue(schedule.isAvailable(extra))
        assertEquals(240L, schedule.shortestNearbyGap(extra))
        assertEquals(0L, schedule.shortestNearbyGap(original.plusHours(12)))
        assertNull(schedule.shortestNearbyGap(original.plusHours(18)))
        assertEquals(240L, withExtra.shortestNearbyGap(extra, ignoring = extra))
        assertEquals(listOf(original, extra), withExtra.shiftsOn(extra.toLocalDate()))
    }

    @Test
    fun changingTheReferenceWithinTheSameCycleKeepsTheStoredKey() {
        val original = LocalDateTime.of(2026, 11, 30, 19, 0)
        assertEquals(cycleSuffix(original), cycleSuffix(original.plusDays(CYCLE_DAYS)))
        assertTrue(cycleSuffix(original) != cycleSuffix(original.plusDays(1)))
        assertTrue(cycleSuffix(original) != cycleSuffix(original.plusHours(1)))
    }

    @Test
    fun sharingDifferentiatesANightShiftExitFromAWholeDayOff() {
        val regular = LocalDateTime.of(2026, 11, 30, 12, 0)
        val extra = LocalDateTime.of(2026, 12, 2, 0, 0)
        val schedule = ShiftSchedule(regular, ScheduleChanges(extras = setOf(extra)))
        val month = YearMonth.of(2026, 12)
        val off = shareSchedule(schedule, month, daysOff = true)
        val shifts = shareSchedule(schedule, month, daysOff = false)

        assertTrue("01/12/2026" in off)
        assertFalse("02/12/2026" in off)
        assertTrue("02/12/2026 às 00:00 → 02/12/2026 às 12:00 (extra)" in shifts)
        assertTrue("02/12/2026 às 12:00 → 03/12/2026 às 00:00" in shifts)
    }

    @Test
    fun monthlySummaryCountsStartsAndClipsHoursAtBothMonthBoundaries() {
        val reference = LocalDateTime.of(2026, 1, 31, 19, 15)
        val month = YearMonth.of(2026, 2)
        val firstStart = reference.plusDays(2)
        val lastStart = reference.plusDays(28)
        val standard = ShiftSchedule(reference, ScheduleChanges())
        val adjusted = ShiftSchedule(reference, ScheduleChanges(
            moves = mapOf(lastStart to lastStart.minusDays(1)),
            daysOff = setOf(firstStart),
            extras = setOf(firstStart.plusDays(1))
        ))

        assertEquals(MonthSummary(14, 168 * 60L), standard.summaryOf(month))
        assertEquals(MonthSummary(14, 168 * 60L + 7 * 60 + 15), adjusted.summaryOf(month))
    }

    @Test
    fun dayOffCancelsMovedOccurrenceAndKeepsItsTimeForUndo() {
        val original = LocalDateTime.of(2026, 11, 30, 19, 0)
        val moved = original.plusDays(1)
        val changes = ScheduleChanges(moves = mapOf(original to moved), daysOff = setOf(original))
        val schedule = ShiftSchedule(original, changes)

        assertTrue(schedule.shiftsOn(original.toLocalDate()).isEmpty())
        assertEquals(listOf(original), schedule.daysOffOn(moved.toLocalDate()))
        assertEquals(moved, schedule.dayOffStart(original))
        assertNull(schedule.activeAt(moved.plusHours(2)))
        assertEquals(original.plusDays(2), schedule.nextAfter(original.minusHours(1)))
        assertTrue(schedule.isAvailable(moved))
        assertFalse(ShiftSchedule(original, changes.copy(extras = setOf(moved))).isAvailable(moved))
        assertEquals(moved, ShiftSchedule(original, changes.copy(daysOff = emptySet())).nextAfter(original))
    }

    @Test
    fun extraReplacesACanceledSlotInTheReminderQueueWithoutOverlappingItsNeighbors() {
        val original = LocalDateTime.of(2026, 11, 30, 19, 0)
        val extra = original.plusHours(2)
        val schedule = ShiftSchedule(original, ScheduleChanges(daysOff = setOf(original), extras = setOf(extra)))

        assertEquals(extra, schedule.nextReminderShift(original.minusMinutes(15), null))
        assertEquals(original.plusDays(2), schedule.nextReminderShift(original.minusMinutes(15), extra))
        assertEquals(extra, schedule.activeAt(extra.plusHours(10)))
        assertFalse(schedule.isAvailable(extra.plusHours(11)))
        assertTrue(schedule.isAvailable(extra.plusHours(12)))
        assertEquals(listOf(extra), schedule.shiftsOn(original.toLocalDate().plusDays(1)))
    }

    @Test
    fun monthlyShareIncludesOvernightShiftOnceAndExcludesItsExitDayFromDaysOff() {
        val original = LocalDateTime.of(2026, 11, 30, 19, 0)
        val extra = original.plusDays(3)
        val schedule = ShiftSchedule(original, ScheduleChanges(extras = setOf(extra)))
        val month = YearMonth.of(2026, 12)
        val shifts = shareSchedule(schedule, month, daysOff = false)
        val daysOff = shareSchedule(schedule, month, daysOff = true)

        assertEquals(1, shifts.lineSequence().count { "30/11/2026 às 19:00" in it })
        assertEquals(1, shifts.lineSequence().count { "(extra)" in it })
        assertTrue("01/12/2026 às 07:00" in shifts)
        assertFalse("01/12/2026" in daysOff)
    }

    @Test
    fun movedNightShiftReplacesOnlyItsOriginalOccurrence() {
        val original = LocalDateTime.of(2026, 11, 30, 19, 0)
        val moved = original.plusDays(1)
        val schedule = ShiftSchedule(original, mapOf(original to moved))

        assertTrue(schedule.shiftsOn(original.toLocalDate()).isEmpty())
        assertEquals(listOf(moved), schedule.shiftsOn(moved.toLocalDate()))
        assertEquals(listOf(moved, original.plusDays(2)), schedule.shiftsOn(moved.toLocalDate().plusDays(1)))
        assertEquals(moved, schedule.nextAfter(original.minusMinutes(1)))
        assertNull(schedule.activeAt(original))
        assertEquals(moved, schedule.activeAt(moved.plusHours(11)))
        assertNull(schedule.activeAt(moved.plusHours(12)))
        assertEquals(original.plusDays(2), schedule.nextAfter(moved))
        assertEquals(original, schedule.originalStart(moved))
    }

    @Test
    fun consecutiveMovedOccurrencesAreSkippedAndCanMoveBeforeTheirOriginalDates() {
        val reference = LocalDateTime.of(2026, 11, 30, 7, 0)
        val earlier = reference.minusDays(1)
        val later = reference.plusDays(5)
        val schedule = ShiftSchedule(reference, mapOf(reference to earlier, reference.plusDays(2) to later))

        assertEquals(earlier, schedule.nextAfter(earlier.minusMinutes(1)))
        assertEquals(reference.plusDays(4), schedule.nextAfter(earlier))
        assertEquals(later, schedule.nextAfter(reference.plusDays(4)))
    }

    @Test
    fun moveRejectsOverlapAcrossMidnightAndAllowsAdjacentShifts() {
        val original = LocalDateTime.of(2026, 11, 30, 19, 0)
        val next = original.plusDays(2)
        val schedule = ShiftSchedule(original, emptyMap())

        assertTrue(schedule.canMove(original, original.plusHours(1)))
        assertFalse(schedule.canMove(original, next.minusHours(11)))
        assertFalse(schedule.canMove(original, next.plusHours(11)))
        assertTrue(schedule.canMove(original, next.minusHours(12)))
        assertTrue(schedule.canMove(original, next.plusHours(12)))
    }

    @Test
    fun nextShiftStarts48HoursAfterReference() {
        val reference = requireNotNull(parseShiftDate("27/11/2026"))
            .atTime(requireNotNull(parseShiftTime("19:00")))

        assertEquals(LocalDateTime.of(2026, 11, 29, 19, 0), nextShiftAfter(reference))
    }

    @Test
    fun invalidDateAndTimeAreRejected() {
        assertNull(parseShiftDate("31/11/2026"))
        assertNull(parseShiftTime("24:00"))
    }

    @Test
    fun nightShiftAppearsOnBothDatesAcrossTheMonthBoundary() {
        val reference = LocalDateTime.of(2026, 11, 30, 19, 0)

        assertEquals(reference, shiftOnDay(reference, LocalDate.of(2026, 11, 30)))
        assertEquals(reference, shiftOnDay(reference, LocalDate.of(2026, 12, 1)))
        assertEquals(reference.minusDays(2), shiftOnDay(reference, LocalDate.of(2026, 11, 29)))
    }

    @Test
    fun dayAfterShiftEndingAtMidnightIsOff() {
        val reference = LocalDateTime.of(2026, 11, 30, 12, 0)

        assertEquals(reference, shiftOnDay(reference, LocalDate.of(2026, 11, 30)))
        assertNull(shiftOnDay(reference, LocalDate.of(2026, 12, 1)))
    }

    @Test
    fun nextShiftUsesCurrentTimeEvenBeforeReference() {
        val reference = LocalDateTime.of(2026, 11, 29, 19, 0)
        val now = LocalDateTime.of(2026, 11, 27, 21, 3)

        assertEquals(reference, nextShiftAfter(reference, now))
        assertEquals(reference, nextShiftAfter(reference, reference.minusMinutes(1)))
        assertEquals(reference.plusDays(2), nextShiftAfter(reference, reference))
    }

    @Test
    fun activeNightShiftIncludesStartAndExcludesEnd() {
        val start = LocalDateTime.of(2026, 11, 29, 19, 0)
        val end = start.plusHours(12)

        assertNull(activeShiftAt(start, start.minusMinutes(1)))
        assertEquals(start, activeShiftAt(start, start))
        assertEquals(start, activeShiftAt(start, end.minusMinutes(1)))
        assertNull(activeShiftAt(start, end))
    }
}
