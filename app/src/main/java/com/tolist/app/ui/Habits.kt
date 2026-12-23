package com.tolist.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    val habits by repo.habits.collectAsStateWithLifecycle(initialValue = emptyList())
    val logs by repo.habitLogs.collectAsStateWithLifecycle(initialValue = emptyList())
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<HabitEntity?>(null) }
    var detailHabitId by remember { mutableStateOf<Long?>(null) }
    var milestone by remember { mutableStateOf<StreakMilestone?>(null) }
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
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        ) {
            if (habits.isNotEmpty()) {
                item {
                    HabitHeatmap(color = MaterialTheme.colorScheme.primary, logs = logs)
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
                val streak = HabitLogic.streak(doneDays, today, habit.targetPerWeek)
                val weekCount = HabitLogic.countInWeek(doneDays, weekStart)
                val color = habit.colorHex.toComposeColor()
                val onToggle: (LocalDate) -> Unit = { day ->
                    reachedMilestone(doneDays, day, today, habit.targetPerWeek)?.let { milestone = it }
                    scope.launch { repo.toggleHabitDay(habit.id, day.toEpochDay()) }
                }
                HabitCard(
                    modifier = Modifier.animateItem(placementSpec = Motion.ListPlacement),
                    habit = habit,
                    color = color,
                    streak = streak,
                    weekCount = weekCount,
                    weekStart = weekStart,
                    today = today,
                    doneDays = doneDays,
                    onOpen = { detailHabitId = habit.id },
                    onEdit = {
                        editing = habit
                        showDialog = true
                    },
                    onToggle = onToggle,
                )
            }
            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
        if (habits.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Column {
                    HorizontalDivider()
                    Button(
                        onClick = {
                            editing = null
                            showDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Icon(imageVector = ToIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.add_habit))
                    }
                }
            }
        }
    }

    if (showDialog) {
        HabitEditDialog(
            repo = repo,
            habit = editing,
            onDismiss = { showDialog = false },
        )
    }
    milestone?.let { reached ->
        HabitMilestoneDialog(milestone = reached, onDismiss = { milestone = null })
    }
}

@Composable
private fun HabitCard(
    habit: HabitEntity,
    color: Color,
    streak: Int,
    weekCount: Int,
    weekStart: LocalDate,
    today: LocalDate,
    doneDays: Set<LocalDate>,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onToggle: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val doneToday = doneDays.contains(today)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .pressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onOpen,
            ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = ToIcons.Edit,
                        contentDescription = stringResource(R.string.edit_habit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (habit.targetPerWeek in 1..6) R.string.habit_streak_weeks else R.string.habit_streak,
                        streak,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "$weekCount/${habit.targetPerWeek} " + stringResource(R.string.habit_this_week),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            HabitProgress(
                fraction = if (habit.targetPerWeek <= 0) {
                    0f
                } else {
                    (weekCount.toFloat() / habit.targetPerWeek.toFloat()).coerceIn(0f, 1f)
                },
                color = color,
            )
            Spacer(modifier = Modifier.height(8.dp))
            HabitWeekRow(
                weekStart = weekStart,
                today = today,
                doneDays = doneDays,
                color = color,
                onToggle = onToggle,
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (doneToday) {
                FilledTonalButton(
                    onClick = { onToggle(today) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = ToIcons.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.habit_done_today))
                }
            } else {
                OutlinedButton(
                    onClick = { onToggle(today) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = ToIcons.Plus,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.habit_done_today))
                }
            }
        }
    }
}

@Composable
private fun HabitProgress(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = androidx.compose.animation.core.tween(Motion.Slow, easing = Motion.StandardEasing),
        label = "habitProgress",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.15f))
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(animated, 0f..1f) },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}

/** Picks dark or white ink for a check drawn on a habit color. */
private fun contentOn(color: Color): Color {
    val luminance = color.luminance()
    val whiteContrast = 1.05f / (luminance + 0.05f)
    return if (whiteContrast >= 3f) Color.White else Color(0xFF111827)
}

