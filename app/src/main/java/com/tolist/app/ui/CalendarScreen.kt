package com.tolist.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.RepeatLogic
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

@Composable
private fun WeekStrip(
    week: List<LocalDate>,
    selected: LocalDate,
    tasksByDay: Map<Long, List<TaskEntity>>,
    categoryById: Map<Long, CategoryEntity>,
    onSelect: (LocalDate) -> Unit,
    onShiftWeek: (Int) -> Unit,
) {
    // The gesture handler outlives a recomposition, so read the latest
    // callback instead of the one captured when it started.
    val currentShift by rememberUpdatedState(onShiftWeek)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                val threshold = 48.dp.toPx()
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        when {
                            drag <= -threshold -> currentShift(1)
                            drag >= threshold -> currentShift(-1)
                        }
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        drag += amount
                    },
                )
            }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.IconButton(onClick = { onShiftWeek(-1) }) {
            androidx.compose.material3.Icon(
                imageVector = ToIcons.ChevronLeft,
                contentDescription = stringResource(R.string.content_prev_week),
            )
        }
        week.forEach { day ->
            WeekStripDay(
                day = day,
                isSelected = day == selected,
                tasks = tasksByDay[day.toEpochDay()].orEmpty(),
                categoryById = categoryById,
                onClick = { onSelect(day) },
                modifier = Modifier.weight(1f),
            )
        }
        androidx.compose.material3.IconButton(onClick = { onShiftWeek(1) }) {
            androidx.compose.material3.Icon(
                imageVector = ToIcons.ChevronRight,
                contentDescription = stringResource(R.string.content_next_week),
            )
        }
    }
}

@Composable
private fun WeekStripDay(
    day: LocalDate,
    isSelected: Boolean,
    tasks: List<TaskEntity>,
    categoryById: Map<Long, CategoryEntity>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isToday = day == LocalDate.now()
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.8f,
        animationSpec = Motion.BouncySpring,
        label = "weekDayScale",
    )
    val circleColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(Motion.Fast),
        label = "weekDayCircle",
    )
    val numberColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.onPrimary
            isToday -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(Motion.Fast),
        label = "weekDayNumber",
    )
    val dotColor = categoryById[tasks.firstOrNull()?.categoryId]?.colorHex?.toComposeColor()
        ?: MaterialTheme.colorScheme.primary
    val dayLabel = if (tasks.isEmpty()) {
        stringResource(R.string.calendar_day_without_tasks, formatDate(day))
    } else {
        stringResource(R.string.calendar_day_with_tasks, formatDate(day), tasks.size)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .semantics {
                contentDescription = dayLabel
                this.selected = isSelected
            }
            .clickable { onClick() }
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = weekdayNarrow(day.dayOfWeek),
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 30.dp, minHeight = 30.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(circleColor),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                color = numberColor,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(
                    when {
                        tasks.isEmpty() -> Color.Transparent
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> dotColor
                    },
                ),
        )
    }
}

