package com.example.escaladeplantes

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.zone.ZoneOffsetTransition
import java.time.temporal.ChronoUnit

internal const val MAX_SHIFT_HOURS = 168L
internal const val MAX_REST_HOURS = 744L
internal const val MAX_CYCLE_DAYS = 31

internal sealed interface CycleDay {
    data object Rest : CycleDay
    data class Work(val time: LocalTime, val minutes: Long) : CycleDay
}

internal sealed interface Recurrence {
    data class Hours(val work: Long, val rest: Long) : Recurrence
    data class Days(val positions: List<CycleDay>) : Recurrence

    // Existing installations repeat at the saved wall time even across offset changes.
    data object Legacy12x36 : Recurrence
}

internal enum class Regime(val label: String, val description: String) {
    H12_36("12×36", "12 h de trabalho · 36 h de descanso"),
    H12_24("12×24", "12 h de trabalho · 24 h de descanso"),
    H24_48("24×48", "24 h de trabalho · 48 h de descanso"),
    H24_72("24×72", "24 h de trabalho · 72 h de descanso"),
    D5_2("5×2", "5 dias de trabalho · 2 dias de descanso"),
    D6_1("6×1", "6 dias de trabalho · 1 dia de descanso"),
    D4_4("4×4", "4 dias de trabalho · 4 dias de descanso"),
    D2_2("2×2", "2 dias de trabalho · 2 dias de descanso"),
    CUSTOM("Personalizada", "Monte um ciclo por horas ou uma sequência de dias");

    fun template(time: LocalTime): Recurrence = when (this) {
        H12_36 -> Recurrence.Hours(12, 36)
        H12_24 -> Recurrence.Hours(12, 24)
        H24_48 -> Recurrence.Hours(24, 48)
        H24_72 -> Recurrence.Hours(24, 72)
        D5_2 -> workingDays(5, 2, time)
        D6_1 -> workingDays(6, 1, time)
        D4_4 -> workingDays(4, 4, time)
        D2_2 -> workingDays(2, 2, time)
        CUSTOM -> Recurrence.Hours(12, 36)
    }

    private fun workingDays(work: Int, rest: Int, time: LocalTime) =
        Recurrence.Days(List(work) { CycleDay.Work(time, 480) } + List(rest) { CycleDay.Rest })
}

