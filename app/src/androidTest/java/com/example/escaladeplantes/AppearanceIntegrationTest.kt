package com.example.escaladeplantes

import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.escaladeplantes.ui.theme.BrandIdentity
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceIntegrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @Test
    fun migrationAndResetPreserveTheReferenceExceptionsAndReminder() {
        val testName = "appearance_preferences_test"
        val isolatedContext = object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                context.getSharedPreferences(testName, mode)
        }
        try {
            val raw = isolatedContext.getSharedPreferences("escala", Context.MODE_PRIVATE)
            raw.edit().putString("tema", "LIGHT").commit()
            val store = SchedulePreferences(isolatedContext)
            val start = LocalDateTime.of(2026, 12, 4, 19, 0)
            val changes = ScheduleChanges(
                moves = mapOf(start to start.plusHours(1)),
                daysOff = setOf(start.plusDays(2)),
                extras = setOf(start.plusDays(3))
            )
            store.saveReference("04/12/2026", "19:00")
            store.saveChanges(start, changes)
            assertTrue(store.saveReminderSettings(ReminderPreference(true, 30)))
            assertEquals(AppearancePreferences(mode = ThemePreference.LIGHT), store.appearance)

            val custom = AppearancePreferences(ThemePreference.LIGHT, BrandIdentity.AMETHYST, true, BrandIdentity.GRAPHITE)
            store.appearance = custom
            assertEquals(custom, SchedulePreferences(isolatedContext).appearance)
            raw.edit().putInt("identidade_cromatica", 9).commit()
            assertEquals(custom.copy(identity = BrandIdentity.EMERALD), store.appearance)
            store.appearance = AppearancePreferences()
            assertEquals(AppearancePreferences(), SchedulePreferences(isolatedContext).appearance)
            assertEquals("04/12/2026", store.date)
            assertEquals("19:00", store.time)
            assertEquals(changes, store.loadChanges(start))
            assertEquals(30, store.reminderMinutes)
        } finally {
            context.deleteSharedPreferences(testName)
        }
    }

    @Test
    fun launcherSwitchesAtomicallyAndMaintainsExplicitActivityRoute() {
        val launcher = LauncherIcons(context)
        val initial = launcher.reconcile(SchedulePreferences(context).appearance).launcherIdentity
        try {
            val variants = if (launcher.supportsSwitching) BrandIdentity.entries else listOf(BrandIdentity.EMERALD)
            variants.forEach { identity ->
                assertEquals(identity, launcher.apply(identity))
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName)
                val entries = context.packageManager.queryIntentActivities(intent, 0)
                assertEquals(1, entries.size)
                assertEquals("${context.packageName}.${identity.launcher.alias}", entries.single().activityInfo.name)
                assertNotNull(context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0))
            }
        } finally {
            launcher.apply(initial)
        }
    }

    @Test
    fun opensAStoredNonEmeraldThemeThenChangesAllFourAndRestoresDefaults() {
        val store = SchedulePreferences(context)
        val launcher = LauncherIcons(context)
        val initial = launcher.reconcile(store.appearance)
        try {
            launcher.apply(BrandIdentity.EMERALD)
            store.appearance = AppearancePreferences(ThemePreference.DARK, BrandIdentity.SAPPHIRE)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                assertBackground(BrandIdentity.SAPPHIRE, dark = true)
                click("Configurações")
                click("Aparência")
                BrandIdentity.entries.forEach { identity ->
                    click(identity.label)
                    assertEquals(identity, store.appearance.identity)
                    assertEquals(ThemePreference.DARK, store.appearance.mode)
                    assertEquals(BrandIdentity.EMERALD, store.appearance.launcherIdentity)
                }
                click("Claro")
                assertEquals(BrandIdentity.GRAPHITE, store.appearance.identity)
                assertEquals(ThemePreference.LIGHT, store.appearance.mode)
                scenario.recreate()
                assertBackground(BrandIdentity.GRAPHITE, dark = false)
                click("Restaurar aparência padrão", scroll = true)
                assertEquals(AppearancePreferences(), store.appearance)
            }
        } finally {
            launcher.apply(initial.launcherIdentity)
            store.appearance = initial
        }
    }

    private fun assertBackground(identity: BrandIdentity, dark: Boolean) {
        val expected = identity.palette(dark).colors.background.toArgb()
        val deadline = SystemClock.elapsedRealtime() + 8_000
        while (SystemClock.elapsedRealtime() < deadline) {
            val screenshot = instrumentation.uiAutomation.takeScreenshot()
            if (screenshot != null) {
                val pixel = screenshot.getPixel(8, screenshot.height / 2)
                screenshot.recycle()
                if (pixel == expected) return
            }
            SystemClock.sleep(180)
        }
        error("Fundo esperado não encontrado para ${identity.label}, escuro=$dark")
    }

    private fun click(label: String, scroll: Boolean = false) {
        val deadline = SystemClock.elapsedRealtime() + 9_000
        while (SystemClock.elapsedRealtime() < deadline) {
            val root = instrumentation.uiAutomation.rootInActiveWindow
            val node = nodes(root).firstOrNull {
                it.isVisibleToUser && (it.text?.toString()?.lines()?.contains(label) == true ||
                    it.contentDescription?.toString() == label)
            }
            val action = generateSequence(node, AccessibilityNodeInfo::getParent).firstOrNull { it.isClickable }
            if (action != null) {
                assertTrue("Controle: $label", action.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                instrumentation.waitForIdleSync()
                return
            }
            if (scroll) nodes(root).firstOrNull { it.isScrollable }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            SystemClock.sleep(180)
        }
        error("Controle ausente: $label")
    }

    private fun nodes(root: AccessibilityNodeInfo?): Sequence<AccessibilityNodeInfo> = sequence {
        if (root == null) return@sequence
        yield(root)
        repeat(root.childCount) { yieldAll(nodes(root.getChild(it))) }
    }
}
