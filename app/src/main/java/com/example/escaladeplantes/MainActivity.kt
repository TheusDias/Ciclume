package com.example.escaladeplantes

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.app.UiModeManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.view.WindowCompat
import com.example.escaladeplantes.ui.EmeraldAction
import com.example.escaladeplantes.ui.EmeraldDialog
import com.example.escaladeplantes.ui.EmeraldIconButton
import com.example.escaladeplantes.ui.Glyph
import com.example.escaladeplantes.ui.RevezHeader
import com.example.escaladeplantes.ui.emeraldPickerContext
import com.example.escaladeplantes.ui.theme.BrandIdentity
import com.example.escaladeplantes.ui.theme.EscalaDePlantõesTheme
import com.example.escaladeplantes.ui.theme.Space
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class MainActivity : ComponentActivity() {
    private lateinit var reminders: ShiftReminder
    private var notificationsEnabled by mutableStateOf(false)
    private var exactAlarmsEnabled by mutableStateOf(false)
    private var reminderChannelSilent by mutableStateOf(false)
    private val requestNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshReminders()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_EscalaDePlantões)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = SchedulePreferences(this)
        val savedDate = preferences.date
        val savedConfig = preferences.config()
        val savedTime = preferences.time
        val launcher = LauncherIcons(this)
        val storedAppearance = preferences.appearance
        val initialAppearance = launcher.reconcile(storedAppearance)
        if (initialAppearance != storedAppearance) preferences.appearance = initialAppearance
        applyStartupAppearance(initialAppearance.mode)
        val systemDark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        val startupPalette = initialAppearance.identity.palette(initialAppearance.mode.isDark(systemDark))
        window.setBackgroundDrawable(ColorDrawable(startupPalette.colors.background.toArgb()))
        reminders = ShiftReminder(this)
        setContent {
            var reminderMinutes by remember { mutableStateOf(preferences.reminderMinutes) }
            var appearance by remember { mutableStateOf(initialAppearance) }
            val darkTheme = appearance.mode.isDark(isSystemInDarkTheme())
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            EscalaDePlantõesTheme(darkTheme = darkTheme, identity = appearance.identity) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    ShiftScreen(
                        savedDate = savedDate,
                        savedTime = savedTime,
                        savedConfig = savedConfig,
                        persistConfig = { config ->
                            val saved = preferences.saveConfig(config)
                            if (saved) reminders.reschedule()
                            saved
                        },
                        previousConfigs = preferences::previousConfigs,
                        loadConfigChanges = preferences::loadChanges,
                        dataIssue = preferences::dataIssue,
                        saveConfigChanges = { config, changes ->
                            preferences.saveChanges(config, changes).also { saved ->
                                if (saved) reminders.reschedule()
                            }
                        },
                        modifier = Modifier.padding(innerPadding),
                        appearance = { back ->
                            AppearanceScreen(appearance, darkTheme, launcher.supportsSwitching, back) { update, icon ->
                                val previousMode = appearance.mode
                                val choice = update(appearance)
                                val applied = icon?.let(launcher::apply) ?: choice.launcherIdentity
                                appearance = choice.copy(
                                    syncIcon = choice.syncIcon || applied != BrandIdentity.EMERALD,
                                    launcherIdentity = applied
                                )
                                preferences.appearance = appearance
                                if (previousMode != appearance.mode) applyStartupAppearance(appearance.mode)
                                applied
                            }
                        },
                        settings = { editScale, back, openAppearance ->
                            SettingsScreen(
                                appearance = appearance,
                                onEditScale = editScale,
                                onBack = back,
                                onAppearance = openAppearance,
                                reminderSettings = {
                                    ReminderSettings(
                                        minutes = reminderMinutes,
                                        notificationsEnabled = notificationsEnabled,
                                        exactAlarmsEnabled = exactAlarmsEnabled,
                                        channelSilent = reminderChannelSilent,
                                        onChange = { minutes ->
                                            reminderMinutes = minutes
                                            preferences.reminderMinutes = minutes
                                            refreshReminders()
                                            if (minutes > 0 && Build.VERSION.SDK_INT >= 33 &&
                                                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                                android.content.pm.PackageManager.PERMISSION_GRANTED
                                            ) {
                                                requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        },
                                        onNotificationSettings = {
                                            val settings = if (reminders.canNotifyAtAppLevel()) {
                                                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                                    .putExtra(Settings.EXTRA_CHANNEL_ID, REMINDER_CHANNEL)
                                            } else {
                                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                            }
                                            startActivity(settings.putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                                        },
                                        onExactAlarmSettings = {
                                            if (Build.VERSION.SDK_INT >= 31) {
                                                startActivity(Intent(
                                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                    Uri.fromParts("package", packageName, null)
                                                ))
                                            }
                                        }
                                    )
                                }
                            )
                        }
                    )
                }
            }
        }
    }

    private fun applyStartupAppearance(preference: ThemePreference) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val nightMode = when (preference) {
                ThemePreference.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemePreference.DARK -> UiModeManager.MODE_NIGHT_YES
                // The app-local automatic mode clears the override and follows the system.
                ThemePreference.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            }
            getSystemService(UiModeManager::class.java).setApplicationNightMode(nightMode)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshReminders()
    }

    private fun refreshReminders() {
        notificationsEnabled = reminders.canNotify()
        exactAlarmsEnabled = reminders.canScheduleExactly()
        reminderChannelSilent = reminders.isChannelSilent()
        reminders.reschedule()
    }
}

