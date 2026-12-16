package com.example.escaladeplantes

import java.time.Instant
import java.time.ZoneOffset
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
    val extras: Set<LocalDateTime> = emptySet(),
    val extraMinutes: Map<LocalDateTime, Long> = emptyMap()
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

internal fun nextShiftAfter(reference: LocalDateTime, now: LocalDateTime): LocalDateTime =
    ShiftSchedule(reference, ScheduleChanges()).nextAfter(now)

internal fun activeShiftAt(reference: LocalDateTime, now: LocalDateTime): LocalDateTime? =
    ShiftSchedule(reference, ScheduleChanges()).activeAt(now)

internal fun shiftOnDay(reference: LocalDateTime, day: LocalDate): LocalDateTime? =
    ShiftSchedule(reference, ScheduleChanges()).shiftsOn(day).firstOrNull()

internal class ShiftSchedule(val config: ScheduleConfig, private val changes: ScheduleChanges) {
    constructor(reference: LocalDateTime, changes: ScheduleChanges) : this(ScheduleConfig(reference), changes)
    constructor(reference: LocalDateTime, moves: Map<LocalDateTime, LocalDateTime>) :
        this(reference, ScheduleChanges(moves = moves))

    private val cycleId = config.cycleId
    private val reference = config.reference
    private val recurrence = config.recurrence
    private val legacy = recurrence == Recurrence.Legacy12x36
    private val lookbackSeconds = (MAX_SHIFT_HOURS + if (legacy) 48 else 0) * 3600
    private val hourAnchor = config.instant(reference)
    private val durationCycleSeconds = (recurrence as? Recurrence.Hours)?.let { (it.work + it.rest) * 3600 }
    private val positions = when (val rule = recurrence) {
        is Recurrence.Days -> rule.positions
        Recurrence.Legacy12x36 -> listOf(CycleDay.Work(reference.toLocalTime(), 720), CycleDay.Rest)
        is Recurrence.Hours -> emptyList()
    }
    val defaultExtraMinutes: Long = when (val rule = recurrence) {
        is Recurrence.Hours -> rule.work * 60
        else -> positions.filterIsInstance<CycleDay.Work>().first().minutes
    }

    private fun hourOccurrence(index: Long): ShiftOccurrence {
        val instant = hourAnchor.plusSeconds(index * checkNotNull(durationCycleSeconds))
        val origin = LocalDateTime.ofInstant(instant, ZoneOffset.UTC)
        return regular(origin, instant, defaultExtraMinutes)
    }

    private fun dayOccurrence(day: LocalDate): ShiftOccurrence? {
        val index = Math.floorMod(day.toEpochDay() - reference.toLocalDate().toEpochDay(), positions.size.toLong())
        val work = positions[index.toInt()] as? CycleDay.Work ?: return null
        val origin = day.atTime(work.time)
        return regular(origin, config.instant(origin), work.minutes, origin)
    }

    private fun regular(origin: LocalDateTime, instant: Instant, minutes: Long, local: LocalDateTime = origin) =
        ShiftOccurrence("${cycleId}|$origin", origin, instant, minutes,
            end = config.endOf(local, instant, minutes, legacy))

    private fun regularFrom(from: Instant): Sequence<ShiftOccurrence> {
        val cycle = durationCycleSeconds
        if (cycle != null) {
            val index = Math.floorDiv(from.epochSecond - hourAnchor.epochSecond, cycle)
            return generateSequence(index) { it + 1 }.map(::hourOccurrence).dropWhile { it.start < from }
        }
        return generateSequence(config.local(from).toLocalDate().minusDays(2)) { it.plusDays(1) }
            .mapNotNull(::dayOccurrence).dropWhile { it.start < from }
    }

    fun originLocal(origin: LocalDateTime): LocalDateTime =
        if (durationCycleSeconds == null) origin else config.local(origin.toInstant(ZoneOffset.UTC))

    fun originalMinutes(origin: LocalDateTime): Long {
        if (durationCycleSeconds != null) return defaultExtraMinutes
        return dayOccurrence(origin.toLocalDate())?.minutes ?: defaultExtraMinutes
    }

