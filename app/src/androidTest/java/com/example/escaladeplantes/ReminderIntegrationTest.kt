package com.example.escaladeplantes

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import org.junit.Assert.*
import org.junit.Test

class ReminderIntegrationTest {
    @Test
    fun successiveChangesReplaceTriggerAndPersistZeroAndDisabledLead() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val name = "custom_reminder_test"
        val raw = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        val isolated = object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int) = raw
        }
        val store = SchedulePreferences(isolated)
        val reminder = ShiftReminder(isolated)
        val start = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(12 * 3600L)
        val config = ScheduleConfig(LocalDateTime.ofInstant(start, ZoneOffset.UTC), zone = ZoneOffset.UTC)
        try {
            assertTrue(store.saveConfig(config))
            assertTrue(raw.edit().putInt("lembrete_minutos", 30).commit())
            reminder.reschedule()
            assertEquals(start.minusSeconds(1800), store.reminderTrigger(config.cycleId))
            for (lead in listOf(75, 150, 0)) {
                assertTrue(reminder.updateSettings(ReminderPreference(true, lead)))
                assertEquals(start.minusSeconds(lead * 60L), store.reminderTrigger(config.cycleId))
                assertEquals(ReminderPreference(true, lead), SchedulePreferences(isolated).reminderSettings)
            }
            assertTrue(reminder.updateSettings(ReminderPreference(false, 150)))
            assertNull(store.reminderTrigger(config.cycleId))
            assertEquals(ReminderPreference(false, 150), SchedulePreferences(isolated).reminderSettings)
            assertTrue(reminder.updateSettings(ReminderPreference(true, 150)))
            assertEquals(start.minusSeconds(9000), store.reminderTrigger(config.cycleId))
            assertTrue(store.reminderRecords.isEmpty())
        } finally {
            reminder.updateSettings(ReminderPreference(false, 0))
            context.deleteSharedPreferences(name)
        }
    }

    @Test
    fun importsLegacyAvisoAndCancelsOnlyTheObsoleteNotification() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val name = "reminder_stability_test"
        val raw = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        val isolated = object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int) = raw
        }
        val store = SchedulePreferences(isolated)
        val reminder = ShiftReminder(isolated)
        val notifications = context.getSystemService(NotificationManager::class.java)
        val now = Instant.now().truncatedTo(ChronoUnit.MINUTES)
        val reference = LocalDateTime.ofInstant(now.plusSeconds(25 * 60), ZoneOffset.UTC)
        val earlier = reference.minusMinutes(10)
        val config = ScheduleConfig(reference, zone = ZoneOffset.UTC)
        val changes = ScheduleChanges(extras = setOf(earlier), extraMinutes = mapOf(earlier to 5))
        fun visible() = notifications.activeNotifications.filter {
            it.notification.channelId == REMINDER_CHANNEL
        }
        fun await(predicate: () -> Boolean) {
            repeat(40) {
                if (predicate()) return
                SystemClock.sleep(50)
            }
            assertTrue("Estado esperado da notificação", predicate())
        }
        try {
            assertTrue(store.saveConfig(config))
            assertTrue(raw.edit().putString("ultimo_aviso", reference.toString()).putInt("lembrete_minutos", 30).commit())
            assertTrue(store.saveChanges(config, changes))
            reminder.reschedule()
            await { visible().size == 1 }
            val first = visible().single()
            assertEquals(context.packageName, first.notification.contentIntent.creatorPackage)
            assertEquals(setOf(config.instant(earlier), config.instant(reference)), store.reminderRecords.map { it.start }.toSet())
            reminder.reschedule()
            assertEquals(first.tag, visible().single().tag)
            assertTrue(store.saveChanges(config, ScheduleChanges()))
            reminder.reschedule()
            await { visible().isEmpty() }
            assertEquals(2, store.reminderRecords.size)
        } finally {
            raw.edit().putInt("lembrete_minutos", 0).commit()
            reminder.reschedule()
            context.deleteSharedPreferences(name)
        }
    }
}
