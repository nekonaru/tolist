package com.tolist.app.ui

import android.content.Intent
import android.media.MediaPlayer
import android.media.RingtoneManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.HabitEntity
import com.tolist.app.data.HabitLogEntity
import com.tolist.app.data.NoteEntity
import com.tolist.app.data.TemplateEntity
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.HabitLogic
import com.tolist.app.domain.NoteChecklist
import com.tolist.app.reminder.NotifHelper
import com.tolist.app.reminder.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

val paletteColors: List<Long> = listOf(
    0xFF2563EB,
    0xFF7C3AED,
    0xFF059669,
    0xFFDC2626,
    0xFFD97706,
    0xFFDB2777,
    0xFF0891B2,
    0xFF475569,
)

private fun formatDateTime(epochMs: Long): String {
    val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), ZoneId.systemDefault())
    return dateTime.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))
}

@Composable
fun HabitsScreen(repo: ToListRepository) {
    val scope = rememberCoroutineScope()
    val habits by repo.habits.collectAsState(initial = emptyList())
    val logs by repo.habitLogs.collectAsState(initial = emptyList())
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<HabitEntity?>(null) }
    var detailHabitId by remember { mutableStateOf<Long?>(null) }
    var milestone by remember { mutableStateOf(0) }
    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val logsByHabit = remember(logs) { logs.groupBy { it.habitId } }

    val detailHabit = habits.firstOrNull { it.id == detailHabitId }
    if (detailHabit != null) {
        HabitDetailScreen(
            repo = repo,
            habit = detailHabit,
            logs = logsByHabit[detailHabit.id].orEmpty(),
            onBack = { detailHabitId = null },
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.nav_habits))
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (habits.isNotEmpty()) {
                item {
                    HabitHeatmap(logs = logs, color = habits.firstOrNull()?.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary)
                }
            }
            if (habits.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.habits_empty_title),
                        body = stringResource(R.string.habits_empty_body),
                        actionLabel = stringResource(R.string.add_habit),
                        onAction = {
                            editing = null
                            showDialog = true
                        },
                    )
                }
            }
            items(habits, key = { "habit-${it.id}" }) { habit ->
                val doneDays = logsByHabit[habit.id].orEmpty()
                    .filter { it.done }
                    .map { LocalDate.ofEpochDay(it.dateEpochDay) }
                    .toSet()
                val streak = HabitLogic.streak(doneDays, today)
                val weekCount = HabitLogic.countInWeek(doneDays, weekStart)
                val onToggle: (LocalDate) -> Unit = { day ->
                    reachedMilestone(doneDays, day, today)?.let { milestone = it }
                    scope.launch { repo.toggleHabitDay(habit.id, day.toEpochDay()) }
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { detailHabitId = habit.id },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(habit.colorHex.toComposeColor()),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = habit.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                editing = habit
                                showDialog = true
                            }) {
                                Icon(
                                    imageVector = ToIcons.Edit,
                                    contentDescription = stringResource(R.string.edit_habit),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.habit_streak, streak) + " - " +
                                "$weekCount/${habit.targetPerWeek} " + stringResource(R.string.habit_this_week),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (habit.targetPerWeek <= 0) 0f else {
                                    (weekCount.toFloat() / habit.targetPerWeek.toFloat()).coerceIn(0f, 1f)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        HabitWeekRow(
                            weekStart = weekStart,
                            today = today,
                            doneDays = doneDays,
                            color = habit.colorHex.toComposeColor(),
                            onToggle = onToggle,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onToggle(today) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                if (doneDays.contains(today)) stringResource(R.string.habit_done_today) + " ✓"
                                else stringResource(R.string.habit_done_today),
                            )
                        }
                    }
                }
            }
        }
        Button(
            onClick = {
                editing = null
                showDialog = true
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text("+ ${stringResource(R.string.add_habit)}") }
    }

    if (showDialog) {
        HabitEditDialog(
            repo = repo,
            habit = editing,
            onDismiss = { showDialog = false },
        )
    }
    if (milestone > 0) {
        HabitMilestoneDialog(streak = milestone, onDismiss = { milestone = 0 })
    }
}

