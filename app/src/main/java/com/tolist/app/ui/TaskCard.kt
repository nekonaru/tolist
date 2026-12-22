package com.tolist.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskCard(
    repo: ToListRepository,
    task: TaskEntity,
    category: CategoryEntity?,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleComplete: () -> Unit,
    onToggleStar: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandle: Modifier? = null,
) {
    val subtasks by repo.subtasksOf(task.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val doneSubs = subtasks.count { it.done }
    var expanded by remember { mutableStateOf(false) }
    val cardScope = rememberCoroutineScope()
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val cardColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primaryContainer
            // A finished task recedes into a solid tinted surface. It stays
            // opaque so the swipe background never shows through it.
            task.completed -> MaterialTheme.colorScheme.surfaceVariant
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = Motion.ColorChange,
        label = "cardColor",
    )
    val cardElevation by animateDpAsState(
        targetValue = if (selected || task.completed) 0.dp else 1.dp,
        animationSpec = Motion.fade(),
        label = "cardElevation",
    )
    val accent = category?.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary
    val accentBar by animateColorAsState(
        targetValue = if (task.completed) accent.copy(alpha = 0.4f) else accent,
        animationSpec = Motion.ColorChange,
        label = "accentBar",
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .pressScale(interaction)
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = cardElevation),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentBar),
            )
            Spacer(modifier = Modifier.width(10.dp))
            if (selectionMode) {
                val selectLabel = stringResource(R.string.select_word)
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 26.dp, minHeight = 26.dp)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        .semantics { contentDescription = selectLabel }
                        .clickable { onClick() }
                        .padding(2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        androidx.compose.material3.Icon(
                            imageVector = ToIcons.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            } else {
                CircleCheck(
                    completed = task.completed,
                    color = category?.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary,
                    onClick = onToggleComplete,
                    label = stringResource(R.string.complete_task_word),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(3.dp))
                TaskMetaLine(task = task, categoryName = category?.name)
                if (subtasks.isNotEmpty()) {
                    val chevronTurn by animateFloatAsState(
                        targetValue = if (expanded) 180f else 0f,
                        animationSpec = Motion.GentleSpring,
                        label = "subtaskChevron",
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { expanded = !expanded }
                            .defaultMinSize(minHeight = 36.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$doneSubs/${subtasks.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        androidx.compose.material3.Icon(
                            imageVector = ToIcons.ChevronDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { rotationZ = chevronTurn },
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = expanded,
                        enter = androidx.compose.animation.expandVertically(animationSpec = Motion.enter()) +
                            androidx.compose.animation.fadeIn(animationSpec = Motion.enter()),
                        exit = androidx.compose.animation.shrinkVertically(animationSpec = Motion.exit()) +
                            androidx.compose.animation.fadeOut(animationSpec = Motion.exit()),
                    ) {
                        Column {
                            subtasks.forEach { sub ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircleCheck(
                                        completed = sub.done,
                                        color = accent,
                                        onClick = { cardScope.launch { repo.toggleSubtask(sub) } },
                                        label = sub.title,
                                    )
                                    Text(
                                        text = sub.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textDecoration = if (sub.done) {
                                            androidx.compose.ui.text.style.TextDecoration.LineThrough
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                if (task.deadlineEpochDay >= 0 && LocalDate.ofEpochDay(task.deadlineEpochDay).isBefore(LocalDate.now())) {
                    Text(
                        text = stringResource(R.string.field_deadline) + ": " + formatDateShort(LocalDate.ofEpochDay(task.deadlineEpochDay)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                            haptic.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                            )
                            onToggleStar()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedStar(
                        starred = task.starred,
                        contentDescription = stringResource(
                            if (task.starred) R.string.content_unstar_task else R.string.content_star_task,
                        ),
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (task.priority >= 2) {
                    Text(
                        text = priorityLabel(task.priority),
                        style = MaterialTheme.typography.labelSmall,
                        color = priorityColor(task.priority),
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (dragHandle != null) {
                    androidx.compose.material3.Icon(
                        imageVector = ToIcons.Menu,
                        contentDescription = stringResource(R.string.reorder_handle),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = dragHandle.padding(8.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableTaskCard(
    repo: ToListRepository,
    task: TaskEntity,
    category: CategoryEntity?,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleComplete: () -> Unit,
    onToggleStar: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandle: Modifier? = null,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val state = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onToggleComplete()
                }
                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onDeleteRequest()
                }
                else -> Unit
            }
            false
        },
    )
    androidx.compose.material3.SwipeToDismissBox(
        state = state,
        backgroundContent = {
            val direction = state.dismissDirection
            val background = when (direction) {
                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primary
                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(background)
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = if (direction == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) {
                        ToIcons.Delete
                    } else {
                        ToIcons.Check
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        enableDismissFromStartToEnd = !selectionMode,
        enableDismissFromEndToStart = !selectionMode,
    ) {
        TaskCard(
            repo = repo,
            task = task,
            category = category,
            selected = selected,
            selectionMode = selectionMode,
            onClick = onClick,
            onLongClick = onLongClick,
            onToggleComplete = onToggleComplete,
            onToggleStar = onToggleStar,
            modifier = modifier,
            dragHandle = dragHandle,
        )
    }
}
