package com.example.escaladeplantes

import android.content.Context
import android.content.SharedPreferences
import java.time.Instant
import java.time.LocalDateTime

internal fun shiftReference(date: String, time: String): LocalDateTime? {
    val day = parseShiftDate(date) ?: return null
    return parseShiftTime(time)?.let(day::atTime)
}

internal class SchedulePreferences(context: Context) {
    private val preferences = context.getSharedPreferences("escala", Context.MODE_PRIVATE)

    val date: String get() = preferences.all["data"] as? String ?: ""
    val time: String get() = preferences.all["hora"] as? String ?: ""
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
    val reminderSettings: ReminderPreference get() = ReminderPreference.fromStored(preferences.all)
    val reminderMinutes: Int get() = reminderSettings.minutes

    fun saveReminderSettings(value: ReminderPreference): Boolean = synchronized(migrationLock) {
        require(value.minutes in 0..MAX_REMINDER_MINUTES)
        val raw = preferences.all
        val edit = preferences.edit()
            .putInt("lembrete_minutos", value.minutes)
            .putBoolean("lembrete_ativo", value.enabled)
            .remove("alarme_motor_v2")
        val keys = mutableSetOf("lembrete_minutos", "lembrete_ativo", "alarme_motor_v2")
        for (key in listOf("lembrete_minutos", "lembrete_ativo")) {
            val previous = raw[key] ?: continue
            if ((key == "lembrete_minutos" && previous != reminderMinutes) ||
                (key == "lembrete_ativo" && previous !is Boolean)) {
                val backup = recoveryKey(raw, key, previous)
                edit.putValue(backup, previous)
                keys.add(backup)
            }
        }
        write(edit, keys)
    }
    val lastNotified: LocalDateTime?
        get() = (preferences.all["ultimo_aviso"] as? String)?.let(::parseTimestamp)

    val reminderRecords: Set<ReminderRecord>
        get() = strings("avisos_motor").mapNotNull { value ->
            runCatching {
                val parts = value.split('|', limit = 3)
                ReminderRecord(parts[2], java.time.Instant.parse(parts[0]), java.time.Instant.parse(parts[1]))
            }.getOrNull()
        }.toSet()

    fun reminderTrigger(cycleId: String): Instant? =
        (preferences.all["alarme_motor_v2"] as? String)?.takeIf { it.substringBefore('|') == cycleId }
            ?.substringAfter('|')?.let { runCatching { Instant.parse(it) }.getOrNull() }

    val legacyReminderImported: Boolean get() = preferences.all["aviso_legado_importado"] == true

    fun saveReminderState(
        records: Set<ReminderRecord>,
        cycleId: String?,
        trigger: Instant?,
        imported: Boolean
    ): Boolean = synchronized(migrationLock) {
        val oldRecords = strings("avisos_motor").toSet()
        val edit = preferences.edit()
            .putStringSet("avisos_motor", oldRecords + records.map { "${it.start}|${it.end}|${it.id}" })
            .putString("alarme_motor_v2", trigger?.let { "$cycleId|$it" })
        if (imported) edit.putBoolean("aviso_legado_importado", true)
        val keys = mutableSetOf("avisos_motor", "alarme_motor_v2", "aviso_legado_importado")
        val raw = preferences.all
        val incompatible = raw["avisos_motor"]?.takeUnless { it is Set<*> }
        if (incompatible != null) {
            val backup = recoveryKey(raw, "avisos_motor", incompatible)
            edit.putValue(backup, incompatible)
            keys.add(backup)
        }
        write(edit, keys)
    }

    fun saveReference(date: String, time: String) {
        val reference = shiftReference(date, time) ?: return
        saveConfig(ScheduleConfig(reference))
    }

    private var checkedConfig: Pair<String, ScheduleConfig?>? = null
    private var migrationWriteFailed = false
    private var checkedCatalog: Pair<List<String>, List<ScheduleConfig>>? = null

    private fun catalog(): List<ScheduleConfig> {
        val raw = strings("ciclos_motor").sorted()
        val cached = checkedCatalog
        if (cached?.first == raw) return cached.second
        return raw.mapNotNull { ScheduleConfig.decode(it)?.takeIf { config -> config.validationError() == null } }
            .also { checkedCatalog = raw to it }
    }

    fun previousConfigs(): List<ScheduleConfig> = catalog()
        .distinctBy { it.cycleId }.sortedBy { it.regime.ordinal }

    fun config(): ScheduleConfig? = synchronized(migrationLock) {
        val stored = preferences.all
        val version = stored["versao_motor"]
        val encoded = stored["config_escala"] as? String
        if (version == 1 || version == ENGINE_VERSION) {
            if (encoded == null) return@synchronized null
            val current = if (checkedConfig?.first == encoded) checkedConfig?.second else
                ScheduleConfig.decode(encoded)?.takeIf { it.validationError() == null }
            checkedConfig = encoded to current
            if (current != null && version == 1) {
                migrationWriteFailed = !write(preferences.edit().putInt("versao_motor", ENGINE_VERSION), setOf("versao_motor"))
            }
            return@synchronized current
        }
        if (version != null || stored.containsKey("config_escala")) return@synchronized null

        val reference = shiftReference(date, time) ?: return@synchronized null
        val legacy = ScheduleConfig(reference)
        if (validLegacyChanges(stored)) {
            migrationWriteFailed = !write(preferences.edit()
                .putString("config_escala", legacy.encode())
                .putStringSet("ciclos_motor", setOf(legacy.encode()))
                .putInt("versao_motor", ENGINE_VERSION), setOf("config_escala", "ciclos_motor", "versao_motor"))
        }
        legacy
    }