@Composable
private fun HabitWeekRow(
    weekStart: LocalDate,
    today: LocalDate,
    doneDays: Set<LocalDate>,
    color: Color,
    onToggle: (LocalDate) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        (0..6).forEach { offset ->
            val day = weekStart.plusDays(offset.toLong())
            val done = doneDays.contains(day)
            val doneLabel = stringResource(R.string.habit_day_done, formatDate(day))
            val notDoneLabel = stringResource(R.string.habit_day_not_done, formatDate(day))
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 34.dp, minHeight = 34.dp)
                        .clip(CircleShape)
                        .background(
                            if (done) color
                            else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .border(
                            1.dp,
                            if (day == today) MaterialTheme.colorScheme.primary else Color.Transparent,
                            CircleShape,
                        )
                        .semantics {
                            contentDescription = if (done) {
                                doneLabel
                            } else {
                                notDoneLabel
                            }
                        }
                        .toggleable(
                            value = done,
                            role = Role.Checkbox,
                            onValueChange = { onToggle(day) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) {
                        Text(
                            text = "✓",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = weekdayShort(day.dayOfWeek).take(1),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HabitDetailScreen(
    repo: ToListRepository,
    habit: HabitEntity,
    logs: List<HabitLogEntity>,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val doneDays = remember(logs) {
        logs.filter { it.done }.map { LocalDate.ofEpochDay(it.dateEpochDay) }.toSet()
    }
    val color = habit.colorHex.toComposeColor()
    val currentStreak = HabitLogic.streak(doneDays, today)
    val bestStreak = HabitLogic.bestStreak(doneDays)
    val weekCount = HabitLogic.countInWeek(doneDays, weekStart)
    var milestone by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf(false) }

    fun toggleDay(day: LocalDate) {
        reachedMilestone(doneDays, day, today)?.let { milestone = it }
        scope.launch { repo.toggleHabitDay(habit.id, day.toEpochDay()) }
    }

    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = habit.name,
            onBack = onBack,
            trailing = {
                TextButton(onClick = { editing = true }) {
                    Icon(
                        imageVector = ToIcons.Edit,
                        contentDescription = stringResource(R.string.edit_habit),
                    )
                }
            },
        )
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp)) {
                        HabitStat(
                            value = doneDays.size.toString(),
                            label = stringResource(R.string.habit_detail_total),
                            modifier = Modifier.weight(1f),
                        )
                        HabitStat(
                            value = currentStreak.toString(),
                            label = stringResource(R.string.habit_detail_current),
                            modifier = Modifier.weight(1f),
                        )
                        HabitStat(
                            value = bestStreak.toString(),
                            label = stringResource(R.string.habit_detail_best),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(color),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.habit_detail_week),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "$weekCount/${habit.targetPerWeek}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = color,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (habit.targetPerWeek <= 0) 0f else {
                                    (weekCount.toFloat() / habit.targetPerWeek.toFloat()).coerceIn(0f, 1f)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            color = color,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        HabitWeekRow(
                            weekStart = weekStart,
                            today = today,
                            doneDays = doneDays,
                            color = color,
                            onToggle = ::toggleDay,
                        )
                    }
                }
            }
            item {
                HabitYearHeatmap(doneDays = doneDays, color = color)
            }
        }
    }

    if (editing) {
        HabitEditDialog(repo = repo, habit = habit, onDismiss = { editing = false })
    }
    if (milestone > 0) {
        HabitMilestoneDialog(streak = milestone, onDismiss = { milestone = 0 })
    }
}

