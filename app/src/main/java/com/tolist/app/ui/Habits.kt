package com.tolist.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.tolist.app.R
import com.tolist.app.data.HabitEntity
import com.tolist.app.data.HabitLogEntity
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.HabitLogic
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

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
