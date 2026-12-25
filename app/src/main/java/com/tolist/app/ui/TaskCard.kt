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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tolist.app.R
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * One task row, kept compact: the check, the title with its metadata and the
 * star share one line, and the card stays between 72 and 88 dp unless its
 * subtasks are expanded. Swipe, the context sheet and the inline subtasks all
 * keep working, and TalkBack gets the same actions as custom actions.
 */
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
    onDeleteRequest: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val subtasks by repo.subtasksOf(task.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val doneSubs = subtasks.count { it.done }
    var expanded by remember { mutableStateOf(false) }
    val cardScope = rememberCoroutineScope()
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    // A tall font scale gets a second title line instead of a clipped one.
    val titleLines = if (LocalDensity.current.fontScale > 1.3f) 2 else 1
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
    val cardBorder = if (selected || task.completed) {
        null
    } else {
        androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    }
    val accent = category?.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary
    val accentBar by animateColorAsState(
        targetValue = if (task.completed) accent.copy(alpha = 0.4f) else accent,
        animationSpec = Motion.ColorChange,
        label = "accentBar",
    )
    val completeLabel = stringResource(R.string.complete_task_word)
    val starLabel = stringResource(if (task.starred) R.string.unstar_word else R.string.star_word)
    val deleteLabel = stringResource(R.string.delete_word)
    val moveUpLabel = stringResource(R.string.move_up_word)
    val moveDownLabel = stringResource(R.string.move_down_word)
    val reorderLabel = stringResource(R.string.reorder_handle)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.md, vertical = 5.dp)
            .pressScale(interaction)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics {
                // The swipe and drag gestures are invisible to TalkBack, so
                // the same actions are offered here as custom actions.
                customActions = listOfNotNull(
                    CustomAccessibilityAction(completeLabel) {
                        onToggleComplete()
                        true
                    },
                    CustomAccessibilityAction(starLabel) {
                        onToggleStar()
                        true
                    },
                    onDeleteRequest?.let { action ->
                        CustomAccessibilityAction(deleteLabel) {
                            action()
                            true
                        }
                    },
                    onMoveUp?.let { action ->
                        CustomAccessibilityAction(moveUpLabel) {
                            action()
                            true
                        }
                    },
                    onMoveDown?.let { action ->
                        CustomAccessibilityAction(moveDownLabel) {
                            action()
                            true
                        }
                    },
                )
            },
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = cardElevation),
        shape = RoundedCornerShape(AppRadii.card),
        border = cardBorder,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(start = AppSpacing.sm, end = AppSpacing.xs, top = AppSpacing.sm, bottom = AppSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(accentBar),
            )
            Spacer(modifier = Modifier.width(AppSpacing.sm))
            if (selectionMode) {
                val selectLabel = stringResource(R.string.select_word)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = selectLabel }
                        .clickable { onClick() },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = ToIcons.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            } else {
                CircleCheck(
                    completed = task.completed,
                    color = category?.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary,
                    onClick = onToggleComplete,
                    label = completeLabel,
                )
            }
            Spacer(modifier = Modifier.width(AppSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (task.completed) FontWeight.Medium else FontWeight.SemiBold,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Priority keeps its word and colour, never colour alone.
                    if (task.priority >= 2) {
                        val prioColor = priorityColor(task.priority)
                        // The tinted pill lightens its own background, so the
                        // word shifts away from the surface to stay at AA.
                        val onDarkSurface = MaterialTheme.colorScheme.background.red < 0.5f
                        val prioText = if (onDarkSurface) {
                            androidx.compose.ui.graphics.lerp(prioColor, Color.White, 0.3f)
                        } else {
                            androidx.compose.ui.graphics.lerp(prioColor, Color.Black, 0.2f)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(prioColor.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = priorityLabel(task.priority),
                                style = MaterialTheme.typography.labelSmall,
                                color = prioText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                        Spacer(modifier = Modifier.width(AppSpacing.sm))
                    }
                    TaskMetaLine(task = task, categoryName = category?.name)
                }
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
                            .heightIn(min = 48.dp)
                            .padding(horizontal = AppSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "$doneSubs/${subtasks.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(AppSpacing.xs))
                        Icon(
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
                                        textDecoration = if (sub.done) TextDecoration.LineThrough else null,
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
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        haptic.performHapticFeedback(
                            androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                        )
                        onToggleStar()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (task.starred) Color(0xFFD97706).copy(alpha = 0.16f) else Color.Transparent,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedStar(
                        starred = task.starred,
                        contentDescription = starLabel,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (dragHandle != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .then(dragHandle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ToIcons.Menu,
                        contentDescription = reorderLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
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
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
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
                    .padding(horizontal = AppSpacing.md, vertical = 5.dp)
                    .clip(RoundedCornerShape(AppRadii.card))
                    .background(background)
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(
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
            onDeleteRequest = onDeleteRequest,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
        )
    }
}
