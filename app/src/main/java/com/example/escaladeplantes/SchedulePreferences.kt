package com.example.escaladeplantes

import android.content.Context
import java.time.LocalDateTime

internal fun shiftReference(date: String, time: String): LocalDateTime? {
    val day = parseShiftDate(date) ?: return null
    return parseShiftTime(time)?.let(day::atTime)
}

internal class SchedulePreferences(context: Context) {
    private val preferences = context.getSharedPreferences("escala", Context.MODE_PRIVATE)

    val date: String get() = preferences.getString("data", "").orEmpty()
    val time: String get() = preferences.getString("hora", "").orEmpty()
    var appearance: AppearancePreferences
        get() {
            val stored = preferences.all
            return AppearancePreferences.fromStored(
                stored["tema"], stored["identidade_cromatica"],
                stored["sincronizar_icone"], stored["identidade_launcher"]
            )
        }
        set(value) {
            preferences.edit()
                .putString("tema", value.mode.name)
                .putString("identidade_cromatica", value.identity.name)
                .putBoolean("sincronizar_icone", value.syncIcon)
                .putString("identidade_launcher", value.launcherIdentity.name)
                .apply()
        }
    var reminderMinutes: Int
        get() = preferences.getInt("lembrete_minutos", 0)
        set(value) { preferences.edit().putInt("lembrete_minutos", value).apply() }
    var lastNotified: LocalDateTime?
        get() = parseTimestamp(preferences.getString("ultimo_aviso", "").orEmpty())
        set(value) { preferences.edit().putString("ultimo_aviso", value?.toString()).apply() }

    fun saveReference(date: String, time: String) {
        preferences.edit().putString("data", date).putString("hora", time).apply()
    }

    fun schedule(): ShiftSchedule? = shiftReference(date, time)?.let {
        ShiftSchedule(it, loadChanges(it))
    }

    fun loadChanges(reference: LocalDateTime): ScheduleChanges {
        val suffix = cycleSuffix(reference)
        val moves = preferences.getStringSet("trocas_$suffix", emptySet()).orEmpty()
            .mapNotNull { entry ->
                val parts = entry.split('|', limit = 2)
                if (parts.size != 2) return@mapNotNull null
                val original = parseTimestamp(parts[0]) ?: return@mapNotNull null
                val destination = parseTimestamp(parts[1]) ?: return@mapNotNull null
                original to destination
            }.toMap()
        return ScheduleChanges(moves, loadStarts("folgas_$suffix"), loadStarts("extras_$suffix"))
    }

    fun saveChanges(reference: LocalDateTime, changes: ScheduleChanges) {
        val suffix = cycleSuffix(reference)
        preferences.edit()
            .putStringSet("trocas_$suffix", changes.moves.map { (original, moved) -> "$original|$moved" }.toSet())
            .putStringSet("folgas_$suffix", changes.daysOff.map(LocalDateTime::toString).toSet())
            .putStringSet("extras_$suffix", changes.extras.map(LocalDateTime::toString).toSet())
            .apply()
    }

    private fun loadStarts(key: String): Set<LocalDateTime> =
        preferences.getStringSet(key, emptySet()).orEmpty().mapNotNull(::parseTimestamp).toSet()

    private fun parseTimestamp(value: String): LocalDateTime? =
        runCatching { LocalDateTime.parse(value) }.getOrNull()
}

internal fun cycleSuffix(reference: LocalDateTime): String =
    "${Math.floorMod(reference.toLocalDate().toEpochDay(), CYCLE_DAYS)}_${reference.toLocalTime()}"