@Composable
private fun HabitStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HabitYearHeatmap(doneDays: Set<LocalDate>, color: Color) {
    val today = LocalDate.now()
    val weeks = 53
    val start = today.minusDays((weeks * 7 - 1).toLong()).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.habit_year_detail_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
            ) {
                val gap = 2.5.dp.toPx()
                val cell = ((size.width - gap * (weeks - 1)) / weeks).coerceAtMost((size.height - gap * 6) / 7f)
                for (week in 0 until weeks) {
                    for (day in 0 until 7) {
                        val date = start.plusDays((week * 7 + day).toLong())
                        if (date.isAfter(today)) continue
                        drawRoundRect(
                            color = if (doneDays.contains(date)) color else emptyColor,
                            topLeft = androidx.compose.ui.geometry.Offset(week * (cell + gap), day * (cell + gap)),
                            size = androidx.compose.ui.geometry.Size(cell, cell),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(cell * 0.25f),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.habit_year_detail_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val milestoneStreaks = setOf(7, 30, 100)

private fun reachedMilestone(doneDays: Set<LocalDate>, day: LocalDate, today: LocalDate): Int? {
    if (day in doneDays) return null
    return HabitLogic.streak(doneDays + day, today).takeIf { it in milestoneStreaks }
}

@Composable
private fun HabitMilestoneDialog(streak: Int, onDismiss: () -> Unit) {
    val scale = remember { Animatable(0.5f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(streak) {
        launch { fade.animateTo(1f, androidx.compose.animation.core.tween(Motion.Medium)) }
        scale.animateTo(1f, Motion.BouncySpring)
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = fade.value
            },
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 96.dp, minHeight = 96.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 72.dp, minHeight = 72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = streak.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Icon(
                        imageVector = ToIcons.Sparkles,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopEnd).size(26.dp),
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.habit_milestone_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.habit_milestone_body, streak),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onDismiss) { Text(stringResource(R.string.habit_milestone_keep)) }
            }
        }
    }
}

@Composable
private fun HabitHeatmap(logs: List<com.tolist.app.data.HabitLogEntity>, color: Color) {
    val today = LocalDate.now()
    val weeks = 20
    val start = today.minusDays((weeks * 7 - 1).toLong()).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val counts = remember(logs) {
        logs.filter { it.done }.groupBy { it.dateEpochDay }.mapValues { entry -> entry.value.distinctBy { it.habitId }.size }
    }
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.habit_year_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
            ) {
                val gap = 3.dp.toPx()
                val cell = ((size.width - gap * (weeks - 1)) / weeks).coerceAtMost((size.height - gap * 6) / 7f)
                for (week in 0 until weeks) {
                    for (day in 0 until 7) {
                        val date = start.plusDays((week * 7 + day).toLong())
                        if (date.isAfter(today)) continue
                        val count = counts[date.toEpochDay()] ?: 0
                        val alpha = when {
                            count <= 0 -> 0f
                            count == 1 -> 0.35f
                            count == 2 -> 0.6f
                            else -> 1f
                        }
                        drawRoundRect(
                            color = if (alpha == 0f) emptyColor else color.copy(alpha = alpha),
                            topLeft = androidx.compose.ui.geometry.Offset(week * (cell + gap), day * (cell + gap)),
                            size = androidx.compose.ui.geometry.Size(cell, cell),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(cell * 0.25f),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.habit_year_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HabitEditDialog(repo: ToListRepository, habit: HabitEntity?, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember(habit?.id) { mutableStateOf(habit?.name ?: "") }
    var target by remember(habit?.id) { mutableIntStateOf(habit?.targetPerWeek ?: 7) }
    var color by remember(habit?.id) { mutableLongStateOf(habit?.colorHex ?: paletteColors[0]) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (habit == null) R.string.new_habit else R.string.edit_habit)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.habit_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(stringResource(R.string.habit_target), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    (1..7).forEachIndexed { index, value ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = value.toString(),
                            selected = target == value,
                            onClick = { target = value },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(stringResource(R.string.category_color_label), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    paletteColors.forEachIndexed { index, colorValue ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorValue.toComposeColor())
                                .border(
                                    if (color == colorValue) 3.dp else 0.dp,
                                    MaterialTheme.colorScheme.onSurface,
                                    CircleShape,
                                )
                                .clickable { color = colorValue },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = name.trim()
                    if (clean.isNotEmpty()) {
                        scope.launch {
                            repo.saveHabit(
                                HabitEntity(
                                    id = habit?.id ?: 0,
                                    name = clean,
                                    colorHex = color,
                                    targetPerWeek = target,
                                    createdAtEpochMs = habit?.createdAtEpochMs ?: 0,
                                ),
                            )
                            onDismiss()
                        }
                    }
                },
            ) { Text(stringResource(R.string.save_word)) }
        },
        dismissButton = {
            Row {
                if (habit != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_word)) }
            }
        },
    )
    if (confirmDelete && habit != null) {
        ConfirmDialog(
            title = stringResource(R.string.delete_habit_confirm_title),
            body = stringResource(R.string.delete_habit_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = {
                scope.launch {
                    repo.deleteHabit(habit)
                    onDismiss()
                }
                confirmDelete = false
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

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

@Composable
fun PerfectDayScreen(repo: ToListRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    var morningText by remember { mutableStateOf("") }
    var eveningText by remember { mutableStateOf("") }
    LaunchedEffect(today) { repo.ensureRoutineFor(today) }
    val items by repo.routineFor(today.toEpochDay()).collectAsState(initial = emptyList())
    val morning = items.filter { it.phase == "MORNING" }
    val evening = items.filter { it.phase == "EVENING" }

    fun shareSummary() {
        val morningDone = morning.count { it.done }
        val eveningDone = evening.count { it.done }
        val builder = StringBuilder()
        builder.append("tolist - ").append(formatDate(today)).append("\n")
        builder.append(context.getString(R.string.perfect_morning))
            .append(" (").append(morningDone).append("/").append(morning.size).append(")\n")
        morning.forEach { item ->
            builder.append(if (item.done) "- [x] " else "- [ ] ").append(item.title).append("\n")
        }
        builder.append(context.getString(R.string.perfect_evening))
            .append(" (").append(eveningDone).append("/").append(evening.size).append(")\n")
        evening.forEach { item ->
            builder.append(if (item.done) "- [x] " else "- [ ] ").append(item.title).append("\n")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, builder.toString())
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_day)))
    }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            ScreenHeader(title = stringResource(R.string.perfect_day_title))
            Row(modifier = Modifier.padding(bottom = 6.dp)) {
                Text(
                    text = formatDate(today),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = { shareSummary() }) { Text(stringResource(R.string.share_day)) }
            }
            Spacer(modifier = Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.perfect_morning))
            Spacer(modifier = Modifier.height(8.dp))
        }
        items(morning, key = { "morning-${it.id}" }) { item ->
            RoutineRow(
                title = item.title,
                done = item.done,
                onToggle = { scope.launch { repo.setRoutineDone(item, !item.done) } },
                onDelete = { scope.launch { repo.deleteRoutineItem(item) } },
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = morningText,
                    onValueChange = { morningText = it },
                    placeholder = { Text(stringResource(R.string.routine_add_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = {
                    scope.launch { repo.addRoutineItem(today, "MORNING", morningText) }
                    morningText = ""
                }) { Text(stringResource(R.string.add_word)) }
            }
            Spacer(modifier = Modifier.height(18.dp))
            SectionTitle(stringResource(R.string.perfect_evening))
            Spacer(modifier = Modifier.height(8.dp))
        }
        items(evening, key = { "evening-${it.id}" }) { item ->
            RoutineRow(
                title = item.title,
                done = item.done,
                onToggle = { scope.launch { repo.setRoutineDone(item, !item.done) } },
                onDelete = { scope.launch { repo.deleteRoutineItem(item) } },
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = eveningText,
                    onValueChange = { eveningText = it },
                    placeholder = { Text(stringResource(R.string.routine_add_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = {
                    scope.launch { repo.addRoutineItem(today, "EVENING", eveningText) }
                    eveningText = ""
                }) { Text(stringResource(R.string.add_word)) }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RoutineRow(title: String, done: Boolean, onToggle: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleCheck(completed = done, color = MaterialTheme.colorScheme.primary, onClick = onToggle, label = title)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        TextButton(onClick = onDelete) {
            Icon(
                imageVector = ToIcons.Close,
                contentDescription = stringResource(R.string.delete_word),
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
fun NotesScreen(repo: ToListRepository, onOpenNote: (Long) -> Unit) {
    val notes by repo.notes.collectAsState(initial = emptyList())
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.notes_title))
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (notes.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.notes_empty_title),
                        body = stringResource(R.string.notes_empty_body),
                    )
                }
            }
            val pinned = notes.filter { it.pinned }
            if (pinned.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.pinned_word),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
                    )
                }
                items(pinned, key = { "pinned-${it.id}" }) { note ->
                    NoteCard(note = note, onClick = { onOpenNote(note.id) })
                }
            }
            items(notes.filter { !it.pinned }, key = { "note-${it.id}" }) { note ->
                NoteCard(note = note, onClick = { onOpenNote(note.id) })
            }
        }
        Button(
            onClick = { onOpenNote(0L) },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text("+ ${stringResource(R.string.add_note)}") }
    }
}

@Composable
private fun NoteCard(note: NoteEntity, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = note.colorHex.toComposeColor()),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = note.title.ifBlank { stringResource(R.string.notes_title) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = Color(0xFF111827),
            )
            if (note.body.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = Color(0xFF374151),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatDateTime(note.updatedAtEpochMs),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF6B7280),
            )
        }
    }
}

