package com.example.escaladeplantes

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

internal val shiftDateFormat = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)
internal val shiftTimeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)

internal fun parseShiftDate(value: String): LocalDate? = try {
    LocalDate.parse(value.trim(), shiftDateFormat).takeIf { it.year in 1..9999 }
} catch (_: DateTimeParseException) {
    null
}

internal fun parseShiftTime(value: String): LocalTime? = try {
    LocalTime.parse(value.trim(), shiftTimeFormat)
} catch (_: DateTimeParseException) {
    null
}

internal const val SHIFT_HOURS = 12L
internal const val CYCLE_DAYS = 2L
internal const val SHORT_GAP_HOURS = 6L

internal data class ScheduleChanges(
    val moves: Map<LocalDateTime, LocalDateTime> = emptyMap(),
    val daysOff: Set<LocalDateTime> = emptySet(),
    val extras: Set<LocalDateTime> = emptySet()
) {
    fun describe(): String {
        val summary = listOf(
            Triple(moves.size, "remarcação", "remarcações"),
            Triple(daysOff.size, "folga", "folgas"),
            Triple(extras.size, "extra", "extras")
        ).filter { (count) -> count > 0 }
        return summary.joinToString(", ") { (count, singular, plural) ->
            "$count ${if (count == 1) singular else plural}"
        }.ifEmpty { "nenhuma exceção" }
    }
}

internal data class MonthSummary(val starts: Int, val minutes: Long)

internal fun nextShiftAfter(reference: LocalDateTime): LocalDateTime = reference.plusDays(CYCLE_DAYS)

internal fun nextShiftAfter(reference: LocalDateTime, now: LocalDateTime): LocalDateTime {
    val start = scheduledStartOnOrBeforeDate(reference, now.toLocalDate())
    return if (start.isAfter(now)) start else nextShiftAfter(start)
}

internal fun activeShiftAt(reference: LocalDateTime, now: LocalDateTime): LocalDateTime? =
    shiftOnDay(reference, now.toLocalDate())?.takeIf { start ->
        !now.isBefore(start) && now.isBefore(start.plusHours(SHIFT_HOURS))
    }

internal fun shiftOnDay(reference: LocalDateTime, day: LocalDate): LocalDateTime? =
    scheduledStartOnOrBeforeDate(reference, day)
        .takeIf { it.plusHours(SHIFT_HOURS).isAfter(day.atStartOfDay()) }

internal class ShiftSchedule(
    private val reference: LocalDateTime,
    private val changes: ScheduleChanges
) {
    constructor(reference: LocalDateTime, moves: Map<LocalDateTime, LocalDateTime>) :
        this(reference, ScheduleChanges(moves = moves))

    private val adjustedStarts = changes.moves.filterKeys { it !in changes.daysOff }.values + changes.extras

    fun originalStart(start: LocalDateTime): LocalDateTime =
        changes.moves.entries.firstOrNull { it.key !in changes.daysOff && it.value == start }?.key ?: start

    fun isExtra(start: LocalDateTime): Boolean = start in changes.extras

    fun dayOffStart(original: LocalDateTime): LocalDateTime = changes.moves[original] ?: original

    fun daysOffOn(day: LocalDate): List<LocalDateTime> =
        changes.daysOff.filter { dayOffStart(it).toLocalDate() == day }.sortedBy(::dayOffStart)

    fun hasShift(start: LocalDateTime): Boolean = start in shiftsOn(start.toLocalDate())

    fun shiftsOn(day: LocalDate): List<LocalDateTime> {
        val dayStart = day.atStartOfDay()
        val dayEnd = day.plusDays(1).atStartOfDay()
        return buildList {
            shiftOnDay(reference, day)
                ?.takeUnless { it in changes.moves || it in changes.daysOff }?.let { add(it) }
            adjustedStarts.filterTo(this) { start ->
                start.isBefore(dayEnd) && start.plusHours(SHIFT_HOURS).isAfter(dayStart)
            }
        }.sorted()
    }

    fun shiftsIn(month: YearMonth): List<LocalDateTime> =
        (1..month.lengthOfMonth()).flatMap { shiftsOn(month.atDay(it)) }.distinct().sorted()

    fun summaryOf(month: YearMonth): MonthSummary {
        val first = month.atDay(1).atStartOfDay()
        val limit = first.plusMonths(1)
        val shifts = shiftsIn(month)
        val minutes = shifts.sumOf { start ->
            ChronoUnit.MINUTES.between(maxOf(first, start), minOf(limit, start.plusHours(SHIFT_HOURS)))
        }
        return MonthSummary(shifts.count { it >= first }, minutes)
    }

    fun activeAt(now: LocalDateTime): LocalDateTime? =
        shiftsOn(now.toLocalDate()).firstOrNull { start ->
            !now.isBefore(start) && now.isBefore(start.plusHours(SHIFT_HOURS))
        }

    fun nextAfter(now: LocalDateTime): LocalDateTime {
        var regular = nextShiftAfter(reference, now)
        while (regular in changes.moves || regular in changes.daysOff) {
            regular = nextShiftAfter(regular)
        }
        val changed = adjustedStarts.filter { it.isAfter(now) }.minOrNull()
        return if (changed == null) regular else minOf(regular, changed)
    }

    fun nextReminderShift(now: LocalDateTime, lastNotified: LocalDateTime?): LocalDateTime {
        val next = nextAfter(now)
        return if (next == lastNotified) nextAfter(next) else next
    }

    fun canMove(start: LocalDateTime, destination: LocalDateTime): Boolean =
        isAvailable(destination, ignoring = start)

    fun shortestNearbyGap(destination: LocalDateTime, ignoring: LocalDateTime? = null): Long? {
        val end = destination.plusHours(SHIFT_HOURS)
        val firstDay = destination.minusHours(SHORT_GAP_HOURS).toLocalDate()
        val lastDay = end.plusHours(SHORT_GAP_HOURS).toLocalDate()
        return (0..ChronoUnit.DAYS.between(firstDay, lastDay)).asSequence()
            .flatMap { shiftsOn(firstDay.plusDays(it)).asSequence() }
            .distinct()
            .filter { it != ignoring }
            .mapNotNull { other ->
                val otherEnd = other.plusHours(SHIFT_HOURS)
                when {
                    otherEnd <= destination -> ChronoUnit.MINUTES.between(otherEnd, destination)
                    other >= end -> ChronoUnit.MINUTES.between(end, other)
                    else -> null
                }
            }
            .filter { it < SHORT_GAP_HOURS * 60 }
            .minOrNull()
    }

    fun isAvailable(destination: LocalDateTime, ignoring: LocalDateTime? = null): Boolean {
        val end = destination.plusHours(SHIFT_HOURS)
        return (shiftsOn(destination.toLocalDate()) + shiftsOn(end.toLocalDate())).none { other ->
            other != ignoring && other.isBefore(end) && other.plusHours(SHIFT_HOURS).isAfter(destination)
        }
    }
}

private fun scheduledStartOnOrBeforeDate(reference: LocalDateTime, day: LocalDate): LocalDateTime {
    val dayOffset = ChronoUnit.DAYS.between(reference.toLocalDate(), day)
    val daysSinceStart = Math.floorMod(dayOffset, CYCLE_DAYS)
    return day.minusDays(daysSinceStart).atTime(reference.toLocalTime())
}