@Composable
private fun HabitWeekRow(
    weekStart: LocalDate,
    today: LocalDate,
    doneDays: Set<LocalDate>,
    color: Color,
    onToggle: (LocalDate) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(modifier = Modifier.fillMaxWidth()) {
        (0..6).forEach { offset ->
            val day = weekStart.plusDays(offset.toLong())
            val done = doneDays.contains(day)
            val isToday = day == today
            val doneLabel = stringResource(R.string.habit_day_done, formatDate(day))
            val notDoneLabel = stringResource(R.string.habit_day_not_done, formatDate(day))
            val fill by animateColorAsState(
                targetValue = if (done) color else MaterialTheme.colorScheme.surfaceVariant,
                animationSpec = Motion.ColorChange,
                label = "habitDayFill",
            )
            val checkScale by animateFloatAsState(
                targetValue = if (done) 1f else 0f,
                animationSpec = Motion.BouncySpring,
                label = "habitDayCheck",
            )
            val interaction = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .pressScale(interaction, pressedScale = 0.9f)
                    .toggleable(
                        value = done,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Checkbox,
                        onValueChange = {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            onToggle(day)
                        },
                    )
                    .semantics { contentDescription = if (done) doneLabel else notDoneLabel }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(fill)
                        .border(
                            width = 1.5.dp,
                            color = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ToIcons.Check,
                        contentDescription = null,
                        tint = contentOn(color),
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                scaleX = checkScale
                                scaleY = checkScale
                                alpha = checkScale
                            },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = weekdayShort(day.dayOfWeek).take(1),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (isToday) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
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
    val weeklyTarget = habit.targetPerWeek in 1..6
    val currentStreak = HabitLogic.streak(doneDays, today, habit.targetPerWeek)
    val bestStreak = if (weeklyTarget) {
        HabitLogic.bestWeekStreak(doneDays, habit.targetPerWeek)
    } else {
        HabitLogic.bestStreak(doneDays)
    }
    val weekCount = HabitLogic.countInWeek(doneDays, weekStart)
    var milestone by remember { mutableStateOf<StreakMilestone?>(null) }
    var editing by remember { mutableStateOf(false) }

    fun toggleDay(day: LocalDate) {
        reachedMilestone(doneDays, day, today, habit.targetPerWeek)?.let { milestone = it }
        scope.launch { repo.toggleHabitDay(habit.id, day.toEpochDay()) }
    }

    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = habit.name,
            onBack = onBack,
            trailing = {
                IconButton(onClick = { editing = true }) {
                    Icon(
                        imageVector = ToIcons.Edit,
                        contentDescription = stringResource(R.string.edit_habit),
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 5.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HabitStat(
                            value = doneDays.size.toString(),
                            label = stringResource(R.string.habit_detail_total),
                            modifier = Modifier.weight(1f),
                        )
                        StatDivider()
                        HabitStat(
                            value = currentStreak.toString(),
                            label = stringResource(R.string.habit_detail_current),
                            modifier = Modifier.weight(1f),
                        )
                        StatDivider()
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
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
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
                        Spacer(modifier = Modifier.height(10.dp))
                        HabitProgress(
                            fraction = if (habit.targetPerWeek <= 0) {
                                0f
                            } else {
                                (weekCount.toFloat() / habit.targetPerWeek.toFloat()).coerceIn(0f, 1f)
                            },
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
            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    if (editing) {
        HabitEditDialog(repo = repo, habit = habit, onDismiss = { editing = false })
    }
    milestone?.let { reached ->
        HabitMilestoneDialog(milestone = reached, onDismiss = { milestone = null })
    }
}

@Composable
private fun HabitStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(38.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    )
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
            .padding(top = 5.dp, bottom = 5.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.habit_year_detail_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(weeks.toFloat() / 7f),
            ) {
                val gap = 2.5.dp.toPx()
                val cell = ((size.width - gap * (weeks - 1)) / weeks).coerceAtMost((size.height - gap * 6) / 7f)
                for (week in 0 until weeks) {
                    for (day in 0 until 7) {
                        val date = start.plusDays((week * 7 + day).toLong())
                        if (date.isAfter(today)) continue
                        val topLeft = androidx.compose.ui.geometry.Offset(week * (cell + gap), day * (cell + gap))
                        val cellSize = androidx.compose.ui.geometry.Size(cell, cell)
                        val corner = androidx.compose.ui.geometry.CornerRadius(cell * 0.3f)
                        drawRoundRect(
                            color = if (doneDays.contains(date)) color else emptyColor,
                            topLeft = topLeft,
                            size = cellSize,
                            cornerRadius = corner,
                        )
                        if (date == today) {
                            drawRoundRect(
                                color = color,
                                topLeft = topLeft,
                                size = cellSize,
                                cornerRadius = corner,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.habit_year_detail_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A reached streak, counted in days or in weeks for a weekly target. */
private data class StreakMilestone(val value: Int, val weeks: Boolean)

private val dayMilestones = setOf(7, 30, 100)
private val weekMilestones = setOf(4, 12, 52)

private fun reachedMilestone(
    doneDays: Set<LocalDate>,
    day: LocalDate,
    today: LocalDate,
    targetPerWeek: Int,
): StreakMilestone? {
    if (day in doneDays) return null
    val weeks = targetPerWeek in 1..6
    val streak = HabitLogic.streak(doneDays + day, today, targetPerWeek)
    val milestones = if (weeks) weekMilestones else dayMilestones
    return if (streak in milestones) StreakMilestone(streak, weeks) else null
}

@Composable
private fun HabitMilestoneDialog(milestone: StreakMilestone, onDismiss: () -> Unit) {
    val scale = remember { Animatable(0.5f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(milestone) {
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
                            text = milestone.value.toString(),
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
                    text = stringResource(
                        if (milestone.weeks) R.string.habit_milestone_body_weeks else R.string.habit_milestone_body,
                        milestone.value,
                    ),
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
private fun HabitHeatmap(logs: List<HabitLogEntity>, color: Color) {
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
            .padding(top = 4.dp, bottom = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.habit_year_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(weeks.toFloat() / 7f),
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
                            count == 1 -> 0.3f
                            count == 2 -> 0.55f
                            count == 3 -> 0.8f
                            else -> 1f
                        }
                        val topLeft = androidx.compose.ui.geometry.Offset(week * (cell + gap), day * (cell + gap))
                        val cellSize = androidx.compose.ui.geometry.Size(cell, cell)
                        val corner = androidx.compose.ui.geometry.CornerRadius(cell * 0.3f)
                        drawRoundRect(
                            color = if (alpha == 0f) emptyColor else color.copy(alpha = alpha),
                            topLeft = topLeft,
                            size = cellSize,
                            cornerRadius = corner,
                        )
                        if (date == today) {
                            drawRoundRect(
                                color = color,
                                topLeft = topLeft,
                                size = cellSize,
                                cornerRadius = corner,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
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

    AnimatedDialog { dialogModifier, close ->
        AlertDialog(
            modifier = dialogModifier,
            onDismissRequest = { close(onDismiss) },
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
                            if (index > 0) Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable { color = colorValue },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(colorValue.toComposeColor()),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (color == colorValue) {
                                        Icon(
                                            imageVector = ToIcons.Check,
                                            contentDescription = null,
                                            tint = contentOn(colorValue.toComposeColor()),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = name.trim()
                        if (clean.isNotEmpty()) {
                            close {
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
                    TextButton(onClick = { close(onDismiss) }) { Text(stringResource(R.string.cancel_word)) }
                }
            },
        )
    }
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
