package com.tolist.app.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.ParsedTask
import com.tolist.app.domain.ReminderTime
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.SmartOptions
import com.tolist.app.domain.SmartParser
import com.tolist.app.domain.TaskOrder
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

private enum class TaskFilter { TODAY, UPCOMING, COMPLETED, STARRED, CATEGORY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskContextSheet(
    repo: ToListRepository,
    task: TaskEntity,
    category: CategoryEntity?,
    onDismiss: () -> Unit,
    onToggleComplete: (TaskEntity) -> Unit,
    onOpen: () -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    // Set when Move to tomorrow needs the occurrence or the series choice.
    var moveChoice by remember { mutableStateOf(false) }
    // Actions run on the app scope: the sheet is dismissed right after they
    // start, and a scope tied to the sheet would cancel them mid-write.
    val scope = repo.appScope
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
            repo.duplicateTask(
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
                .sheetEnter()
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
                onToggleComplete(task)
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
                // A repeating task keeps its own schedule: the old anchor is
                // right for one occurrence and wrong for the whole series, so
                // the choice is offered instead of guessing.
                if (task.repeatType == "NONE") {
                    scope.launch { repo.moveTaskToDate(task, LocalDate.now().plusDays(1)) }
                    onDismiss()
                } else {
                    moveChoice = true
                }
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

    if (moveChoice) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { moveChoice = false },
            title = { Text(stringResource(R.string.move_tomorrow_word)) },
            text = { Text(stringResource(R.string.move_repeat_body)) },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        moveChoice = false
                        scope.launch { repo.moveTaskToDate(task, LocalDate.now().plusDays(1)) }
                        onDismiss()
                    }) { Text(stringResource(R.string.move_this_occurrence)) }
                    TextButton(onClick = {
                        moveChoice = false
                        scope.launch { repo.moveTaskToDate(task, LocalDate.now().plusDays(1), moveSeries = true) }
                        onDismiss()
                    }) { Text(stringResource(R.string.move_whole_series)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { moveChoice = false }) { Text(stringResource(R.string.cancel_word)) }
            },
        )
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
    onToggleComplete: (TaskEntity) -> Unit,
    onBulkComplete: (List<TaskEntity>) -> Unit,
    onOpenTask: (Long) -> Unit,
    onAddTask: (LocalDate?) -> Unit,
    onMoreOptions: (ParsedTask) -> Unit,
    onOpenSmart: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var quickAdd by remember { mutableStateOf(false) }
    val allTasks by repo.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    var filter by remember { mutableStateOf(TaskFilter.TODAY) }
    var filterCategoryId by remember { mutableStateOf(0L) }
    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    var confirmDeleteCompleted by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TaskEntity?>(null) }
    var contextTask by remember { mutableStateOf<TaskEntity?>(null) }
    val today = rememberToday()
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
        // The app scope outlives this tab: leaving it must not commit the
        // deletion before the undo can be chosen.
        repo.appScope.launch {
            val deleted = repo.deleteTasksForUndo(tasks)
            var restored = false
            try {
                // The app scope outlives the tab, so the snackbar and its undo
                // survive a tab change. The timeout keeps the deletion from
                // waiting forever if the whole host leaves the screen (lock,
                // editor) and the snackbar is never dismissed.
                val result = withTimeoutOrNull(20_000L) {
                    snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Long,
                    )
                }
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
        HeroHeader(openCount = todayOpen, doneCount = todayDone, date = today)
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
        }
        // The row scrolls edge to edge: the next chip peeks in at the edge,
        // which is the hint that there are more filters.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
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
                        onBulkComplete(picked)
                        selectedIds = emptySet()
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

        if (!searching && filter == TaskFilter.COMPLETED && filtered.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { confirmDeleteCompleted = true }) {
                    Text(
                        text = stringResource(R.string.delete_completed_word),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 4.dp),
        ) {
            if (!searching && filter == TaskFilter.TODAY) {
                if (overdue.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.today_overdue),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(overdue, key = { "overdue-${it.id}" }) { task ->
                        SwipeableTaskCard(
                            modifier = Modifier.animateItem(placementSpec = Motion.ListPlacement),
                            repo = repo,
                            task = task,
                            category = categoryById[task.categoryId],
                            selected = selectedIds.contains(task.id),
                            selectionMode = selectedIds.isNotEmpty(),
                            onClick = { if (selectedIds.isNotEmpty()) toggleSelect(task) else onOpenTask(task.id) },
                            onLongClick = { contextTask = task },
                            onToggleComplete = { onToggleComplete(task) },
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
                                    .animateItem(placementSpec = Motion.ListPlacement)
                                    .onGloballyPositioned { reorder.onRowHeight(task.id, it.size.height) }
                            },
                            repo = repo,
                            task = task,
                            category = categoryById[task.categoryId],
                            selected = selectedIds.contains(task.id),
                            selectionMode = selectedIds.isNotEmpty(),
                            onClick = { if (selectedIds.isNotEmpty()) toggleSelect(task) else onOpenTask(task.id) },
                            onLongClick = { contextTask = task },
                            onToggleComplete = { onToggleComplete(task) },
                            onToggleStar = { scope.launch { repo.toggleStarred(task.id) } },
                            onDeleteRequest = { pendingDelete = task },
                            dragHandle = if (canReorder) {
                                Modifier
                                    .size(40.dp)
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
                    val completedSegment = !searching && filter == TaskFilter.COMPLETED
                    EmptyState(
                        title = stringResource(
                            if (completedSegment) R.string.empty_completed_title else R.string.empty_segment_title,
                        ),
                        body = stringResource(
                            if (completedSegment) R.string.empty_completed_body else R.string.empty_segment_body,
                        ),
                    )
                }
            } else {
                items(filtered, key = { "list-${it.id}-${it.dateEpochDay}-${it.completed}" }) { task ->
                    SwipeableTaskCard(
                        modifier = Modifier.animateItem(placementSpec = Motion.ListPlacement),
                        repo = repo,
                        task = task,
                        category = categoryById[task.categoryId],
                        selected = selectedIds.contains(task.id),
                        selectionMode = selectedIds.isNotEmpty(),
                        onClick = { if (selectedIds.isNotEmpty()) toggleSelect(task) else onOpenTask(task.id) },
                        onLongClick = { contextTask = task },
                        onToggleComplete = { onToggleComplete(task) },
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

    if (confirmDeleteCompleted) {
        ConfirmDialog(
            title = stringResource(R.string.delete_completed_confirm_title),
            body = stringResource(R.string.delete_completed_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = {
                confirmDeleteCompleted = false
                scope.launch { repo.deleteCompletedTasks() }
            },
            onDismiss = { confirmDeleteCompleted = false },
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
            onToggleComplete = onToggleComplete,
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
    // A reminder whose trigger already passed would be silently dropped when
    // the alarm is scheduled, so warn here and save the task without it.
    val reminderInPast = parsed != null && ReminderTime.isPast(
        parsed.dateEpochDay,
        parsed.timeMinutes,
        parsed.reminderMinutesBefore,
    )

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .sheetEnter()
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
            androidx.compose.animation.AnimatedVisibility(
                visible = preview != null,
                enter = androidx.compose.animation.expandVertically(animationSpec = Motion.enter()) +
                    androidx.compose.animation.fadeIn(animationSpec = Motion.enter()),
                exit = androidx.compose.animation.shrinkVertically(animationSpec = Motion.exit()) +
                    androidx.compose.animation.fadeOut(animationSpec = Motion.exit()),
            ) {
                if (preview != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        AppChip(formatDate(LocalDate.ofEpochDay(preview.dateEpochDay)), false, {}, withHaptic = false)
                        if (preview.timeMinutes >= 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppChip(formatTimeMinutes(preview.timeMinutes), false, {}, withHaptic = false)
                        }
                        if (preview.categoryName.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppChip(
                                text = preview.categoryName,
                                selected = false,
                                onClick = {},
                                dotColor = matchedCategory?.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary,
                                withHaptic = false,
                            )
                        }
                        if (preview.priority > 1) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppChip(priorityLabel(preview.priority), false, {}, dotColor = priorityColor(preview.priority), withHaptic = false)
                        }
                        if (preview.repeatType != "NONE") {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppChip(repeatLabel(preview.repeatType, preview.repeatWeekdays), false, {}, withHaptic = false)
                        }
                    }
                    if (reminderInPast) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.editor_reminder_past),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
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
                        val reminderPast = ReminderTime.isPast(
                            result.dateEpochDay,
                            result.timeMinutes,
                            result.reminderMinutesBefore,
                        )
                        scope.launch {
                            repo.saveTask(
                                TaskEntity(
                                    title = result.title,
                                    categoryId = categoryId,
                                    priority = result.priority,
                                    dateEpochDay = result.dateEpochDay,
                                    timeMinutes = result.timeMinutes,
                                    reminderMinutesBefore = if (reminderPast) -1 else result.reminderMinutesBefore,
                                    repeatType = result.repeatType,
                                    repeatInterval = result.repeatInterval,
                                    repeatWeekdays = result.repeatWeekdays,
                                    repeatAnchorDay = RepeatLogic.startAnchor(
                                        result.repeatType,
                                        LocalDate.ofEpochDay(result.dateEpochDay),
                                    ),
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
