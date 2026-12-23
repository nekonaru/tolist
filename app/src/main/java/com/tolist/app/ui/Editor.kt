package com.tolist.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.webkit.MimeTypeMap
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
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.SubTaskEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.AttachmentCopyResult
import com.tolist.app.domain.ParsedTask
import com.tolist.app.domain.ReminderTime
import com.tolist.app.domain.RepeatLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

private data class SubDraft(val key: Long, val title: String, val done: Boolean)

private data class AttachmentDraft(val key: Long, val path: String, val kind: String)

/** Every editor field, compared against the loaded state to detect edits. */
private data class EditorSnapshot(
    val title: String,
    val notes: String,
    val categoryId: Long,
    val priority: Int,
    val starred: Boolean,
    val dateEpochDay: Long,
    val hasTime: Boolean,
    val timeMinutes: Int,
    val hasDeadline: Boolean,
    val deadlineEpochDay: Long,
    val reminder: Int,
    val repeatType: String,
    val repeatInterval: Int,
    val repeatWeekdays: Int,
    val newSubText: String,
    val subtasks: List<Pair<String, Boolean>>,
    val attachments: List<String>,
)

private val SubDraftSaver = listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<SubDraft>, Any>(
    save = { drafts -> drafts.flatMap { listOf(it.key, it.title, it.done) } },
    restore = { values ->
        androidx.compose.runtime.mutableStateListOf<SubDraft>().apply {
            var index = 0
            while (index + 2 < values.size) {
                add(SubDraft(values[index] as Long, values[index + 1] as String, values[index + 2] as Boolean))
                index += 3
            }
        }
    },
)