internal data class ScheduleConfig(
    val reference: LocalDateTime,
    val regime: Regime = Regime.H12_36,
    val recurrence: Recurrence = Recurrence.Legacy12x36,
    val zone: ZoneId = ZoneId.systemDefault()
) {
    val cycleId: String get() = cycleId(minimal = true)
    val previousCycleId: String get() = cycleId(minimal = false)

    private fun cycleId(minimal: Boolean): String = when (val rule = recurrence) {
            Recurrence.Legacy12x36 -> cycleSuffix(reference)
            is Recurrence.Hours -> {
                require(rule.work in 1..MAX_SHIFT_HOURS && rule.rest in 0..MAX_REST_HOURS)
                val phase = Math.floorMod(instant(reference).epochSecond, (rule.work + rule.rest) * 3600)
                "h_${rule.work}_${rule.rest}_${zone.id}_$phase"
            }
            is Recurrence.Days -> {
                val anchor = reference.toLocalDate().toEpochDay()
                val positions = rule.positions
                require(positions.isNotEmpty())
                val period = if (minimal) (1..positions.size).first { length ->
                    positions.size % length == 0 && positions.indices.all { positions[it] == positions[it % length] }
                } else positions.size
                val canonical = (0 until period).joinToString(",") { index ->
                    encodeDay(positions[Math.floorMod(index - anchor, period.toLong()).toInt()])
                }
                "d_${zone.id}_$canonical"
            }
        }

    fun instant(local: LocalDateTime): Instant = local.atZone(zone).toInstant()
    fun local(instant: Instant): LocalDateTime = LocalDateTime.ofInstant(instant, zone)

    fun endOf(localStart: LocalDateTime, start: Instant, minutes: Long, wallTime: Boolean): Instant =
        if (wallTime) instant(localStart.plusMinutes(minutes)) else start.plusSeconds(minutes * 60)

    fun validationError(): String? = when (val rule = recurrence) {
        Recurrence.Legacy12x36 -> null
        is Recurrence.Hours -> when {
            rule.work !in 1..MAX_SHIFT_HOURS -> "Informe de 1 a $MAX_SHIFT_HOURS horas de trabalho."
            rule.rest !in 0..MAX_REST_HOURS -> "Informe de 0 a $MAX_REST_HOURS horas de descanso."
            else -> null
        }
        is Recurrence.Days -> validateDays(rule.positions)
    }

    private fun validateDays(positions: List<CycleDay>): String? {
        if (positions.size !in 1..MAX_CYCLE_DAYS) return "Use até $MAX_CYCLE_DAYS dias por ciclo."
        val work = positions.withIndex().mapNotNull { (index, day) ->
            (day as? CycleDay.Work)?.let { index to it }
        }
        if (work.isEmpty()) return "Inclua pelo menos um dia de trabalho."
        if (work.any { (_, day) -> day.minutes !in 1..MAX_SHIFT_HOURS * 60 }) {
            return "Informe uma duração de até $MAX_SHIFT_HOURS horas por plantão."
        }
        fun overlaps(first: Int, last: Int, resolve: (LocalDateTime) -> Instant): Boolean {
            val dates = (first..last).mapNotNull { index ->
                (positions[Math.floorMod(index, positions.size)] as? CycleDay.Work)?.let {
                    resolve(reference.toLocalDate().plusDays(index.toLong()).atTime(it.time)) to it.minutes
                }
            }
            return dates.zipWithNext().any { (a, b) -> a.first.plusSeconds(a.second * 60) > b.first }
        }
        if (overlaps(0, positions.size * 2) { it.toInstant(java.time.ZoneOffset.UTC) }) {
            return "Há sobreposição entre turnos, inclusive na repetição do ciclo."
        }
        val offsets = buildList {
            add(zone.rules.getOffset(Instant.EPOCH).totalSeconds)
            zone.rules.transitions.forEach { add(it.offsetBefore.totalSeconds); add(it.offsetAfter.totalSeconds) }
            zone.rules.transitionRules.forEach { add(it.offsetBefore.totalSeconds); add(it.offsetAfter.totalSeconds) }
        }
        val largestOffsetJump = offsets.max() - offsets.min()
        val (firstIndex, firstWork) = work.first()
        val wraps = work + (positions.size + firstIndex to firstWork)
        val enoughGap = wraps.zipWithNext().all { (a, b) ->
            val localGap = (b.first - a.first) * 86400L + b.second.time.toSecondOfDay() -
                a.second.time.toSecondOfDay() - a.second.minutes * 60
            localGap >= largestOffsetJump
        }
        if (enoughGap) return null
        // Inspect the actual phase around historical transitions and recurring rules.
        val transitions = zone.rules.transitions.asSequence() + futureTransitions()
        if (transitions.any { transition ->
                val index = ChronoUnit.DAYS.between(reference.toLocalDate(), transition.dateTimeBefore.toLocalDate()).toInt()
                val margin = MAX_SHIFT_HOURS.toInt() / 24 + 2
                overlaps(index - margin, index + margin, ::instant)
            }
        ) return "Há sobreposição de turnos em uma transição de horário no fuso da escala."
        return null
    }

    private fun futureTransitions(): Sequence<ZoneOffsetTransition> {
        if (zone.rules.transitionRules.isEmpty()) return emptySequence()
        val first = maxOf(2000, (zone.rules.transitions.lastOrNull()?.dateTimeAfter?.year ?: 1999) + 1)
        // Gregorian dates and weekdays repeat after 400 years. Extra blocks cover cycle phases.
        val blocks = (1..MAX_CYCLE_DAYS).first { 146097L * it % (recurrence as Recurrence.Days).positions.size == 0L }
        return (first until first + 400 * blocks).asSequence().flatMap { year ->
            zone.rules.transitionRules.map { it.createTransition(year) }
        }
    }

    fun encode(): String {
        val rule = when (val value = recurrence) {
            Recurrence.Legacy12x36 -> "L"
            is Recurrence.Hours -> "H,${value.work},${value.rest}"
            is Recurrence.Days -> "D,${value.positions.joinToString(",", transform = ::encodeDay)}"
        }
        return "$reference|${regime.name}|$zone|$rule"
    }

    companion object {
        fun decode(value: String): ScheduleConfig? = runCatching {
            val (reference, regime, zone, rule) = value.split('|', limit = 4)
            val parts = rule.split(',')
            val recurrence = when (parts.first()) {
                "L" -> Recurrence.Legacy12x36
                "H" -> Recurrence.Hours(parts[1].toLong(), parts[2].toLong())
                "D" -> Recurrence.Days(parts.drop(1).map(::decodeDay))
                else -> error("Recorrência desconhecida")
            }
            val parsed = LocalDateTime.parse(reference)
            require(parsed.year in 1..9999)
            ScheduleConfig(parsed, Regime.valueOf(regime), recurrence, ZoneId.of(zone))
        }.getOrNull()
    }
}

internal fun encodeDay(day: CycleDay): String = when (day) {
    CycleDay.Rest -> "-"
    is CycleDay.Work -> "${day.time}@${day.minutes}"
}

internal fun decodeDay(value: String): CycleDay {
    if (value == "-") return CycleDay.Rest
    val (time, minutes) = value.split('@', limit = 2)
    return CycleDay.Work(LocalTime.parse(time), minutes.toLong())
}

internal data class ShiftOccurrence(
    val id: String,
    val origin: LocalDateTime,
    val start: Instant,
    val minutes: Long,
    val extra: Boolean = false,
    val end: Instant = start.plus(Duration.ofMinutes(minutes))
)
