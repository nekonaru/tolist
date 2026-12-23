package com.tolist.app.ui

import android.content.Intent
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tolist.app.R
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.ParsedTask
import com.tolist.app.domain.TaskOrder
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskContextSheet(
    task: TaskEntity,
    category: CategoryEntity?,
    onDismiss: () -> Unit,
    onToggleComplete: (TaskEntity) -> Unit,
    onToggleStar: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onMoveTomorrow: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    // Set when Move to tomorrow needs the occurrence or the series choice.
    var moveChoice by remember { mutableStateOf(false) }
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                onToggleStar()
                onDismiss()
            }
            ContextAction(label = stringResource(R.string.duplicate_word), icon = ToIcons.Copy) {
                onDuplicate()
                onDismiss()
            }
            ContextAction(label = stringResource(R.string.share_word), icon = ToIcons.Share) {
                onShare()
                onDismiss()
            }
            ContextAction(label = stringResource(R.string.move_tomorrow_word), icon = ToIcons.Calendar) {
                // A repeating task keeps its own schedule: the old anchor is
                // right for one occurrence and wrong for the whole series, so
                // the choice is offered instead of guessing.
                if (task.repeatType == "NONE") {
                    onMoveTomorrow(false)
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
                        onMoveTomorrow(false)
                        onDismiss()
                    }) { Text(stringResource(R.string.move_this_occurrence)) }
                    TextButton(onClick = {
                        moveChoice = false
                        onMoveTomorrow(true)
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
    snackbarHostState: SnackbarHostState,
    onToggleComplete: (TaskEntity) -> Unit,
    onBulkComplete: (List<TaskEntity>) -> Unit,
    onOpenTask: (Long) -> Unit,
    onAddTask: (LocalDate?) -> Unit,
    onMoreOptions: (ParsedTask) -> Unit,
    onOpenSmart: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: TodayViewModel = viewModel(
        factory = viewModelFactory {
            initializer { TodayViewModel(repo, repo.appScope) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val today = rememberToday()
    LaunchedEffect(today) { viewModel.setToday(today) }
    val haptic = LocalHapticFeedback.current
    val undoLabel = stringResource(R.string.undo_word)
    val reorder = remember { ReorderState() }

    val showUndo: suspend (String) -> Boolean = { message ->
        withTimeoutOrNull(20_000L) {
            snackbarHostState.showSnackbar(
                message = message,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
        } == SnackbarResult.ActionPerformed
    }

    fun shareTask(task: TaskEntity) {
        // The app scope outlives the sheet: sharing must finish after it closes.
        repo.appScope.launch {
            val text = viewModel.shareText(task)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_word)))
        }
    }

    val currentTodayIds by rememberUpdatedState(state.todayTasks.map { it.id })
    val shownToday = if (reorder.draggingId == null) {
        state.todayTasks
    } else {
        val byId = state.todayTasks.associateBy { it.id }
        reorder.order.mapNotNull { byId[it] }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HeroHeader(openCount = state.openTodayCount, doneCount = state.doneTodayCount, date = today)
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.searchOpen) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = viewModel::closeSearch) { Text(stringResource(R.string.clear_word)) }
                } else {
                    TextButton(onClick = viewModel::openSearch) {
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
                text = stringResource(if (state.byPriority) R.string.sort_priority else R.string.sort_time),
                selected = state.byPriority,
                onClick = viewModel::toggleSort,
            )
            Spacer(modifier = Modifier.width(8.dp))
            AppChip(stringResource(R.string.seg_today), state.filter == TodayFilter.TODAY && !state.searching, {
                viewModel.setFilter(TodayFilter.TODAY)
            })
            Spacer(modifier = Modifier.width(8.dp))
            AppChip(stringResource(R.string.seg_upcoming), state.filter == TodayFilter.UPCOMING && !state.searching, {
                viewModel.setFilter(TodayFilter.UPCOMING)
            })
            Spacer(modifier = Modifier.width(8.dp))
            AppChip(stringResource(R.string.seg_completed), state.filter == TodayFilter.COMPLETED && !state.searching, {
                viewModel.setFilter(TodayFilter.COMPLETED)
            })
            Spacer(modifier = Modifier.width(8.dp))
            AppChip(stringResource(R.string.seg_starred), state.filter == TodayFilter.STARRED && !state.searching, {
                viewModel.setFilter(TodayFilter.STARRED)
            })
            state.categories.forEach { category ->
                Spacer(modifier = Modifier.width(8.dp))
                AppChip(
                    text = category.name,
                    selected = state.filter == TodayFilter.CATEGORY &&
                        state.filterCategoryId == category.id &&
                        !state.searching,
                    onClick = { viewModel.setCategoryFilter(category.id) },
                    dotColor = category.colorHex.toComposeColor(),
                )
            }
        }

        if (state.selectedIds.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.selected_count, state.selectedIds.size),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { viewModel.bulkComplete(onBulkComplete) }) {
                        Text(stringResource(R.string.complete_word))
                    }
                    TextButton(onClick = viewModel::requestDeleteSelected) {
                        Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = viewModel::clearSelection) {
                        Text(stringResource(R.string.clear_word))
                    }
                }
            }
        }

        if (!state.searching && state.filter == TodayFilter.COMPLETED && state.visibleTasks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = viewModel::requestDeleteCompleted) {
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
            if (!state.searching && state.filter == TodayFilter.TODAY) {
                if (state.overdue.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.today_overdue),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(state.overdue, key = { "overdue-${it.id}" }) { task ->
                        SwipeableTaskCard(
                            modifier = Modifier.animateItem(placementSpec = Motion.ListPlacement),
                            repo = repo,
                            task = task,
                            category = state.categoryById[task.categoryId],
                            selected = state.selectedIds.contains(task.id),
                            selectionMode = state.selectedIds.isNotEmpty(),
                            onClick = { viewModel.onTaskClick(task, onOpenTask) },
                            onLongClick = { viewModel.openContext(task) },
                            onToggleComplete = { onToggleComplete(task) },
                            onToggleStar = { viewModel.toggleStar(task) },
                            onDeleteRequest = { viewModel.requestDelete(task) },
                        )
                    }
                }
                if (state.todayTasks.isEmpty() && state.overdue.isEmpty()) {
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
                            category = state.categoryById[task.categoryId],
                            selected = state.selectedIds.contains(task.id),
                            selectionMode = state.selectedIds.isNotEmpty(),
                            onClick = { viewModel.onTaskClick(task, onOpenTask) },
                            onLongClick = { viewModel.openContext(task) },
                            onToggleComplete = { onToggleComplete(task) },
                            onToggleStar = { viewModel.toggleStar(task) },
                            onDeleteRequest = { viewModel.requestDelete(task) },
                            dragHandle = if (state.canReorder) {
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
                                                if (ids != currentTodayIds) viewModel.reorder(ids)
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
            } else if (state.visibleTasks.isEmpty()) {
                item {
                    val completedSegment = !state.searching && state.filter == TodayFilter.COMPLETED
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
                items(state.visibleTasks, key = { "list-${it.id}-${it.dateEpochDay}-${it.completed}" }) { task ->
                    SwipeableTaskCard(
                        modifier = Modifier.animateItem(placementSpec = Motion.ListPlacement),
                        repo = repo,
                        task = task,
                        category = state.categoryById[task.categoryId],
                        selected = state.selectedIds.contains(task.id),
                        selectionMode = state.selectedIds.isNotEmpty(),
                        onClick = { viewModel.onTaskClick(task, onOpenTask) },
                        onLongClick = { viewModel.openContext(task) },
                        onToggleComplete = { onToggleComplete(task) },
                        onToggleStar = { viewModel.toggleStar(task) },
                        onDeleteRequest = { viewModel.requestDelete(task) },
                    )
                }
                if (!state.searching && state.filter == TodayFilter.COMPLETED && state.completedHasMore) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            TextButton(onClick = viewModel::loadMoreCompleted) {
                                Text(stringResource(R.string.load_more_word))
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Button(onClick = viewModel::openQuickAdd, modifier = Modifier.weight(1f)) {
                Text("+ ${stringResource(R.string.add_task)}")
            }
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedButton(onClick = onOpenSmart, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.smart_create))
            }
        }
    }

    if (state.confirmDeleteSelected) {
        ConfirmDialog(
            title = stringResource(R.string.delete_selected_confirm_title),
            body = stringResource(R.string.delete_selected_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = {
                val count = state.selectedIds.size
                val message = if (count == 1) {
                    context.getString(R.string.task_deleted_message)
                } else {
                    context.getString(R.string.tasks_deleted_message, count)
                }
                viewModel.confirmDeleteSelected { showUndo(message) }
            },
            onDismiss = viewModel::cancelDeleteSelected,
        )
    }

    if (state.confirmDeleteCompleted) {
        ConfirmDialog(
            title = stringResource(R.string.delete_completed_confirm_title),
            body = stringResource(R.string.delete_completed_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = viewModel::confirmDeleteCompleted,
            onDismiss = viewModel::cancelDeleteCompleted,
        )
    }

    val contextValue = state.contextTask
    if (contextValue != null) {
        val contextIndex = state.todayTasks.indexOfFirst { it.id == contextValue.id }
        TaskContextSheet(
            task = contextValue,
            category = state.categoryById[contextValue.categoryId],
            onDismiss = viewModel::dismissContext,
            onToggleComplete = onToggleComplete,
            onToggleStar = { viewModel.toggleStar(contextValue) },
            onDuplicate = { viewModel.duplicateTask(contextValue, context.getString(R.string.copy_suffix)) },
            onShare = { shareTask(contextValue) },
            onMoveTomorrow = { moveSeries -> viewModel.moveToTomorrow(contextValue, moveSeries) },
            onOpen = { onOpenTask(contextValue.id) },
            onSelect = { viewModel.selectTask(contextValue) },
            onDelete = { viewModel.requestDelete(contextValue) },
            onMoveUp = if (state.byPriority || contextIndex <= 0) {
                null
            } else {
                { viewModel.moveTask(contextValue, -1) }
            },
            onMoveDown = if (state.byPriority || contextIndex < 0 || contextIndex >= state.todayTasks.lastIndex) {
                null
            } else {
                { viewModel.moveTask(contextValue, 1) }
            },
        )
    }

    val toDelete = state.pendingDelete
    if (toDelete != null) {
        ConfirmDialog(
            title = stringResource(R.string.delete_task_confirm_title),
            body = stringResource(R.string.delete_task_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = {
                val message = context.getString(R.string.task_deleted_message)
                viewModel.confirmPendingDelete { showUndo(message) }
            },
            onDismiss = viewModel::cancelPendingDelete,
        )
    }

    if (state.quickAddOpen) {
        QuickAddSheet(
            state = state,
            onTextChange = viewModel::setQuickAddText,
            onSave = viewModel::saveQuickAdd,
            onMoreOptions = { viewModel.quickAddMoreOptions(onMoreOptions) },
            onDismiss = viewModel::dismissQuickAdd,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAddSheet(
    state: TodayUiState,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onMoreOptions: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val parsed = state.quickAddParsed
    val matchedCategory = parsed?.let { result ->
        state.categories.firstOrNull { it.name.equals(result.categoryName, ignoreCase = true) }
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
                text = stringResource(R.string.quick_add_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = state.quickAddText,
                onValueChange = onTextChange,
                placeholder = { Text(stringResource(R.string.quick_add_hint)) },
                minLines = 1,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            androidx.compose.animation.AnimatedVisibility(
                visible = parsed != null,
                enter = androidx.compose.animation.expandVertically(animationSpec = Motion.enter()) +
                    androidx.compose.animation.fadeIn(animationSpec = Motion.enter()),
                exit = androidx.compose.animation.shrinkVertically(animationSpec = Motion.exit()) +
                    androidx.compose.animation.fadeOut(animationSpec = Motion.exit()),
            ) {
                if (parsed != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        AppChip(formatDate(LocalDate.ofEpochDay(parsed.dateEpochDay)), false, {}, withHaptic = false)
                        if (parsed.timeMinutes >= 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppChip(formatTimeMinutes(parsed.timeMinutes), false, {}, withHaptic = false)
                        }
                        if (parsed.categoryName.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppChip(
                                text = parsed.categoryName,
                                selected = false,
                                onClick = {},
                                dotColor = matchedCategory?.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary,
                                withHaptic = false,
                            )
                        }
                        if (parsed.priority > 1) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppChip(priorityLabel(parsed.priority), false, {}, dotColor = priorityColor(parsed.priority), withHaptic = false)
                        }
                        if (parsed.repeatType != "NONE") {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppChip(repeatLabel(parsed.repeatType, parsed.repeatWeekdays), false, {}, withHaptic = false)
                        }
                    }
                    if (state.quickAddReminderInPast) {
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
                    onClick = onMoreOptions,
                    enabled = state.quickAddText.isNotBlank(),
                ) { Text(stringResource(R.string.quick_add_more)) }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = onSave,
                    enabled = state.quickAddText.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.add_word)) }
            }
        }
    }
}
