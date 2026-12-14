package com.example.escaladeplantes

import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.escaladeplantes.ui.theme.EscalaDePlantõesTheme
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RefinementTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun newUserCanPreviewAndSaveWithoutAnAccount() {
        var saved: Pair<String, String>? = null
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    EscalaDePlantõesTheme {
                        ShiftScreen("", "", onSave = { date, time -> saved = date to time })
                    }
                }
            }
            assertNotNull(find("Boas-vindas ao Ciclume"))
            click("Configurar minha escala")
            fillReference("01/12/2026", "19:00")
            assertNotNull(find("Próximos 3 plantões", scroll = true))
            click("Abrir calendário", scroll = true)
            assertNotNull(find("Calendário"))
            assertEquals("01/12/2026" to "19:00", saved)
        }
    }

    @Test
    fun existingUserSkipsOnboardingAndConfirmsAChangeOfCycle() {
        var saved: Pair<String, String>? = null
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    EscalaDePlantõesTheme {
                        ShiftScreen(
                            "01/12/2026", "19:00",
                            onSave = { date, time -> saved = date to time },
                            loadChanges = { reference ->
                                if (reference.dayOfMonth == 1) ScheduleChanges(daysOff = setOf(reference)) else ScheduleChanges()
                            },
                            settings = { edit, _, _ -> TextButton(onClick = checkNotNull(edit)) { Text("Editar escala") } }
                        )
                    }
                }
            }
            assertNotNull(find("Calendário"))
            assertNull(nodes(instrumentation.uiAutomation.rootInActiveWindow).firstOrNull { it.text == "Boas-vindas ao Ciclume" })
            click("Configurações")
            click("Editar escala")
            fillReference("02/12/2026", "19:00")
            click("Salvar escala", scroll = true)
            assertNotNull(find("Alterar o ciclo da escala?"))
            assertNull(saved)
            click("Alterar ciclo")
            assertNotNull(find("Calendário"))
            assertEquals("02/12/2026" to "19:00", saved)
        }
    }

    @Test
    fun previewShowsTheExitDateWhenTheShiftCrossesIntoTheNextMonth() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    EscalaDePlantõesTheme {
                        Box(Modifier.padding(top = 48.dp)) {
                            ShiftTimePreview(LocalDateTime.of(2026, 12, 31, 19, 0))
                        }
                    }
                }
            }
            assertNotNull(find("Entrada · 31/12/2026 às 19:00"))
            assertNotNull(find("Saída · 01/01/2027 às 07:00"))
        }
    }

    // Use Android's public accessibility actions so the checks do not depend on
    // Espresso's input reflection on the API 37 emulator.
    private fun fillReference(date: String, time: String) {
        listOf(date, time).forEachIndexed { index, value ->
            val field = await(scroll = true) { tree -> tree.filter { it.isEditable }.elementAtOrNull(index) }
                ?: error("Campo obrigatório ausente: $index")
            val arguments = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
            }
            assertTrue(field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments))
        }
    }

    private fun click(label: String, scroll: Boolean = false) {
        val node = find(label, scroll) ?: error("Controle ausente: $label")
        val actionNode = generateSequence(node, AccessibilityNodeInfo::getParent).firstOrNull { it.isClickable }
            ?: error("Controle não clicável: $label")
        assertTrue(actionNode.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun find(label: String, scroll: Boolean = false): AccessibilityNodeInfo? =
        await(scroll) { tree -> tree.firstOrNull { it.text?.toString() == label || it.contentDescription?.toString() == label } }

    private fun await(
        scroll: Boolean,
        findNode: (Sequence<AccessibilityNodeInfo>) -> AccessibilityNodeInfo?
    ): AccessibilityNodeInfo? {
        val deadline = SystemClock.elapsedRealtime() + 6_000
        while (SystemClock.elapsedRealtime() < deadline) {
            val root = instrumentation.uiAutomation.rootInActiveWindow
            findNode(nodes(root))?.let { return it }
            if (scroll) {
                nodes(root).firstOrNull { it.isScrollable }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            }
            SystemClock.sleep(170)
        }
        return null
    }

    private fun nodes(root: AccessibilityNodeInfo?): Sequence<AccessibilityNodeInfo> = sequence {
        if (root == null) return@sequence
        yield(root)
        repeat(root.childCount) { yieldAll(nodes(root.getChild(it))) }
    }
}