private val AttachmentDraftSaver = listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<AttachmentDraft>, Any>(
    save = { drafts -> drafts.flatMap { listOf(it.key, it.path, it.kind) } },
    restore = { values ->
        androidx.compose.runtime.mutableStateListOf<AttachmentDraft>().apply {
            var index = 0
            while (index + 2 < values.size) {
                add(AttachmentDraft(values[index] as Long, values[index + 1] as String, values[index + 2] as String))
                index += 3
            }
        }
    },
)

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
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val completionsFlow = remember(taskId) { repo.completionsOf(taskId) }
    val completions by completionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var existingState by remember(taskId) { mutableStateOf<TaskEntity?>(null) }
    var loaded by remember(taskId) { mutableStateOf(taskId == 0L) }
    LaunchedEffect(taskId) {
        existingState = if (taskId > 0) repo.getTask(taskId) else null
        loaded = true
    }
    val existing = existingState
    // The row was deleted elsewhere: the editor says so instead of saving the
    // empty form as a brand new task.
    val missing = taskId > 0 && loaded && existing == null

    var initialized by rememberSaveable(taskId) { mutableStateOf(false) }
    var title by rememberSaveable(taskId) { mutableStateOf(prefill?.title ?: "") }
    var notes by rememberSaveable(taskId) { mutableStateOf("") }
    var categoryId by rememberSaveable(taskId) { mutableStateOf(0L) }
    var priority by rememberSaveable(taskId) { mutableIntStateOf(prefill?.priority ?: 1) }
    var starred by rememberSaveable(taskId) { mutableStateOf(false) }
    var date by rememberSaveable(taskId) {
        mutableStateOf(
            when {
                prefill != null -> LocalDate.ofEpochDay(prefill.dateEpochDay)
                presetDate != null -> presetDate
                else -> LocalDate.now()
            }
        )
    }
    var hasTime by rememberSaveable(taskId) { mutableStateOf((prefill?.timeMinutes ?: -1) >= 0) }
    var timeMinutes by rememberSaveable(taskId) { mutableIntStateOf(if ((prefill?.timeMinutes ?: -1) >= 0) prefill!!.timeMinutes else 9 * 60) }
    var hasDeadline by rememberSaveable(taskId) { mutableStateOf(false) }
    var deadline by rememberSaveable(taskId) { mutableStateOf(LocalDate.now()) }
    var reminder by rememberSaveable(taskId) { mutableIntStateOf(prefill?.reminderMinutesBefore ?: -1) }
    var repeatType by rememberSaveable(taskId) { mutableStateOf(prefill?.repeatType ?: "NONE") }
    var repeatInterval by rememberSaveable(taskId) { mutableIntStateOf(prefill?.repeatInterval ?: 1) }
    var repeatWeekdays by rememberSaveable(taskId) { mutableIntStateOf(prefill?.repeatWeekdays ?: 0) }
    val attachments = rememberSaveable(taskId, saver = AttachmentDraftSaver) { mutableStateListOf<AttachmentDraft>() }
    var cropSource by remember(taskId) { mutableStateOf<String?>(null) }
    var videoPath by remember(taskId) { mutableStateOf<String?>(null) }
    var errorText by remember(taskId) { mutableStateOf("") }
    var confirmDelete by remember(taskId) { mutableStateOf(false) }
    var confirmDiscard by remember(taskId) { mutableStateOf(false) }
    var newSubText by rememberSaveable(taskId) { mutableStateOf("") }
    val subs = rememberSaveable(taskId, saver = SubDraftSaver) { mutableStateListOf<SubDraft>() }
    // A save is in flight: the button is disabled and a second tap is ignored.
    var saving by remember(taskId) { mutableStateOf(false) }
    // The row changed elsewhere (completed from a reminder) while it was open.
    var conflict by remember(taskId) { mutableStateOf(false) }
    // Attachment copies in flight, and the last failure to show.
    var copying by remember(taskId) { mutableIntStateOf(0) }
    var attachError by remember(taskId) { mutableStateOf("") }
    var baseline by remember(taskId) { mutableStateOf<EditorSnapshot?>(null) }

    fun snapshotOf(): EditorSnapshot = EditorSnapshot(
        title = title,
        notes = notes,
        categoryId = categoryId,
        priority = priority,
        starred = starred,
        dateEpochDay = date.toEpochDay(),
        hasTime = hasTime,
        timeMinutes = timeMinutes,
        hasDeadline = hasDeadline,
        deadlineEpochDay = deadline.toEpochDay(),
        reminder = reminder,
        repeatType = repeatType,
        repeatInterval = repeatInterval,
        repeatWeekdays = repeatWeekdays,
        newSubText = newSubText,
        subtasks = subs.map { it.title to it.done },
        attachments = attachments.map { it.path },
    )

    val dirty = baseline != null && snapshotOf() != baseline

    fun requestBack() {
        if (saving) return
        if (dirty) confirmDiscard = true else onBack()
    }

    BackHandler(enabled = dirty && !saving) { confirmDiscard = true }

    LaunchedEffect(taskId) {
        // The first state of a new task is the baseline every edit is
        // compared against, so untouched fields never ask to discard.
        if (taskId == 0L && baseline == null) baseline = snapshotOf()
    }

    LaunchedEffect(existing) {
        val loaded = existing
        if (loaded != null && !initialized) {
            title = loaded.title
            notes = loaded.notes
            categoryId = loaded.categoryId
            priority = loaded.priority
            starred = loaded.starred
            val safeEpoch = loaded.dateEpochDay.coerceIn(
                LocalDate.of(1900, 1, 1).toEpochDay(),
                LocalDate.of(2200, 12, 31).toEpochDay(),
            )
            date = LocalDate.ofEpochDay(safeEpoch)
            hasTime = loaded.timeMinutes in 0..1439
            if (hasTime) timeMinutes = loaded.timeMinutes
            hasDeadline = loaded.deadlineEpochDay in LocalDate.of(1900, 1, 1).toEpochDay()..LocalDate.of(2200, 12, 31).toEpochDay()
            if (hasDeadline) deadline = LocalDate.ofEpochDay(loaded.deadlineEpochDay)
            reminder = loaded.reminderMinutesBefore
            repeatType = loaded.repeatType
            repeatInterval = loaded.repeatInterval
            repeatWeekdays = loaded.repeatWeekdays
            attachments.clear()
            repo.attachments(loaded.id).forEach { attachments.add(AttachmentDraft(it.id, it.path, it.kind)) }
            val dbSubs = repo.subtasksOf(loaded.id).first()
            subs.clear()
            subs.addAll(dbSubs.mapIndexed { index, sub -> SubDraft(index.toLong() + 1, sub.title, sub.done) })
            initialized = true
            baseline = snapshotOf()
        }
    }

    LaunchedEffect(categories, prefill) {
        val wanted = prefill?.categoryName
        if (!wanted.isNullOrBlank() && taskId == 0L && categories.isNotEmpty() && categoryId == 0L) {
            val match = categories.firstOrNull { it.name.equals(wanted, ignoreCase = true) }
            if (match != null) {
                categoryId = match.id
                // Picking the category from the typed text is not a user
                // edit, so it must not trigger the discard prompt.
                baseline = baseline?.copy(categoryId = match.id)
            }
        }
    }

    fun copyInto(uri: Uri, kind: String, onCopied: (String) -> Unit) {
        copying++
        attachError = ""
        scope.launch {
            when (val result = withContext(Dispatchers.IO) { copyAttachment(context, uri, kind) }) {
                is AttachmentCopyResult.Success -> onCopied(result.path)
                AttachmentCopyResult.TooLarge -> attachError = context.getString(R.string.attachment_too_large)
                AttachmentCopyResult.ReadFailed -> attachError = context.getString(R.string.attachment_read_failed)
            }
            copying--
        }
    }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) copyInto(uri, "image") { cropSource = it }
    }
    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            copyInto(uri, "audio") { attachments.add(AttachmentDraft(System.nanoTime(), it, "audio")) }
        }
    }
    val videoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            copyInto(uri, "video") { attachments.add(AttachmentDraft(System.nanoTime(), it, "video")) }
        }
    }

    fun save() {
        // A second tap while the first save is still running must not insert
        // the task twice.
        if (saving) return
        // Saving before the row has loaded would write a new task with the
        // default fields, and a row that no longer exists cannot be saved.
        if (taskId > 0 && existing == null) {
            errorText = context.getString(if (missing) R.string.editor_task_missing else R.string.editor_task_loading)
            return
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            errorText = context.getString(R.string.title_required)
            return
        }
        if (repeatType == "CUSTOM" && repeatWeekdays == 0) {
            errorText = context.getString(R.string.editor_custom_days_required)
            return
        }
        if (reminder >= 0 && existing?.completed != true) {
            val trigger = ReminderTime.trigger(date.toEpochDay(), if (hasTime) timeMinutes else -1, reminder)
            if (!trigger.isAfter(LocalDateTime.now())) {
                errorText = context.getString(R.string.editor_reminder_past)
                return
            }
        }
        val base = existing
        val anchorDay = when {
            base != null && base.repeatType == repeatType && base.repeatAnchorDay > 0 &&
                base.dateEpochDay == date.toEpochDay() -> base.repeatAnchorDay
            else -> RepeatLogic.startAnchor(repeatType, date)
        }
        val entity = TaskEntity(
            id = base?.id ?: 0,
            title = cleanTitle,
            notes = notes.trim(),
            categoryId = categoryId,
            priority = priority,
            starred = starred,
            dateEpochDay = date.toEpochDay(),
            timeMinutes = if (hasTime) timeMinutes else -1,
            deadlineEpochDay = if (hasDeadline) deadline.toEpochDay() else -1,
            reminderMinutesBefore = reminder,
            repeatType = repeatType,
            repeatInterval = repeatInterval.coerceAtLeast(1),
            repeatWeekdays = repeatWeekdays,
            repeatAnchorDay = anchorDay,
            attachmentPath = "",
            attachmentKind = "",
            calendarEventId = base?.calendarEventId ?: 0,
            completed = base?.completed ?: false,
            completedAtEpochMs = base?.completedAtEpochMs ?: 0,
            createdAtEpochMs = base?.createdAtEpochMs ?: 0,
            updatedAtEpochMs = 0,
            sortOrder = base?.sortOrder ?: 0,
        )
        val subEntities = subs.mapIndexed { index, draft ->
            SubTaskEntity(taskId = 0, title = draft.title.trim(), done = draft.done, sortOrder = index)
        }.filter { it.title.isNotEmpty() }
        saving = true
        scope.launch {
            try {
                // The row may have changed while the editor was open, for
                // example completed from a reminder. Writing the whole stale
                // row would undo that, so the latest row is compared first.
                val latest = if (entity.id > 0L) repo.getTask(entity.id) else null
                if (entity.id > 0L && latest == null) {
                    saving = false
                    errorText = context.getString(R.string.editor_task_missing)
                    return@launch
                }
                if (latest != null && latest.updatedAtEpochMs != base?.updatedAtEpochMs) {
                    saving = false
                    conflict = true
                    return@launch
                }
                repo.saveTask(entity, subEntities, attachments.map { it.path to it.kind })
                onBack()
            } catch (e: Exception) {
                saving = false
                errorText = context.getString(R.string.editor_save_failed)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(
            title = stringResource(if (taskId > 0) R.string.editor_edit_title else R.string.editor_new_title),
            onBack = ::requestBack,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val lines = mutableListOf(title.trim())
                        if (notes.isNotBlank()) lines.add(notes.trim())
                        lines.add(formatDate(date) + if (hasTime) " " + formatTimeMinutes(timeMinutes) else "")
                        if (subs.isNotEmpty()) {
                            subs.filter { it.title.isNotBlank() }.forEach { draft ->
                                lines.add((if (draft.done) "- [x] " else "- [ ] ") + draft.title.trim())
                            }
                        }
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, lines.joinToString("\n"))
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, context.getString(R.string.share_word)))
                    }) {
                        androidx.compose.material3.Icon(
                            imageVector = ToIcons.Share,
                            contentDescription = stringResource(R.string.content_share_task),
                        )
                    }
                    if (existing != null) {
                        TextButton(onClick = {
                            val base = existing ?: return@TextButton
                            scope.launch {
                                repo.duplicateTask(
                                    base.copy(
                                        id = 0,
                                        title = base.title + context.getString(R.string.copy_suffix),
                                        completed = false,
                                        completedAtEpochMs = 0,
                                        calendarEventId = 0,
                                        attachmentPath = "",
                                        attachmentKind = "",
                                    ),
                                    subs.mapIndexed { index, draft ->
                                        SubTaskEntity(taskId = 0, title = draft.title.trim(), done = draft.done, sortOrder = index)
                                    }.filter { it.title.isNotEmpty() },
                                    attachments.map { it.path to it.kind },
                                )
                                onBack()
                            }
                        }) {
                            androidx.compose.material3.Icon(
                                imageVector = ToIcons.Copy,
                                contentDescription = stringResource(R.string.content_duplicate_task),
                            )
                        }
                    }
                    TextButton(onClick = {
                        starred = !starred
                        haptic.performHapticFeedback(
                            androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                        )
                    }) {
                        AnimatedStar(
                            starred = starred,
                            contentDescription = stringResource(
                                if (starred) R.string.content_unstar_task else R.string.content_star_task,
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
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.field_title)) },
                    placeholder = { Text(stringResource(R.string.field_title_hint)) },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorText.isNotEmpty()) {
                    Text(
                        text = errorText,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                if (missing && errorText.isEmpty()) {
                    Text(
                        text = stringResource(R.string.editor_task_missing),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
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
                    AppChip(stringResource(R.string.today_word), date == LocalDate.now(), { date = LocalDate.now() })
                    Spacer(modifier = Modifier.width(8.dp))
                    AppChip(stringResource(R.string.tomorrow_word), date == LocalDate.now().plusDays(1), {
                        date = LocalDate.now().plusDays(1)
                    })
                    Spacer(modifier = Modifier.width(8.dp))
                    DatePickButton(label = stringResource(R.string.field_date), date = date, onPick = { date = it })
                }
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_time))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    AppChip(stringResource(R.string.field_no_time), !hasTime, { hasTime = false })
                    Spacer(modifier = Modifier.width(8.dp))
                    TimePickButton(
                        label = stringResource(R.string.field_time),
                        timeMinutes = if (hasTime) timeMinutes else -1,
                        onPick = {
                            timeMinutes = it
                            hasTime = true
                        },
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_deadline))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    AppChip(stringResource(R.string.field_no_deadline), !hasDeadline, { hasDeadline = false })
                    Spacer(modifier = Modifier.width(8.dp))
                    if (!hasDeadline) {
                        OutlinedButton(onClick = {
                            hasDeadline = true
                            deadline = date
                        }) { Text(stringResource(R.string.field_deadline)) }
                    } else {
                        DatePickButton(
                            label = stringResource(R.string.field_deadline),
                            date = deadline,
                            onPick = { deadline = it },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_category))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    AppChip(stringResource(R.string.none_word), categoryId == 0L, { categoryId = 0 })
                    categories.forEach { category ->
                        Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = category.name,
                            selected = categoryId == category.id,
                            onClick = { categoryId = category.id },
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
                            selected = priority == value,
                            onClick = { priority = value },
                            dotColor = priorityColor(value),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                SectionTitle(stringResource(R.string.field_reminder))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(-1, 0, 5, 10, 15, 30, 60, 1440).forEachIndexed { index, value ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        AppChip(
                            text = reminderLabel(value),
                            selected = reminder == value,
                            onClick = { reminder = value },
                        )
                    }
                }
                // A reminder whose moment already passed is dropped by the
                // scheduler, so say it here instead of losing it silently.
                if (reminder >= 0 && existing?.completed != true &&
                    ReminderTime.isPast(date.toEpochDay(), if (hasTime) timeMinutes else -1, reminder)
                ) {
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
                            text = repeatLabel(value, if (value == "CUSTOM") repeatWeekdays else 0),
                            selected = repeatType == value,
                            onClick = {
                                repeatType = value
                                if (value == "CUSTOM" && repeatWeekdays == 0) {
                                    repeatWeekdays = weekdayBit(date.dayOfWeek)
                                }
                            },
                        )
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = repeatType != "NONE" && repeatType != "CUSTOM",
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
                            OutlinedButton(onClick = { repeatInterval = (repeatInterval - 1).coerceAtLeast(1) }) { Text("-") }
                            Text(
                                text = repeatInterval.toString(),
                                modifier = Modifier.padding(horizontal = 12.dp),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            OutlinedButton(onClick = { repeatInterval = (repeatInterval + 1).coerceAtMost(30) }) { Text("+") }
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = repeatType == "CUSTOM",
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
                                    selected = repeatWeekdays and bit != 0,
                                    onClick = {
                                        repeatWeekdays = if (repeatWeekdays and bit != 0) {
                                            repeatWeekdays and bit.inv()
                                        } else {
                                            repeatWeekdays or bit
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                if (repeatType != "NONE") {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.editor_repeat_reminder_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (existing != null && completions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    SectionTitle(stringResource(R.string.completion_history_title))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (repeatType != "NONE") {
                            stringResource(R.string.completion_history_repeat_summary, completions.size)
                        } else {
                            stringResource(R.string.completion_history_summary, completions.size)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    completions.take(10).forEach { completion ->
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
                    if (completions.size > 10) {
                        Text(
                            text = stringResource(R.string.completion_history_more, completions.size - 10),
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
            itemsIndexed(subs, key = { _, draft -> draft.key }) { index, draft ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    CircleCheck(
                        completed = draft.done,
                        color = MaterialTheme.colorScheme.primary,
                        onClick = { subs[index] = draft.copy(done = !draft.done) },
                        label = draft.title.ifBlank { stringResource(R.string.complete_task_word) },
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = { subs[index] = draft.copy(title = it) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { subs.removeAt(index) }) {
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
                        value = newSubText,
                        onValueChange = { newSubText = it },
                        placeholder = { Text(stringResource(R.string.subtask_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = {
                        val clean = newSubText.trim()
                        if (clean.isNotEmpty()) {
                            subs.add(SubDraft(System.nanoTime(), clean, false))
                            newSubText = ""
                        }
                    }) { Text(stringResource(R.string.add_word)) }
                }
                Spacer(modifier = Modifier.height(18.dp))

                SectionTitle(stringResource(R.string.field_attach))
                Spacer(modifier = Modifier.height(8.dp))
                attachments.forEachIndexed { index, draft ->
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
                        TextButton(onClick = {
                            // The file is not deleted here: a cancelled edit
                            // must keep it, and the save that drops the
                            // attachment deletes it only when no other task
                            // still references it.
                            attachments.removeAt(index)
                        }) {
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
                    if (copying > 0) {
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
                if (attachError.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = attachError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))

                if (existing != null) {
                    Row {
                        OutlinedButton(
                            onClick = {
                                // The row may have been completed from a
                                // reminder while this editor was open, so the
                                // toggle works on the latest row, never on the
                                // stale one that could finish the next
                                // occurrence.
                                scope.launch {
                                    val latest = repo.getTask(existing.id)
                                    when {
                                        latest == null -> errorText = context.getString(R.string.editor_task_missing)
                                        latest.updatedAtEpochMs != existing.updatedAtEpochMs -> conflict = true
                                        else -> {
                                            onToggleComplete(latest)
                                            onBack()
                                        }
                                    }
                                }
                            },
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
                    if (existing != null) {
                        TextButton(onClick = { confirmDelete = true }) {
                            Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = ::requestBack) { Text(stringResource(R.string.cancel_word)) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { save() },
                        enabled = !saving && !missing && !(taskId > 0 && existing == null),
                    ) {
                        if (saving) {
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

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = stringResource(R.string.delete_task_confirm_title),
            body = stringResource(R.string.delete_task_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = {
                scope.launch {
                    repo.deleteTask(existing)
                    onBack()
                }
                confirmDelete = false
            },
            onDismiss = { confirmDelete = false },
        )
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.editor_discard_title),
            body = stringResource(R.string.editor_discard_body),
            confirmLabel = stringResource(R.string.editor_discard_confirm),
            onConfirm = {
                confirmDiscard = false
                onBack()
            },
            onDismiss = { confirmDiscard = false },
        )
    }

    if (conflict) {
        ConfirmDialog(
            title = stringResource(R.string.editor_conflict_title),
            body = stringResource(R.string.editor_conflict_body),
            confirmLabel = stringResource(R.string.editor_conflict_reload),
            onConfirm = {
                conflict = false
                scope.launch {
                    val latest = repo.getTask(taskId)
                    if (latest == null) {
                        existingState = null
                    } else {
                        // Reloading replaces the fields with the stored row.
                        initialized = false
                        existingState = latest
                    }
                }
            },
            onDismiss = { conflict = false },
        )
    }

    val playingVideo = videoPath
    if (playingVideo != null) {
        VideoPlayerDialog(path = playingVideo, onDismiss = { videoPath = null })
    }

    val cropPath = cropSource
    if (cropPath != null) {
        CropDialog(
            sourcePath = cropPath,
            onDismiss = {
                scope.launch { withContext(Dispatchers.IO) { File(cropPath).delete() } }
                cropSource = null
            },
            onUseOriginal = {
                attachments.add(AttachmentDraft(System.nanoTime(), cropPath, "image"))
                cropSource = null
            },
            onCropped = { croppedPath ->
                // The crop dialog already removed the original.
                attachments.add(AttachmentDraft(System.nanoTime(), croppedPath, "image"))
                cropSource = null
            },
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
