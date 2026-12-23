package com.tolist.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(repo: ToListRepository) {
    val scope = rememberCoroutineScope()
    val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val tasks by repo.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.categories_title))
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            items(categories, key = { "cat-${it.id}" }) { category ->
                val count = tasks.count { it.categoryId == category.id }
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable {
                        editing = category
                        showDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(category.colorHex.toComposeColor()),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = pluralStringResource(R.plurals.category_tasks_count, count, count),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Button(
            onClick = {
                editing = null
                showDialog = true
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text("+ ${stringResource(R.string.add_category)}") }
    }

    if (showDialog) {
        CategoryEditDialog(
            repo = repo,
            category = editing,
            sortOrder = categories.size,
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
private fun CategoryEditDialog(
    repo: ToListRepository,
    category: CategoryEntity?,
    sortOrder: Int,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember(category?.id) { mutableStateOf(category?.name ?: "") }
    var color by remember(category?.id) { mutableLongStateOf(category?.colorHex ?: paletteColors[0]) }
    var confirmDelete by remember { mutableStateOf(false) }

    AnimatedDialog { dialogModifier, close ->
        AlertDialog(
            modifier = dialogModifier,
            onDismissRequest = { close(onDismiss) },
            title = { Text(stringResource(if (category == null) R.string.new_category else R.string.edit_category)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.category_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(stringResource(R.string.category_color_label), style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        paletteColors.forEachIndexed { index, colorValue ->
                            if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colorValue.toComposeColor())
                                    .border(
                                        if (color == colorValue) 3.dp else 0.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape,
                                    )
                                    .clickable { color = colorValue },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = name.trim()
                        if (clean.isNotEmpty()) {
                            close {
                                scope.launch {
                                    repo.saveCategory(
                                        CategoryEntity(
                                            id = category?.id ?: 0,
                                            name = clean,
                                            colorHex = color,
                                            sortOrder = category?.sortOrder ?: sortOrder,
                                        ),
                                    )
                                    onDismiss()
                                }
                            }
                        }
                    },
                ) { Text(stringResource(R.string.save_word)) }
            },
            dismissButton = {
                Row {
                    if (category != null) {
                        TextButton(onClick = { confirmDelete = true }) {
                            Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { close(onDismiss) }) { Text(stringResource(R.string.cancel_word)) }
                }
            },
        )
    }
    if (confirmDelete && category != null) {
        ConfirmDialog(
            title = stringResource(R.string.delete_category_confirm_title),
            body = stringResource(R.string.delete_category_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = {
                scope.launch {
                    repo.deleteCategory(category)
                    onDismiss()
                }
                confirmDelete = false
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
