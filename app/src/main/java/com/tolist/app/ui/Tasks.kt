package com.tolist.app.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.ParsedTask
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.SmartOptions
import com.tolist.app.domain.SmartParser
import com.tolist.app.domain.TaskOrder
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            androidx.compose.material3.IconButton(onClick = onBack) {
                androidx.compose.material3.Icon(
                    imageVector = ToIcons.Back,
                    contentDescription = stringResource(R.string.back_word),
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) trailing()
    }
}

private enum class TaskFilter { TODAY, UPCOMING, COMPLETED, STARRED, CATEGORY }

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
    val subtasks by repo.subtasksOf(task.id).collectAsState(initial = emptyList())
    val doneSubs = subtasks.count { it.done }
    var expanded by remember { mutableStateOf(false) }
    val cardScope = rememberCoroutineScope()
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val cardColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = androidx.compose.animation.core.tween(Motion.Medium),
        label = "cardColor",
    )
    val accent = category?.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary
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
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 0.dp else 1.dp),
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
                    .background(accent),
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
                    if (selected) Text("✓", color = MaterialTheme.colorScheme.onPrimary)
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
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { expanded = !expanded }
                            .padding(vertical = 2.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$doneSubs/${subtasks.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        androidx.compose.material3.Icon(
                            imageVector = if (expanded) ToIcons.ChevronUp else ToIcons.ChevronDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(visible = expanded) {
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
                androidx.compose.material3.Icon(
                    imageVector = if (task.starred) ToIcons.StarFilled else ToIcons.Star,
                    contentDescription = stringResource(
                        if (task.starred) R.string.content_unstar_task else R.string.content_star_task,
                    ),
                    tint = if (task.starred) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable { onToggleStar() }
                        .padding(2.dp),
                )
                if (task.priority >= 2) {
                    Text(
                        text = priorityLabel(task.priority),
                        style = MaterialTheme.typography.labelSmall,
                        color = priorityColor(task.priority),
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (dragHandle != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    androidx.compose.material3.Icon(
                        imageVector = ToIcons.Menu,
                        contentDescription = stringResource(R.string.reorder_handle),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = dragHandle.padding(5.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskContextSheet(
    repo: ToListRepository,
    task: TaskEntity,
    category: CategoryEntity?,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun shareTask() {
        scope.launch {
            val subs = repo.subtasksOf(task.id).first()
            val text = buildString {
                append(task.title)
                if (task.notes.isNotBlank()) append("\n").append(task.notes)
                append("\n").append(formatDate(LocalDate.ofEpochDay(task.dateEpochDay)))
                if (task.timeMinutes >= 0) append(" ").append(formatTimeMinutes(task.timeMinutes))
                subs.forEach { sub ->
                    append("\n").append(if (sub.done) "- [x] " else "- [ ] ").append(sub.title)
                }
            }
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_TEXT, text)
            }
            context.startActivity(
                android.content.Intent.createChooser(intent, context.getString(R.string.share_word)),
            )
        }
    }

    fun duplicateTask() {
        scope.launch {
            val subs = repo.subtasksOf(task.id).first()
            val attachments = repo.attachments(task.id)
            repo.saveTask(
                task.copy(
                    id = 0,
                    title = task.title + context.getString(R.string.copy_suffix),
                    completed = false,
                    completedAtEpochMs = 0,
                    calendarEventId = 0,
                    attachmentPath = "",
                    attachmentKind = "",
                ),
                subs,
                attachments.map { it.path to it.kind },
            )
        }
    }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            if (category != null) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            ContextAction(
                label = stringResource(if (task.completed) R.string.reopen_task_word else R.string.complete_task_word),
                icon = ToIcons.Check,
            ) {
                scope.launch { repo.setTaskCompleted(task, !task.completed) }
                onDismiss()
            }
            ContextAction(
                label = stringResource(if (task.starred) R.string.unstar_word else R.string.star_word),
                icon = if (task.starred) ToIcons.StarFilled else ToIcons.Star,
            ) {
                scope.launch { repo.toggleStarred(task.id) }
                onDismiss()
            }
            ContextAction(label = stringResource(R.string.duplicate_word), icon = ToIcons.Copy) {
                duplicateTask()
                onDismiss()
            }
            ContextAction(label = stringResource(R.string.share_word), icon = ToIcons.Share) {
                shareTask()
                onDismiss()
            }
            ContextAction(label = stringResource(R.string.move_tomorrow_word), icon = ToIcons.Calendar) {
                scope.launch { repo.moveTaskToDate(task, LocalDate.now().plusDays(1)) }
                onDismiss()
            }
            if (onMoveUp != null) {
                ContextAction(label = stringResource(R.string.move_up_word), icon = ToIcons.ChevronUp) {
                    onMoveUp()
                    onDismiss()
                }
            }
            if (onMoveDown != null) {
                ContextAction(label = stringResource(R.string.move_down_word), icon = ToIcons.ChevronDown) {
                    onMoveDown()
                    onDismiss()
                }
            }
            ContextAction(label = stringResource(R.string.select_word), icon = ToIcons.Menu) {
                onSelect()
                onDismiss()
            }
            ContextAction(label = stringResource(R.string.open_word), icon = ToIcons.Note) {
                onOpen()
                onDismiss()
            }
            ContextAction(
                label = stringResource(R.string.delete_word),
                icon = ToIcons.Delete,
                danger = true,
            ) {
                onDelete()
                onDismiss()
            }
        }
    }
}

@Composable
private fun ContextAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(imageVector = icon, contentDescription = null, tint = color)
        Spacer(modifier = Modifier.width(14.dp))
        Text(text = label, color = color, style = MaterialTheme.typography.bodyLarge)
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

/**
 * Live state for dragging one Today row up or down. The displayed order is
 * kept here while a drag runs, row heights come from the laid out list, and
 * the final order is written to sortOrder when the finger lifts.
 */
private class ReorderState {
    private val heights = mutableMapOf<Long, Int>()

    var draggingId by mutableStateOf<Long?>(null)
        private set
    var dragOffset by mutableFloatStateOf(0f)
        private set
    var order by mutableStateOf<List<Long>>(emptyList())
        private set

    fun onRowHeight(id: Long, height: Int) {
        heights[id] = height
    }

    fun start(id: Long, currentOrder: List<Long>) {
        if (id !in currentOrder) return
        draggingId = id
        order = currentOrder
        dragOffset = 0f
    }

    fun drag(delta: Float) {
        val id = draggingId ?: return
        val index = order.indexOf(id)
        if (index < 0) return
        dragOffset += delta
        val (target, leftover) = TaskOrder.dragTarget(order, index, dragOffset, heights)
        if (target != index) {
            order = order.toMutableList().also { it.add(target, it.removeAt(index)) }
        }
        dragOffset = leftover
    }

    fun finish(): List<Long> {
        val result = order
        cancel()
        return result
    }

    fun cancel() {
        draggingId = null
        dragOffset = 0f
        order = emptyList()
    }
}

@Composable
fun TodayScreen(
    repo: ToListRepository,
    settings: AppSettings,
    snackbarHostState: SnackbarHostState,
    onOpenTask: (Long) -> Unit,
    onAddTask: (LocalDate?) -> Unit,
    onMoreOptions: (ParsedTask) -> Unit,
    onOpenSmart: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var quickAdd by remember { mutableStateOf(false) }
    val allTasks by repo.tasks.collectAsState(initial = emptyList())
    val categories by repo.categories.collectAsState(initial = emptyList())
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    var filter by remember { mutableStateOf(TaskFilter.TODAY) }
    var filterCategoryId by remember { mutableStateOf(0L) }
    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TaskEntity?>(null) }
    var contextTask by remember { mutableStateOf<TaskEntity?>(null) }
    val today = LocalDate.now()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val undoLabel = stringResource(R.string.undo_word)
    val reorder = remember { ReorderState() }

    val searching = query.isNotBlank()
    val todayOpen = allTasks.count { !it.completed && it.dateEpochDay <= today.toEpochDay() }
    val todayDone = allTasks.count { it.completed && it.dateEpochDay == today.toEpochDay() }

    val byPriority = settings.todaySort == "PRIORITY"
    val overdue = allTasks.filter { !it.completed && it.dateEpochDay < today.toEpochDay() }
        .sortedWith(
            if (byPriority) {
                compareByDescending<TaskEntity> { it.priority }.thenBy { it.dateEpochDay }.thenBy { it.id }
            } else {
                compareBy({ it.dateEpochDay }, { it.timeMinutes }, { it.id })
            },
        )
    val todayList = allTasks.filter {
        it.dateEpochDay == today.toEpochDay() && (settings.showCompletedOnToday || !it.completed)
    }.sortedWith(
        if (byPriority) {
            compareBy<TaskEntity> { it.completed }
                .thenByDescending { it.priority }
                .thenBy { TaskOrder.timeRank(it.timeMinutes) }
                .thenBy { it.id }
        } else {
            // Time first, then the manual order a drag wrote, so reordering
            // only changes the order inside one time slot.
            compareBy<TaskEntity> { it.completed }
                .thenBy { TaskOrder.timeRank(it.timeMinutes) }
                .thenBy { TaskOrder.manualRank(it.sortOrder) }
                .thenBy { it.id }
        },
    )

    val currentTodayIds by rememberUpdatedState(todayList.map { it.id })
    val shownToday = if (reorder.draggingId == null) {
        todayList
    } else {
        val byId = todayList.associateBy { it.id }
        reorder.order.mapNotNull { byId[it] }
    }
    // Dragging only makes sense on the plain Today list, where time order
    // (with the manual order inside a time slot) is the sort.
    val canReorder = filter == TaskFilter.TODAY && !searching && !byPriority && selectedIds.isEmpty()

    val filtered: List<TaskEntity> = when {
        searching -> allTasks.filter {
            it.title.contains(query, ignoreCase = true) || it.notes.contains(query, ignoreCase = true)
        }.sortedBy { it.dateEpochDay }
        filter == TaskFilter.UPCOMING -> allTasks.filter { !it.completed && it.dateEpochDay > today.toEpochDay() }
            .sortedBy { it.dateEpochDay }
        filter == TaskFilter.COMPLETED -> allTasks.filter { it.completed }.sortedByDescending { it.completedAtEpochMs }
        filter == TaskFilter.STARRED -> allTasks.filter { it.starred }.sortedBy { it.dateEpochDay }
        filter == TaskFilter.CATEGORY -> allTasks.filter { it.categoryId == filterCategoryId }.sortedBy { it.dateEpochDay }
        else -> todayList
    }

    fun toggleSelect(task: TaskEntity) {
        selectedIds = if (selectedIds.contains(task.id)) selectedIds - task.id else selectedIds + task.id
    }

    fun moveTask(task: TaskEntity, delta: Int) {
        val index = todayList.indexOfFirst { it.id == task.id }
        val target = index + delta
        if (index < 0 || target !in todayList.indices) return
        scope.launch {
            repo.renumberSortOrder(TaskOrder.move(todayList, index, target).map { it.id })
        }
    }

    fun deleteWithUndo(tasks: List<TaskEntity>) {
        if (tasks.isEmpty()) return
        val message = if (tasks.size == 1) {
            context.getString(R.string.task_deleted_message)
        } else {
            context.getString(R.string.tasks_deleted_message, tasks.size)
        }
        scope.launch {
            val deleted = repo.deleteTasksForUndo(tasks)
            var restored = false
            try {
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
                restored = result == SnackbarResult.ActionPerformed
            } finally {
                // Runs even when the screen leaves the composition, so kept
                // attachment files are never orphaned.
                withContext(NonCancellable) {
                    if (restored) repo.restoreDeletedTasks(deleted) else repo.discardDeletedTasks(deleted)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HeroHeader(openCount = todayOpen, doneCount = todayDone)
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showSearch) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = {
                        showSearch = false
                        query = ""
                    }) { Text(stringResource(R.string.clear_word)) }
                } else {
                    TextButton(onClick = { showSearch = true }) {
                        androidx.compose.material3.Icon(imageVector = ToIcons.Search, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.search_hint))
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
            ) {
                AppChip(
                    text = stringResource(if (byPriority) R.string.sort_priority else R.string.sort_time),
                    selected = byPriority,
                    onClick = {
                        scope.launch {
                            repo.prefs.setTodaySort(if (byPriority) "TIME" else "PRIORITY")
                        }
                    },
                )
                Spacer(modifier = Modifier.width(8.dp))
                AppChip(stringResource(R.string.seg_today), filter == TaskFilter.TODAY && !searching, {
                    filter = TaskFilter.TODAY
                })
                Spacer(modifier = Modifier.width(8.dp))
                AppChip(stringResource(R.string.seg_upcoming), filter == TaskFilter.UPCOMING && !searching, {
                    filter = TaskFilter.UPCOMING
                })
                Spacer(modifier = Modifier.width(8.dp))
                AppChip(stringResource(R.string.seg_completed), filter == TaskFilter.COMPLETED && !searching, {
                    filter = TaskFilter.COMPLETED
                })
                Spacer(modifier = Modifier.width(8.dp))
                AppChip(stringResource(R.string.seg_starred), filter == TaskFilter.STARRED && !searching, {
                    filter = TaskFilter.STARRED
                })
                categories.forEach { category ->
                    Spacer(modifier = Modifier.width(8.dp))
                    AppChip(
                        text = category.name,
                        selected = filter == TaskFilter.CATEGORY && filterCategoryId == category.id && !searching,
                        onClick = {
                            filter = TaskFilter.CATEGORY
                            filterCategoryId = category.id
                        },
                        dotColor = category.colorHex.toComposeColor(),
                    )
                }
            }
        }

        if (selectedIds.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.selected_count, selectedIds.size),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        val picked = allTasks.filter { selectedIds.contains(it.id) }
                        scope.launch {
                            repo.bulkComplete(picked)
                            selectedIds = emptySet()
                        }
                    }) { Text(stringResource(R.string.complete_word)) }
                    TextButton(onClick = { confirmDeleteSelected = true }) {
                        Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { selectedIds = emptySet() }) {
                        Text(stringResource(R.string.clear_word))
                    }
                }
            }
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (!searching && filter == TaskFilter.TODAY) {
                if (overdue.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.today_overdue),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp),
                        )
                    }
                    items(overdue, key = { "overdue-${it.id}" }) { task ->
                        SwipeableTaskCard(
                            modifier = Modifier.animateItem(),
                            repo = repo,
                            task = task,
                            category = categoryById[task.categoryId],
                            selected = selectedIds.contains(task.id),
                            selectionMode = selectedIds.isNotEmpty(),
                            onClick = { if (selectedIds.isNotEmpty()) toggleSelect(task) else onOpenTask(task.id) },
                            onLongClick = { contextTask = task },
                            onToggleComplete = { scope.launch { repo.setTaskCompleted(task, !task.completed) } },
                            onToggleStar = { scope.launch { repo.toggleStarred(task.id) } },
                            onDeleteRequest = { pendingDelete = task },
                        )
                    }
                }
                if (todayList.isEmpty() && overdue.isEmpty()) {
                    item {
                        EmptyState(
                            title = stringResource(R.string.empty_today_title),
                            body = stringResource(R.string.empty_today_body),
                            actionLabel = stringResource(R.string.add_task),
                            onAction = { onAddTask(today) },
                        )
                    }
                } else {
                    items(shownToday, key = { "today-${it.id}-${it.dateEpochDay}" }) { task ->
                        val dragging = reorder.draggingId == task.id
                        SwipeableTaskCard(
                            modifier = if (dragging) {
                                Modifier
                                    .zIndex(1f)
                                    .graphicsLayer {
                                        translationY = reorder.dragOffset
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                    .onGloballyPositioned { reorder.onRowHeight(task.id, it.size.height) }
                            } else {
                                Modifier
                                    .animateItem()
                                    .onGloballyPositioned { reorder.onRowHeight(task.id, it.size.height) }
                            },
                            repo = repo,
                            task = task,
                            category = categoryById[task.categoryId],
                            selected = selectedIds.contains(task.id),
                            selectionMode = selectedIds.isNotEmpty(),
                            onClick = { if (selectedIds.isNotEmpty()) toggleSelect(task) else onOpenTask(task.id) },
                            onLongClick = { contextTask = task },
                            onToggleComplete = { scope.launch { repo.setTaskCompleted(task, !task.completed) } },
                            onToggleStar = { scope.launch { repo.toggleStarred(task.id) } },
                            onDeleteRequest = { pendingDelete = task },
                            dragHandle = if (canReorder) {
                                Modifier
                                    .size(32.dp)
                                    .pointerInput(task.id) {
                                        detectDragGestures(
                                            onDragStart = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                reorder.start(task.id, currentTodayIds)
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                reorder.drag(amount.y)
                                            },
                                            onDragEnd = {
                                                val ids = reorder.finish()
                                                if (ids != currentTodayIds) scope.launch { repo.renumberSortOrder(ids) }
                                            },
                                            onDragCancel = { reorder.cancel() },
                                        )
                                    }
                            } else {
                                null
                            },
                        )
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.empty_segment_title),
                        body = stringResource(R.string.empty_segment_body),
                    )
                }
            } else {
                items(filtered, key = { "list-${it.id}-${it.dateEpochDay}-${it.completed}" }) { task ->
                    SwipeableTaskCard(
                        modifier = Modifier.animateItem(),
                        repo = repo,
                        task = task,
                        category = categoryById[task.categoryId],
                        selected = selectedIds.contains(task.id),
                        selectionMode = selectedIds.isNotEmpty(),
                        onClick = { if (selectedIds.isNotEmpty()) toggleSelect(task) else onOpenTask(task.id) },
                        onLongClick = { contextTask = task },
                        onToggleComplete = { scope.launch { repo.setTaskCompleted(task, !task.completed) } },
                        onToggleStar = { scope.launch { repo.toggleStarred(task.id) } },
                        onDeleteRequest = { pendingDelete = task },
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Button(onClick = { quickAdd = true }, modifier = Modifier.weight(1f)) {
                Text("+ ${stringResource(R.string.add_task)}")
            }
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedButton(onClick = onOpenSmart, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.smart_create))
            }
        }
    }

    if (confirmDeleteSelected) {
        ConfirmDialog(
            title = stringResource(R.string.delete_selected_confirm_title),
            body = stringResource(R.string.delete_selected_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = {
                val picked = allTasks.filter { selectedIds.contains(it.id) }
                selectedIds = emptySet()
                confirmDeleteSelected = false
                deleteWithUndo(picked)
            },
            onDismiss = { confirmDeleteSelected = false },
        )
    }

    val contextValue = contextTask
    if (contextValue != null) {
        val contextIndex = todayList.indexOfFirst { it.id == contextValue.id }
        TaskContextSheet(
            repo = repo,
            task = contextValue,
            category = categoryById[contextValue.categoryId],
            onDismiss = { contextTask = null },
            onOpen = { onOpenTask(contextValue.id) },
            onSelect = { selectedIds = selectedIds + contextValue.id },
            onDelete = { pendingDelete = contextValue },
            onMoveUp = if (byPriority || contextIndex <= 0) null else { { moveTask(contextValue, -1) } },
            onMoveDown = if (byPriority || contextIndex < 0 || contextIndex >= todayList.lastIndex) {
                null
            } else {
                { { moveTask(contextValue, 1) } }
            },
        )
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        ConfirmDialog(
            title = stringResource(R.string.delete_task_confirm_title),
            body = stringResource(R.string.delete_task_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = {
                pendingDelete = null
                deleteWithUndo(listOf(toDelete))
            },
            onDismiss = { pendingDelete = null },
        )
    }

    if (quickAdd) {
        QuickAddSheet(
            repo = repo,
            settings = settings,
            categories = categories,
            onDismiss = { quickAdd = false },
            onMoreOptions = { parsed ->
                quickAdd = false
                onMoreOptions(parsed)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAddSheet(
    repo: ToListRepository,
    settings: AppSettings,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onMoreOptions: (ParsedTask) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val smartOptions = SmartOptions(
        dates = settings.smartDates,
        times = settings.smartTimes,
        categories = settings.smartCategories,
        priority = settings.smartPriority,
        repeat = settings.smartRepeat,
    )
    val parsed = remember(text, smartOptions) {
        if (text.isBlank()) null else SmartParser.parse(text, LocalDate.now(), smartOptions)
    }
    val matchedCategory = parsed?.let { result ->
        categories.firstOrNull { it.name.equals(result.categoryName, ignoreCase = true) }
    }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.quick_add_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(stringResource(R.string.quick_add_hint)) },
                minLines = 1,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            val preview = parsed
            if (preview != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    AppChip(formatDate(LocalDate.ofEpochDay(preview.dateEpochDay)), false, {})
                    if (preview.timeMinutes >= 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        AppChip(formatTimeMinutes(preview.timeMinutes), false, {})
                    }
                    if (preview.categoryName.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = preview.categoryName,
                            selected = false,
                            onClick = {},
                            dotColor = matchedCategory?.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (preview.priority > 1) {
                        Spacer(modifier = Modifier.width(8.dp))
                        AppChip(priorityLabel(preview.priority), false, {}, dotColor = priorityColor(preview.priority))
                    }
                    if (preview.repeatType != "NONE") {
                        Spacer(modifier = Modifier.width(8.dp))
                        AppChip(repeatLabel(preview.repeatType, preview.repeatWeekdays), false, {})
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        val base = parsed ?: ParsedTask(text.trim(), LocalDate.now().toEpochDay())
                        onMoreOptions(base)
                    },
                    enabled = text.isNotBlank(),
                ) { Text(stringResource(R.string.quick_add_more)) }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = {
                        val result = parsed ?: ParsedTask(text.trim(), LocalDate.now().toEpochDay())
                        val categoryId = categories
                            .firstOrNull { it.name.equals(result.categoryName, ignoreCase = true) }
                            ?.id ?: 0L
                        val now = System.currentTimeMillis()
                        scope.launch {
                            repo.saveTask(
                                TaskEntity(
                                    title = result.title,
                                    categoryId = categoryId,
                                    priority = result.priority,
                                    dateEpochDay = result.dateEpochDay,
                                    timeMinutes = result.timeMinutes,
                                    reminderMinutesBefore = result.reminderMinutesBefore,
                                    repeatType = result.repeatType,
                                    repeatInterval = result.repeatInterval,
                                    repeatWeekdays = result.repeatWeekdays,
                                    createdAtEpochMs = now,
                                    updatedAtEpochMs = now,
                                ),
                                emptyList(),
                            )
                        }
                        text = ""
                        onDismiss()
                    },
                    enabled = text.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.add_word)) }
            }
        }
    }
}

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