@Composable
fun CalendarScreen(
    repo: ToListRepository,
    onOpenTask: (Long) -> Unit,
    onAddTask: (LocalDate) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val allTasks by repo.tasks.collectAsState(initial = emptyList())
    val categories by repo.categories.collectAsState(initial = emptyList())
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val week = remember(selected) { weekOf(selected) }
    val weekTasks = remember(allTasks, week) { occurrencesInRange(allTasks, week.first(), week.last()) }

    fun shiftWeek(weeks: Int) {
        val next = selected.plusWeeks(weeks.toLong())
        selected = next
        month = YearMonth.from(next)
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { month = month.minusMonths(1) }) {
                androidx.compose.material3.Icon(
                    imageVector = ToIcons.ChevronLeft,
                    contentDescription = stringResource(R.string.content_prev_month),
                )
            }
            AnimatedContent(
                targetState = month,
                transitionSpec = { monthTransition() },
                modifier = Modifier.weight(1f),
                label = "monthTitle",
            ) { shownMonth ->
                Text(
                    text = formatMonthYear(shownMonth),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            TextButton(onClick = { month = month.plusMonths(1) }) {
                androidx.compose.material3.Icon(
                    imageVector = ToIcons.ChevronRight,
                    contentDescription = stringResource(R.string.content_next_month),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            DayOfWeek.entries.forEach { day ->
                Text(
                    text = weekdayShort(day),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AnimatedContent(
            targetState = month,
            transitionSpec = { monthTransition() },
            label = "monthGrid",
        ) { shownMonth ->
            val firstDay = shownMonth.atDay(1)
            val lastDay = shownMonth.atEndOfMonth()
            val cells = remember(shownMonth) {
                val list = mutableListOf<LocalDate?>()
                repeat(firstDay.dayOfWeek.value - 1) { list.add(null) }
                var day = firstDay
                while (!day.isAfter(lastDay)) {
                    list.add(day)
                    day = day.plusDays(1)
                }
                list
            }
            val tasksByDay = remember(allTasks, shownMonth) { occurrencesInMonth(allTasks, shownMonth) }
            Column {
                cells.chunked(7).forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 1.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (day != null) {
                                    val isSelected = day == selected
                                    val isToday = day == LocalDate.now()
                                    val dayTasks = tasksByDay[day.toEpochDay()].orEmpty()
                                    val circleColor by animateColorAsState(
                                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        animationSpec = tween(Motion.Fast),
                                        label = "dayCircle",
                                    )
                                    val dayLabel = if (dayTasks.isEmpty()) {
                                        stringResource(R.string.calendar_day_without_tasks, formatDate(day))
                                    } else {
                                        stringResource(R.string.calendar_day_with_tasks, formatDate(day), dayTasks.size)
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 42.dp, minHeight = 42.dp)
                                            .clip(CircleShape)
                                            .background(circleColor)
                                            .then(
                                                if (!isSelected && isToday) {
                                                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .semantics {
                                                contentDescription = dayLabel
                                                this.selected = isSelected
                                            }
                                            .clickable { selected = day }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = day.dayOfMonth.toString(),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                        )
                                        if (dayTasks.isNotEmpty()) {
                                            Row(modifier = Modifier.padding(top = 2.dp)) {
                                                dayTasks.take(3).forEach { task ->
                                                    val dot = categoryById[task.categoryId]?.colorHex?.toComposeColor()
                                                        ?: MaterialTheme.colorScheme.primary
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else dot),
                                                    )
                                                    Spacer(modifier = Modifier.width(2.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (week.size < 7) {
                            repeat(7 - week.size) { Spacer(modifier = Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        WeekStrip(
            week = week,
            selected = selected,
            tasksByDay = weekTasks,
            categoryById = categoryById,
            onSelect = { day ->
                selected = day
                if (YearMonth.from(day) != month) month = YearMonth.from(day)
            },
            onShiftWeek = { shiftWeek(it) },
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
        AnimatedContent(
            targetState = selected,
            transitionSpec = { dayTransition() },
            modifier = Modifier.weight(1f),
            label = "dayDetail",
        ) { shownDay ->
            val dayTasks = remember(allTasks, shownDay) { tasksOnDay(allTasks, shownDay) }
            Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = formatDate(shownDay),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                )
                if (dayTasks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.calendar_empty_day),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                    )
                }
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(dayTasks, key = { "cal-${shownDay}-${it.id}" }) { task ->
                        TaskCard(
                            modifier = Modifier.animateItem(),
                            repo = repo,
                            task = task,
                            category = categoryById[task.categoryId],
                            selected = false,
                            selectionMode = false,
                            onClick = { onOpenTask(task.id) },
                            onLongClick = { onOpenTask(task.id) },
                            onToggleComplete = { scope.launch { repo.setTaskCompleted(task, !task.completed) } },
                            onToggleStar = { scope.launch { repo.toggleStarred(task.id) } },
                        )
                    }
                }
            }
        }
        Button(
            onClick = { onAddTask(selected) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
        ) {
            Text("+ ${stringResource(R.string.calendar_add_for_day)}")
        }
    }
}

private val CLAMP_MIN_DAY = LocalDate.of(1900, 1, 1).toEpochDay()
private val CLAMP_MAX_DAY = LocalDate.of(2200, 12, 31).toEpochDay()

/** The seven days of the Monday-start week that contains [date]. */
fun weekOf(date: LocalDate): List<LocalDate> {
    val monday = date.with(DayOfWeek.MONDAY)
    return (0L until 7L).map { monday.plusDays(it) }
}

private fun occurrencesInMonth(tasks: List<TaskEntity>, month: YearMonth): Map<Long, List<TaskEntity>> =
    occurrencesInRange(tasks, month.atDay(1), month.atEndOfMonth())

private fun occurrencesInRange(
    tasks: List<TaskEntity>,
    fromInclusive: LocalDate,
    toInclusive: LocalDate,
): Map<Long, List<TaskEntity>> {
    val map = mutableMapOf<Long, MutableList<TaskEntity>>()
    tasks.forEach { task ->
        if (task.dateEpochDay !in CLAMP_MIN_DAY..CLAMP_MAX_DAY) return@forEach
        RepeatLogic.expand(
            start = LocalDate.ofEpochDay(task.dateEpochDay),
            repeatType = task.repeatType,
            interval = task.repeatInterval,
            weekdaysBitmask = task.repeatWeekdays,
            fromInclusive = fromInclusive,
            toInclusive = toInclusive,
        ).forEach { day ->
            map.getOrPut(day.toEpochDay()) { mutableListOf() }.add(task)
        }
    }
    return map
}

private fun tasksOnDay(tasks: List<TaskEntity>, day: LocalDate): List<TaskEntity> {
    return tasks.filter { task ->
        task.dateEpochDay in CLAMP_MIN_DAY..CLAMP_MAX_DAY &&
            RepeatLogic.expand(
                start = LocalDate.ofEpochDay(task.dateEpochDay),
                repeatType = task.repeatType,
                interval = task.repeatInterval,
                weekdaysBitmask = task.repeatWeekdays,
                fromInclusive = day,
                toInclusive = day,
            ).isNotEmpty()
    }.sortedWith(compareBy({ if (it.timeMinutes < 0) Int.MAX_VALUE else it.timeMinutes }, { it.id }))
}

private fun AnimatedContentTransitionScope<YearMonth>.monthTransition(): ContentTransform {
    val forward = targetState > initialState
    val enter = slideInHorizontally(
        animationSpec = tween(Motion.Medium, easing = Motion.StandardEasing),
    ) { width -> if (forward) width / 3 else -width / 3 } + fadeIn(tween(Motion.Fast))
    val exit = slideOutHorizontally(
        animationSpec = tween(Motion.Medium, easing = Motion.StandardEasing),
    ) { width -> if (forward) -width / 3 else width / 3 } + fadeOut(tween(Motion.Fast))
    return enter togetherWith exit
}

private fun AnimatedContentTransitionScope<LocalDate>.dayTransition(): ContentTransform {
    val forward = targetState > initialState
    val enter = slideInVertically(
        animationSpec = tween(Motion.Medium, easing = Motion.StandardEasing),
    ) { height -> if (forward) height / 4 else -height / 4 } + fadeIn(tween(Motion.Fast))
    val exit = slideOutVertically(
        animationSpec = tween(Motion.Medium, easing = Motion.StandardEasing),
    ) { height -> if (forward) -height / 4 else height / 4 } + fadeOut(tween(Motion.Fast))
    return enter togetherWith exit
}
