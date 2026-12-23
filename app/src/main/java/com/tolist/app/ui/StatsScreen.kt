package com.tolist.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tolist.app.R
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.WeeklyStats
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Weekly statistics: the last seven days of completed tasks, focus minutes
 * and habit logs, with a per-day bar chart and the deltas against the seven
 * days before.
 */
@Composable
fun StatsScreen(repo: ToListRepository, onBack: () -> Unit) {
    val today = remember { LocalDate.now() }
    val zone = remember { ZoneId.systemDefault() }
    // The two week window the narrow queries load, previous week included so
    // the deltas need no second subscription.
    val fromMs = remember(today, zone) {
        today.minusDays(13).atStartOfDay(zone).toInstant().toEpochMilli()
    }
    val toMs = remember(today, zone) {
        today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    }

    val tasks by repo.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val habits by repo.habits.collectAsStateWithLifecycle(initialValue = emptyList())
    val habitLogs by repo.habitLogs.collectAsStateWithLifecycle(initialValue = emptyList())
    val completions by remember(fromMs, toMs) { repo.taskCompletionsBetween(fromMs, toMs) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val focusSessions by remember(fromMs, toMs) { repo.focusSessionsBetween(fromMs, toMs) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val stats = remember(today, zone, tasks, completions, habits, habitLogs, focusSessions) {
        WeeklyStats.calculate(
            today = today,
            tasks = tasks,
            completions = completions,
            habits = habits,
            habitLogs = habitLogs,
            focusSessions = focusSessions,
            zone = zone,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.stats_title), onBack = onBack)
        if (!stats.hasData) {
            EmptyState(
                title = stringResource(R.string.stats_empty_title),
                body = stringResource(R.string.stats_empty_body),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { SummaryCard(stats) }
                item { ChartCard(stats) }
                if (stats.habits.isNotEmpty()) item { HabitsCard(stats) }
                item { StreakCard(stats) }
                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun SummaryCard(stats: WeeklyStats.Result) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = stringResource(R.string.stats_window),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                MetricBlock(
                    value = stats.current.tasksCompleted,
                    label = stringResource(R.string.stats_tasks_completed),
                    delta = stats.taskDelta,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                MetricBlock(
                    value = stats.current.focusMinutes,
                    label = stringResource(R.string.stats_focus_minutes),
                    delta = stats.focusDelta,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MetricBlock(value: Int, label: String, delta: Int, modifier: Modifier = Modifier) {
    val deltaColor = when {
        delta > 0 -> MaterialTheme.colorScheme.primary
        delta < 0 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(modifier = modifier) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (delta != 0) {
                Icon(
                    imageVector = if (delta > 0) ToIcons.ChevronUp else ToIcons.ChevronDown,
                    contentDescription = null,
                    tint = deltaColor,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = when {
                    delta > 0 -> stringResource(R.string.stats_delta_up, delta)
                    delta < 0 -> stringResource(R.string.stats_delta_down, -delta)
                    else -> stringResource(R.string.stats_delta_zero)
                },
                style = MaterialTheme.typography.labelMedium,
                color = deltaColor,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.stats_vs_last_week),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChartCard(stats: WeeklyStats.Result) {
    val maxTasks = stats.days.maxOfOrNull { it.tasks } ?: 0
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = stringResource(R.string.stats_chart_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                stats.days.forEach { day ->
                    ChartBar(day = day, maxTasks = maxTasks, modifier = Modifier.weight(1f))
                }
            }
            val bestDay = stats.current.bestDay
            if (bestDay != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.stats_best_day, weekdayShort(bestDay.dayOfWeek)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ChartBar(day: WeeklyStats.Day, maxTasks: Int, modifier: Modifier = Modifier) {
    val fraction = when {
        day.tasks <= 0 || maxTasks <= 0 -> 0f
        else -> (day.tasks.toFloat() / maxTasks).coerceAtLeast(0.06f)
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (day.tasks > 0) day.tasks.toString() else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier.fillMaxWidth().height(88.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .align(Alignment.BottomCenter),
            )
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .fillMaxHeight(fraction)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .align(Alignment.BottomCenter),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = weekdayNarrow(day.date.dayOfWeek),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HabitsCard(stats: WeeklyStats.Result) {
    val rate = (stats.current.habitRate * 100).roundToInt()
    val lastWeekRate = (stats.previous.habitRate * 100).roundToInt()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.stats_habits_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.stats_habit_rate, rate),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = stringResource(R.string.stats_habit_last_week, lastWeekRate),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            stats.habits.forEachIndexed { index, habit ->
                if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = habit.name,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        stats.days.forEach { day ->
                            val done = day.date in habit.doneDays
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (done) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakCard(stats: WeeklyStats.Result) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ToIcons.Target,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.stats_streak_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (stats.longestStreak > 0) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.stats_streak_days,
                            stats.longestStreak,
                            stats.longestStreak,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.stats_streak_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
