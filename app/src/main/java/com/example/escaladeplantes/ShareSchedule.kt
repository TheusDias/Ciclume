package com.example.escaladeplantes

import java.time.Instant
import java.time.YearMonth

internal fun shareSchedule(schedule: ShiftSchedule, month: YearMonth, daysOff: Boolean, noEntry: Boolean = false): String {
    val days = (1..month.lengthOfMonth()).map(month::atDay)
    val heading = when {
        noEntry -> "Dias sem entrada"
        daysOff -> "Dias sem plantão"
        else -> "Plantões"
    }
    val lines = if (daysOff || noEntry) {
        days.filter { day ->
            val shifts = schedule.occurrencesOn(day)
            if (noEntry) shifts.none { schedule.config.local(it.start).toLocalDate() == day } else shifts.isEmpty()
        }
            .map { "• ${it.format(shiftDateFormat)} — ${calendarDateLabel(it)}" }
    } else {
        schedule.occurrencesIn(month).map { occurrence ->
            val startLabel = shareTime(schedule.config, occurrence.start)
            val endLabel = shareTime(schedule.config, occurrence.end)
            val detail = when {
                occurrence.extra -> " (extra)"
                schedule.isMoved(occurrence) -> " (remarcado)"
                else -> ""
            }
            val continuation = if (YearMonth.from(schedule.config.local(occurrence.start)) < month)
                " (continuação do mês anterior)" else ""
            "• $startLabel → $endLabel$detail$continuation"
        }
    }
    val body = if (lines.isNotEmpty()) lines.joinToString("\n")
        else when {
            noEntry -> "Todos os dias têm entrada de plantão."
            daysOff -> "Todos os dias têm horas de plantão."
            else -> "Sem plantões neste mês."
        }
    return "$heading de ${month.format(monthFormat)}\nCiclume · Escala ${schedule.config.regime.label}\nFuso da escala: ${schedule.config.zone.id}\n\n$body"
}

private fun shareTime(config: ScheduleConfig, instant: Instant): String {
    val zoned = instant.atZone(config.zone)
    val offset = if (config.zone.rules.getValidOffsets(zoned.toLocalDateTime()).size > 1) " (UTC${zoned.offset})" else ""
    return "${zoned.format(shiftDateFormat)} às ${zoned.format(shiftTimeFormat)}$offset"
}