    fun originalOccurrence(origin: LocalDateTime): ShiftOccurrence? {
        val cycle = durationCycleSeconds
        if (cycle == null) return dayOccurrence(origin.toLocalDate())?.takeIf { it.origin == origin }
        val delta = origin.toEpochSecond(ZoneOffset.UTC) - hourAnchor.epochSecond
        if (Math.floorMod(delta, cycle) != 0L) return null
        return hourOccurrence(Math.floorDiv(delta, cycle)).takeIf { it.origin == origin }
    }

    fun canRestore(origin: LocalDateTime, keepMove: Boolean): Boolean {
        val original = originalOccurrence(origin) ?: return false
        val destination = changes.moves[origin]?.takeIf { keepMove }
        val restored = destination?.let { regular(origin, config.instant(it), original.minutes, it) } ?: original
        return available(restored.start, restored.end, restored.id)
    }

    private val adjusted = buildList {
        changes.moves.forEach { (origin, destination) ->
            if (origin !in changes.daysOff) {
                originalOccurrence(origin)?.let { add(regular(origin, config.instant(destination), it.minutes, destination)) }
            }
        }
        changes.extras.forEach { start ->
            val instant = config.instant(start)
            val minutes = changes.extraMinutes[start] ?: SHIFT_HOURS * 60
            add(ShiftOccurrence("${cycleId}|extra|$start", start, instant, minutes, extra = true,
                end = config.endOf(start, instant, minutes, legacy && start !in changes.extraMinutes)))
        }
    }.sortedBy { it.start }

