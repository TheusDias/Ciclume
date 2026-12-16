package com.example.escaladeplantes

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.Instant
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class ScheduleMigrationTest {
    @Test
    fun migrationIsIdempotentAndRestoresExceptionsAcrossRegimeChanges() = withStore { raw, store ->
        val original = LocalDateTime.of(2026, 12, 4, 19, 0)
        val suffix = cycleSuffix(original)
        val previous = cycleSuffix(original.plusDays(1))
        raw.edit().putString("data", "04/12/2026").putString("hora", "19:00")
            .putStringSet("trocas_$suffix", setOf("$original|${original.plusHours(1)}"))
            .putStringSet("folgas_$suffix", setOf(original.plusDays(2).toString()))
            .putStringSet("extras_$suffix", setOf(original.plusDays(3).toString()))
            .putStringSet("folgas_$previous", setOf(original.plusDays(1).toString()))
            .putInt("lembrete_minutos", 30).putString("tema", "DARK")
            .putString("identidade_cromatica", "AMETHYST").putString("identidade_launcher", "AMETHYST")
            .putBoolean("sincronizar_icone", true).commit()
        val before = raw.all
        val migrated = checkNotNull(store.config())
        assertEquals(Recurrence.Legacy12x36, migrated.recurrence)
        assertEquals(original, migrated.reference)
        assertEquals(2, raw.getInt("versao_motor", 0))
        assertEquals(before, raw.all.filterKeys { it in before })
        val after = raw.all
        assertEquals(migrated, store.config())
        assertEquals(after, raw.all)
        val originalChanges = store.loadChanges(migrated)
        val next = migrated.copy(regime = Regime.H24_72, recurrence = Regime.H24_72.template(original.toLocalTime()))
        assertTrue(store.saveConfig(next))
        assertEquals(ScheduleChanges(), store.loadChanges(next))
        val extra = original.plusDays(2)
        val changes = ScheduleChanges(extras = setOf(extra), extraMinutes = mapOf(extra to 375))
        store.saveChanges(next, changes)
        assertTrue(store.saveConfig(migrated))
        assertEquals(originalChanges, store.loadChanges(migrated))
        assertEquals(setOf(original.plusDays(1)), store.loadChanges(original.plusDays(1)).daysOff)
        assertTrue(store.saveConfig(next.copy(reference = original.plusDays(4))))
        assertEquals(changes, store.loadChanges(checkNotNull(store.config())))
        assertEquals(2, store.previousConfigs().size)
        assertEquals(30, store.reminderMinutes)
        assertEquals("AMETHYST", store.appearance.launcherIdentity.name)
    }

    @Test
    fun malformedLegacyDataRemainsAvailableForRecovery() = withStore { raw, store ->
        val original = LocalDateTime.of(2026, 12, 4, 19, 0)
        val key = "trocas_${cycleSuffix(original)}"
        raw.edit().putString("data", "04/12/2026").putString("hora", "19:00")
            .putStringSet(key, setOf("dado-incompleto")).commit()
        val before = raw.all
        val legacy = checkNotNull(store.config())
        assertEquals(before, raw.all)
        store.saveChanges(legacy, ScheduleChanges(daysOff = setOf(original)))
        assertEquals(setOf("dado-incompleto"), raw.getStringSet("recuperacao_$key", emptySet()))
        assertEquals(setOf(original), store.loadChanges(legacy).daysOff)
    }

    @Test
    fun versionOneKeepsItsZoneAndRestoresTheLegacyWallTime() = withStore { raw, store ->
        val reference = LocalDateTime.parse("2026-03-07T19:00")
        val extra = reference.plusHours(12)
        val config = ScheduleConfig(reference, zone = ZoneId.of("America/New_York"))
        raw.edit().putInt("versao_motor", 1).putString("config_escala", config.encode())
            .putStringSet("ciclos_motor", setOf(config.encode()))
            .putStringSet("extras_${config.cycleId}", setOf(extra.toString())).commit()
        val originals = raw.all - "versao_motor"
        val schedule = checkNotNull(store.schedule())
        assertEquals(config.zone, schedule.config.zone)
        assertEquals(extra, schedule.end(reference))
        assertFalse(schedule.hasAdjustedConflict())
        assertEquals(originals, raw.all - "versao_motor")
        assertEquals(2, raw.getInt("versao_motor", 0))
        val after = raw.all
        assertEquals(config, store.config())
        assertEquals(after, raw.all)
    }

    @Test
    fun malformedPreferencesAndCatalogDoNotCrashOrReplaceTheOriginal() = withStore { raw, store ->
        val config = ScheduleConfig(LocalDateTime.parse("2026-03-07T19:00"), zone = ZoneOffset.UTC)
        val invalid = "2026-03-07T19:00|CUSTOM|UTC|H,0,0"
        raw.edit().putInt("versao_motor", 1).putString("config_escala", config.encode())
            .putStringSet("ciclos_motor", setOf(config.encode(), invalid))
            .putString("lembrete_minutos", "30").putInt("ultimo_aviso", 42).commit()
        assertEquals(0, store.reminderMinutes)
        assertNull(store.lastNotified)
        assertEquals(listOf(config), store.previousConfigs())
        assertNotNull(store.dataIssue(store.config()))
        assertTrue(store.saveConfig(config))
        assertTrue(raw.getStringSet("ciclos_motor", emptySet())!!.contains(invalid))
        raw.edit().putString("config_escala", invalid).putString("data", "07/03/2026").putString("hora", "19:00").commit()
        assertNull(store.config())
        assertNotNull(store.dataIssue(null))
        assertEquals(invalid, raw.getString("config_escala", null))
    }

    @Test
    fun equivalentOldKeysMergeAndRemainArchivedAfterAnEdit() = withStore { raw, store ->
        val reference = LocalDateTime.parse("2028-02-29T08:00")
        val work = CycleDay.Work(LocalTime.of(8, 0), 480)
        val short = ScheduleConfig(reference, Regime.CUSTOM, Recurrence.Days(listOf(work)), ZoneOffset.UTC)
        val repeated = short.copy(recurrence = Recurrence.Days(listOf(work, work)))
        val originalKey = "folgas_${repeated.previousCycleId}"
        val extra = reference.plusHours(10)
        raw.edit().putInt("versao_motor", 1).putString("config_escala", repeated.encode())
            .putStringSet("ciclos_motor", setOf(short.encode(), repeated.encode()))
            .putStringSet(originalKey, setOf(reference.toString()))
            .putStringSet("trocas_${repeated.previousCycleId}", setOf("${reference.plusDays(1)}|${reference.plusDays(1).plusHours(1)}"))
            .putStringSet("extras_${short.cycleId}", setOf(extra.toString()))
            .putStringSet("duracoes_${short.cycleId}", setOf("$extra|60")).commit()
        val loaded = store.loadChanges(short)
        assertEquals(setOf(reference), loaded.daysOff)
        assertEquals(1, loaded.moves.size)
        assertEquals(60L, loaded.extraMinutes[extra])
        assertTrue(store.saveChanges(short, loaded.copy(daysOff = emptySet())))
        assertTrue(store.loadChanges(repeated).daysOff.isEmpty())
        assertEquals(setOf(reference.toString()), raw.getStringSet(originalKey, emptySet()))
    }

    @Test
    fun invalidOriginsDuplicateMovesAndBrokenDurationsAreRecoverable() = withStore { raw, store ->
        val origin = LocalDateTime.parse("2026-03-07T19:00")
        val config = ScheduleConfig(origin, zone = ZoneOffset.UTC)
        val suffix = config.cycleId
        val extra = origin.plusHours(12)
        val badMoves = setOf("$origin|${origin.plusHours(1)}", "$origin|${origin.plusHours(2)}",
            "${origin.plusDays(1)}|$extra")
        assertTrue(store.saveConfig(config))
        raw.edit().putStringSet("trocas_$suffix", badMoves)
            .putStringSet("extras_$suffix", setOf(extra.toString()))
            .putStringSet("duracoes_$suffix", setOf("$extra|inválido")).commit()
        assertEquals(ScheduleChanges(), store.loadChanges(config))
        assertNotNull(store.dataIssue(config))
        assertTrue(store.saveChanges(config, ScheduleChanges(daysOff = setOf(origin))))
        assertEquals(badMoves, raw.getStringSet("recuperacao_trocas_$suffix", emptySet()))
        assertEquals(setOf("$extra|inválido"), raw.getStringSet("recuperacao_duracoes_$suffix", emptySet()))
        assertEquals(setOf(origin), store.loadChanges(config).daysOff)
    }

    @Test
    fun reminderStateSurvivesSwitchingCycles() = withStore { _, store ->
        val reference = LocalDateTime.parse("2026-03-07T19:00")
        val legacy = ScheduleConfig(reference, zone = ZoneOffset.UTC)
        val a = checkNotNull(ShiftSchedule(legacy, ScheduleChanges()).originalOccurrence(reference))
        val record = ReminderRecord(a.id, a.start, a.end)
        assertTrue(store.saveReminderState(setOf(record), legacy.cycleId, a.start, true))
        val other = legacy.copy(recurrence = Recurrence.Hours(12, 36))
        assertTrue(store.saveConfig(other))
        val next = Instant.parse("2026-03-07T20:00:00Z")
        assertTrue(store.saveReminderState(emptySet(), other.cycleId, next, false))
        assertTrue(store.saveConfig(legacy))
        assertTrue(store.legacyReminderImported)
        assertTrue(record in store.reminderRecords)
        assertNull(store.reminderTrigger(legacy.cycleId))
    }

    @Test
    fun saveFailureRestoresThePreviousPreferenceState() = withStore { raw, store ->
        val origin = LocalDateTime.parse("2026-03-07T19:00")
        val config = ScheduleConfig(origin, zone = ZoneOffset.UTC)
        assertTrue(store.saveConfig(config))
        val initial = raw.all
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val faulty = object : SharedPreferences by raw {
            var fail = true
            override fun edit(): SharedPreferences.Editor {
                val delegate = raw.edit()
                // The Android editor's put methods return the underlying editor. Intercept commit
                // even when those methods were chained before the write.
                return java.lang.reflect.Proxy.newProxyInstance(
                    SharedPreferences.Editor::class.java.classLoader,
                    arrayOf(SharedPreferences.Editor::class.java)
                ) { proxy, method, arguments ->
                    val result = method.invoke(delegate, *(arguments ?: emptyArray()))
                    if (method.name == "commit" && fail) {
                        fail = false
                        false
                    } else if (result === delegate) proxy else result
                } as SharedPreferences.Editor
            }
        }
        val isolated = object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int) = faulty
        }
        assertFalse(SchedulePreferences(isolated).saveChanges(config, ScheduleChanges(daysOff = setOf(origin))))
        assertEquals(initial, raw.all)
        assertEquals(ScheduleChanges(), store.loadChanges(config))
    }

    private fun withStore(block: (SharedPreferences, SchedulePreferences) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "schedule_migration_test"
        val isolated = object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                context.getSharedPreferences("schedule_migration_test", mode)
        }
        context.deleteSharedPreferences(name)
        try {
            block(isolated.getSharedPreferences(name, Context.MODE_PRIVATE), SchedulePreferences(isolated))
        } finally {
            context.deleteSharedPreferences(name)
        }
    }
}