@Composable
fun SmartCreateScreen(
    repo: ToListRepository,
    onBack: () -> Unit,
    onUseParsed: (ParsedTask) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var parsed by remember { mutableStateOf<ParsedTask?>(null) }
    var showScan by remember { mutableStateOf(false) }
    val categories by repo.categories.collectAsState(initial = emptyList())
    val settings by repo.settings.collectAsState(initial = AppSettings())
    val smartOptions = SmartOptions(
        dates = settings.smartDates,
        times = settings.smartTimes,
        categories = settings.smartCategories,
        priority = settings.smartPriority,
        repeat = settings.smartRepeat,
    )
    val examples = listOf(
        stringResource(R.string.smart_example_1),
        stringResource(R.string.smart_example_2),
        stringResource(R.string.smart_example_3),
        stringResource(R.string.smart_example_4),
    )
    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(title = stringResource(R.string.smart_title), onBack = onBack)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
        ) {
            item {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        parsed = null
                    },
                    placeholder = { Text(stringResource(R.string.smart_hint)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { parsed = SmartParser.parse(text, LocalDate.now(), smartOptions) },
                        enabled = text.isNotBlank(),
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.smart_analyze)) }
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedButton(onClick = { showScan = true }) { Text(stringResource(R.string.smart_scan)) }
                }
                Spacer(modifier = Modifier.height(18.dp))
                SectionTitle(stringResource(R.string.smart_examples_title))
                Spacer(modifier = Modifier.height(8.dp))
            }
            items(examples) { example ->
                OutlinedButton(
                    onClick = { text = example },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) { Text(example) }
            }
            if (showScan) {
                item {
                    SmartScanDialog(
                        onDismiss = { showScan = false },
                        onText = { scanned ->
                            text = scanned
                            parsed = null
                        },
                    )
                }
            }
            parsed?.let { result ->
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    SectionTitle(stringResource(R.string.smart_preview_title))
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(result.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(8.dp))
                            PreviewRow(stringResource(R.string.smart_field_date), formatDate(LocalDate.ofEpochDay(result.dateEpochDay)))
                            PreviewRow(
                                stringResource(R.string.smart_field_time),
                                if (result.timeMinutes >= 0) formatTimeMinutes(result.timeMinutes) else stringResource(R.string.field_no_time),
                            )
                            PreviewRow(
                                stringResource(R.string.smart_field_category),
                                result.categoryName.ifBlank { stringResource(R.string.none_word) },
                            )
                            if (result.categoryName.isNotBlank() && categories.none {
                                    it.name.equals(result.categoryName, ignoreCase = true)
                                }
                            ) {
                                Text(
                                    text = stringResource(R.string.smart_category_missing),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                            PreviewRow(stringResource(R.string.smart_field_priority), priorityLabel(result.priority))
                            PreviewRow(stringResource(R.string.smart_field_repeat), repeatLabel(result.repeatType, result.repeatWeekdays))
                            PreviewRow(stringResource(R.string.smart_field_reminder), reminderLabel(result.reminderMinutesBefore))
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { onUseParsed(result) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.smart_use)) }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SmartScanDialog(onDismiss: () -> Unit, onText: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var imagePath by remember { mutableStateOf<String?>(null) }
    var recognized by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var cameraTarget by remember { mutableStateOf<String?>(null) }

    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) { copyAttachment(context, uri, "image") }
                if (copied != null) {
                    imagePath = copied
                    recognized = ""
                }
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) {
            imagePath = cameraTarget
            recognized = ""
        }
    }

    fun runOcr() {
        val path = imagePath ?: return
        busy = true
        scope.launch {
            val bitmap: Bitmap? = withContext(Dispatchers.IO) { decodeSampledFile(path, 1600) }
            if (bitmap == null) {
                busy = false
                return@launch
            }
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { result ->
                    recognized = result.text
                    busy = false
                    recognizer.close()
                }
                .addOnFailureListener {
                    busy = false
                    recognizer.close()
                }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.smart_scan_title)) },
        text = {
            Column {
                val path = imagePath
                if (path != null) {
                    var bitmap by remember(path) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(path) {
                        bitmap = withContext(Dispatchers.IO) { decodeSampledFile(path, 900) }
                    }
                    val shown = bitmap
                    if (shown != null) {
                        Image(
                            bitmap = shown.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                Row {
                    OutlinedButton(onClick = { pickLauncher.launch(arrayOf("image/*")) }) {
                        Text(stringResource(R.string.scan_pick_image))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(onClick = {
                        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
                        val file = File(dir, "scan-${System.currentTimeMillis()}.jpg")
                        cameraTarget = file.absolutePath
                        val uri = androidx.core.content.FileProvider.getUriForFile(
                            context,
                            "com.tolist.app.fileprovider",
                            file,
                        )
                        cameraLauncher.launch(uri)
                    }) { Text(stringResource(R.string.scan_camera)) }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { runOcr() },
                    enabled = imagePath != null && !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(if (busy) R.string.scan_reading else R.string.scan_read_text)) }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = recognized,
                    onValueChange = { recognized = it },
                    placeholder = { Text(stringResource(R.string.scan_result_hint)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onText(recognized)
                    onDismiss()
                },
                enabled = recognized.isNotBlank(),
            ) { Text(stringResource(R.string.scan_use)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_word)) }
        },
    )
}

@Composable
private fun PreviewRow(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(110.dp),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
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
