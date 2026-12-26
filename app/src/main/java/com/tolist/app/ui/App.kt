package com.tolist.app.ui

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.BiometricUnlockLogic
import com.tolist.app.domain.ForgotPinLogic
import com.tolist.app.domain.ParsedTask
import com.tolist.app.domain.PinHashLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** How long the app may stay in the background before a PIN locks it again. */
private const val RELOCK_GRACE_MS = 60_000L

enum class MainTab { TODAY, CALENDAR, HABITS, FOCUS, MORE }

private enum class MoreDest(val depth: Int) {
    ROOT(0),
    SEARCH(1),
    TEMPLATES(1),
    TEMPLATE_EDIT(2),
    NOTES(1),
    NOTE_EDIT(2),
    PERFECT_DAY(1),
    CATEGORIES(1),
    THEMES(1),
    SETTINGS(1),
    GALLERY(1),
    TODAY_REVIEW(1),
    STATS(1),
    TRASH(1),
}

@Composable
fun ToListApp(
    repo: ToListRepository,
    pendingTaskId: Long,
    pendingAction: String?,
    pendingFocus: Boolean,
    pendingShareText: String = "",
    onConsumePending: () -> Unit,
) {
    // No default value: the first frame must never assume "no PIN". The
    // splash stays on screen until the real settings have arrived, so the
    // lock screen is shown from the first frame that shows anything.
    val settingsState by repo.settings.collectAsStateWithLifecycle(initialValue = null)
    val settings = settingsState
    if (settings == null) {
        ToListTheme(settings = AppSettings()) { SplashScreen() }
        return
    }
    ToListTheme(settings = settings) {
        ToListAppContent(
            repo = repo,
            settings = settings,
            pendingTaskId = pendingTaskId,
            pendingAction = pendingAction,
            pendingFocus = pendingFocus,
            pendingShareText = pendingShareText,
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
    pendingShareText: String,
    onConsumePending: () -> Unit,
) {
    val context = LocalContext.current
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var showForgotPin by remember { mutableStateOf(false) }
    var clearingData by remember { mutableStateOf(false) }
    // Saved too: after a process death the unlock survives, but the time the
    // app went to the background does as well, so the grace check still
    // relocks an app that was left in the background.
    var backgroundedAtElapsed by rememberSaveable { mutableLongStateOf(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                // Picking a file or opening the camera stops the activity for a
                // moment, so a short trip to the background must not relock.
                Lifecycle.Event.ON_STOP -> backgroundedAtElapsed = SystemClock.elapsedRealtime()
                Lifecycle.Event.ON_START -> {
                    val leftAt = backgroundedAtElapsed
                    if (leftAt > 0L && SystemClock.elapsedRealtime() - leftAt > RELOCK_GRACE_MS) {
                        unlocked = false
                    }
                    backgroundedAtElapsed = 0L
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var tab by rememberSaveable { mutableStateOf(MainTab.TODAY) }
    // Each tab keeps its own light state (scroll, filters, chips) while it is
    // off screen, the way a real tab UI is expected to behave.
    val tabStateHolder = rememberSaveableStateHolder()
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var editorTaskId by rememberSaveable { mutableLongStateOf(0L) }
    var editorPresetDate by remember { mutableStateOf<LocalDate?>(null) }
    var editorPrefill by remember { mutableStateOf<ParsedTask?>(null) }
    var smartOpen by remember { mutableStateOf(false) }
    // Text shared into the app, handed to Today's quick add sheet once.
    var sharedDraft by remember { mutableStateOf("") }
    var focusRequestTaskId by remember { mutableStateOf(0L) }
    var focusRequestLabel by remember { mutableStateOf("") }
    var moreDest by remember { mutableStateOf(MoreDest.ROOT) }
    var moreTemplateId by remember { mutableLongStateOf(0L) }
    var moreNoteId by remember { mutableLongStateOf(0L) }
    val snackbarHostState = remember { SnackbarHostState() }
    val appScope = rememberCoroutineScope()
    // One undo handler for every completion in the app, on the app scope so a
    // tab change never commits the change before the undo can be chosen.
    val completionUndo = remember(repo, snackbarHostState, context) {
        CompletionUndo(repo, snackbarHostState, context)
    }
    val toggleComplete: (com.tolist.app.data.TaskEntity) -> Unit = { task ->
        if (task.completed) {
            repo.appScope.launch { repo.setTaskCompleted(task, false) }
        } else {
            completionUndo.complete(listOf(task))
        }
    }
    val contentAlpha = remember { androidx.compose.animation.core.Animatable(1f) }
    val contentShift = remember { androidx.compose.animation.core.Animatable(0f) }
    var previousTab by remember { mutableStateOf(tab) }
    LaunchedEffect(tab) {
        val forward = tab.ordinal >= previousTab.ordinal
        previousTab = tab
        contentAlpha.snapTo(0.15f)
        contentShift.snapTo(if (forward) 28f else -28f)
        kotlinx.coroutines.coroutineScope {
            launch {
                contentAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = Motion.Medium,
                        easing = Motion.StandardEasing,
                    ),
                )
            }
            launch {
                contentShift.animateTo(
                    targetValue = 0f,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = Motion.Medium,
                        easing = Motion.StandardEasing,
                    ),
                )
            }
        }
    }

    LaunchedEffect(tab) {
        if (tab != MainTab.MORE) moreDest = MoreDest.ROOT
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    var onboardingDone by remember {
        mutableStateOf(
            context.getSharedPreferences("flags", android.content.Context.MODE_PRIVATE)
                .getBoolean("onboarding_done", false),
        )
    }
    if (!onboardingDone) {
        OnboardingScreen(
            onDone = {
                context.getSharedPreferences("flags", android.content.Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("onboarding_done", true)
                    .apply()
                onboardingDone = true
            },
        )
        return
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

    // A pending shortcut or notification must not silently replace an open
    // draft: the action waits behind a confirmation dialog instead.
    var pendingReplace by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmReplace by remember { mutableStateOf(false) }

    LaunchedEffect(pendingTaskId, pendingAction, pendingFocus, pendingShareText, unlocked, settings.pinHash) {
        if (settings.pinHash.isNotBlank() && !unlocked) return@LaunchedEffect
        val replace: (() -> Unit) -> Unit = { action ->
            if (editorOpen) {
                pendingReplace = action
                confirmReplace = true
            } else {
                action()
            }
        }
        when {
            pendingShareText.isNotBlank() -> {
                val draft = pendingShareText
                replace {
                    tab = MainTab.TODAY
                    editorOpen = false
                    smartOpen = false
                    sharedDraft = draft
                }
                onConsumePending()
            }
            pendingTaskId > 0 -> {
                val target = pendingTaskId
                replace { openTask(target) }
                onConsumePending()
            }
            pendingAction == "create" -> {
                replace { openNewTask(LocalDate.now(), null) }
                onConsumePending()
            }
            pendingAction == "today" -> {
                replace {
                    tab = MainTab.TODAY
                    editorOpen = false
                    smartOpen = false
                }
                onConsumePending()
            }
            pendingAction == "calendar" -> {
                replace {
                    tab = MainTab.CALENDAR
                    editorOpen = false
                    smartOpen = false
                }
                onConsumePending()
            }
            pendingFocus -> {
                tab = MainTab.FOCUS
                onConsumePending()
            }
        }
    }

    // While this is true the whole screen tree stays composed behind an
    // opaque lock overlay, so an open editor keeps its draft and a running
    // focus timer keeps its state. See the overlay at the end.
    val locked = settings.pinHash.isNotBlank() && !unlocked
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(locked) {
        // A field in the hidden tree must not keep the keyboard open over the
        // lock screen.
        if (locked) focusManager.clearFocus()
    }

    LaunchedEffect(locked) {
        if (locked) return@LaunchedEffect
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

    Box(modifier = Modifier.fillMaxSize()) {
        // Kept composed while locked, so drafts and timers survive, but
        // hidden: nothing is drawn, focused or read by TalkBack.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (locked) {
                        Modifier
                            .clearAndSetSemantics { }
                            .focusProperties { canFocus = false }
                            .graphicsLayer { alpha = 0f }
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (editorOpen) {
                PredictiveBackContainer(onBack = closeTop) {
                    TaskEditorScreen(
                        repo = repo,
                        taskId = editorTaskId,
                        presetDate = editorPresetDate,
                        prefill = editorPrefill,
                        onToggleComplete = toggleComplete,
                        onBack = { editorOpen = false },
                        onOpenFocus = { taskId, label ->
                            focusRequestTaskId = taskId
                            focusRequestLabel = label
                            editorOpen = false
                            tab = MainTab.FOCUS
                        },
                    )
                }
            } else if (smartOpen) {
                PredictiveBackContainer(onBack = closeTop) {
                    SmartCreateScreen(
                        repo = repo,
                        onBack = { smartOpen = false },
                        onUseParsed = { parsed -> openNewTask(LocalDate.ofEpochDay(parsed.dateEpochDay), parsed) },
                    )
                }
            } else {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        ToListBottomBar(current = tab) { target -> tab = target }
                    },
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .graphicsLayer {
                                alpha = contentAlpha.value
                                translationX = contentShift.value
                            },
                    ) {
                        tabStateHolder.SaveableStateProvider(tab.name) {
                        when (tab) {
                                MainTab.TODAY -> TodayScreen(
                                    repo = repo,
                                    snackbarHostState = snackbarHostState,
                                    onToggleComplete = toggleComplete,
                                    onBulkComplete = { tasks -> completionUndo.complete(tasks) },
                                    onOpenTask = ::openTask,
                                    onAddTask = { date -> openNewTask(date ?: LocalDate.now(), null) },
                                    onMoreOptions = { parsed -> openNewTask(LocalDate.ofEpochDay(parsed.dateEpochDay), parsed) },
                                    sharedDraft = sharedDraft,
                                    onSharedDraftConsumed = { sharedDraft = "" },
                                )
                                MainTab.CALENDAR -> CalendarScreen(
                                    repo = repo,
                                    onToggleComplete = toggleComplete,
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
                                MainTab.MORE -> PredictiveBackContainer(
                                    enabled = moreDest != MoreDest.ROOT,
                                    onBack = closeTop,
                                ) {
                                    androidx.compose.animation.AnimatedContent(
                                        targetState = moreDest,
                                        transitionSpec = {
                                            pushThrough(forward = targetState.depth >= initialState.depth)
                                        },
                                        label = "moreDest",
                                    ) { dest ->
                                        when (dest) {
                                            MoreDest.ROOT -> MoreScreen(
                                                onOpenSearch = { moreDest = MoreDest.SEARCH },
                                                onOpenTemplates = { moreDest = MoreDest.TEMPLATES },
                                                onOpenNotes = { moreDest = MoreDest.NOTES },
                                                onOpenPerfectDay = { moreDest = MoreDest.PERFECT_DAY },
                                                onOpenCategories = { moreDest = MoreDest.CATEGORIES },
                                                onOpenThemes = { moreDest = MoreDest.THEMES },
                                                onOpenSettings = { moreDest = MoreDest.SETTINGS },
                                                onOpenSmart = { smartOpen = true },
                                                onOpenGallery = { moreDest = MoreDest.GALLERY },
                                                onOpenTodayReview = { moreDest = MoreDest.TODAY_REVIEW },
                                                onOpenStats = { moreDest = MoreDest.STATS },
                                                onOpenTrash = { moreDest = MoreDest.TRASH },
                                            )
                                            MoreDest.SEARCH -> GlobalSearchScreen(
                                                repo = repo,
                                                onOpenTask = ::openTask,
                                                onOpenNote = { noteId ->
                                                    moreNoteId = noteId
                                                    moreDest = MoreDest.NOTE_EDIT
                                                },
                                                onOpenTemplate = { templateId ->
                                                    moreTemplateId = templateId
                                                    moreDest = MoreDest.TEMPLATE_EDIT
                                                },
                                                onBack = { moreDest = MoreDest.ROOT },
                                            )
                                            MoreDest.GALLERY -> GalleryScreen(
                                                repo = repo,
                                                onBack = { moreDest = MoreDest.ROOT },
                                            )
                                            MoreDest.TODAY_REVIEW -> TodayReviewScreen(
                                                repo = repo,
                                                onToggleComplete = toggleComplete,
                                                onOpenTask = ::openTask,
                                                onBack = { moreDest = MoreDest.ROOT },
                                            )
                                            MoreDest.STATS -> StatsScreen(
                                                repo = repo,
                                                onBack = { moreDest = MoreDest.ROOT },
                                            )
                                            MoreDest.TRASH -> TrashScreen(
                                                repo = repo,
                                                onBack = { moreDest = MoreDest.ROOT },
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
                    }
                }
            }
        }

        if (locked) {
            // Back on the lock screen never reaches the hidden screen tree.
            BackHandler { }
            // Swallows taps that would otherwise land on the invisible content.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { } },
            )
            Surface(modifier = Modifier.fillMaxSize()) {
                LockScreen(
                    settings = settings,
                    remainingLockMs = { repo.prefs.pinLockRemainingMs(settings) },
                    onCheckPin = { pin -> repo.prefs.checkPin(pin, settings.pinHash) },
                    onWrongPin = { appScope.launch { repo.prefs.registerPinFailure() } },
                    onSuccess = { enteredPin ->
                        appScope.launch {
                            // A PIN saved by an old version is upgraded the moment it
                            // is known to be correct, off the main thread.
                            if (PinHashLogic.shouldUpgrade(settings.pinHash, matched = true)) {
                                val upgraded = withContext(Dispatchers.Default) { repo.prefs.hashPin(enteredPin) }
                                repo.prefs.setPinHash(upgraded)
                            }
                            repo.prefs.resetPinFailures()
                        }
                        unlocked = true
                    },
                    onBiometricSuccess = {
                        // The PIN is unknown here, so there is nothing to upgrade,
                        // but a successful unlock clears earlier wrong attempts.
                        appScope.launch { repo.prefs.resetPinFailures() }
                        unlocked = true
                    },
                    onForgotPin = { showForgotPin = true },
                )
            }
            if (showForgotPin) {
                if (clearingData) {
                    // A blocking progress dialog: the app is not revealed until
                    // the wipe has finished.
                    AnimatedDialog { dialogModifier, _ ->
                        AlertDialog(
                            modifier = dialogModifier,
                            onDismissRequest = { },
                            title = { Text(stringResource(R.string.lock_forgot)) },
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(stringResource(R.string.progress_working))
                                }
                            },
                            confirmButton = { },
                        )
                    }
                } else {
                    ForgotPinDialog(
                        onWipe = {
                            // The app only opens once both the data and the PIN
                            // are really gone, so a slow wipe never reveals the
                            // old data.
                            clearingData = true
                            appScope.launch {
                                repo.clearAllData()
                                repo.prefs.setPinHash("")
                                showForgotPin = false
                                clearingData = false
                                unlocked = true
                            }
                        },
                        onUnlockedWithDevice = {
                            // Device credentials proved it is the owner. The
                            // forgotten app PIN is removed so a new one can be
                            // set, and no data is touched.
                            appScope.launch {
                                repo.prefs.setPinHash("")
                                showForgotPin = false
                                unlocked = true
                            }
                        },
                        onDismiss = { showForgotPin = false },
                    )
                }
            }
        }
    }

    if (confirmReplace) {
        ConfirmDialog(
            title = stringResource(R.string.editor_discard_title),
            body = stringResource(R.string.draft_discard_body),
            confirmLabel = stringResource(R.string.editor_discard_confirm),
            onConfirm = {
                confirmReplace = false
                val action = pendingReplace
                pendingReplace = null
                action?.invoke()
            },
            onDismiss = {
                confirmReplace = false
                pendingReplace = null
            },
        )
    }
}

@Composable
private fun ToListBottomBar(current: MainTab, onSelect: (MainTab) -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val tabs = listOf(
        Triple(MainTab.TODAY, ToIcons.Check, R.string.nav_today),
        Triple(MainTab.CALENDAR, ToIcons.Calendar, R.string.nav_calendar),
        Triple(MainTab.HABITS, ToIcons.Target, R.string.nav_habits),
        Triple(MainTab.FOCUS, ToIcons.Clock, R.string.nav_focus),
        Triple(MainTab.MORE, ToIcons.More, R.string.nav_more),
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { (target, glyph, labelRes) ->
                    val selected = current == target
                    val label = stringResource(labelRes)
                    val pill by androidx.compose.animation.animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            androidx.compose.ui.graphics.Color.Transparent
                        },
                        animationSpec = androidx.compose.animation.core.tween(Motion.Medium),
                        label = "navPill",
                    )
                    val content by androidx.compose.animation.animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = androidx.compose.animation.core.tween(Motion.Medium),
                        label = "navContent",
                    )
                    val scale by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (selected) 1.04f else 1f,
                        animationSpec = Motion.GentleSpring,
                        label = "navScale",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .selectable(
                                selected = selected,
                                role = androidx.compose.ui.semantics.Role.Tab,
                                onClick = {
                                    if (!selected) {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        onSelect(target)
                                    }
                                },
                            )
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(pill)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = glyph,
                                contentDescription = null,
                                tint = content,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = label,
                            color = content,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LockScreen(
    settings: AppSettings,
    remainingLockMs: () -> Long,
    onCheckPin: (String) -> Boolean,
    onWrongPin: () -> Unit,
    onSuccess: (String) -> Unit,
    onBiometricSuccess: () -> Unit,
    onForgotPin: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var tick by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()
    val remainingMs = remember(settings, tick) { remainingLockMs() }
    val isLocked = remainingMs > 0L
    LaunchedEffect(isLocked) {
        while (isLocked) {
            kotlinx.coroutines.delay(500L)
            tick++
        }
    }
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    // Checked once per lock screen entry: a relock after the grace period
    // creates the screen again, so a changed enrollment is picked up then.
    val biometricAvailable = remember { BiometricUnlock.isAvailable(context) }
    val biometricAllowed = BiometricUnlockLogic.canOffer(
        hasPin = settings.pinHash.isNotBlank(),
        available = biometricAvailable && activity != null,
        enabled = settings.biometricUnlock,
        pinLocked = isLocked,
    )
    var biometricError by remember { mutableStateOf<String?>(null) }
    var biometricRunning by remember { mutableStateOf(false) }
    var autoPrompted by remember { mutableStateOf(false) }

    fun startBiometric() {
        val host = activity ?: return
        if (!biometricAllowed || biometricRunning) return
        biometricRunning = true
        biometricError = null
        BiometricUnlock.prompt(
            activity = host,
            onSuccess = {
                biometricRunning = false
                onBiometricSuccess()
            },
            onError = { errorCode, _ ->
                biometricRunning = false
                // A cancel is not an error: the PIN field is simply used.
                biometricError = when (errorCode) {
                    BiometricPrompt.ERROR_LOCKOUT -> context.getString(R.string.biometric_locked)
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> context.getString(R.string.biometric_locked_permanent)
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_CANCELED -> null
                    else -> context.getString(R.string.biometric_failed)
                }
            },
        )
    }

    // One automatic attempt each time the lock screen appears and the
    // activity is in front. The short wait lets the splash fade first.
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    LaunchedEffect(biometricAllowed, lifecycleState) {
        if (biometricAllowed && lifecycleState.isAtLeast(Lifecycle.State.RESUMED) && !autoPrompted) {
            autoPrompted = true
            kotlinx.coroutines.delay(600L)
            startBiometric()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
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
        if (isLocked) {
            Spacer(modifier = Modifier.height(10.dp))
            val remainingSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
            Text(
                text = stringResource(R.string.lock_wrong) + " (" + remainingSeconds + "s)",
                color = MaterialTheme.colorScheme.error,
            )
        } else if (error) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = stringResource(R.string.lock_wrong), color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = {
                // PBKDF2 is deliberately slow, so it never runs on the main
                // thread, and the button shows progress while it checks.
                checking = true
                scope.launch {
                    val matched = withContext(Dispatchers.Default) { onCheckPin(pin) }
                    checking = false
                    if (matched) {
                        onSuccess(pin)
                    } else {
                        error = true
                        onWrongPin()
                    }
                }
            },
            enabled = pin.length >= 4 && !isLocked && !checking,
        ) {
            if (checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(stringResource(R.string.lock_unlock))
            }
        }
        if (biometricAllowed) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { startBiometric() },
                enabled = !biometricRunning,
            ) {
                Text(stringResource(R.string.biometric_unlock))
            }
        }
        if (biometricError != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = biometricError!!, color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.height(10.dp))
        androidx.compose.material3.TextButton(onClick = onForgotPin) {
            Text(stringResource(R.string.lock_forgot))
        }
    }
}

/**
 * The last resort when the PIN is gone: typing a confirmation word after a
 * countdown wipes everything, while device credentials (biometric or the
 * device PIN) open the app without touching the data.
 */
@Composable
private fun ForgotPinDialog(
    onWipe: () -> Unit,
    onUnlockedWithDevice: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val keyguard = remember {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }
    // Below Android 11 the system prompt for device credentials is the
    // KeyguardManager confirm intent, which needs an activity too.
    val deviceCredentialAvailable = remember(activity) {
        activity != null && BiometricUnlock.isDeviceCredentialAvailable(context)
    }
    val requiredWord = stringResource(R.string.lock_forgot_word)
    var typed by remember { mutableStateOf("") }
    var secondsLeft by remember { mutableIntStateOf(ForgotPinLogic.COUNTDOWN_SECONDS) }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            kotlinx.coroutines.delay(1_000L)
            secondsLeft--
        }
    }
    val credentialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) onUnlockedWithDevice()
    }
    fun startDeviceCredential() {
        val host = activity ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricUnlock.promptDeviceCredential(
                activity = host,
                onSuccess = onUnlockedWithDevice,
                onError = { _, _ -> },
            )
        } else {
            @Suppress("DEPRECATION")
            val intent = keyguard?.createConfirmDeviceCredentialIntent(
                context.getString(R.string.device_credential_title),
                context.getString(R.string.device_credential_subtitle),
            )
            if (intent != null) credentialLauncher.launch(intent)
        }
    }
    val canWipe = ForgotPinLogic.canWipe(secondsLeft, typed, requiredWord)
    AnimatedDialog { dialogModifier, close ->
        AlertDialog(
            modifier = dialogModifier,
            onDismissRequest = { close(onDismiss) },
            title = { Text(stringResource(R.string.lock_forgot)) },
            text = {
                Column {
                    Text(stringResource(R.string.lock_forgot_body))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.lock_forgot_type_word, requiredWord),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = { Text(requiredWord) },
                        singleLine = true,
                    )
                    if (deviceCredentialAvailable) {
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(onClick = { startDeviceCredential() }) {
                            Text(stringResource(R.string.lock_forgot_device))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.lock_forgot_device_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = canWipe, onClick = { close(onWipe) }) {
                    Text(
                        text = if (secondsLeft > 0) {
                            stringResource(R.string.lock_forgot_confirm_wait, secondsLeft)
                        } else {
                            stringResource(R.string.lock_forgot_confirm)
                        },
                        color = if (canWipe) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { close(onDismiss) }) {
                    Text(stringResource(R.string.cancel_word))
                }
            },
        )
    }
}
