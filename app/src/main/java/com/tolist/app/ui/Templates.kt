package com.tolist.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.TemplateEntity
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.launch

@Composable
fun TemplatesScreen(
    repo: ToListRepository,
    onOpenEditor: (Long) -> Unit,
    onApply: (TemplateEntity) -> Unit,
) {
    val templates by repo.templates.collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.templates_title))
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (templates.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.templates_empty_title),
                        body = stringResource(R.string.templates_empty_body),
                    )
                }
            }
            items(templates, key = { "tpl-${it.id}" }) { template ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = template.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onOpenEditor(template.id) }) {
                                Icon(
                                    imageVector = ToIcons.Edit,
                                    contentDescription = stringResource(R.string.edit_template),
                                )
                            }
                        }
                        if (template.notes.isNotBlank()) {
                            Text(
                                text = template.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = listOfNotNull(
                                categoryById[template.categoryId]?.name,
                                priorityLabel(template.priority),
                                if (template.repeatType != "NONE") repeatLabel(template.repeatType, template.repeatWeekdays) else null,
                            ).joinToString(" - "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { onApply(template) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.use_template))
                        }
                    }
                }
            }
        }
        Button(
            onClick = { onOpenEditor(0L) },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text("+ ${stringResource(R.string.new_template)}") }
    }
}

@Composable
fun TemplateEditorScreen(repo: ToListRepository, templateId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    var existingState by remember(templateId) { mutableStateOf<TemplateEntity?>(null) }
    LaunchedEffect(templateId) {
        existingState = if (templateId > 0) repo.database().templateDao().getById(templateId) else null
    }
    var initialized by rememberSaveable(templateId) { mutableStateOf(false) }
    // Saveable, so a draft survives the lock overlay and process death.
    var title by rememberSaveable(templateId) { mutableStateOf("") }
    var notes by rememberSaveable(templateId) { mutableStateOf("") }
    var categoryId by rememberSaveable(templateId) { mutableLongStateOf(0L) }
    var priority by rememberSaveable(templateId) { mutableIntStateOf(1) }
    var reminder by rememberSaveable(templateId) { mutableIntStateOf(-1) }
    var repeatType by rememberSaveable(templateId) { mutableStateOf("NONE") }
    var subtasksText by rememberSaveable(templateId) { mutableStateOf("") }
    var errorText by remember(templateId) { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    LaunchedEffect(existingState) {
        val loaded = existingState
        if (loaded != null && !initialized) {
            title = loaded.title
            notes = loaded.notes
            categoryId = loaded.categoryId
            priority = loaded.priority
            reminder = loaded.reminderMinutesBefore
            repeatType = loaded.repeatType
            subtasksText = loaded.subtaskTitles
            initialized = true
        }
    }

    val existing = existingState
    val dirty = title != (existing?.title ?: "") ||
        notes != (existing?.notes ?: "") ||
        categoryId != (existing?.categoryId ?: 0L) ||
        priority != (existing?.priority ?: 1) ||
        reminder != (existing?.reminderMinutesBefore ?: -1) ||
        repeatType != (existing?.repeatType ?: "NONE") ||
        subtasksText != (existing?.subtaskTitles ?: "")

    fun requestBack() {
        if (dirty) confirmDiscard = true else onBack()
    }
    BackHandler { requestBack() }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(if (templateId > 0) R.string.edit_template else R.string.new_template),
            onBack = ::requestBack,
        )
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.field_title)) },
                    singleLine = true,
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
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.field_category))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    AppChip(stringResource(R.string.none_word), categoryId == 0L, { categoryId = 0L })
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
                        AppChip(priorityLabel(value), priority == value, { priority = value }, dotColor = priorityColor(value))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.field_reminder))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(-1, 0, 5, 10, 15, 30, 60, 1440).forEachIndexed { index, value ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        AppChip(reminderLabel(value), reminder == value, { reminder = value })
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.field_repeat))
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY").forEachIndexed { index, value ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        AppChip(repeatLabel(value, 0), repeatType == value, { repeatType = value })
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.field_subtasks))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = subtasksText,
                    onValueChange = { subtasksText = it },
                    placeholder = { Text(stringResource(R.string.template_subtasks_hint)) },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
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
                enabled = !(templateId > 0 && existingState == null),
                onClick = {
                    if (title.isBlank()) {
                        errorText = context.getString(R.string.title_required)
                        return@Button
                    }
                    scope.launch {
                        repo.saveTemplate(
                            TemplateEntity(
                                id = existing?.id ?: 0,
                                title = title.trim(),
                                notes = notes.trim(),
                                categoryId = categoryId,
                                priority = priority,
                                reminderMinutesBefore = reminder,
                                repeatType = repeatType,
                                repeatInterval = existing?.repeatInterval ?: 1,
                                repeatWeekdays = existing?.repeatWeekdays ?: 0,
                                subtaskTitles = subtasksText.trim(),
                            ),
                        )
                        onBack()
                    }
                },
            ) { Text(stringResource(R.string.save_word)) }
        }
    }

    if (confirmDelete) {
        val existing = existingState
        if (existing != null) {
            ConfirmDialog(
                title = stringResource(R.string.delete_template_confirm_title),
                body = stringResource(R.string.delete_template_confirm_body),
                confirmLabel = stringResource(R.string.delete_word),
                onConfirm = {
                    scope.launch {
                        repo.deleteTemplate(existing.id)
                        onBack()
                    }
                    confirmDelete = false
                },
                onDismiss = { confirmDelete = false },
            )
        }
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.editor_discard_title),
            body = stringResource(R.string.draft_discard_body),
            confirmLabel = stringResource(R.string.editor_discard_confirm),
            onConfirm = {
                confirmDiscard = false
                onBack()
            },
            onDismiss = { confirmDiscard = false },
        )
    }
}