@Composable
fun NoteEditorScreen(repo: ToListRepository, noteId: Long, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var existingState by remember(noteId) { mutableStateOf<NoteEntity?>(null) }
    LaunchedEffect(noteId) {
        existingState = if (noteId > 0) repo.noteById(noteId).first() else null
    }
    var initialized by remember(noteId) { mutableStateOf(false) }
    var title by remember(noteId) { mutableStateOf("") }
    var body by remember(noteId) { mutableStateOf("") }
    var pinned by remember(noteId) { mutableStateOf(false) }
    var color by remember(noteId) { mutableLongStateOf(0xFFFFF3C4) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(existingState) {
        val loaded = existingState
        if (loaded != null && !initialized) {
            title = loaded.title
            body = loaded.body
            pinned = loaded.pinned
            color = loaded.colorHex
            initialized = true
        }
    }

    val noteColors = listOf(
        0xFFFFF3C4,
        0xFFFFE4EC,
        0xFFE0F2FE,
        0xFFDCFCE7,
        0xFFFFFFFF,
        0xFFFDE68A,
    )

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(if (noteId > 0) R.string.note_edit_title else R.string.note_new_title),
            onBack = onBack,
        )
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.note_title_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    placeholder = { Text(stringResource(R.string.note_body_hint)) },
                    minLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                val checklist = remember(body) { NoteChecklist.parse(body) }
                if (checklist.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.note_checklist_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    checklist.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .toggleable(
                                    value = item.done,
                                    role = Role.Checkbox,
                                    onValueChange = { body = NoteChecklist.toggle(body, item.lineIndex) },
                                )
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (item.done) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    )
                                    .border(
                                        1.5.dp,
                                        if (item.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(6.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (item.done) {
                                    Icon(
                                        imageVector = ToIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (item.done) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.category_color_label), style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(12.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        noteColors.forEachIndexed { index, colorValue ->
                            if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colorValue.toComposeColor())
                                    .border(
                                        if (color == colorValue) 3.dp else 1.dp,
                                        if (color == colorValue) MaterialTheme.colorScheme.primary else Color(0xFFCBD5E1),
                                        CircleShape,
                                    )
                                    .clickable { color = colorValue },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                AppChip(
                    text = stringResource(R.string.pinned_word),
                    selected = pinned,
                    onClick = { pinned = !pinned },
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val existing = existingState
            if (existing != null) {
                TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onBack) { Text(stringResource(R.string.cancel_word)) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = !(noteId > 0 && existingState == null),
                onClick = {
                if (title.isBlank() && body.isBlank() && noteId == 0L) {
                    onBack()
                    return@Button
                }
                scope.launch {
                    repo.saveNote(
                        NoteEntity(
                            id = existing?.id ?: 0,
                            title = title.trim(),
                            body = body.trim(),
                            pinned = pinned,
                            colorHex = color,
                            createdAtEpochMs = existing?.createdAtEpochMs ?: 0,
                            updatedAtEpochMs = 0,
                        ),
                    )
                    onBack()
                }
            }) { Text(stringResource(R.string.save_word)) }
        }
    }

    if (confirmDelete) {
        val existing = existingState
        if (existing != null) {
            ConfirmDialog(
                title = stringResource(R.string.delete_note_confirm_title),
                body = stringResource(R.string.delete_note_confirm_body),
                confirmLabel = stringResource(R.string.delete_word),
                onConfirm = {
                    scope.launch {
                        repo.deleteNote(existing.id)
                        onBack()
                    }
                    confirmDelete = false
                },
                onDismiss = { confirmDelete = false },
            )
        }
    }
}

@Composable
fun TemplatesScreen(
    repo: ToListRepository,
    onOpenEditor: (Long) -> Unit,
    onApply: (TemplateEntity) -> Unit,
) {
    val templates by repo.templates.collectAsState(initial = emptyList())
    val categories by repo.categories.collectAsState(initial = emptyList())
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.templates_title))
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (templates.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.templates_empty_title),
                        body = stringResource(R.string.templates_empty_body),
                    )
                }
            }
            items(templates, key = { "tpl-${it.id}" }) { template ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = template.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onOpenEditor(template.id) }) {
                                Icon(
                                    imageVector = ToIcons.Edit,
                                    contentDescription = stringResource(R.string.edit_template),
                                )
                            }
                        }
                        if (template.notes.isNotBlank()) {
                            Text(
                                text = template.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = listOfNotNull(
                                categoryById[template.categoryId]?.name,
                                priorityLabel(template.priority),
                                if (template.repeatType != "NONE") repeatLabel(template.repeatType, template.repeatWeekdays) else null,
                            ).joinToString(" - "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { onApply(template) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.use_template))
                        }
                    }
                }
            }
        }
        Button(
            onClick = { onOpenEditor(0L) },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text("+ ${stringResource(R.string.new_template)}") }
    }
}