@Composable
private fun SettingsScreen(
    appearance: AppearancePreferences,
    onEditScale: (() -> Unit)?,
    onBack: () -> Unit,
    onAppearance: () -> Unit,
    reminderSettings: @Composable () -> Unit
) {
    var editingReminder by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        EmeraldIconButton(Glyph.Previous, "Voltar", onBack)
        Text("Configurações", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
    }
    if (onEditScale != null) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
            Text("Minha escala", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            EmeraldAction(Glyph.Calendar, "Minha escala", "Veja ou altere seu regime e a referência.", onClick = onEditScale)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
        Text("Lembretes e notificações", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        EmeraldAction(
            Glyph.Bell,
            if (editingReminder) "Ocultar opções de lembrete" else "Lembrete de plantão",
            "Ajuste a antecedência do aviso.",
            onClick = { editingReminder = !editingReminder }
        )
        if (editingReminder) reminderSettings()
    }
    EmeraldAction(
        Glyph.Appearance, "Aparência", "${appearance.identity.label} · ${appearance.mode.label}",
        onClick = onAppearance
    )
}

@Composable
private fun ReminderSettings(
    minutes: Int,
    notificationsEnabled: Boolean,
    exactAlarmsEnabled: Boolean,
    channelSilent: Boolean,
    onChange: (Int) -> Unit,
    onNotificationSettings: () -> Unit,
    onExactAlarmSettings: () -> Unit
) {
    Column(Modifier.selectableGroup()) {
        val options = listOf(
            0 to "Desativado", 15 to "15 minutos antes", 30 to "30 minutos antes",
            60 to "1 hora antes", 120 to "2 horas antes"
        )
        options.forEach { (value, label) ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = Space.Touch)
                    .selectable(minutes == value, role = Role.RadioButton) { onChange(value) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = minutes == value, onClick = null)
                Text(label, Modifier.padding(start = Space.Md))
            }
        }
        if (minutes > 0) {
            if (!notificationsEnabled) {
                Text("Ative as notificações do app para receber o lembrete.")
                TextButton(onClick = onNotificationSettings) { Text("Abrir notificações") }
            } else {
                if (!exactAlarmsEnabled) {
                    Text("O Android pode atrasar o aviso. Permita alarmes exatos para receber no horário escolhido.")
                    TextButton(onClick = onExactAlarmSettings) { Text("Permitir alarmes exatos") }
                }
                if (channelSilent) Text("Os lembretes estão sem som e sem vibração nas configurações do Android.")
                TextButton(onClick = onNotificationSettings) { Text("Som e vibração") }
            }
        }
    }
}

