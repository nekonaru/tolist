package com.tolist.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.ParsedTask
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class MainTab { TODAY, CALENDAR, HABITS, FOCUS, MORE }

private enum class MoreDest { ROOT, TEMPLATES, TEMPLATE_EDIT, NOTES, NOTE_EDIT, PERFECT_DAY, CATEGORIES, THEMES, SETTINGS }

@Composable
fun ToListApp(
    repo: ToListRepository,
    pendingTaskId: Long,
    pendingAction: String?,
    pendingFocus: Boolean,
    onConsumePending: () -> Unit,
) {
    val settings by repo.settings.collectAsState(initial = AppSettings())
    ToListTheme(settings = settings) {
        ToListAppContent(
            repo = repo,
            settings = settings,
            pendingTaskId = pendingTaskId,
            pendingAction = pendingAction,
            pendingFocus = pendingFocus,
            onConsumePending = onConsumePending,
        )
    }
}

@Composable
private fun ToListAppContent(
    repo: ToListRepository,
    settings: AppSettings,
    pendingTaskId: Long,
    pendingAction: String?,
    pendingFocus: Boolean,
    onConsumePending: () -> Unit,
) {
    val context = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(MainTab.TODAY) }
    var editorOpen by remember { mutableStateOf(false) }
    var editorTaskId by remember { mutableStateOf(0L) }
    var editorPresetDate by remember { mutableStateOf<LocalDate?>(null) }
    var editorPrefill by remember { mutableStateOf<ParsedTask?>(null) }
    var smartOpen by remember { mutableStateOf(false) }
    var focusRequestTaskId by remember { mutableStateOf(0L) }
    var focusRequestLabel by remember { mutableStateOf("") }
    var moreDest by remember { mutableStateOf(MoreDest.ROOT) }
    var moreTemplateId by remember { mutableLongStateOf(0L) }
    var moreNoteId by remember { mutableLongStateOf(0L) }
    val appScope = rememberCoroutineScope()

    LaunchedEffect(tab) {
        if (tab != MainTab.MORE) moreDest = MoreDest.ROOT
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun openNewTask(date: LocalDate?, prefill: ParsedTask?) {
        editorTaskId = 0
        editorPresetDate = date
        editorPrefill = prefill
        smartOpen = false
        editorOpen = true
    }

    fun openTask(id: Long) {
        editorTaskId = id
        editorPresetDate = null
        editorPrefill = null
        smartOpen = false
        editorOpen = true
    }

    LaunchedEffect(pendingTaskId, pendingAction, pendingFocus) {
        when {
            pendingTaskId > 0 -> {
                openTask(pendingTaskId)
                onConsumePending()
            }
            pendingAction == "create" -> {
                openNewTask(LocalDate.now(), null)
                onConsumePending()
            }
            pendingAction == "today" -> {
                tab = MainTab.TODAY
                editorOpen = false
                smartOpen = false
                onConsumePending()
            }
            pendingFocus -> {
                tab = MainTab.TODAY
                onConsumePending()
            }
        }
    }

    if (settings.pinHash.isNotBlank() && !unlocked) {
        LockScreen(
            onCheckPin = { pin -> repo.prefs.checkPin(pin, settings.pinHash) },
            onUnlocked = { unlocked = true },
        )
        return
    }

    val closeTop: () -> Unit = {
        when {
            editorOpen -> editorOpen = false
            smartOpen -> smartOpen = false
            tab == MainTab.MORE && moreDest != MoreDest.ROOT -> {
                moreDest = when (moreDest) {
                    MoreDest.TEMPLATE_EDIT -> MoreDest.TEMPLATES
                    MoreDest.NOTE_EDIT -> MoreDest.NOTES
                    else -> MoreDest.ROOT
                }
            }
        }
    }
    BackHandler(enabled = editorOpen || smartOpen || (tab == MainTab.MORE && moreDest != MoreDest.ROOT)) { closeTop() }

    if (editorOpen) {
        TaskEditorScreen(
            repo = repo,
            taskId = editorTaskId,
            presetDate = editorPresetDate,
            prefill = editorPrefill,
            onBack = { editorOpen = false },
            onOpenFocus = { taskId, label ->
                focusRequestTaskId = taskId
                focusRequestLabel = label
                editorOpen = false
                tab = MainTab.FOCUS
            },
        )
        return
    }
    if (smartOpen) {
        SmartCreateScreen(
            onBack = { smartOpen = false },
            onUseParsed = { parsed -> openNewTask(LocalDate.ofEpochDay(parsed.dateEpochDay), parsed) },
        )
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == MainTab.TODAY,
                    onClick = { tab = MainTab.TODAY },
                    icon = { Text("✓", style = MaterialTheme.typography.titleMedium) },
                    label = { Text(stringResource(R.string.nav_today)) },
                )
                NavigationBarItem(
                    selected = tab == MainTab.CALENDAR,
                    onClick = { tab = MainTab.CALENDAR },
                    icon = { Text("▦", style = MaterialTheme.typography.titleMedium) },
                    label = { Text(stringResource(R.string.nav_calendar)) },
                )
                NavigationBarItem(
                    selected = tab == MainTab.HABITS,
                    onClick = { tab = MainTab.HABITS },
                    icon = { Text("◎", style = MaterialTheme.typography.titleMedium) },
                    label = { Text(stringResource(R.string.nav_habits)) },
                )
                NavigationBarItem(
                    selected = tab == MainTab.FOCUS,
                    onClick = { tab = MainTab.FOCUS },
                    icon = { Text("◷", style = MaterialTheme.typography.titleMedium) },
                    label = { Text(stringResource(R.string.nav_focus)) },
                )
                NavigationBarItem(
                    selected = tab == MainTab.MORE,
                    onClick = { tab = MainTab.MORE },
                    icon = { Text("•••", style = MaterialTheme.typography.titleMedium) },
                    label = { Text(stringResource(R.string.nav_more)) },
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (tab) {
                MainTab.TODAY -> TodayScreen(
                    repo = repo,
                    settings = settings,
                    onOpenTask = ::openTask,
                    onAddTask = { date -> openNewTask(date ?: LocalDate.now(), null) },
                    onOpenSmart = { smartOpen = true },
                )
                MainTab.CALENDAR -> CalendarScreen(
                    repo = repo,
                    onOpenTask = ::openTask,
                    onAddTask = { date -> openNewTask(date, null) },
                )
                MainTab.HABITS -> HabitsScreen(repo = repo)
                MainTab.FOCUS -> FocusScreen(
                    repo = repo,
                    settings = settings,
                    initialTaskId = focusRequestTaskId,
                    initialLabel = focusRequestLabel,
                    onConsumeInitial = {
                        focusRequestTaskId = 0L
                        focusRequestLabel = ""
                    },
                )
                MainTab.MORE -> when (moreDest) {
                    MoreDest.ROOT -> MoreScreen(
                        onOpenTemplates = { moreDest = MoreDest.TEMPLATES },
                        onOpenNotes = { moreDest = MoreDest.NOTES },
                        onOpenPerfectDay = { moreDest = MoreDest.PERFECT_DAY },
                        onOpenCategories = { moreDest = MoreDest.CATEGORIES },
                        onOpenThemes = { moreDest = MoreDest.THEMES },
                        onOpenSettings = { moreDest = MoreDest.SETTINGS },
                        onOpenSmart = { smartOpen = true },
                    )
                    MoreDest.TEMPLATES -> TemplatesScreen(
                        repo = repo,
                        onOpenEditor = { templateId ->
                            moreTemplateId = templateId
                            moreDest = MoreDest.TEMPLATE_EDIT
                        },
                        onApply = { template ->
                            appScope.launch {
                                val newId = repo.taskFromTemplate(template, LocalDate.now())
                                openTask(newId)
                            }
                        },
                    )
                    MoreDest.TEMPLATE_EDIT -> TemplateEditorScreen(
                        repo = repo,
                        templateId = moreTemplateId,
                        onBack = { moreDest = MoreDest.TEMPLATES },
                    )
                    MoreDest.NOTES -> NotesScreen(
                        repo = repo,
                        onOpenNote = { noteId ->
                            moreNoteId = noteId
                            moreDest = MoreDest.NOTE_EDIT
                        },
                    )
                    MoreDest.NOTE_EDIT -> NoteEditorScreen(
                        repo = repo,
                        noteId = moreNoteId,
                        onBack = { moreDest = MoreDest.NOTES },
                    )
                    MoreDest.PERFECT_DAY -> PerfectDayScreen(repo = repo)
                    MoreDest.CATEGORIES -> CategoriesScreen(repo = repo)
                    MoreDest.THEMES -> ThemesScreen(
                        repo = repo,
                        settings = settings,
                        onBack = { moreDest = MoreDest.ROOT },
                    )
                    MoreDest.SETTINGS -> SettingsScreen(
                        repo = repo,
                        settings = settings,
                        onBack = { moreDest = MoreDest.ROOT },
                        onOpenThemes = { moreDest = MoreDest.THEMES },
                        onPinChanged = { unlocked = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun LockScreen(onCheckPin: (String) -> Boolean, onUnlocked: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(80.dp))
        Text(text = "tolist", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = stringResource(R.string.lock_title), style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(20.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = {
                pin = it.filter { ch -> ch.isDigit() }.take(6)
                error = false
            },
            label = { Text(stringResource(R.string.lock_pin_hint)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
        )
        if (error) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = stringResource(R.string.lock_wrong), color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = {
                if (onCheckPin(pin)) onUnlocked() else error = true
            },
            enabled = pin.length >= 4,
        ) { Text(stringResource(R.string.lock_unlock)) }
    }
}
