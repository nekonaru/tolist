package com.tolist.app.ui

import android.media.MediaPlayer
import android.media.RingtoneManager
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.ToListRepository
import com.tolist.app.reminder.NotifHelper
import com.tolist.app.reminder.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FocusScreen(
    repo: ToListRepository,
    settings: AppSettings,
    initialTaskId: Long,
    initialLabel: String,
    onConsumeInitial: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tasks by repo.tasks.collectAsState(initial = emptyList())
    val sessions by repo.focusSessions.collectAsState(initial = emptyList())
    val openTasks = tasks.filter { !it.completed }

    var selectedTaskId by rememberSaveable { mutableLongStateOf(0L) }
    var customLabel by rememberSaveable { mutableStateOf("") }
    var durationMinutes by rememberSaveable { mutableIntStateOf(25) }
    var ambient by rememberSaveable { mutableStateOf("SILENT") }
    var running by rememberSaveable { mutableStateOf(false) }
    var paused by rememberSaveable { mutableStateOf(false) }
    var started by rememberSaveable { mutableStateOf(false) }
    var endAtMs by rememberSaveable { mutableLongStateOf(0L) }
    var remainingMs by rememberSaveable { mutableLongStateOf(25L * 60_000L) }
    var plannedMinutes by rememberSaveable { mutableIntStateOf(25) }
    var startedAtMs by rememberSaveable { mutableLongStateOf(0L) }
    var message by remember { mutableStateOf("") }
    var endRingtone by remember { mutableStateOf<android.media.Ringtone?>(null) }

    LaunchedEffect(initialTaskId, initialLabel) {
        if (initialTaskId > 0L && selectedTaskId != initialTaskId) {
            selectedTaskId = initialTaskId
            customLabel = initialLabel
            onConsumeInitial()
        }
    }

    LaunchedEffect(durationMinutes, started) {
        if (!started) remainingMs = durationMinutes.toLong() * 60_000L
    }

    val selectedTitle = openTasks.firstOrNull { it.id == selectedTaskId }?.title
        ?: customLabel.trim().ifBlank { null }

    fun currentLabel(): String = selectedTitle ?: ""

    fun finishSession(auto: Boolean) {
        ReminderScheduler.cancelFocus(context)
        val now = System.currentTimeMillis()
        val plannedSeconds = plannedMinutes * 60
        val elapsedSeconds = if (auto) plannedSeconds else {
            (plannedSeconds - (remainingMs / 1000L).toInt()).coerceIn(0, plannedSeconds)
        }
        val label = currentLabel()
        scope.launch {
            repo.insertFocusSession(
                com.tolist.app.data.FocusSessionEntity(
                    label = label,
                    plannedMinutes = plannedMinutes,
                    elapsedSeconds = elapsedSeconds,
                    startedAtEpochMs = startedAtMs,
                    finishedAtEpochMs = now,
                    completed = auto,
                ),
            )
            message = context.getString(R.string.focus_saved)
        }
        val uri = NotifHelper.soundUri(context, settings.alarmSoundUri, RingtoneManager.TYPE_ALARM)
        try {
            endRingtone?.stop()
        } catch (e: Exception) {
            // Already stopped.
        }
        try {
            endRingtone = RingtoneManager.getRingtone(context, uri)?.also { it.play() }
        } catch (e: Exception) {
            // No sound available.
        }
        running = false
        paused = false
        started = false
        remainingMs = durationMinutes.toLong() * 60_000L
    }

    fun cancelSession() {
        ReminderScheduler.cancelFocus(context)
        val plannedSeconds = plannedMinutes * 60
        val elapsedSeconds = (plannedSeconds - (remainingMs / 1000L).toInt()).coerceAtLeast(0)
        if (elapsedSeconds > 15) {
            val label = currentLabel()
            val startedSnapshot = startedAtMs
            scope.launch {
                repo.insertFocusSession(
                    com.tolist.app.data.FocusSessionEntity(
                        label = label,
                        plannedMinutes = plannedMinutes,
                        elapsedSeconds = elapsedSeconds,
                        startedAtEpochMs = startedSnapshot,
                        finishedAtEpochMs = System.currentTimeMillis(),
                        completed = false,
                    ),
                )
                message = context.getString(R.string.focus_saved)
            }
        }
        running = false
        paused = false
        started = false
        remainingMs = durationMinutes.toLong() * 60_000L
    }

    LaunchedEffect(running, paused) {
        while (running && !paused) {
            val left = endAtMs - System.currentTimeMillis()
            remainingMs = left.coerceAtLeast(0L)
            if (left <= 0L) {
                finishSession(auto = true)
                break
            }
            delay(200L)
        }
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

    val totalMs = (plannedMinutes.toLong() * 60_000L).coerceAtLeast(1L)
    val progress = if (started) {
        (1f - remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val remainingText = formatCountdown(remainingMs)

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.nav_focus))
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                SectionTitle(stringResource(R.string.field_title))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    AppChip(
                        text = stringResource(R.string.focus_none_task),
                        selected = selectedTaskId == 0L,
                        onClick = { if (!started) selectedTaskId = 0L },
                    )
                    openTasks.forEach { task ->
                        Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = task.title,
                            selected = selectedTaskId == task.id,
                            onClick = { if (!started) selectedTaskId = task.id },
                        )
                    }
                }
                if (selectedTaskId == 0L) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customLabel,
                        onValueChange = { if (!started) customLabel = it },
                        label = { Text(stringResource(R.string.focus_label_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.focus_duration_label))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(5, 10, 15, 25, 45, 60, 90).forEachIndexed { index, value ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = stringResource(R.string.rem_minutes, value).substringBefore(" "),
                            selected = durationMinutes == value,
                            onClick = { if (!started) durationMinutes = value },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    AppChip(stringResource(R.string.focus_silent), ambient == "SILENT", { ambient = "SILENT" })
                    Spacer(modifier = Modifier.width(8.dp))
                    AppChip(stringResource(R.string.focus_tone), ambient == "TONE", { ambient = "TONE" })
                }
                Spacer(modifier = Modifier.height(22.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (immersive) {
                        FocusBreathingGlow(modifier = Modifier.size(300.dp))
                    }
                    FocusRing(
                        progress = progress,
                        remainingText = remainingText,
                        active = started,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (message.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(16.dp))

                if (!started) {
                    Button(
                        onClick = {
                            plannedMinutes = durationMinutes
                            startedAtMs = System.currentTimeMillis()
                            endAtMs = startedAtMs + durationMinutes.toLong() * 60_000L
                            remainingMs = durationMinutes.toLong() * 60_000L
                            started = true
                            running = true
                            paused = false
                            message = ""
                            ReminderScheduler.scheduleFocusEnd(context, endAtMs, currentLabel(), plannedMinutes, startedAtMs)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.focus_start)) }
                } else {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (paused) {
                                    endAtMs = System.currentTimeMillis() + remainingMs
                                    paused = false
                                    running = true
                                    ReminderScheduler.scheduleFocusEnd(context, endAtMs, currentLabel(), plannedMinutes, startedAtMs)
                                } else {
                                    ReminderScheduler.cancelFocus(context)
                                    paused = true
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(if (paused) R.string.focus_resume else R.string.focus_pause))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OutlinedButton(
                            onClick = { finishSession(auto = false) },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.focus_finish)) }
                        Spacer(modifier = Modifier.width(10.dp))
                        TextButton(onClick = { cancelSession() }) {
                            Text(stringResource(R.string.focus_cancel_session), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
                SectionTitle(stringResource(R.string.focus_records))
                Spacer(modifier = Modifier.height(8.dp))
                if (sessions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.focus_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
            }
            items(sessions, key = { "focus-${it.id}" }) { session ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.label.ifBlank { stringResource(R.string.focus_none_task) },
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatDateTime(session.finishedAtEpochMs) + " - " +
                                    "${session.elapsedSeconds / 60}:${(session.elapsedSeconds % 60).toString().padStart(2, '0')}" +
                                    if (session.completed) " ✓" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { scope.launch { repo.deleteFocusSession(session.id) } }) {
                            androidx.compose.material3.Icon(
                                imageVector = ToIcons.Close,
                                contentDescription = stringResource(R.string.delete_word),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusRing(progress: Float, remainingText: String, active: Boolean, modifier: Modifier = Modifier) {
    val animated by androidx.compose.animation.core.animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = androidx.compose.animation.core.tween(Motion.Slow, easing = Motion.StandardEasing),
        label = "focusRing",
    )
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier.defaultMinSize(minWidth = 240.dp, minHeight = 240.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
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
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = remainingText,
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = primary,
                maxLines = 1,
            )
            if (active) {
                Text(
                    text = stringResource(R.string.focus_in_progress),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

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
