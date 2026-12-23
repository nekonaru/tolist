package com.tolist.app.ui

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.createSavedStateHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.AttachmentCopyResult
import com.tolist.app.domain.ParsedTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

/** The reminder offsets the editor offers as chips. */
private val REMINDER_CHOICES = listOf(0, 10, 30, 60, 1440)

@Composable
fun TaskEditorScreen(
    repo: ToListRepository,
    taskId: Long,
    presetDate: LocalDate? = null,
    prefill: ParsedTask? = null,
    onToggleComplete: (TaskEntity) -> Unit,
    onBack: () -> Unit,
    onOpenFocus: (Long, String) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val viewModel: EditorViewModel = viewModel(
        factory = viewModelFactory {
            initializer { EditorViewModel(repo, createSavedStateHandle()) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(taskId, presetDate, prefill) { viewModel.open(taskId, presetDate, prefill) }
    // Every path that leaves the editor sends one CLOSE effect, so onBack has
    // one place and a reopened editor never sees a stale flag.
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            if (effect == EditorEffect.CLOSE) onBack()
        }
    }

    var videoPath by remember(taskId) { mutableStateOf<String?>(null) }

    // File copying is IO and stays here: the ViewModel only stages the result.
    fun copyInto(uri: Uri, kind: String) {
        viewModel.beginAttachmentCopy()
        scope.launch {
            when (val result = withContext(Dispatchers.IO) { copyAttachment(context, uri, kind) }) {
                is AttachmentCopyResult.Success ->
                    if (kind == "image") {
                        viewModel.imageCopied(result.path)
                    } else {
                        viewModel.attachmentCopied(result.path, kind)
                    }
                AttachmentCopyResult.TooLarge -> viewModel.attachmentCopyFailed(AttachmentError.TOO_LARGE)
                AttachmentCopyResult.ReadFailed -> viewModel.attachmentCopyFailed(AttachmentError.READ_FAILED)
            }
        }
    }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) copyInto(uri, "image")
    }
    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) copyInto(uri, "audio")
    }
    val videoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) copyInto(uri, "video")
    }

    BackHandler(enabled = state.dirty && !state.saving) { viewModel.requestBack() }

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(
            title = stringResource(if (taskId > 0) R.string.editor_edit_title else R.string.editor_new_title),
            onBack = viewModel::requestBack,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, viewModel.shareText())
                        }
                        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_word)))
                    }) {
                        androidx.compose.material3.Icon(
                            imageVector = ToIcons.Share,
                            contentDescription = stringResource(R.string.content_share_task),
                        )
                    }
                    if (state.existing != null) {
                        TextButton(onClick = { viewModel.duplicate(context.getString(R.string.copy_suffix)) }) {
                            androidx.compose.material3.Icon(
                                imageVector = ToIcons.Copy,
                                contentDescription = stringResource(R.string.content_duplicate_task),
                            )
                        }
                    }
                    TextButton(onClick = {
                        viewModel.toggleStar()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }) {
                        AnimatedStar(
                            starred = state.starred,
                            contentDescription = stringResource(
                                if (state.starred) R.string.content_unstar_task else R.string.content_star_task,
                            ),
                        )
                    }
                }
            },
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
        ) {
            item {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::setTitle,
                    label = { Text(stringResource(R.string.field_title)) },
                    placeholder = { Text(stringResource(R.string.field_title_hint)) },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                val errorText = state.error?.let { error ->
                    stringResource(
                        when (error) {
                            EditorError.TITLE_REQUIRED -> R.string.title_required
                            EditorError.CUSTOM_DAYS_REQUIRED -> R.string.editor_custom_days_required
                            EditorError.REMINDER_PAST -> R.string.editor_reminder_past
                            EditorError.TASK_MISSING -> R.string.editor_task_missing
                            EditorError.TASK_LOADING -> R.string.editor_task_loading
                            EditorError.SAVE_FAILED -> R.string.editor_save_failed
                        },
                    )
                }
                if (errorText != null) {
                    Text(
                        text = errorText,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                if (state.missing && state.error == null) {
                    Text(
                        text = stringResource(R.string.editor_task_missing),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = viewModel::setNotes,
                    label = { Text(stringResource(R.string.field_notes)) },
                    placeholder = { Text(stringResource(R.string.field_notes_hint)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_date))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    AppChip(stringResource(R.string.today_word), state.date == LocalDate.now(), { viewModel.setDate(LocalDate.now()) })
                    Spacer(modifier = Modifier.width(8.dp))
                    AppChip(stringResource(R.string.tomorrow_word), state.date == LocalDate.now().plusDays(1), {
                        viewModel.setDate(LocalDate.now().plusDays(1))
                    })
                    Spacer(modifier = Modifier.width(8.dp))
                    DatePickButton(label = stringResource(R.string.field_date), date = state.date, onPick = viewModel::setDate)
                }
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_time))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    AppChip(stringResource(R.string.field_no_time), !state.hasTime, viewModel::disableTime)
                    Spacer(modifier = Modifier.width(8.dp))
                    TimePickButton(
                        label = stringResource(R.string.field_time),
                        timeMinutes = if (state.hasTime) state.timeMinutes else -1,
                        onPick = viewModel::setTime,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_deadline))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    AppChip(stringResource(R.string.field_no_deadline), !state.hasDeadline, viewModel::disableDeadline)
                    Spacer(modifier = Modifier.width(8.dp))
                    if (!state.hasDeadline) {
                        OutlinedButton(onClick = viewModel::enableDeadline) { Text(stringResource(R.string.field_deadline)) }
                    } else {
                        DatePickButton(
                            label = stringResource(R.string.field_deadline),
                            date = state.deadline,
                            onPick = viewModel::setDeadline,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_category))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    AppChip(stringResource(R.string.none_word), state.categoryId == 0L, { viewModel.setCategory(0L) })
                    state.categories.forEach { category ->
                        Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = category.name,
                            selected = state.categoryId == category.id,
                            onClick = { viewModel.setCategory(category.id) },
                            dotColor = category.colorHex.toComposeColor(),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_priority))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(0, 1, 2, 3).forEachIndexed { index, value ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = priorityLabel(value),
                            selected = state.priority == value,
                            onClick = { viewModel.setPriority(value) },
                            dotColor = priorityColor(value),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_reminder))
                Spacer(modifier = Modifier.height(8.dp))
                // A chip adds its reminder, and a selected chip removes it
                // again, so a task can hold several.
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    AppChip(
                        text = stringResource(R.string.rem_none),
                        selected = state.reminders.isEmpty(),
                        onClick = viewModel::clearReminders,
                    )
                    REMINDER_CHOICES.forEach { value ->
                        Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = reminderLabel(value),
                            selected = value in state.reminders,
                            onClick = { viewModel.toggleReminder(value) },
                        )
                    }
                }
                // A reminder whose moment already passed is dropped by the
                // scheduler, so say it here instead of losing it silently.
                if (state.reminderInPast) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.editor_reminder_past_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_repeat))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY", "CUSTOM").forEachIndexed { index, value ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = repeatLabel(value, if (value == "CUSTOM") state.repeatWeekdays else 0),
                            selected = state.repeatType == value,
                            onClick = { viewModel.setRepeatType(value) },
                        )
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.repeatType != "NONE" && state.repeatType != "CUSTOM",
                    enter = androidx.compose.animation.expandVertically(animationSpec = Motion.enter()) +
                        androidx.compose.animation.fadeIn(animationSpec = Motion.enter()),
                    exit = androidx.compose.animation.shrinkVertically(animationSpec = Motion.exit()) +
                        androidx.compose.animation.fadeOut(animationSpec = Motion.exit()),
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            Text(stringResource(R.string.field_every))
                            Spacer(modifier = Modifier.width(10.dp))
                            OutlinedButton(onClick = { viewModel.setRepeatInterval(state.repeatInterval - 1) }) { Text("-") }
                            Text(
                                text = state.repeatInterval.toString(),
                                modifier = Modifier.padding(horizontal = 12.dp),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            OutlinedButton(onClick = { viewModel.setRepeatInterval(state.repeatInterval + 1) }) { Text("+") }
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.repeatType == "CUSTOM",
                    enter = androidx.compose.animation.expandVertically(animationSpec = Motion.enter()) +
                        androidx.compose.animation.fadeIn(animationSpec = Motion.enter()),
                    exit = androidx.compose.animation.shrinkVertically(animationSpec = Motion.exit()) +
                        androidx.compose.animation.fadeOut(animationSpec = Motion.exit()),
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            DayOfWeek.entries.forEachIndexed { index, day ->
                                if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                                val bit = weekdayBit(day)
                                AppChip(
                                    text = weekdayShort(day),
                                    selected = state.repeatWeekdays and bit != 0,
                                    onClick = { viewModel.toggleWeekday(day) },
                                )
                            }
                        }
                    }
                }
                if (state.repeatType != "NONE") {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.editor_repeat_reminder_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.existing != null && state.completions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    SectionTitle(stringResource(R.string.completion_history_title))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (state.repeatType != "NONE") {
                            stringResource(R.string.completion_history_repeat_summary, state.completions.size)
                        } else {
                            stringResource(R.string.completion_history_summary, state.completions.size)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    state.completions.take(10).forEach { completion ->
                        val occurredOn = LocalDate.ofEpochDay(completion.dateEpochDay)
                        val finishedOn = java.time.Instant.ofEpochMilli(completion.completedAtEpochMs)
                            .atZone(java.time.ZoneId.systemDefault())
                            .toLocalDate()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = ToIcons.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatDate(occurredOn),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            if (finishedOn != occurredOn) {
                                // Completed late: the day it was really done.
                                Text(
                                    text = formatDateShort(finishedOn),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (state.completions.size > 10) {
                        Text(
                            text = stringResource(R.string.completion_history_more, state.completions.size - 10),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            item {
                SectionTitle(stringResource(R.string.field_subtasks))
                Spacer(modifier = Modifier.height(8.dp))
            }
            itemsIndexed(state.subtasks, key = { _, draft -> draft.key }) { _, draft ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    CircleCheck(
                        completed = draft.done,
                        color = MaterialTheme.colorScheme.primary,
                        onClick = { viewModel.toggleSubtaskDone(draft.key) },
                        label = draft.title.ifBlank { stringResource(R.string.complete_task_word) },
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = { viewModel.setSubtaskTitle(draft.key, it) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { viewModel.removeSubtask(draft.key) }) {
                        androidx.compose.material3.Icon(
                            imageVector = ToIcons.Close,
                            contentDescription = stringResource(R.string.delete_word),
                        )
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = state.newSubText,
                        onValueChange = viewModel::setNewSubText,
                        placeholder = { Text(stringResource(R.string.subtask_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = viewModel::addSubtask) { Text(stringResource(R.string.add_word)) }
                }
                Spacer(modifier = Modifier.height(18.dp))

                SectionTitle(stringResource(R.string.field_attach))
                Spacer(modifier = Modifier.height(8.dp))
                state.attachments.forEach { draft ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when (draft.kind) {
                            "image" -> AttachmentThumb(path = draft.path)
                            "video" -> OutlinedButton(onClick = { videoPath = draft.path }) {
                                Text(stringResource(R.string.play_word))
                            }
                            else -> AudioPlayerControls(path = draft.path)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.removeAttachment(draft.key) }) {
                            // The file is not deleted here: a cancelled edit
                            // must keep it, and the save that drops the
                            // attachment deletes it only when no other task
                            // still references it.
                            androidx.compose.material3.Icon(
                                imageVector = ToIcons.Close,
                                contentDescription = stringResource(R.string.remove_attachment),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    OutlinedButton(onClick = { imageLauncher.launch(arrayOf("image/*")) }) {
                        Text(stringResource(R.string.attach_image))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedButton(onClick = { audioLauncher.launch(arrayOf("audio/*")) }) {
                        Text(stringResource(R.string.attach_audio))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedButton(onClick = { videoLauncher.launch(arrayOf("video/*")) }) {
                        Text(stringResource(R.string.attach_video))
                    }
                    if (state.copying > 0) {
                        Spacer(modifier = Modifier.width(12.dp))
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.copying_attachment),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val attachErrorText = state.attachError?.let { error ->
                    stringResource(
                        if (error == AttachmentError.TOO_LARGE) R.string.attachment_too_large else R.string.attachment_read_failed,
                    )
                }
                if (attachErrorText != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = attachErrorText,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))

                val existing = state.existing
                if (existing != null) {
                    Row {
                        OutlinedButton(
                            onClick = { viewModel.toggleComplete(onToggleComplete) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(if (existing.completed) R.string.reopen_task_word else R.string.complete_task_word))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OutlinedButton(
                            onClick = { onOpenFocus(existing.id, existing.title) },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.focus_word)) }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column {
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.existing != null) {
                        TextButton(onClick = viewModel::requestDelete) {
                            Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::requestBack) { Text(stringResource(R.string.cancel_word)) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = viewModel::save,
                        enabled = state.canSave,
                    ) {
                        if (state.saving) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(stringResource(R.string.save_word))
                        }
                    }
                }
            }
        }
    }

    val existing = state.existing
    if (state.confirmDelete && existing != null) {
        ConfirmDialog(
            title = stringResource(R.string.delete_task_confirm_title),
            body = stringResource(R.string.delete_task_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
        )
    }

    if (state.confirmDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.editor_discard_title),
            body = stringResource(R.string.editor_discard_body),
            confirmLabel = stringResource(R.string.editor_discard_confirm),
            onConfirm = viewModel::confirmDiscard,
            onDismiss = viewModel::cancelDiscard,
        )
    }

    if (state.conflict) {
        ConfirmDialog(
            title = stringResource(R.string.editor_conflict_title),
            body = stringResource(R.string.editor_conflict_body),
            confirmLabel = stringResource(R.string.editor_conflict_reload),
            onConfirm = viewModel::confirmConflictReload,
            onDismiss = viewModel::cancelConflict,
        )
    }

    val playingVideo = videoPath
    if (playingVideo != null) {
        VideoPlayerDialog(path = playingVideo, onDismiss = { videoPath = null })
    }

    val cropPath = state.cropSource
    if (cropPath != null) {
        CropDialog(
            sourcePath = cropPath,
            onDismiss = {
                scope.launch { withContext(Dispatchers.IO) { File(cropPath).delete() } }
                viewModel.cancelCrop()
            },
            onUseOriginal = viewModel::useOriginalCrop,
            onCropped = viewModel::croppedImage,
        )
    }
}

@Composable
private fun AttachmentThumb(path: String) {
    var bitmapState by remember(path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) {
        bitmapState = withContext(Dispatchers.IO) { decodeSampledFile(path, 200) }
    }
    val bitmap = bitmapState
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .height(64.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Text(text = File(path).name, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun AudioPlayerControls(path: String) {
    var playing by remember(path) { mutableStateOf(false) }
    var prepared by remember(path) { mutableStateOf(false) }
    val player = remember(path) {
        try {
            MediaPlayer().apply {
                setDataSource(path)
            }
        } catch (e: Exception) {
            null
        }
    }
    DisposableEffect(player) {
        onDispose {
            try {
                player?.release()
            } catch (e: Exception) {
                // Player already released.
            }
        }
    }
    LaunchedEffect(player) {
        player?.setOnPreparedListener {
            prepared = true
        }
        player?.setOnCompletionListener { playing = false }
        try {
            player?.prepareAsync()
        } catch (e: Exception) {
            prepared = false
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(
            enabled = prepared,
            onClick = {
            val mp = player ?: return@Button
            if (playing) {
                mp.pause()
                playing = false
            } else {
                mp.start()
                playing = true
            }
        }) {
            Text(stringResource(if (playing) R.string.pause_word else R.string.play_word))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = File(path).name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
