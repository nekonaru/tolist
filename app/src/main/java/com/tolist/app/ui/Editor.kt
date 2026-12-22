package com.tolist.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.webkit.MimeTypeMap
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.tolist.app.domain.ParsedTask
import com.tolist.app.domain.ReminderTime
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

@Composable
fun TaskEditorScreen(
    repo: ToListRepository,
    taskId: Long,
    presetDate: LocalDate? = null,
    prefill: ParsedTask? = null,
    onBack: () -> Unit,
    onOpenFocus: (Long, String) -> Unit,
) {
    val context = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val categories by repo.categories.collectAsState(initial = emptyList())

    var existingState by remember(taskId) { mutableStateOf<TaskEntity?>(null) }
    LaunchedEffect(taskId) {
        existingState = if (taskId > 0) repo.getTask(taskId) else null
    }
    val existing = existingState

    var initialized by remember(taskId) { mutableStateOf(false) }
    var title by remember(taskId) { mutableStateOf(prefill?.title ?: "") }
    var notes by remember(taskId) { mutableStateOf("") }
    var categoryId by remember(taskId) { mutableStateOf(0L) }
    var priority by remember(taskId) { mutableIntStateOf(prefill?.priority ?: 1) }
    var starred by remember(taskId) { mutableStateOf(false) }
    var date by remember(taskId) {
        mutableStateOf(
            when {
                prefill != null -> LocalDate.ofEpochDay(prefill.dateEpochDay)
                presetDate != null -> presetDate
                else -> LocalDate.now()
            }
        )
    }
    var hasTime by remember(taskId) { mutableStateOf((prefill?.timeMinutes ?: -1) >= 0) }
    var timeMinutes by remember(taskId) { mutableIntStateOf(if ((prefill?.timeMinutes ?: -1) >= 0) prefill!!.timeMinutes else 9 * 60) }
    var hasDeadline by remember(taskId) { mutableStateOf(false) }
    var deadline by remember(taskId) { mutableStateOf(LocalDate.now()) }
    var reminder by remember(taskId) { mutableIntStateOf(prefill?.reminderMinutesBefore ?: -1) }
    var repeatType by remember(taskId) { mutableStateOf(prefill?.repeatType ?: "NONE") }
    var repeatInterval by remember(taskId) { mutableIntStateOf(prefill?.repeatInterval ?: 1) }
    var repeatWeekdays by remember(taskId) { mutableIntStateOf(prefill?.repeatWeekdays ?: 0) }
    val attachments = remember(taskId) { mutableStateListOf<AttachmentDraft>() }
    var cropSource by remember(taskId) { mutableStateOf<String?>(null) }
    var videoPath by remember(taskId) { mutableStateOf<String?>(null) }
    var errorText by remember(taskId) { mutableStateOf("") }
    var confirmDelete by remember(taskId) { mutableStateOf(false) }
    var newSubText by remember(taskId) { mutableStateOf("") }
    val subs = remember(taskId) { mutableStateListOf<SubDraft>() }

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
        }
    }

    LaunchedEffect(categories, prefill) {
        val wanted = prefill?.categoryName
        if (!wanted.isNullOrBlank() && taskId == 0L && categories.isNotEmpty() && categoryId == 0L) {
            val match = categories.firstOrNull { it.name.equals(wanted, ignoreCase = true) }
            if (match != null) categoryId = match.id
        }
    }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) { copyAttachment(context, uri, "image") }
                if (copied != null) cropSource = copied
            }
        }
    }
    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) { copyAttachment(context, uri, "audio") }
                if (copied != null) {
                    attachments.add(AttachmentDraft(System.nanoTime(), copied, "audio"))
                }
            }
        }
    }
    val videoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) { copyAttachment(context, uri, "video") }
                if (copied != null) {
                    attachments.add(AttachmentDraft(System.nanoTime(), copied, "video"))
                }
            }
        }
    }

    fun save() {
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
        scope.launch {
            repo.saveTask(entity, subEntities, attachments.map { it.path to it.kind })
            onBack()
        }
    }

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(
            title = stringResource(if (taskId > 0) R.string.editor_edit_title else R.string.editor_new_title),
            onBack = onBack,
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
                }
                Spacer(modifier = Modifier.height(16.dp))

                if (existing != null) {
                    Row {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    repo.setTaskCompleted(existing, !existing.completed)
                                    onBack()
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
                    TextButton(onClick = onBack) { Text(stringResource(R.string.cancel_word)) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = { save() }, enabled = !(taskId > 0 && existing == null)) {
                        Text(stringResource(R.string.save_word))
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
                scope.launch { withContext(Dispatchers.IO) { File(cropPath).delete() } }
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