    fun saveConfig(config: ScheduleConfig): Boolean = synchronized(migrationLock) {
        if (config.validationError() != null) return@synchronized false
        val before = config()
        // Keep older encodings so their exception keys can still be found.
        val history = strings("ciclos_motor").toSet() + listOfNotNull(before, config).map(ScheduleConfig::encode)
        val edit = preferences.edit()
            .putStringSet("ciclos_motor", history)
            .putString("config_escala", config.encode())
            .putInt("versao_motor", ENGINE_VERSION)
        if (config.recurrence == Recurrence.Legacy12x36 || shiftReference(date, time) == null) {
            edit.putString("data", config.reference.format(shiftDateFormat))
                .putString("hora", config.reference.format(shiftTimeFormat))
        }
        val raw = preferences.all
        val keys = mutableSetOf("ciclos_motor", "config_escala", "versao_motor", "data", "hora")
        for (key in listOf("config_escala", "ciclos_motor")) {
            val value = raw[key] ?: continue
            val valid = if (key == "config_escala") before != null else value is Set<*>
            if (!valid) {
                val backup = recoveryKey(raw, key, value)
                edit.putValue(backup, value)
                keys.add(backup)
            }
        }
        write(edit, keys).also {
            if (it) {
                checkedConfig = config.encode() to config
                migrationWriteFailed = false
            }
        }
    }

    private fun validLegacyChanges(stored: Map<String, *>): Boolean =
        stored.filterKeys { key -> listOf("trocas_", "folgas_", "extras_").any(key::startsWith) }
            .all { (key, value) ->
                value is Set<*> && value.all { entry ->
                    entry is String && if (key.startsWith("trocas_")) {
                        val parts = entry.split('|')
                        parts.size == 2 && parts.all { parseTimestamp(it) != null }
                    } else parseTimestamp(entry) != null
                } && (!key.startsWith("trocas_") || value.filterIsInstance<String>()
                    .distinctBy { it.substringBefore('|') }.size == value.size)
            }

    fun schedule(): ShiftSchedule? = config()?.let { ShiftSchedule(it, loadChanges(it)) }

    fun loadChanges(reference: LocalDateTime): ScheduleChanges = loadChanges(ScheduleConfig(reference))

    fun loadChanges(config: ScheduleConfig): ScheduleChanges = readChanges(config).first

    fun equivalentCycleIds(config: ScheduleConfig): Set<String> =
        (sequenceOf(config) + catalog().asSequence().filter { it.cycleId == config.cycleId })
            .map { it.previousCycleId }.toSet() + config.cycleId

    private fun sourceKeys(config: ScheduleConfig): Set<String> {
        val suffix = config.cycleId
        val ids = if (preferences.all["excecoes_v2_$suffix"] == true) setOf(suffix) else equivalentCycleIds(config)
        return ids.flatMap { id -> CHANGE_PREFIXES.map { "${it}_$id" } }.toSet()
    }

    private fun readChanges(config: ScheduleConfig): Pair<ScheduleChanges, Boolean> {
        val raw = preferences.all
        val keys = sourceKeys(config)
        var invalid = false
        fun entries(prefix: String): List<String> = keys.filter { it.startsWith("${prefix}_") }.flatMap { key ->
            val value = raw[key] ?: return@flatMap emptyList()
            if (value !is Set<*> || value.any { it !is String }) invalid = true
            (value as? Set<*>)?.filterIsInstance<String>().orEmpty()
        }.distinct().sorted()
        val regular = ShiftSchedule(config, ScheduleChanges())
        val moves = entries("trocas").mapNotNull { entry ->
            val origin = parseTimestamp(entry.substringBefore('|'))
            val target = parseTimestamp(entry.substringAfter('|', ""))
            if (origin == null || target == null || regular.originalOccurrence(origin) == null) {
                invalid = true
                null
            } else origin to target
        }.groupBy({ it.first }, { it.second }).mapNotNull { (origin, targets) ->
            if (targets.size == 1) origin to targets.single() else {
                invalid = true
                null
            }
        }.toMap()
        val daysOff = entries("folgas").mapNotNull { entry ->
            parseTimestamp(entry)?.takeIf { regular.originalOccurrence(it) != null }.also {
                if (it == null) invalid = true
            }
        }.toSet()
        val durations = entries("duracoes").mapNotNull { entry ->
            val start = parseTimestamp(entry.substringBefore('|'))
            if (start == null) {
                invalid = true
                null
            } else start to entry.substringAfter('|', "").toLongOrNull()?.takeIf { it in 1..MAX_SHIFT_HOURS * 60 }
        }.groupBy({ it.first }, { it.second })
        val extras = entries("extras").mapNotNull { entry ->
            val start = parseTimestamp(entry)
            val values = durations[start]
            val usable = start != null && (values?.let { it.size == 1 && it.single() != null }
                ?: (config.recurrence == Recurrence.Legacy12x36))
            if (usable) start else {
                invalid = true
                null
            }
        }.toSet()
        if (durations.keys.any { it !in extras }) invalid = true
        val changes = ScheduleChanges(moves, daysOff, extras,
            durations.filterKeys { it in extras }.mapValues { checkNotNull(it.value.single()) })
        return changes to invalid
    }

