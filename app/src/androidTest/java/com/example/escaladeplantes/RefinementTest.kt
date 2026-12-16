package com.example.escaladeplantes

import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.escaladeplantes.ui.theme.EscalaDePlantõesTheme
import java.time.LocalDate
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
            click("12×36")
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

    @Test
    fun flexibleRegimesPreviewAndSaveWithCustomDurationExtra() {
        val reference = LocalDate.now().atTime(19, 0)
        val date = reference.format(shiftDateFormat)
        val changesByCycle = mutableMapOf<String, ScheduleChanges>()
        var saved: ScheduleConfig? = null
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    var dark by remember { mutableStateOf(false) }
                    EscalaDePlantõesTheme(darkTheme = dark) {
                        Scaffold { innerPadding ->
                            ShiftScreen(
                                "", "",
                                modifier = Modifier.padding(innerPadding),
                                persistConfig = { config -> saved = config; true },
                                loadConfigChanges = { changesByCycle[it.cycleId] ?: ScheduleChanges() },
                                saveConfigChanges = { config, changes ->
                                    changesByCycle[config.cycleId] = changes
                                    true
                                },
                                settings = { edit, back, _ ->
                                    TextButton(onClick = checkNotNull(edit)) { Text("Minha escala") }
                                    TextButton(onClick = { dark = true; back() }) { Text("Modo escuro") }
                                }
                            )
                        }
                    }
                }
            }
            capture("01-boas-vindas-claro")
            click("Configurar minha escala")
            assertNotNull(find("Escolha seu regime"))
            capture("02-seletor-regimes")
            click("24×72")
            assertNotNull(find("Escala 24×72"))
            capture("03-configuracao-24x72")
            fillReference(date, "19:00")
            assertNotNull(find("Próximos 3 plantões", scroll = true))
            capture("04-previa-24x72")
            click("Abrir calendário", scroll = true)
            assertNotNull(find("24 h"))
            capture("05-inicio-24x72-claro")
            click("Ver detalhes")
            assertNotNull(find("Fechar detalhes"))
            assertNotNull(find("24 h"))
            capture("06-detalhes-plantao-24h")
            click("Adicionar plantão extra", scroll = true)
            val extra = reference.plusDays(2).withHour(8)
            fillFields("6:30", extra.format(shiftDateFormat), extra.format(shiftTimeFormat))
            assertNotNull(find("Prévia do plantão", scroll = true))
            capture("07-extra-duracao-personalizada")
            click("Salvar extra", scroll = true)
            assertNotNull(find("6 h 30 min", scroll = true))
            assertEquals(390L, changesByCycle[saved?.cycleId]?.extraMinutes?.get(extra))
            capture("08-extra-salvo")
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)

            click("Configurações")
            click("Minha escala")
            click("Alterar regime")
            click("6×1", scroll = true)
            assertNotNull(find("Minha escala · 6×1"))
            capture("09-configuracao-6x1")
            click("Salvar escala", scroll = true)
            assertEquals(Regime.H24_72, saved?.regime)
            click("Alterar ciclo")
            assertNotNull(find("Escala 6×1"))
            capture("10-inicio-6x1-claro")
            click("Configurações")
            click("Modo escuro")
            assertNotNull(find("Escala 6×1"))
            capture("11-inicio-6x1-escuro")

            click("Configurações")
            click("Minha escala")
            click("Alterar regime")
            click("Personalizada", scroll = true)
            click("Por dias")
            click("Adicionar dia", scroll = true)
            click("Marcar trabalho", scroll = true)
            click("Adicionar dia", scroll = true)
            capture("13-sequencia-personalizada")
            await(scroll = false) { tree ->
                tree.firstOrNull { it.isScrollable }?.also {
                    repeat(4) { _ -> it.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) }
                }
            }
            assertNotNull(find("Dia 1 · Trabalho"))
            capture("12-editor-personalizado-escuro")
            click("Salvar escala", scroll = true)
            click("Alterar ciclo")
            assertNotNull(find("Escala Personalizada"))
            assertEquals(3, (saved?.recurrence as Recurrence.Days).positions.size)
            capture("14-inicio-personalizada-escuro")
        }
    }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("etapa6Captures") != "true") return
        instrumentation.waitForIdleSync()
        SystemClock.sleep(if (name == "06-detalhes-plantao-24h") 1800 else 300)
        val image = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        val context = instrumentation.targetContext
        try {
            context.openFileOutput("$name.png", android.content.Context.MODE_PRIVATE).use { file ->
                check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, file))
            }
        } finally {
            image.recycle()
        }
    }

    // Use Android's public accessibility actions so the checks do not depend on
    // Espresso's input reflection on the API 37 emulator.
    private fun fillReference(date: String, time: String) = fillFields(date, time)

    private fun fillFields(vararg values: String) {
        values.forEachIndexed { index, value ->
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
