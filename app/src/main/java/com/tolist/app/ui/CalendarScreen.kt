package com.tolist.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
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
                .padding(horizontal = 2.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onShiftWeek(-1) }) {
                Icon(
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
            IconButton(onClick = { onShiftWeek(1) }) {
                Icon(
                    imageVector = ToIcons.ChevronRight,
                    contentDescription = stringResource(R.string.content_next_week),
                )
            }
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
    val circleColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = Motion.ColorChange,
        label = "weekDayCircle",
    )
    val numberColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.onPrimary
            isToday -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = Motion.ColorChange,
        label = "weekDayNumber",
    )
    val weekdayColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = Motion.ColorChange,
        label = "weekDayLabel",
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
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = weekdayNarrow(day.dayOfWeek),
            style = MaterialTheme.typography.labelSmall,
            color = weekdayColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(circleColor)
                .then(
                    if (!isSelected && isToday) {
                        Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    } else {
                        Modifier
                    },
                ),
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
    onToggleComplete: (com.tolist.app.data.TaskEntity) -> Unit,
    onOpenTask: (Long) -> Unit,
    onAddTask: (LocalDate) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val allTasks by repo.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())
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
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { month = month.minusMonths(1) }) {
                Icon(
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
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            IconButton(onClick = { month = month.plusMonths(1) }) {
                Icon(
                    imageVector = ToIcons.ChevronRight,
                    contentDescription = stringResource(R.string.content_next_month),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
        ) {
            DayOfWeek.entries.forEach { day ->
                Text(
                    text = weekdayShort(day),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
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
                                        animationSpec = Motion.ColorChange,
                                        label = "dayCircle",
                                    )
                                    val numberColor by animateColorAsState(
                                        targetValue = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        animationSpec = Motion.ColorChange,
                                        label = "dayNumber",
                                    )
                                    val dayLabel = if (dayTasks.isEmpty()) {
                                        stringResource(R.string.calendar_day_without_tasks, formatDate(day))
                                    } else {
                                        stringResource(R.string.calendar_day_with_tasks, formatDate(day), dayTasks.size)
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 44.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .semantics {
                                                contentDescription = dayLabel
                                                this.selected = isSelected
                                            }
                                            .clickable { selected = day }
                                            .padding(vertical = 3.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(circleColor)
                                                .then(
                                                    if (!isSelected && isToday) {
                                                        Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                    } else {
                                                        Modifier
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = day.dayOfMonth.toString(),
                                                color = numberColor,
                                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(
                                            modifier = Modifier.height(5.dp),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                                        ) {
                                            dayTasks.take(3).forEach { task ->
                                                val dot = categoryById[task.categoryId]?.colorHex?.toComposeColor()
                                                    ?: MaterialTheme.colorScheme.primary
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else dot),
                                                )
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

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        AnimatedContent(
            targetState = selected,
            transitionSpec = { dayTransition() },
            modifier = Modifier.weight(1f),
            label = "dayDetail",
        ) { shownDay ->
            val dayTasks = remember(allTasks, shownDay) { tasksOnDay(allTasks, shownDay) }
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatDate(shownDay),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    if (dayTasks.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = dayTasks.size.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                if (dayTasks.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = ToIcons.Calendar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.calendar_empty_day),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 8.dp),
                ) {
                    items(dayTasks, key = { "cal-${shownDay}-${it.id}" }) { task ->
                        TaskCard(
                            modifier = Modifier.animateItem(placementSpec = Motion.ListPlacement),
                            repo = repo,
                            task = task,
                            category = categoryById[task.categoryId],
                            selected = false,
                            selectionMode = false,
                            onClick = { onOpenTask(task.id) },
                            onLongClick = { onOpenTask(task.id) },
                            onToggleComplete = { onToggleComplete(task) },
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
            Icon(
                imageVector = ToIcons.Plus,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.calendar_add_for_day))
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
            anchorDay = task.repeatAnchorDay,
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
                anchorDay = task.repeatAnchorDay,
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