    fun dataIssue(config: ScheduleConfig?): String? {
        val raw = preferences.all
        return when {
            migrationWriteFailed -> "Não foi possível registrar a migração. Os dados de origem foram preservados."
            config == null && (raw.containsKey("config_escala") || raw.containsKey("versao_motor") ||
                raw.containsKey("data") || raw.containsKey("hora")) ->
                "A escala salva precisa de revisão. Os dados originais foram preservados."
            config != null -> {
                val (changes, invalid) = readChanges(config)
                when {
                    ShiftSchedule(config, changes).hasAdjustedConflict() ->
                        "Há plantões sobrepostos nos registros salvos. Revise os horários no calendário."
                    invalid || raw.keys.any { it.startsWith("recuperacao_") } ||
                        strings("ciclos_motor").size != catalog().size ||
                        (raw.containsKey("ciclos_motor") && raw["ciclos_motor"] !is Set<*>) ->
                        "Há registros de escala que precisam de revisão. Os dados originais foram preservados."
                    (raw.containsKey("lembrete_minutos") && raw["lembrete_minutos"] != reminderMinutes) ||
                        (raw.containsKey("lembrete_ativo") && raw["lembrete_ativo"] !is Boolean) ->
                        "A preferência de lembrete precisa de revisão em Configurações."
                    else -> null
                }
            }
            else -> null
        }
    }

    fun saveChanges(reference: LocalDateTime, changes: ScheduleChanges) =
        saveChanges(ScheduleConfig(reference), changes)

    fun saveChanges(config: ScheduleConfig, changes: ScheduleChanges): Boolean = synchronized(migrationLock) {
        val suffix = config.cycleId
        val raw = preferences.all
        val keys = sourceKeys(config)
        val marker = "excecoes_v2_$suffix"
        val edit = preferences.edit()
        val touched = CHANGE_PREFIXES.map { "${it}_$suffix" }.toMutableSet()
        if (readChanges(config).second || keys.size > CHANGE_PREFIXES.size) {
            keys.forEach { key ->
                val value = raw[key] ?: return@forEach
                val backup = recoveryKey(raw, key, value)
                touched.add(backup)
                edit.putValue(backup, value)
            }
        }
        touched.add(marker)
        edit.putBoolean(marker, true)
            .putStringSet("trocas_$suffix", changes.moves.map { (original, moved) -> "$original|$moved" }.toSet())
            .putStringSet("folgas_$suffix", changes.daysOff.map(LocalDateTime::toString).toSet())
            .putStringSet("extras_$suffix", changes.extras.map(LocalDateTime::toString).toSet())
            .putStringSet("duracoes_$suffix", changes.extraMinutes.map { (start, minutes) -> "$start|$minutes" }.toSet())
        write(edit, touched)
    }

    private fun recoveryKey(raw: Map<String, *>, key: String, value: Any): String =
        generateSequence(0) { it + 1 }.map { index ->
            if (index == 0) "recuperacao_$key" else "recuperacao_${key}_$index"
        }.first { it !in raw || raw[it] == value }

    private fun write(edit: SharedPreferences.Editor, keys: Set<String>): Boolean {
        val before = preferences.all
        if (edit.commit()) return true
        // SharedPreferences changes its in-process map even when the disk write fails.
        val rollback = preferences.edit()
        keys.forEach { rollback.putValue(it, before[it]) }
        rollback.commit()
        return false
    }

    private fun SharedPreferences.Editor.putValue(key: String, value: Any?) {
        when (value) {
            is String -> putString(key, value)
            is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
            is Int -> putInt(key, value)
            is Boolean -> putBoolean(key, value)
            is Long -> putLong(key, value)
            is Float -> putFloat(key, value)
            null -> remove(key)
        }
    }

    private fun strings(key: String): List<String> =
        (preferences.all[key] as? Set<*>)?.filterIsInstance<String>().orEmpty()

    private companion object {
        val migrationLock = Any()
        const val ENGINE_VERSION = 2
        val CHANGE_PREFIXES = listOf("trocas", "folgas", "extras", "duracoes")
    }

    private fun parseTimestamp(value: String): LocalDateTime? =
        runCatching { LocalDateTime.parse(value) }.getOrNull()?.takeIf { it.year in 0..10000 }
}

internal fun cycleSuffix(reference: LocalDateTime): String =
    "${Math.floorMod(reference.toLocalDate().toEpochDay(), CYCLE_DAYS)}_${reference.toLocalTime()}"
