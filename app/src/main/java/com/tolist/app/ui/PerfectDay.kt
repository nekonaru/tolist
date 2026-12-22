package com.tolist.app.ui

import android.content.Intent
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
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun PerfectDayScreen(repo: ToListRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    var morningText by remember { mutableStateOf("") }
    var eveningText by remember { mutableStateOf("") }
    LaunchedEffect(today) { repo.ensureRoutineFor(today) }
    val items by repo.routineFor(today.toEpochDay()).collectAsStateWithLifecycle(initialValue = emptyList())
    val morning = items.filter { it.phase == "MORNING" }
    val evening = items.filter { it.phase == "EVENING" }

    fun shareSummary() {
        val morningDone = morning.count { it.done }
        val eveningDone = evening.count { it.done }
        val builder = StringBuilder()
        builder.append("tolist - ").append(formatDate(today)).append("\n")
        builder.append(context.getString(R.string.perfect_morning))
            .append(" (").append(morningDone).append("/").append(morning.size).append(")\n")
        morning.forEach { item ->
            builder.append(if (item.done) "- [x] " else "- [ ] ").append(item.title).append("\n")
        }
        builder.append(context.getString(R.string.perfect_evening))
            .append(" (").append(eveningDone).append("/").append(evening.size).append(")\n")
        evening.forEach { item ->
            builder.append(if (item.done) "- [x] " else "- [ ] ").append(item.title).append("\n")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, builder.toString())
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_day)))
    }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            ScreenHeader(title = stringResource(R.string.perfect_day_title))
            Row(modifier = Modifier.padding(bottom = 6.dp)) {
                Text(
                    text = formatDate(today),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = { shareSummary() }) { Text(stringResource(R.string.share_day)) }
            }
            Spacer(modifier = Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.perfect_morning))
            Spacer(modifier = Modifier.height(8.dp))
        }
        items(morning, key = { "morning-${it.id}" }) { item ->
            RoutineRow(
                title = item.title,
                done = item.done,
                onToggle = { scope.launch { repo.setRoutineDone(item, !item.done) } },
                onDelete = { scope.launch { repo.deleteRoutineItem(item) } },
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = morningText,
                    onValueChange = { morningText = it },
                    placeholder = { Text(stringResource(R.string.routine_add_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = {
                    scope.launch { repo.addRoutineItem(today, "MORNING", morningText) }
                    morningText = ""
                }) { Text(stringResource(R.string.add_word)) }
            }
            Spacer(modifier = Modifier.height(18.dp))
            SectionTitle(stringResource(R.string.perfect_evening))
            Spacer(modifier = Modifier.height(8.dp))
        }
        items(evening, key = { "evening-${it.id}" }) { item ->
            RoutineRow(
                title = item.title,
                done = item.done,
                onToggle = { scope.launch { repo.setRoutineDone(item, !item.done) } },
                onDelete = { scope.launch { repo.deleteRoutineItem(item) } },
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = eveningText,
                    onValueChange = { eveningText = it },
                    placeholder = { Text(stringResource(R.string.routine_add_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = {
                    scope.launch { repo.addRoutineItem(today, "EVENING", eveningText) }
                    eveningText = ""
                }) { Text(stringResource(R.string.add_word)) }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RoutineRow(title: String, done: Boolean, onToggle: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleCheck(completed = done, color = MaterialTheme.colorScheme.primary, onClick = onToggle, label = title)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        TextButton(onClick = onDelete) {
            Icon(
                imageVector = ToIcons.Close,
                contentDescription = stringResource(R.string.delete_word),
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}
