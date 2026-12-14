package com.example.escaladeplantes

import java.time.YearMonth

internal fun shareSchedule(schedule: ShiftSchedule, month: YearMonth, daysOff: Boolean): String {
    val days = (1..month.lengthOfMonth()).map(month::atDay)
    val heading = if (daysOff) "Dias sem plantão" else "Plantões"
    val lines = if (daysOff) {
        days.filter { schedule.shiftsOn(it).isEmpty() }
            .map { "• ${it.format(shiftDateFormat)} — ${calendarDateLabel(it)}" }
    } else {
        schedule.shiftsIn(month).map { start ->
            val end = start.plusHours(SHIFT_HOURS)
            val startLabel = "${start.format(shiftDateFormat)} às ${start.format(shiftTimeFormat)}"
            val endLabel = if (start.toLocalDate() == end.toLocalDate()) end.format(shiftTimeFormat)
                else "${end.format(shiftDateFormat)} às ${end.format(shiftTimeFormat)}"
            val detail = when {
                schedule.isExtra(start) -> " (extra)"
                schedule.originalStart(start) != start -> " (remarcado)"
                else -> ""
            }
            "• $startLabel → $endLabel$detail"
        }
    }
    val body = if (lines.isNotEmpty()) lines.joinToString("\n")
        else if (daysOff) "Todos os dias têm horas de plantão." else "Sem plantões neste mês."
    return "$heading de ${month.format(monthFormat)}\n\n$body"
}
