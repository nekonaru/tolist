package com.tolist.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tolist.app.R
import com.tolist.app.data.TaskAttachmentEntity
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

@Composable
private fun rememberBitmap(path: String, maxSize: Int): Bitmap? {
    var bitmap by remember(path, maxSize) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path, maxSize) {
        bitmap = withContext(Dispatchers.IO) { decodeSampledFile(path, maxSize) }
    }
    return bitmap
}

@Composable
fun GalleryScreen(repo: ToListRepository, onBack: () -> Unit) {
    val images by repo.galleryImages.collectAsState(initial = emptyList())
    var selected by remember { mutableStateOf<TaskAttachmentEntity?>(null) }
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.gallery_title), onBack = onBack)
        if (images.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.gallery_empty_title),
                body = stringResource(R.string.gallery_empty_body),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(images, key = { it.id }) { item ->
                    val bitmap = rememberBitmap(item.path, 400)
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selected = item },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text("?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    selected?.let { item ->
        Dialog(
            onDismissRequest = { selected = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.gallery_title),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { selected = null }) { Text(stringResource(R.string.done_word)) }
                    }
                    val bitmap = rememberBitmap(item.path, 1600)
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)),
                            )
                        } else {
                            Text(stringResource(R.string.crop_failed))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TodayReviewScreen(repo: ToListRepository, onOpenTask: (Long) -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val tasks by repo.tasks.collectAsState(initial = emptyList())
    val today = LocalDate.now()
    val todayStartMs = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val completedToday = tasks.filter { it.completed && it.completedAtEpochMs >= todayStartMs }
    val pendingToday = tasks.filter { !it.completed && it.dateEpochDay == today.toEpochDay() }
    val overdue = tasks.filter { !it.completed && it.dateEpochDay < today.toEpochDay() }
    var confirmMove by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.review_title), onBack = onBack)
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    ReviewStat(
                        value = completedToday.size,
                        label = stringResource(R.string.review_completed),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ReviewStat(
                        value = pendingToday.size,
                        label = stringResource(R.string.review_pending),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ReviewStat(
                        value = overdue.size,
                        label = stringResource(R.string.review_overdue),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                SectionTitle(stringResource(R.string.review_pending))
                Spacer(modifier = Modifier.height(4.dp))
            }
            if (pendingToday.isEmpty() && overdue.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.review_all_clear),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                }
            }
            items(pendingToday + overdue, key = { "review-${it.id}-${it.dateEpochDay}" }) { task ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleCheck(
                        completed = false,
                        color = MaterialTheme.colorScheme.primary,
                        onClick = { scope.launch { repo.setTaskCompleted(task, true) } },
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenTask(task.id) },
                    ) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (task.dateEpochDay < today.toEpochDay()) {
                            Text(
                                text = formatDateShort(LocalDate.ofEpochDay(task.dateEpochDay)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { confirmMove = true },
                    enabled = pendingToday.isNotEmpty() || overdue.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.review_move_pending)) }
                Spacer(modifier = Modifier.height(18.dp))
                SectionTitle(stringResource(R.string.review_completed))
                Spacer(modifier = Modifier.height(4.dp))
            }
            items(completedToday, key = { "done-${it.id}-${it.completedAtEpochMs}" }) { task ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTask(task.id) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("✓", color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyLarge,
                        textDecoration = TextDecoration.LineThrough,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (confirmMove) {
        val toMove = pendingToday + overdue
        ConfirmDialog(
            title = stringResource(R.string.review_move_confirm_title),
            body = stringResource(R.string.review_move_confirm_body),
            confirmLabel = stringResource(R.string.review_move_pending),
            onConfirm = {
                scope.launch {
                    toMove.forEach { repo.moveTaskToDate(it, today.plusDays(1)) }
                }
                confirmMove = false
            },
            onDismiss = { confirmMove = false },
        )
    }
}

@Composable
private fun ReviewStat(value: Int, label: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