@Composable
fun TemplateEditorScreen(repo: ToListRepository, templateId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val categories by repo.categories.collectAsState(initial = emptyList())
    var existingState by remember(templateId) { mutableStateOf<TemplateEntity?>(null) }
    LaunchedEffect(templateId) {
        existingState = if (templateId > 0) repo.database().templateDao().getById(templateId) else null
    }
    var initialized by remember(templateId) { mutableStateOf(false) }
    var title by remember(templateId) { mutableStateOf("") }
    var notes by remember(templateId) { mutableStateOf("") }
    var categoryId by remember(templateId) { mutableLongStateOf(0L) }
    var priority by remember(templateId) { mutableIntStateOf(1) }
    var reminder by remember(templateId) { mutableIntStateOf(-1) }
    var repeatType by remember(templateId) { mutableStateOf("NONE") }
    var subtasksText by remember(templateId) { mutableStateOf("") }
    var errorText by remember(templateId) { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(existingState) {
        val loaded = existingState
        if (loaded != null && !initialized) {
            title = loaded.title
            notes = loaded.notes
            categoryId = loaded.categoryId
            priority = loaded.priority
            reminder = loaded.reminderMinutesBefore
            repeatType = loaded.repeatType
            subtasksText = loaded.subtaskTitles
            initialized = true
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(if (templateId > 0) R.string.edit_template else R.string.new_template),
            onBack = onBack,
        )
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorText.isNotEmpty()) {
                    Text(
                        text = errorText,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.field_notes)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.field_category))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    AppChip(stringResource(R.string.none_word), categoryId == 0L, { categoryId = 0L })
                    categories.forEach { category ->
                        Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = category.name,
                            selected = categoryId == category.id,
                            onClick = { categoryId = category.id },
                            dotColor = category.colorHex.toComposeColor(),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.field_priority))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(0, 1, 2, 3).forEachIndexed { index, value ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        AppChip(priorityLabel(value), priority == value, { priority = value }, dotColor = priorityColor(value))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.field_reminder))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(-1, 0, 5, 10, 15, 30, 60, 1440).forEachIndexed { index, value ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        AppChip(reminderLabel(value), reminder == value, { reminder = value })
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.field_repeat))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY").forEachIndexed { index, value ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        AppChip(repeatLabel(value, 0), repeatType == value, { repeatType = value })
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.field_subtasks))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = subtasksText,
                    onValueChange = { subtasksText = it },
                    placeholder = { Text(stringResource(R.string.template_subtasks_hint)) },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val existing = existingState
            if (existing != null) {
                TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onBack) { Text(stringResource(R.string.cancel_word)) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = !(templateId > 0 && existingState == null),
                onClick = {
                    if (title.isBlank()) {
                        errorText = context.getString(R.string.title_required)
                        return@Button
                    }
                    scope.launch {
                        repo.saveTemplate(
                            TemplateEntity(
                                id = existing?.id ?: 0,
                                title = title.trim(),
                                notes = notes.trim(),
                                categoryId = categoryId,
                                priority = priority,
                                reminderMinutesBefore = reminder,
                                repeatType = repeatType,
                                repeatInterval = existing?.repeatInterval ?: 1,
                                repeatWeekdays = existing?.repeatWeekdays ?: 0,
                                subtaskTitles = subtasksText.trim(),
                            ),
                        )
                        onBack()
                    }
                },
            ) { Text(stringResource(R.string.save_word)) }
        }
    }

    if (confirmDelete) {
        val existing = existingState
        if (existing != null) {
            ConfirmDialog(
                title = stringResource(R.string.delete_template_confirm_title),
                body = stringResource(R.string.delete_template_confirm_body),
                confirmLabel = stringResource(R.string.delete_word),
                onConfirm = {
                    scope.launch {
                        repo.deleteTemplate(existing.id)
                        onBack()
                    }
                    confirmDelete = false
                },
                onDismiss = { confirmDelete = false },
            )
        }
    }
}