@Composable
internal fun ShiftScreen(
    savedDate: String,
    savedTime: String,
    onSave: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    loadChanges: (LocalDateTime) -> ScheduleChanges = { ScheduleChanges() },
    saveChanges: (LocalDateTime, ScheduleChanges) -> Unit = { _, _ -> },
    savedConfig: ScheduleConfig? = shiftReference(savedDate, savedTime)?.let { ScheduleConfig(it) },
    persistConfig: (ScheduleConfig) -> Boolean = { config ->
        onSave(config.reference.format(shiftDateFormat), config.reference.format(shiftTimeFormat))
        true
    },
    previousConfigs: () -> List<ScheduleConfig> = { emptyList() },
    loadConfigChanges: (ScheduleConfig) -> ScheduleChanges = { loadChanges(it.reference) },
    saveConfigChanges: (ScheduleConfig, ScheduleChanges) -> Boolean = { config, changes ->
        saveChanges(config.reference, changes)
        true
    },
    dataIssue: (ScheduleConfig?) -> String? = { null },
    appearance: @Composable (() -> Unit) -> Unit = {},
    settings: @Composable ((() -> Unit)?, () -> Unit, () -> Unit) -> Unit = { _, _, _ -> }
) {
    var currentValue by rememberSaveable { mutableStateOf(savedConfig?.encode()) }
    val current = remember(currentValue) { currentValue?.let(ScheduleConfig::decode) }
    var changes by remember(current?.cycleId) { mutableStateOf(current?.let(loadConfigChanges) ?: ScheduleChanges()) }
    var storageError by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var showingSettings by rememberSaveable { mutableStateOf(false) }
    var showingAppearance by rememberSaveable { mutableStateOf(false) }
    var onboardingStarted by rememberSaveable { mutableStateOf(false) }
    var pendingReference by rememberSaveable { mutableStateOf<String?>(null) }
    val screenState = rememberSaveableStateHolder()

    fun closeForm() {
        screenState.removeState("form")
        if (editing) {
            editing = false
            showingSettings = true
        } else {
            onboardingStarted = false
        }
    }

    fun commit(config: ScheduleConfig) {
        if (!persistConfig(config)) {
            storageError = true
            return
        }
        storageError = false
        currentValue = config.encode()
        screenState.removeState("form")
        editing = false
        onboardingStarted = false
        pendingReference = null
    }

    BackHandler(showingSettings || editing || (current == null && onboardingStarted)) {
        when {
            showingAppearance -> showingAppearance = false
            showingSettings -> showingSettings = false
            else -> closeForm()
        }
    }

    Box(modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        val screen = when {
            showingAppearance -> "appearance"
            showingSettings -> "settings"
            editing || (current == null && onboardingStarted) -> "form"
            current == null -> "welcome"
            else -> "calendar"
        }
        screenState.SaveableStateProvider(screen) {
          val scrollState = rememberScrollState()
          Column(
            modifier = Modifier
                .widthIn(max = Space.ContentWidth)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(start = Space.Lg, top = Space.Md, end = Space.Lg, bottom = Space.Xl),
            verticalArrangement = Arrangement.spacedBy(if (screen == "calendar") Space.Sm else Space.Lg)
          ) {
            val issue = remember(current, changes) { dataIssue(current) }
            if (issue != null) Text(issue, color = MaterialTheme.colorScheme.error)
            if (showingAppearance) {
                appearance { showingAppearance = false }
                return@Column
            }
            if (showingSettings) {
                settings(
                    if (current != null) {
                        { showingSettings = false; editing = true }
                    } else null,
                    { showingSettings = false },
                    { showingAppearance = true }
                )
                return@Column
            }
            RevezHeader(showSymbol = screen != "welcome") {
                if (screen != "form") EmeraldIconButton(Glyph.Settings, "Configurações") { showingSettings = true }
            }
            if (screen == "welcome") {
                WelcomeToRevez { onboardingStarted = true }
            } else if (screen == "form") {
                val colors = MaterialTheme.colorScheme
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = colors.surface,
                    border = BorderStroke(Space.Stroke, colors.outlineVariant)
                ) {
                    Column(Modifier.padding(Space.Xl), verticalArrangement = Arrangement.spacedBy(Space.Md)) {
                        ScheduleEditor(current, ::closeForm, previousConfigs, loadConfigChanges, { scrollState.scrollTo(0) }) { candidate ->
                            if (current != null && (candidate.cycleId != current.cycleId || candidate.regime != current.regime)) {
                                pendingReference = candidate.encode()
                            } else {
                                commit(candidate)
                            }
                        }
                        if (storageError) Text("Não foi possível salvar a escala. Tente novamente.",
                            color = colors.error)
                    }
                }
            } else {
                val config = checkNotNull(current)
                val schedule = remember(config, changes) { ShiftSchedule(config, changes) }
                ShiftCalendar(schedule, changes) { updated ->
                    saveConfigChanges(config, updated).also { saved ->
                        if (saved) changes = updated
                    }
                }
            }
          }
        }
    }
    pendingReference?.let(ScheduleConfig::decode)?.let { candidate ->
        val candidateChanges = remember(candidate) { loadConfigChanges(candidate) }
        EmeraldDialog(
            title = "Alterar o ciclo da escala?",
            glyph = Glyph.Calendar,
            onDismiss = { pendingReference = null },
            confirmLabel = "Alterar ciclo",
            onConfirm = { commit(candidate) }
        ) {
            Text(
                "Ciclo atual: ${changes.describe()}. Esses registros continuam guardados e reaparecem quando você voltar ao mesmo ciclo. " +
                    "O calendário passará a usar ${candidate.regime.label}, com ${candidateChanges.describe()}."
            )
            if (storageError) Text("Não foi possível salvar a escala. Tente novamente.",
                color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
internal fun ReferenceForm(
    initialDate: String,
    initialTime: String,
    onCancel: (() -> Unit)?,
    onSave: (String, String) -> Unit,
    heading: String? = "Minha escala",
    instructions: String = "Informe a data e a hora de início de um plantão da sua escala.",
    saveLabel: String = "Salvar escala",
    validate: (LocalDateTime) -> String? = { null },
    warning: (LocalDateTime) -> String? = { null },
    preview: @Composable (LocalDateTime) -> Unit = { ShiftTimePreview(it) },
    dateOnly: Boolean = false,
    leadingFields: @Composable () -> Unit = {},
    restore: (() -> Unit)? = null
) {
    var date by rememberSaveable { mutableStateOf(initialDate) }
    var time by rememberSaveable { mutableStateOf(initialTime) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val effectiveTime = if (dateOnly) "00:00" else time
    val candidate = shiftReference(date, effectiveTime)
    val scheduleError = candidate?.let(validate)
    val dateError = submitted && parseShiftDate(date) == null
    val timeError = !dateOnly && submitted && parseShiftTime(time) == null
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val pickerContext = emeraldPickerContext(context)

    if (heading != null) {
        Text(heading, Modifier.semantics { this.heading() }, style = MaterialTheme.typography.headlineSmall)
    }
    Text(instructions, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    leadingFields()

    OutlinedTextField(
        value = date,
        onValueChange = {
            date = it
            submitted = false
        },
        label = { Text("Data de início") },
        trailingIcon = {
            EmeraldIconButton(Glyph.Calendar, "Escolher data") {
                focusManager.clearFocus()
                val initial = parseShiftDate(date) ?: LocalDate.now()
                DatePickerDialog(
                    pickerContext,
                    { _, year, month, day ->
                        date = LocalDate.of(year, month + 1, day).format(shiftDateFormat)
                        submitted = false
                    },
                    initial.year,
                    initial.monthValue - 1,
                    initial.dayOfMonth
                ).show()
            }
        },
        supportingText = { Text(if (dateError) "Informe uma data válida em DD/MM/AAAA." else "Obrigatória · DD/MM/AAAA") },
        isError = dateError,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    )
    if (!dateOnly) OutlinedTextField(
        value = time,
        onValueChange = {
            time = it
            submitted = false
        },
        label = { Text("Horário de início") },
        trailingIcon = {
            EmeraldIconButton(Glyph.Clock, "Escolher horário") {
                focusManager.clearFocus()
                val initial = parseShiftTime(time) ?: LocalTime.now()
                TimePickerDialog(
                    pickerContext,
                    { _, hour, minute ->
                        time = LocalTime.of(hour, minute).format(shiftTimeFormat)
                        submitted = false
                    },
                    initial.hour,
                    initial.minute,
                    true
                ).show()
            }
        },
        supportingText = { Text(if (timeError) "Informe um horário válido em HH:MM." else "Obrigatório · HH:MM (24 horas)") },
        isError = timeError,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    )
    fun submit(dateInput: String, timeInput: String) {
        submitted = true
        val parsedDate = parseShiftDate(dateInput) ?: return
        val parsedTime = parseShiftTime(timeInput) ?: return
        if (validate(parsedDate.atTime(parsedTime)) == null) {
            focusManager.clearFocus()
            onSave(dateInput.trim(), timeInput.trim())
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }
    if (candidate != null) {
        preview(candidate)
        if (scheduleError == null) warning(candidate)?.let {
            Text(
                it,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    scheduleError?.let {
        Text(
            it,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
    }
    Button(
        onClick = {
            submit(date, effectiveTime)
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().heightIn(min = Space.Touch)
    ) {
        Text(saveLabel)
    }
    if (restore != null) {
        OutlinedButton(
            modifier = Modifier.fillMaxWidth().heightIn(min = Space.Touch),
            shape = MaterialTheme.shapes.medium,
            onClick = restore
        ) { Text("Restaurar horário original") }
    }
    if (onCancel != null) {
        TextButton(onClick = onCancel) { Text("Cancelar") }
    }
}

@Preview(showBackground = true)
@Composable
private fun ShiftScreenPreview() {
    EscalaDePlantõesTheme {
        ShiftScreen(savedDate = "", savedTime = "", onSave = { _, _ -> })
    }
}
