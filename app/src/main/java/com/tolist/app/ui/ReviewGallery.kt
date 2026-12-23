package com.tolist.app.ui

import android.graphics.Bitmap
import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.tolist.app.domain.CompletionStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
    val attachments by repo.galleryAttachments.collectAsStateWithLifecycle(initialValue = emptyList())
    var tab by rememberSaveable { mutableStateOf(GalleryTab.PHOTOS) }
    var selectedImage by remember { mutableStateOf<TaskAttachmentEntity?>(null) }
    var videoPath by remember { mutableStateOf<String?>(null) }
    var playingAudioId by remember { mutableStateOf<Long?>(null) }

    val photos = remember(attachments) { attachments.filter { it.kind == "image" } }
    val audio = remember(attachments) { attachments.filter { it.kind == "audio" } }
    val videos = remember(attachments) { attachments.filter { it.kind == "video" } }

    DisposableEffect(playingAudioId) {
        val item = attachments.firstOrNull { it.id == playingAudioId && it.kind == "audio" }
        var player: MediaPlayer? = null
        if (item != null) {
            try {
                val mp = MediaPlayer()
                mp.setDataSource(item.path)
                mp.setOnPreparedListener { prepared -> prepared.start() }
                mp.setOnCompletionListener { playingAudioId = null }
                mp.setOnErrorListener { _, _, _ ->
                    playingAudioId = null
                    true
                }
                mp.prepareAsync()
                player = mp
            } catch (e: Exception) {
                try {
                    player?.release()
                } catch (ignored: Exception) {
                    // Player never started.
                }
                player = null
            }
        }
        onDispose {
            try {
                player?.stop()
            } catch (e: Exception) {
                // Already stopped.
            }
            try {
                player?.release()
            } catch (e: Exception) {
                // Already released.
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.gallery_title), onBack = onBack)
        if (attachments.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.gallery_empty_title),
                body = stringResource(R.string.gallery_empty_body),
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
            ) {
                AppChip(
                    text = stringResource(R.string.gallery_tab_photos),
                    selected = tab == GalleryTab.PHOTOS,
                    onClick = {
                        tab = GalleryTab.PHOTOS
                        playingAudioId = null
                    },
                )
                Spacer(modifier = Modifier.width(8.dp))
                AppChip(
                    text = stringResource(R.string.gallery_tab_audio),
                    selected = tab == GalleryTab.AUDIO,
                    onClick = { tab = GalleryTab.AUDIO },
                )
                Spacer(modifier = Modifier.width(8.dp))
                AppChip(
                    text = stringResource(R.string.gallery_tab_video),
                    selected = tab == GalleryTab.VIDEO,
                    onClick = {
                        tab = GalleryTab.VIDEO
                        playingAudioId = null
                    },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            when (tab) {
                GalleryTab.PHOTOS -> if (photos.isEmpty()) {
                    GallerySectionEmpty(R.string.gallery_empty_body)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(photos, key = { it.id }) { item ->
                            val bitmap = rememberBitmap(item.path, 400)
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedImage = item },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = stringResource(R.string.content_open_photo),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text("?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                GalleryTab.AUDIO -> if (audio.isEmpty()) {
                    GallerySectionEmpty(R.string.gallery_audio_empty)
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(audio, key = { it.id }) { item ->
                            AudioAttachmentRow(
                                path = item.path,
                                playing = playingAudioId == item.id,
                                onToggle = {
                                    playingAudioId = if (playingAudioId == item.id) null else item.id
                                },
                            )
                        }
                    }
                }
                GalleryTab.VIDEO -> if (videos.isEmpty()) {
                    GallerySectionEmpty(R.string.gallery_video_empty)
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(videos, key = { it.id }) { item ->
                            VideoAttachmentRow(path = item.path, onOpen = { videoPath = item.path })
                        }
                    }
                }
            }
        }
    }
    selectedImage?.let { item ->
        AnimatedDialog { dialogModifier, close ->
            Dialog(
                onDismissRequest = { close { selectedImage = null } },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize().padding(12.dp).then(dialogModifier)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.gallery_title),
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { close { selectedImage = null } }) {
                                Text(stringResource(R.string.done_word))
                            }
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
    videoPath?.let { path ->
        VideoPlayerDialog(path = path, onDismiss = { videoPath = null })
    }
}

private enum class GalleryTab { PHOTOS, AUDIO, VIDEO }

@Composable
private fun GallerySectionEmpty(bodyRes: Int) {
    Text(
        text = stringResource(bodyRes),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun AudioAttachmentRow(path: String, playing: Boolean, onToggle: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (playing) ToIcons.Pause else ToIcons.Play,
                    contentDescription = stringResource(if (playing) R.string.pause_word else R.string.play_word),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = File(path).name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VideoAttachmentRow(path: String, onOpen: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clickable { onOpen() },
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = ToIcons.Play,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = File(path).name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TodayReviewScreen(
    repo: ToListRepository,
    onToggleComplete: (com.tolist.app.data.TaskEntity) -> Unit,
    onOpenTask: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val tasks by repo.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val completions by repo.taskCompletions.collectAsStateWithLifecycle(initialValue = emptyList())
    val today = LocalDate.now()
    val todayStartMs = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val completedToday = tasks.filter { it.completed && it.completedAtEpochMs >= todayStartMs }
    val pendingToday = tasks.filter { !it.completed && it.dateEpochDay == today.toEpochDay() }
    val overdue = tasks.filter { !it.completed && it.dateEpochDay < today.toEpochDay() }
    // Monday starts the week, and a completion counts by the moment it was
    // checked off, not by the occurrence date it belongs to.
    val weekStartMs = today.minusDays((today.dayOfWeek.value - 1).toLong())
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val weekEndMs = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
    val completedThisWeek = remember(completions, weekStartMs, weekEndMs) {
        CompletionStats.countBetween(completions.map { it.completedAtEpochMs }, weekStartMs, weekEndMs)
    }
    val repeatStreaks = remember(tasks, completions) {
        val byTask = completions.groupBy { it.taskId }
        tasks.filter { it.repeatType != "NONE" }
            .map { task ->
                task to CompletionStats.currentStreak(
                    byTask[task.id]?.map { it.dateEpochDay } ?: emptyList(),
                    task.repeatType,
                    task.repeatInterval,
                    task.repeatWeekdays,
                )
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(5)
    }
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
                Text(
                    text = stringResource(R.string.review_completed_this_week, completedThisWeek),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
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
                        onClick = { onToggleComplete(task) },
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
            if (repeatStreaks.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(14.dp))
                    SectionTitle(stringResource(R.string.review_streaks_title))
                    Spacer(modifier = Modifier.height(4.dp))
                }
                items(repeatStreaks, key = { "streak-${it.first.id}" }) { (task, streak) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.review_streak_count, streak),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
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
                    toMove.forEach { repo.moveTaskToDate(it, today.plusDays(1), moveSeries = false) }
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