@Composable
fun CategoriesScreen(repo: ToListRepository) {
    val scope = rememberCoroutineScope()
    val categories by repo.categories.collectAsState(initial = emptyList())
    val tasks by repo.tasks.collectAsState(initial = emptyList())
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.categories_title))
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            items(categories, key = { "cat-${it.id}" }) { category ->
                val count = tasks.count { it.categoryId == category.id }
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable {
                        editing = category
                        showDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(category.colorHex.toComposeColor()),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.category_tasks_count, count),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Button(
            onClick = {
                editing = null
                showDialog = true
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text("+ ${stringResource(R.string.add_category)}") }
    }

    if (showDialog) {
        CategoryEditDialog(
            repo = repo,
            category = editing,
            sortOrder = categories.size,
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
private fun CategoryEditDialog(
    repo: ToListRepository,
    category: CategoryEntity?,
    sortOrder: Int,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember(category?.id) { mutableStateOf(category?.name ?: "") }
    var color by remember(category?.id) { mutableLongStateOf(category?.colorHex ?: paletteColors[0]) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (category == null) R.string.new_category else R.string.edit_category)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.category_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(stringResource(R.string.category_color_label), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    paletteColors.forEachIndexed { index, colorValue ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colorValue.toComposeColor())
                                .border(
                                    if (color == colorValue) 3.dp else 0.dp,
                                    MaterialTheme.colorScheme.onSurface,
                                    CircleShape,
                                )
                                .clickable { color = colorValue },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = name.trim()
                    if (clean.isNotEmpty()) {
                        scope.launch {
                            repo.saveCategory(
                                CategoryEntity(
                                    id = category?.id ?: 0,
                                    name = clean,
                                    colorHex = color,
                                    sortOrder = category?.sortOrder ?: sortOrder,
                                ),
                            )
                            onDismiss()
                        }
                    }
                },
            ) { Text(stringResource(R.string.save_word)) }
        },
        dismissButton = {
            Row {
                if (category != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_word)) }
            }
        },
    )
    if (confirmDelete && category != null) {
        ConfirmDialog(
            title = stringResource(R.string.delete_category_confirm_title),
            body = stringResource(R.string.delete_category_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = {
                scope.launch {
                    repo.deleteCategory(category)
                    onDismiss()
                }
                confirmDelete = false
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
