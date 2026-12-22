package com.tolist.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.SearchLogic
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

/**
 * One field across tasks, notes and templates. Tasks come from TaskDao.search,
 * so subtask titles match too. Notes and templates filter the lists the
 * repository already observes. Results only appear from two characters on.
 */
@Composable
fun GlobalSearchScreen(
    repo: ToListRepository,
    onOpenTask: (Long) -> Unit,
    onOpenNote: (Long) -> Unit,
    onOpenTemplate: (Long) -> Unit,
    onBack: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val trimmed = SearchLogic.normalize(query)
    val active = SearchLogic.isActive(trimmed)

    val taskFlow = remember(trimmed) {
        if (active) repo.searchTasks(trimmed) else flowOf(emptyList<TaskEntity>())
    }
    val tasks by taskFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val notes by repo.notes.collectAsStateWithLifecycle(initialValue = emptyList())
    val templates by repo.templates.collectAsStateWithLifecycle(initialValue = emptyList())

    val matchedNotes = remember(notes, trimmed) {
        if (active) {
            notes.filter { SearchLogic.matches(it.title, trimmed) || SearchLogic.matches(it.body, trimmed) }
        } else {
            emptyList()
        }
    }
    val matchedTemplates = remember(templates, trimmed) {
        if (active) {
            templates.filter { SearchLogic.matches(it.title, trimmed) || SearchLogic.matches(it.notes, trimmed) }
        } else {
            emptyList()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.more_search), onBack = onBack)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_all_hint)) },
            leadingIcon = { Icon(imageVector = ToIcons.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            imageVector = ToIcons.Close,
                            contentDescription = stringResource(R.string.clear_word),
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
        LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            when {
                !active -> item {
                    Text(
                        text = stringResource(R.string.search_min_chars),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 18.dp),
                    )
                }
                tasks.isEmpty() && matchedNotes.isEmpty() && matchedTemplates.isEmpty() -> item {
                    EmptyState(
                        title = stringResource(R.string.search_empty_title),
                        body = stringResource(R.string.search_empty_body, trimmed),
                    )
                }
                else -> {
                    if (tasks.isNotEmpty()) {
                        item(key = "header-tasks") {
                            SearchSectionHeader(stringResource(R.string.search_section_tasks))
                        }
                        items(tasks, key = { "task-${it.id}" }) { task ->
                            SearchResultCard(
                                glyph = ToIcons.Check,
                                title = task.title,
                                subtitle = task.notes.ifBlank {
                                    formatDate(LocalDate.ofEpochDay(task.dateEpochDay))
                                },
                                onClick = { onOpenTask(task.id) },
                            )
                        }
                    }
                    if (matchedNotes.isNotEmpty()) {
                        item(key = "header-notes") {
                            SearchSectionHeader(stringResource(R.string.search_section_notes))
                        }
                        items(matchedNotes, key = { "note-${it.id}" }) { note ->
                            SearchResultCard(
                                glyph = ToIcons.Note,
                                title = note.title.ifBlank { stringResource(R.string.notes_title) },
                                subtitle = note.body.lineSequence().firstOrNull { line -> line.isNotBlank() } ?: "",
                                onClick = { onOpenNote(note.id) },
                            )
                        }
                    }
                    if (matchedTemplates.isNotEmpty()) {
                        item(key = "header-templates") {
                            SearchSectionHeader(stringResource(R.string.search_section_templates))
                        }
                        items(matchedTemplates, key = { "template-${it.id}" }) { template ->
                            SearchResultCard(
                                glyph = ToIcons.Template,
                                title = template.title,
                                subtitle = template.notes,
                                onClick = { onOpenTemplate(template.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(text: String) {
    SectionTitle(text, modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 4.dp))
}

@Composable
private fun SearchResultCard(
    glyph: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = glyph,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