    private fun adjustedFrom(from: Instant): Sequence<ShiftOccurrence> {
        var low = 0
        var high = adjusted.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (adjusted[middle].start < from) low = middle + 1 else high = middle
        }
        return adjusted.subList(low, adjusted.size).asSequence()
    }

    private fun ShiftOccurrence.isUnchanged() = origin !in changes.moves && origin !in changes.daysOff

    private fun between(from: Instant, until: Instant): List<ShiftOccurrence> {
        if (from >= until) return emptyList()
        val lower = from.minusSeconds(lookbackSeconds)
        val regular = regularFrom(lower)
            .takeWhile { it.start < until }
            .filter { it.isUnchanged() }
        return (regular + adjustedFrom(lower).takeWhile { it.start < until })
            .filter { it.end > from && it.end > it.start }
            .sortedBy { it.start }.toList()
    }

    fun occurrencesOn(day: LocalDate): List<ShiftOccurrence> =
        between(day.atStartOfDay(config.zone).toInstant(), day.plusDays(1).atStartOfDay(config.zone).toInstant())

    private fun atLocal(start: LocalDateTime): ShiftOccurrence? =
        occurrencesOn(start.toLocalDate()).firstOrNull { config.local(it.start) == start }

    fun isMoved(occurrence: ShiftOccurrence): Boolean = !occurrence.extra && occurrence.origin in changes.moves

    fun occurrenceStartingAt(start: Instant): ShiftOccurrence? =
        between(start, start.plusNanos(1)).firstOrNull { it.start == start }

    fun occurrencesStartingBetween(from: Instant, until: Instant): List<ShiftOccurrence> =
        between(from, until).filter { it.start >= from }

    fun hasAdjustedConflict(): Boolean = adjusted.any { occurrence ->
        !available(occurrence.start, occurrence.end, occurrence.id)
    }

    fun originalStart(start: LocalDateTime): LocalDateTime =
        atLocal(start)?.let { if (it.extra) start else originLocal(it.origin) } ?: start

    fun isExtra(start: LocalDateTime): Boolean = atLocal(start)?.extra == true
    fun minutes(start: LocalDateTime): Long = atLocal(start)?.minutes ?: defaultExtraMinutes
    fun end(start: LocalDateTime): LocalDateTime =
        config.local(atLocal(start)?.end ?: config.instant(start).plusSeconds(defaultExtraMinutes * 60))

    fun dayOffStart(original: LocalDateTime): LocalDateTime {
        val start = changes.moves[original]?.let(config::instant) ?: originalOccurrence(original)?.start
        return start?.let(config::local) ?: originLocal(original)
    }

    fun daysOffOn(day: LocalDate): List<LocalDateTime> =
        changes.daysOff.filter { dayOffStart(it).toLocalDate() == day }.sortedBy(::dayOffStart)

    fun hasShift(start: LocalDateTime): Boolean = atLocal(start) != null

    fun shiftsOn(day: LocalDate): List<LocalDateTime> = occurrencesOn(day).map { config.local(it.start) }

    fun occurrencesIn(month: YearMonth): List<ShiftOccurrence> =
        between(month.atDay(1).atStartOfDay(config.zone).toInstant(),
            month.plusMonths(1).atDay(1).atStartOfDay(config.zone).toInstant())

    fun shiftsIn(month: YearMonth): List<LocalDateTime> = occurrencesIn(month).map { config.local(it.start) }

    fun summaryOf(month: YearMonth): MonthSummary {
        val first = month.atDay(1).atStartOfDay(config.zone).toInstant()
        val limit = month.plusMonths(1).atDay(1).atStartOfDay(config.zone).toInstant()
        val shifts = occurrencesIn(month)
        var coveredUntil = first
        var seconds = 0L
        for (shift in shifts) {
            val start = maxOf(coveredUntil, shift.start)
            val end = minOf(limit, shift.end)
            if (end > start) {
                val wallStart = if (!legacy || (shift.extra && shift.origin in changes.extraMinutes)) null
                    else if (shift.extra) shift.origin else changes.moves[shift.origin] ?: shift.origin
                seconds += if (wallStart == null) ChronoUnit.SECONDS.between(start, end) else {
                    val localStart = if (start == shift.start) wallStart else config.local(start)
                    val localEnd = if (end == shift.end) wallStart.plusMinutes(shift.minutes) else config.local(end)
                    ChronoUnit.SECONDS.between(localStart, localEnd).coerceAtLeast(0)
                }
                coveredUntil = end
            }
        }
        return MonthSummary(shifts.count { it.start >= first }, seconds / 60)
    }

    fun activeOccurrence(now: Instant): ShiftOccurrence? =
        between(now, now.plusNanos(1)).firstOrNull()

    fun activeAt(now: LocalDateTime): LocalDateTime? =
        activeOccurrence(config.instant(now))?.let { config.local(it.start) }

    fun nextOccurrence(now: Instant): ShiftOccurrence {
        val regular = regularFrom(now.plusNanos(1)).first { it.isUnchanged() }
        val changed = adjustedFrom(now.plusNanos(1)).firstOrNull()
        return if (changed != null && changed.start < regular.start) changed else regular
    }

    fun nextAfter(now: LocalDateTime): LocalDateTime = config.local(nextOccurrence(config.instant(now)).start)

    fun nextReminderShift(now: LocalDateTime, lastNotified: LocalDateTime?): LocalDateTime {
        val next = nextAfter(now)
        return if (next == lastNotified) nextAfter(next) else next
    }

    fun canMove(start: LocalDateTime, destination: LocalDateTime): Boolean =
        isAvailable(destination, ignoring = start)

    fun shortestNearbyGap(
        destination: LocalDateTime,
        ignoring: LocalDateTime? = null,
        minutes: Long = ignoring?.let(::minutes) ?: defaultExtraMinutes,
        ignoringId: String? = ignoring?.let(::atLocal)?.id,
        extra: Boolean = false
    ): Long? {
        val start = config.instant(destination)
        val end = proposedEnd(destination, minutes, extra)
        val gap = SHORT_GAP_HOURS * 3600
        return between(start.minusSeconds(gap), end.plusSeconds(gap)).asSequence()
            .filter { it.id != ignoringId }
            .mapNotNull { other ->
                when {
                    other.end <= start -> ChronoUnit.MINUTES.between(other.end, start)
                    other.start >= end -> ChronoUnit.MINUTES.between(end, other.start)
                    else -> null
                }
            }
            .filter { it < SHORT_GAP_HOURS * 60 }
            .minOrNull()
    }

    fun isAvailable(
        destination: LocalDateTime,
        ignoring: LocalDateTime? = null,
        minutes: Long = ignoring?.let(::minutes) ?: defaultExtraMinutes,
        ignoringId: String? = ignoring?.let(::atLocal)?.id,
        extra: Boolean = false
    ): Boolean {
        if (config.zone.rules.getValidOffsets(destination).isEmpty()) return false
        val start = config.instant(destination)
        return available(start, proposedEnd(destination, minutes, extra), ignoringId)
    }

    fun proposedEnd(destination: LocalDateTime, minutes: Long, extra: Boolean): Instant =
        config.endOf(destination, config.instant(destination), minutes, legacy && !extra)

    private fun available(start: Instant, end: Instant, ignoringId: String?): Boolean =
        end > start && between(start, end).none { it.id != ignoringId }
}
