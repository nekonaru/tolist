package com.tolist.app.ui

import android.media.MediaPlayer
import android.media.RingtoneManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.FocusSessionLogic
import com.tolist.app.domain.FocusSessionState
import com.tolist.app.reminder.NotifHelper
import com.tolist.app.reminder.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale


@Composable
fun FocusScreen(
    repo: ToListRepository,
    settings: AppSettings,
    initialTaskId: Long,
    initialLabel: String,
    onConsumeInitial: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val tasks by repo.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val sessions by repo.focusSessions.collectAsStateWithLifecycle(initialValue = emptyList())
    val openTasks = tasks.filter { !it.completed }

    // The active timer lives in DataStore, not in this composition, so it
    // survives a tab switch, a PIN lock, the editor and process death. Only
    // the light choices below stay local to the tab.
    val session by repo.focus.session.collectAsStateWithLifecycle(initialValue = null)
    var selectedTaskId by rememberSaveable { mutableLongStateOf(0L) }
    var customLabel by rememberSaveable { mutableStateOf("") }
    var durationMinutes by rememberSaveable { mutableIntStateOf(25) }
    var ambient by rememberSaveable { mutableStateOf("SILENT") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var message by remember { mutableStateOf("") }
    var endRingtone by remember { mutableStateOf<android.media.Ringtone?>(null) }
    var endTonePlaying by remember { mutableStateOf(false) }
    // One finalize per started session, so a recomposition before the store
    // clears cannot record or ring the same session twice.
    var finalizedStartedAt by remember { mutableLongStateOf(0L) }

    LaunchedEffect(initialTaskId, initialLabel) {
        if (initialTaskId > 0L && selectedTaskId != initialTaskId) {
            selectedTaskId = initialTaskId
            customLabel = initialLabel
            onConsumeInitial()
        }
    }

    // A tick only while a running timer is on screen. The saved end time is
    // the truth, so a late frame or a paused second never changes it.
    LaunchedEffect(session?.startedAtEpochMs, session?.paused) {
        if (session == null || session?.paused == true) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(200L)
        }
    }

    val selectedTitle = openTasks.firstOrNull { it.id == selectedTaskId }?.title
        ?: customLabel.trim().ifBlank { null }
    val started = session != null
    val paused = session?.paused == true
    val running = started && !paused
    val remainingMs = session?.let { FocusSessionLogic.remainingMs(it, nowMs) }
        ?: (durationMinutes.toLong() * 60_000L)
    val progress = session?.let { FocusSessionLogic.progress(it, nowMs) } ?: 0f
    val activeLabel = session?.label?.takeIf { it.isNotBlank() } ?: selectedTitle
    val remainingText = formatCountdown(remainingMs)

    fun stopEndTone() {
        try {
            endRingtone?.stop()
        } catch (e: Exception) {
            // Already stopped.
        }
        endRingtone = null
        endTonePlaying = false
    }

    /**
     * Plays the end tone once, for an automatic finish only. The sound is the
     * same notification sound the end alarm uses, so the two paths sound
     * alike, and the alarm is cancelled first (see finishSession) so they
     * never play over each other.
     */
    fun playEndTone() {
        if (!FocusSessionLogic.shouldPlayEndTone(autoFinished = true, alreadyPlaying = endTonePlaying)) return
        val uri = NotifHelper.soundUri(context, settings.notificationSoundUri, RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        try {
            endRingtone = RingtoneManager.getRingtone(context, uri)?.also { ringtone ->
                // Some devices loop an alarm ringtone forever.
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    ringtone.isLooping = false
                }
                ringtone.play()
                endTonePlaying = true
            }
        } catch (e: Exception) {
            endRingtone = null
            endTonePlaying = false
        }
    }

    // A tone that is left playing stops by itself after half a minute, and
    // the Stop button stops it right away.
    LaunchedEffect(endTonePlaying) {
        if (!endTonePlaying) return@LaunchedEffect
        delay(30_000L)
        stopEndTone()
    }

    // Leaving the screen (another tab, the editor, process death) never
    // leaves the tone running.
    DisposableEffect(Unit) {
        onDispose { stopEndTone() }
    }

    fun finishSession(finished: FocusSessionState, auto: Boolean) {
        if (finalizedStartedAt == finished.startedAtEpochMs) return
        finalizedStartedAt = finished.startedAtEpochMs
        // The screen takes over the end of the session, so its alarm must not
        // fire as well: one sound source only.
        ReminderScheduler.cancelFocus(context)
        val now = System.currentTimeMillis()
        val elapsed = FocusSessionLogic.elapsedSeconds(finished, now, completed = auto)
        repo.appScope.launch {
            repo.insertFocusSessionOnce(
                startedAtEpochMs = finished.startedAtEpochMs,
                label = finished.label,
                plannedMinutes = finished.plannedMinutes,
                elapsedSeconds = elapsed,
                finishedAtEpochMs = now,
                completed = auto,
            )
            repo.focus.clear()
            message = context.getString(R.string.focus_saved)
        }
        // A manual finish stays quiet: the user stopped it on purpose.
        if (auto) playEndTone()
    }

    fun cancelSession(cancelled: FocusSessionState) {
        if (finalizedStartedAt == cancelled.startedAtEpochMs) return
        finalizedStartedAt = cancelled.startedAtEpochMs
        val now = System.currentTimeMillis()
        val elapsed = FocusSessionLogic.elapsedSeconds(cancelled, now, completed = false)
        repo.appScope.launch {
            if (elapsed > 15) {
                repo.insertFocusSessionOnce(
                    startedAtEpochMs = cancelled.startedAtEpochMs,
                    label = cancelled.label,
                    plannedMinutes = cancelled.plannedMinutes,
                    elapsedSeconds = elapsed,
                    finishedAtEpochMs = now,
                    completed = false,
                )
                message = context.getString(R.string.focus_saved)
            }
            repo.focus.clear()
        }
    }

    // Runs when the running timer reaches its end, whether it was on screen
    // the whole time or the app is just coming back after a long pause.
    LaunchedEffect(session, nowMs) {
        val active = session ?: return@LaunchedEffect
        if (FocusSessionLogic.isFinished(active, nowMs)) finishSession(active, auto = true)
    }

    DisposableEffect(running, paused, ambient) {
        var player: MediaPlayer? = null
        if (running && !paused && ambient == "TONE") {
            try {
                val uri = NotifHelper.soundUri(context, settings.notificationSoundUri, RingtoneManager.TYPE_NOTIFICATION)
                player = MediaPlayer.create(context, uri)?.apply {
                    isLooping = true
                    start()
                }
            } catch (e: Exception) {
                player = null
            }
        }
        onDispose {
            try {
                player?.stop()
                player?.release()
            } catch (e: Exception) {
                // Already stopped.
            }
        }
    }

    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(started) {
        view.keepScreenOn = started
        onDispose { view.keepScreenOn = false }
    }

    val immersive = started && !paused
    DisposableEffect(immersive) {
        val window = findActivity(view.context)?.window
        val controller = window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, view)
        }
        if (immersive) {
            controller?.systemBarsBehavior =
                androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {        ScreenHeader(title = stringResource(R.string.nav_focus))
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            item {
                AnimatedVisibility(
                    visible = !started,
                    enter = expandVertically(animationSpec = Motion.enter()) + fadeIn(animationSpec = Motion.enter()),
                    exit = shrinkVertically(animationSpec = Motion.exit()) + fadeOut(animationSpec = Motion.exit()),
                ) {
                    Column {
                        SectionTitle(stringResource(R.string.field_title))
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            AppChip(
                                text = stringResource(R.string.focus_none_task),
                                selected = selectedTaskId == 0L,
                                onClick = { selectedTaskId = 0L },
                            )
                            openTasks.forEach { task ->
                                Spacer(modifier = Modifier.width(8.dp))
                                AppChip(
                                    text = task.title,
                                    selected = selectedTaskId == task.id,
                                    onClick = { selectedTaskId = task.id },
                                )
                            }
                        }
                        if (selectedTaskId == 0L) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = customLabel,
                                onValueChange = { customLabel = it },
                                label = { Text(stringResource(R.string.focus_label_hint)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        SectionTitle(stringResource(R.string.focus_duration_label))
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf(5, 10, 15, 25, 45, 60, 90).forEachIndexed { index, value ->
                                if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                                AppChip(
                                    text = stringResource(R.string.rem_minutes, value).substringBefore(" "),
                                    selected = durationMinutes == value,
                                    onClick = { durationMinutes = value },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            AppChip(stringResource(R.string.focus_silent), ambient == "SILENT", { ambient = "SILENT" })
                            Spacer(modifier = Modifier.width(8.dp))
                            AppChip(stringResource(R.string.focus_tone), ambient == "TONE", { ambient = "TONE" })
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (immersive) {
                        FocusBreathingGlow(modifier = Modifier.size(320.dp))
                    }
                    FocusRing(
                        progress = progress,
                        remainingText = remainingText,
                        active = started,
                        paused = paused,
                        label = activeLabel,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            item {
                AnimatedVisibility(
                    visible = message.isNotEmpty(),
                    enter = expandVertically(animationSpec = Motion.enter()) + fadeIn(animationSpec = Motion.enter()),
                    exit = shrinkVertically(animationSpec = Motion.exit()) + fadeOut(animationSpec = Motion.exit()),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = ToIcons.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                if (endTonePlaying) {
                    OutlinedButton(
                        onClick = { stopEndTone() },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(imageVector = ToIcons.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.focus_stop_sound))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                if (!started) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress,
                            )
                            val label = selectedTitle ?: ""
                            val taskId = selectedTaskId
                            val minutes = durationMinutes
                            nowMs = System.currentTimeMillis()
                            message = ""
                            repo.appScope.launch {
                                repo.focus.start(taskId, label, minutes, System.currentTimeMillis())
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Icon(imageVector = ToIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.focus_start))
                    }
                } else {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress,
                            )
                            val active = session ?: return@Button
                            repo.appScope.launch {
                                if (active.paused) {
                                    repo.focus.resume(System.currentTimeMillis())
                                } else {
                                    repo.focus.pause(System.currentTimeMillis())
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        androidx.compose.animation.AnimatedContent(
                            targetState = paused,
                            transitionSpec = { swapThrough() },
                            label = "focusControl",
                        ) { isPaused ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isPaused) ToIcons.Play else ToIcons.Pause,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(if (isPaused) R.string.focus_resume else R.string.focus_pause))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(
                                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress,
                                )
                                session?.let { finishSession(it, auto = false) }
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(imageVector = ToIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.focus_finish))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = {
                            haptic.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress,
                            )
                            session?.let { cancelSession(it) }
                        }) {
                            Text(stringResource(R.string.focus_cancel_session), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(stringResource(R.string.focus_records))
                    Spacer(modifier = Modifier.weight(1f))
                    if (sessions.isNotEmpty()) {
                        Text(
                            text = sessions.size.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (sessions.isEmpty()) {
                    FocusEmptyState()
                }
            }
            itemsIndexed(sessions, key = { _, session -> "focus-${session.id}" }) { index, session ->
                val sessionDay = epochToDay(session.finishedAtEpochMs)
                val previousDay = sessions.getOrNull(index - 1)?.let { epochToDay(it.finishedAtEpochMs) }
                if (sessionDay != previousDay) {
                    Text(
                        text = formatDate(sessionDay),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(
                            start = 4.dp,
                            top = if (index == 0) 0.dp else 12.dp,
                            bottom = 6.dp,
                        ),
                    )
                }
                FocusRecordCard(
                    session = session,
                    onDelete = { scope.launch { repo.deleteFocusSession(session.id) } },
                    modifier = Modifier.animateItem(placementSpec = Motion.ListPlacement),
                )
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun FocusRing(
    progress: Float,
    remainingText: String,
    active: Boolean,
    paused: Boolean,
    label: String?,
    modifier: Modifier = Modifier,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = androidx.compose.animation.core.tween(Motion.Slow, easing = Motion.StandardEasing),
        label = "focusRing",
    )
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier.size(260.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawCircle(
                color = track.copy(alpha = 0.35f),
                radius = (size.minDimension - stroke * 4f) / 2f,
            )
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
            )
            if (animated > 0.001f) {
                drawArc(
                    brush = androidx.compose.ui.graphics.Brush.sweepGradient(
                        listOf(primary, secondary, primary),
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        stroke,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    ),
                )
                val angle = Math.toRadians((-90f + 360f * animated).toDouble())
                val radius = arcSize.width / 2f
                val tip = androidx.compose.ui.geometry.Offset(
                    center.x + radius * kotlin.math.cos(angle).toFloat(),
                    center.y + radius * kotlin.math.sin(angle).toFloat(),
                )
                drawCircle(color = primary, radius = stroke / 2f, center = tip)
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp),
        ) {
            Text(
                text = remainingText,
                style = (if (remainingText.length > 5) {
                    MaterialTheme.typography.headlineLarge
                } else {
                    MaterialTheme.typography.displaySmall
                }).copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = primary,
                maxLines = 1,
            )
            if (active) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(if (paused) R.string.focus_pause else R.string.focus_in_progress),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!label.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusEmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = ToIcons.Clock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.focus_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FocusRecordCard(
    session: com.tolist.app.data.FocusSessionEntity,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val completed = session.completed
    Card(
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (completed) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ToIcons.Clock,
                    contentDescription = null,
                    tint = if (completed) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.label.ifBlank { stringResource(R.string.focus_none_task) },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatTimeOfDay(session.finishedAtEpochMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (completed) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = ToIcons.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formatElapsed(session.elapsedSeconds),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = ToIcons.Close,
                    contentDescription = stringResource(R.string.delete_word),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun formatTimeOfDay(epochMs: Long): String {
    val time = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalTime()
    return time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()))
}

private fun epochToDay(epochMs: Long): LocalDate =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()

private fun formatElapsed(seconds: Int): String =
    "%d:%02d".format(seconds / 60, seconds % 60)

@Composable
private fun FocusBreathingGlow(modifier: Modifier = Modifier) {
    val breath = if (rememberMotionEnabled()) {
        val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "focusBreath")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(
                    durationMillis = 2600,
                    easing = Motion.StandardEasing,
                ),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "focusBreathValue",
        )
        animated
    } else {
        0f
    }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val radius = size.minDimension * (0.52f + 0.10f * breath)
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.14f + 0.10f * breath),
                    secondary.copy(alpha = 0.07f + 0.05f * breath),
                    Color.Transparent,
                ),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}

private fun findActivity(context: android.content.Context): android.app.Activity? {
    var current: android.content.Context? = context
    while (current is android.content.ContextWrapper) {
        if (current is android.app.Activity) return current
        current = current.baseContext
    }
    return null
}

private fun formatCountdown(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
