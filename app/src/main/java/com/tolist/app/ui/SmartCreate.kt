package com.tolist.app.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.AttachmentCopyResult
import com.tolist.app.domain.ParsedTask
import com.tolist.app.domain.SmartOptions
import com.tolist.app.domain.SmartParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

@Composable
fun SmartCreateScreen(
    repo: ToListRepository,
    onBack: () -> Unit,
    onUseParsed: (ParsedTask) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var parsed by remember { mutableStateOf<ParsedTask?>(null) }
    var showScan by remember { mutableStateOf(false) }
    val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val smartOptions = SmartOptions(
        dates = settings.smartDates,
        times = settings.smartTimes,
        categories = settings.smartCategories,
        priority = settings.smartPriority,
        repeat = settings.smartRepeat,
    )
    val examples = listOf(
        stringResource(R.string.smart_example_1),
        stringResource(R.string.smart_example_2),
        stringResource(R.string.smart_example_3),
        stringResource(R.string.smart_example_4),
    )
    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(title = stringResource(R.string.smart_title), onBack = onBack)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
        ) {
            item {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        parsed = null
                    },
                    placeholder = { Text(stringResource(R.string.smart_hint)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { parsed = SmartParser.parse(text, LocalDate.now(), smartOptions) },
                        enabled = text.isNotBlank(),
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.smart_analyze)) }
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedButton(onClick = { showScan = true }) { Text(stringResource(R.string.smart_scan)) }
                }
                Spacer(modifier = Modifier.height(18.dp))
                SectionTitle(stringResource(R.string.smart_examples_title))
                Spacer(modifier = Modifier.height(8.dp))
            }
            items(examples) { example ->
                OutlinedButton(
                    onClick = { text = example },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) { Text(example) }
            }
            if (showScan) {
                item {
                    SmartScanDialog(
                        onDismiss = { showScan = false },
                        onText = { scanned ->
                            text = scanned
                            parsed = null
                        },
                    )
                }
            }
            parsed?.let { result ->
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    SectionTitle(stringResource(R.string.smart_preview_title))
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(result.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(8.dp))
                            PreviewRow(stringResource(R.string.smart_field_date), formatDate(LocalDate.ofEpochDay(result.dateEpochDay)))
                            PreviewRow(
                                stringResource(R.string.smart_field_time),
                                if (result.timeMinutes >= 0) formatTimeMinutes(result.timeMinutes) else stringResource(R.string.field_no_time),
                            )
                            PreviewRow(
                                stringResource(R.string.smart_field_category),
                                result.categoryName.ifBlank { stringResource(R.string.none_word) },
                            )
                            if (result.categoryName.isNotBlank() && categories.none {
                                    it.name.equals(result.categoryName, ignoreCase = true)
                                }
                            ) {
                                Text(
                                    text = stringResource(R.string.smart_category_missing),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                            PreviewRow(stringResource(R.string.smart_field_priority), priorityLabel(result.priority))
                            PreviewRow(stringResource(R.string.smart_field_repeat), repeatLabel(result.repeatType, result.repeatWeekdays))
                            PreviewRow(stringResource(R.string.smart_field_reminder), reminderLabel(result.reminderMinutesBefore))
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { onUseParsed(result) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.smart_use)) }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SmartScanDialog(onDismiss: () -> Unit, onText: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var imagePath by remember { mutableStateOf<String?>(null) }
    var recognized by remember { mutableStateOf("") }
    var scanError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var cameraTarget by remember { mutableStateOf<String?>(null) }

    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                when (val result = withContext(Dispatchers.IO) { copyAttachment(context, uri, "image") }) {
                    is AttachmentCopyResult.Success -> {
                        imagePath = result.path
                        recognized = ""
                        scanError = ""
                    }
                    AttachmentCopyResult.TooLarge -> scanError = context.getString(R.string.attachment_too_large)
                    AttachmentCopyResult.ReadFailed -> scanError = context.getString(R.string.attachment_read_failed)
                }
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) {
            imagePath = cameraTarget
            recognized = ""
        }
    }

    fun runOcr() {
        val path = imagePath ?: return
        busy = true
        scope.launch {
            val bitmap: Bitmap? = withContext(Dispatchers.IO) { decodeSampledFile(path, 1600) }
            if (bitmap == null) {
                busy = false
                return@launch
            }
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { result ->
                    recognized = result.text
                    busy = false
                    recognizer.close()
                }
                .addOnFailureListener {
                    busy = false
                    recognizer.close()
                }
        }
    }

    AnimatedDialog { dialogModifier, close ->
        AlertDialog(
            modifier = dialogModifier,
            onDismissRequest = { close(onDismiss) },
            title = { Text(stringResource(R.string.smart_scan_title)) },
            text = {
                Column {
                    val path = imagePath
                    if (path != null) {
                        var bitmap by remember(path) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(path) {
                            bitmap = withContext(Dispatchers.IO) { decodeSampledFile(path, 900) }
                        }
                        val shown = bitmap
                        if (shown != null) {
                            Image(
                                bitmap = shown.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                    if (scanError.isNotEmpty()) {
                        Text(
                            text = scanError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Row {
                        OutlinedButton(onClick = { pickLauncher.launch(arrayOf("image/*")) }) {
                            Text(stringResource(R.string.scan_pick_image))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(onClick = {
                            val dir = File(context.cacheDir, "scans").apply { mkdirs() }
                            val file = File(dir, "scan-${System.currentTimeMillis()}.jpg")
                            cameraTarget = file.absolutePath
                            val uri = androidx.core.content.FileProvider.getUriForFile(
                                context,
                                "com.tolist.app.fileprovider",
                                file,
                            )
                            cameraLauncher.launch(uri)
                        }) { Text(stringResource(R.string.scan_camera)) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { runOcr() },
                        enabled = imagePath != null && !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(if (busy) R.string.scan_reading else R.string.scan_read_text)) }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = recognized,
                        onValueChange = { recognized = it },
                        placeholder = { Text(stringResource(R.string.scan_result_hint)) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        close {
                            onText(recognized)
                            onDismiss()
                        }
                    },
                    enabled = recognized.isNotBlank(),
                ) { Text(stringResource(R.string.scan_use)) }
            },
            dismissButton = {
                TextButton(onClick = { close(onDismiss) }) { Text(stringResource(R.string.cancel_word)) }
            },
        )
    }
}

@Composable
private fun PreviewRow(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(110.dp),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
