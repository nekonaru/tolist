package com.tolist.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.NoteEntity
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.NoteChecklist
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun NotesScreen(repo: ToListRepository, onOpenNote: (Long) -> Unit) {
    val notes by repo.notes.collectAsStateWithLifecycle(initialValue = emptyList())
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.notes_title))
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (notes.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.notes_empty_title),
                        body = stringResource(R.string.notes_empty_body),
                    )
                }
            }
            val pinned = notes.filter { it.pinned }
            if (pinned.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.pinned_word),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
                    )
                }
                items(pinned, key = { "pinned-${it.id}" }) { note ->
                    NoteCard(note = note, onClick = { onOpenNote(note.id) })
                }
            }
            items(notes.filter { !it.pinned }, key = { "note-${it.id}" }) { note ->
                NoteCard(note = note, onClick = { onOpenNote(note.id) })
            }
        }
        Button(
            onClick = { onOpenNote(0L) },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text("+ ${stringResource(R.string.add_note)}") }
    }
}

@Composable
private fun NoteCard(note: NoteEntity, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = note.colorHex.toComposeColor()),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = note.title.ifBlank { stringResource(R.string.notes_title) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = Color(0xFF111827),
            )
            if (note.body.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = Color(0xFF374151),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatDateTime(note.updatedAtEpochMs),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF6B7280),
            )
        }
    }
}

@Composable
fun NoteEditorScreen(repo: ToListRepository, noteId: Long, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    // A save is in flight: the button is disabled and a second tap is ignored,
    // so one note is never inserted twice.
    var saving by remember(noteId) { mutableStateOf(false) }
    var saveError by remember(noteId) { mutableStateOf("") }
    var existingState by remember(noteId) { mutableStateOf<NoteEntity?>(null) }
    LaunchedEffect(noteId) {
        existingState = if (noteId > 0) repo.noteById(noteId).first() else null
    }
    // Saveable, so the draft survives the lock overlay and process death.
    var initialized by rememberSaveable(noteId) { mutableStateOf(false) }
    var title by rememberSaveable(noteId) { mutableStateOf("") }
    var body by rememberSaveable(noteId) { mutableStateOf("") }
    var pinned by rememberSaveable(noteId) { mutableStateOf(false) }
    var color by rememberSaveable(noteId) { mutableLongStateOf(0xFFFFF3C4) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    LaunchedEffect(existingState) {
        val loaded = existingState
        if (loaded != null && !initialized) {
            title = loaded.title
            body = loaded.body
            pinned = loaded.pinned
            color = loaded.colorHex
            initialized = true
        }
    }

    val existing = existingState
    val dirty = title != (existing?.title ?: "") ||
        body != (existing?.body ?: "") ||
        pinned != (existing?.pinned ?: false) ||
        color != (existing?.colorHex ?: 0xFFFFF3C4)

    fun requestBack() {
        if (dirty) confirmDiscard = true else onBack()
    }
    BackHandler { requestBack() }

    val noteColors = listOf(
        0xFFFFF3C4,
        0xFFFFE4EC,
        0xFFE0F2FE,
        0xFFDCFCE7,
        0xFFFFFFFF,
        0xFFFDE68A,
    )

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(if (noteId > 0) R.string.note_edit_title else R.string.note_new_title),
            onBack = ::requestBack,
        )
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.note_title_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    placeholder = { Text(stringResource(R.string.note_body_hint)) },
                    minLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                val checklist = remember(body) { NoteChecklist.parse(body) }
                if (checklist.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.note_checklist_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    checklist.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .toggleable(
                                    value = item.done,
                                    role = Role.Checkbox,
                                    onValueChange = { body = NoteChecklist.toggle(body, item.lineIndex) },
                                )
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (item.done) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    )
                                    .border(
                                        1.5.dp,
                                        if (item.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(6.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (item.done) {
                                    Icon(
                                        imageVector = ToIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (item.done) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.category_color_label), style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(12.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        noteColors.forEachIndexed { index, colorValue ->
                            if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colorValue.toComposeColor())
                                    .border(
                                        if (color == colorValue) 3.dp else 1.dp,
                                        if (color == colorValue) MaterialTheme.colorScheme.primary else Color(0xFFCBD5E1),
                                        CircleShape,
                                    )
                                    .clickable { color = colorValue },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                AppChip(
                    text = stringResource(R.string.pinned_word),
                    selected = pinned,
                    onClick = { pinned = !pinned },
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
        if (saveError.isNotEmpty()) {
            Text(
                text = saveError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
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
                enabled = !saving && !(noteId > 0 && existingState == null),
                onClick = {
                if (saving) return@Button
                if (title.isBlank() && body.isBlank() && noteId == 0L) {
                    onBack()
                    return@Button
                }
                saving = true
                scope.launch {
                    try {
                        repo.saveNote(
                            NoteEntity(
                                id = existing?.id ?: 0,
                                title = title.trim(),
                                body = body.trim(),
                                pinned = pinned,
                                colorHex = color,
                                createdAtEpochMs = existing?.createdAtEpochMs ?: 0,
                                updatedAtEpochMs = 0,
                            ),
                        )
                        onBack()
                    } catch (e: Exception) {
                        saving = false
                        saveError = context.getString(R.string.editor_save_failed)
                    }
                }
            }) { Text(stringResource(R.string.save_word)) }
        }
    }

    if (confirmDelete) {
        val existing = existingState
        if (existing != null) {
            ConfirmDialog(
                title = stringResource(R.string.delete_note_confirm_title),
                body = stringResource(R.string.delete_note_confirm_body),
                confirmLabel = stringResource(R.string.delete_word),
                onConfirm = {
                    scope.launch {
                        repo.deleteNote(existing.id)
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
