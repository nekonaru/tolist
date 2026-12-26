package com.tolist.app.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tolist.app.R
import com.tolist.app.data.TaskEntity
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

fun Long.toComposeColor(): Color = Color(this)

fun priorityColor(priority: Int): Color = when (priority) {
    0 -> Color(0xFF64748B)
    2 -> Color(0xFFD97706)
    3 -> Color(0xFFDC2626)
    else -> Color(0xFF2563EB)
}

@Composable
fun priorityLabel(priority: Int): String = stringResource(
    when (priority) {
        0 -> R.string.prio_low
        2 -> R.string.prio_high
        3 -> R.string.prio_urgent
        else -> R.string.prio_normal
    }
)

@Composable
fun repeatLabel(repeatType: String, weekdaysBitmask: Int): String {
    return when (repeatType) {
        "DAILY" -> stringResource(R.string.repeat_daily)
        "WEEKLY" -> stringResource(R.string.repeat_weekly)
        "MONTHLY" -> stringResource(R.string.repeat_monthly)
        "YEARLY" -> stringResource(R.string.repeat_yearly)
        "CUSTOM" -> {
            val days = DayOfWeek.entries.filter { bitmaskContains(weekdaysBitmask, it) }
            if (days.isEmpty()) {
                stringResource(R.string.repeat_custom)
            } else {
                days.joinToString(", ") { weekdayShort(it) }
            }
        }
        else -> stringResource(R.string.repeat_none)
    }
}

fun bitmaskContains(bitmask: Int, day: DayOfWeek): Boolean =
    bitmask and (1 shl (day.value - 1)) != 0

fun weekdayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

@Composable
fun reminderLabel(reminderMinutesBefore: Int): String {
    return when (reminderMinutesBefore) {
        -1 -> stringResource(R.string.rem_none)
        0 -> stringResource(R.string.rem_at_time)
        60 -> stringResource(R.string.rem_one_hour)
        1440 -> stringResource(R.string.rem_one_day)
        else -> stringResource(R.string.rem_minutes, reminderMinutesBefore)
    }
}

fun formatDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))

fun formatDateShort(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(Locale.getDefault()))

fun formatMonthYear(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern("MMMM yyyy").withLocale(Locale.getDefault()))

fun weekdayShort(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.SHORT, Locale.getDefault())

fun weekdayNarrow(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.NARROW, Locale.getDefault())

fun formatTimeMinutes(minutes: Int): String {
    if (minutes !in 0..1439) return ""
    val time = LocalTime.of(minutes / 60, minutes % 60)
    return time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()))
}

@Composable
fun AppChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    withHaptic: Boolean = true,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val bg by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = Motion.ColorChange,
        label = "chipBackground",
    )
    val fg by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = Motion.ColorChange,
        label = "chipContent",
    )
    // The chosen chip settles slightly forward, so a filter or priority row
    // reads its selection without a color change being the only cue.
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = Motion.GentleSpring,
        label = "chipScale",
    )
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable {
                if (withHaptic && !selected) {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.onPrimary else dotColor),
            )
            Spacer(modifier = Modifier.size(6.dp))
        } else if (selected) {
            androidx.compose.material3.Icon(
                imageVector = ToIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
        }
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}

/**
 * The star action: an outlined or filled star that pops once when it is
 * toggled. The first composition stays still, so scrolling a starred task
 * into view does not animate it.
 */
@Composable
fun AnimatedStar(
    starred: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tint: Color = if (starred) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    var settled by remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(starred) {
        if (!settled) {
            settled = true
            return@LaunchedEffect
        }
        if (starred) {
            scale.snapTo(0.6f)
            scale.animateTo(1f, Motion.BouncySpring)
        } else {
            scale.animateTo(1f, Motion.PressSpring)
        }
    }
    androidx.compose.material3.Icon(
        imageVector = if (starred) ToIcons.StarFilled else ToIcons.Star,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
    )
}

@Composable
fun DayProgressRing(
    done: Int,
    total: Int,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    showLabel: Boolean = true,
    description: String? = null,
) {
    val fraction = if (total <= 0) 0f else done.toFloat() / total.toFloat()
    val animated by androidx.compose.animation.core.animateFloatAsState(
        targetValue = fraction,
        animationSpec = androidx.compose.animation.core.tween(AppDurations.slow, easing = Motion.StandardEasing),
        label = "dayRing",
    )
    val track = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)
    val fill = MaterialTheme.colorScheme.onPrimary
    val ringModifier = if (description != null) {
        modifier
            .size(size)
            .clearAndSetSemantics { contentDescription = description }
    } else {
        modifier.size(size)
    }
    Box(
        modifier = ringModifier,
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = (if (size <= 44.dp) 5.dp else 7.dp).toPx()
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = arcSize,
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
            drawArc(
                color = fill,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = arcSize,
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
        }
        if (showLabel) {
            Text(
                text = "$done/$total",
                color = fill,
                style = if (size <= 44.dp) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

/**
 * Today's date, refreshed when the app resumes and again just after midnight,
 * so a screen left open overnight never keeps showing yesterday.
 */
@Composable
fun rememberToday(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now()) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) today = LocalDate.now()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(today) {
        while (true) {
            val now = LocalDateTime.now()
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
            val waitMs = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L) + 1_000L
            delay(waitMs)
            today = LocalDate.now()
        }
    }
    return today
}

/**
 * The Today hero: a gradient mesh behind a greeting block at rest. As the list
 * folds it (see [collapseOffset]) the block shrinks to one compact row (date,
 * tasks left, progress ring), so the identity stays while the list gets the
 * room. [onMeasure] reports both natural heights so the caller can drive the
 * fold, and [collapseFraction] is read in the draw phase for the crossfade.
 */
@Composable
fun HeroHeader(
    openCount: Int,
    doneCount: Int,
    date: LocalDate,
    collapseOffset: () -> Float,
    collapseFraction: () -> Float,
    onMeasure: (expanded: Int, compact: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hour = java.time.LocalTime.now().hour
    val greetingRes = when (hour) {
        in 5..11 -> R.string.greet_morning
        in 12..16 -> R.string.greet_afternoon
        in 17..22 -> R.string.greet_evening
        else -> R.string.greet_night
    }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val summary = stringResource(R.string.today_summary, openCount, doneCount)
    val left = pluralStringResource(R.plurals.tasks_left, openCount, openCount)
    // Crossfade without recomposing: the fraction is read in the draw phase.
    val expandedAlpha = Modifier.graphicsLayer {
        alpha = (1f - collapseFraction() * 1.8f).coerceIn(0f, 1f)
    }
    val compactAlpha = Modifier.graphicsLayer {
        alpha = ((collapseFraction() - 0.55f) / 0.45f).coerceIn(0f, 1f)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = AppRadii.sheet, bottomEnd = AppRadii.sheet))
            .background(
                Brush.linearGradient(
                    colors = listOf(primary, secondary),
                    start = androidx.compose.ui.geometry.Offset.Zero,
                    end = androidx.compose.ui.geometry.Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                ),
            ),
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
            val topGlowCenter = androidx.compose.ui.geometry.Offset(size.width * 0.88f, size.height * 0.08f)
            val topGlowRadius = size.width * 0.75f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondary.copy(alpha = 0.6f), Color.Transparent),
                    center = topGlowCenter,
                    radius = topGlowRadius,
                ),
                radius = topGlowRadius,
                center = topGlowCenter,
            )
            val bottomGlowCenter = androidx.compose.ui.geometry.Offset(size.width * 0.08f, size.height * 0.95f)
            val bottomGlowRadius = size.width * 0.65f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.55f), Color.Transparent),
                    center = bottomGlowCenter,
                    radius = bottomGlowRadius,
                ),
                radius = bottomGlowRadius,
                center = bottomGlowCenter,
            )
            // A quiet outlined ring and dot field in the top corner, clipped
            // by the sheet corner, so the mesh has a designed edge.
            val ringCenter = androidx.compose.ui.geometry.Offset(size.width * 0.94f, -size.height * 0.25f)
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = size.height * 0.85f,
                center = ringCenter,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 28.dp.toPx()),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.1f),
                radius = size.height * 0.5f,
                center = ringCenter,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
            )
            val dotSpacing = 26.dp.toPx()
            val dotStartX = size.width * 0.58f
            var dotY = size.height * 0.62f
            while (dotY < size.height * 0.96f) {
                var dotX = dotStartX
                while (dotX < size.width * 0.96f) {
                    drawCircle(color = Color.White.copy(alpha = 0.18f), radius = 2.2.dp.toPx(), center = androidx.compose.ui.geometry.Offset(dotX, dotY))
                    dotX += dotSpacing
                }
                dotY += dotSpacing
            }
        }
        Layout(
            contents = listOf(
                {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 22.dp)
                            .then(expandedAlpha),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(greetingRes),
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = "tolist",
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatDate(date),
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = summary,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        DayProgressRing(
                            done = doneCount,
                            total = openCount + doneCount,
                        )
                    }
                },
                {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                            .then(compactAlpha),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatDate(date),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Text(
                                text = left,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                            )
                        }
                        DayProgressRing(
                            done = doneCount,
                            total = openCount + doneCount,
                            size = 40.dp,
                            showLabel = false,
                            description = summary,
                        )
                    }
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        ) { measurables, constraints ->
            val unbounded = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
            val expanded = measurables[0].first().measure(unbounded)
            val compact = measurables[1].first().measure(unbounded)
            // Only the fold offset is read here, never the heights written by
            // onMeasure, so a state write cannot invalidate this measure.
            val range = (expanded.height - compact.height).coerceAtLeast(1)
            val fraction = (collapseOffset() / range).coerceIn(0f, 1f)
            val height = (expanded.height + (compact.height - expanded.height) * fraction).roundToInt()
            onMeasure(expanded.height, compact.height)
            layout(constraints.maxWidth, height.coerceAtLeast(compact.height)) {
                expanded.place(0, 0)
                compact.place(0, 0)
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
fun EmptyState(title: String, body: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val pulse = if (rememberMotionEnabled()) {
            val infinite = androidx.compose.animation.core.rememberInfiniteTransition(label = "empty")
            val animated by infinite.animateFloat(
                initialValue = 0.92f,
                targetValue = 1.04f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(1600, easing = Motion.StandardEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
                ),
                label = "emptyPulse",
            )
            animated
        } else {
            1f
        }
        Box(
            modifier = Modifier
                .size(88.dp)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                },
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = (-14).dp, y = 10.dp)
                    .size(width = 56.dp, height = 48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = 10.dp, y = (-8).dp)
                    .size(width = 56.dp, height = 48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = ToIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AnimatedDialog { modifier, close ->
        AlertDialog(
            modifier = modifier,
            onDismissRequest = { close(onDismiss) },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = { close(onConfirm) }) {
                    Text(text = confirmLabel, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { close(onDismiss) }) { Text(stringResource(R.string.cancel_word)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickButton(
    label: String,
    date: LocalDate,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var show by remember { androidx.compose.runtime.mutableStateOf(false) }
    OutlinedButton(onClick = { show = true }, modifier = modifier) {
        Text("$label: ${formatDate(date)}")
    }
    if (show) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        onPick(java.time.Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    show = false
                }) { Text(stringResource(R.string.done_word)) }
            },
            dismissButton = {
                TextButton(onClick = { show = false }) { Text(stringResource(R.string.cancel_word)) }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickButton(
    label: String,
    timeMinutes: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var show by remember { androidx.compose.runtime.mutableStateOf(false) }
    val context = LocalContext.current
    val is24Hour = remember { DateFormat.is24HourFormat(context) }
    val shownTime = if (timeMinutes >= 0) formatTimeMinutes(timeMinutes) else stringResource(R.string.field_no_time)
    OutlinedButton(onClick = { show = true }, modifier = modifier) {
        Text("$label: $shownTime")
    }
    if (show) {
        val initialHour = if (timeMinutes >= 0) timeMinutes / 60 else 9
        val initialMinute = if (timeMinutes >= 0) timeMinutes % 60 else 0
        val state = rememberTimePickerState(
            initialHour = initialHour,
            initialMinute = initialMinute,
            is24Hour = is24Hour,
        )
        AnimatedDialog { dialogModifier, close ->
            AlertDialog(
                modifier = dialogModifier,
                onDismissRequest = { close { show = false } },
                confirmButton = {
                    TextButton(onClick = {
                        close {
                            onPick(state.hour * 60 + state.minute)
                            show = false
                        }
                    }) { Text(stringResource(R.string.done_word)) }
                },
                dismissButton = {
                    TextButton(onClick = { close { show = false } }) { Text(stringResource(R.string.cancel_word)) }
                },
                text = {
                    TimePicker(state = state)
                },
            )
        }
    }
}

@Composable
fun TaskMetaLine(task: TaskEntity, categoryName: String?) {
    val parts = mutableListOf<String>()
    if (task.timeMinutes >= 0) parts.add(formatTimeMinutes(task.timeMinutes))
    if (!categoryName.isNullOrBlank()) parts.add(categoryName)
    if (task.reminderMinutesBefore >= 0) parts.add(stringResource(R.string.meta_reminder))
    if (task.repeatType != "NONE" && task.repeatType.isNotBlank()) parts.add(repeatLabel(task.repeatType, task.repeatWeekdays))
    if (parts.isEmpty()) return
    Text(
        text = parts.joinToString(" - "),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
    )
}

@Composable
fun CircleCheck(
    completed: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val fill by androidx.compose.animation.animateColorAsState(
        targetValue = if (completed) color else Color.Transparent,
        animationSpec = androidx.compose.animation.core.tween(Motion.Medium),
        label = "checkFill",
    )
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (completed) color else color.copy(alpha = 0.55f),
        animationSpec = androidx.compose.animation.core.tween(Motion.Medium),
        label = "checkBorder",
    )
    val checkScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (completed) 1f else 0f,
        animationSpec = Motion.BouncySpring,
        label = "checkScale",
    )
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .semantics {
                if (label != null) contentDescription = label
                role = androidx.compose.ui.semantics.Role.Checkbox
                toggleableState = ToggleableState(completed)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(fill)
                .border(2.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                imageVector = ToIcons.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                        alpha = checkScale
                    },
            )
        }
    }
}

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            androidx.compose.material3.Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(48.dp),
            ) {
                androidx.compose.material3.IconButton(onClick = onBack) {
                    androidx.compose.material3.Icon(
                        imageVector = ToIcons.Back,
                        contentDescription = stringResource(R.string.back_word),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) trailing()
    }
}

internal fun formatDateTime(epochMs: Long): String {
    val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), ZoneId.systemDefault())
    return dateTime.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))
}
