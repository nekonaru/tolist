package com.tolist.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.CalendarSync
import com.tolist.app.data.ImportResult
import com.tolist.app.data.LanguagePrefs
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.BackupPassphraseLogic
import com.tolist.app.domain.BackupTooLargeException
import com.tolist.app.reminder.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun rememberResumeTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return tick
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String? = null,
    stacked: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val titleBlock: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier = modifier) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (trailing != null && (stacked || fontScale >= 1.3f)) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            titleBlock(Modifier.fillMaxWidth())
            Box(modifier = Modifier.padding(top = 8.dp)) { trailing() }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            titleBlock(Modifier.weight(1f))
            if (trailing != null) {
                Spacer(modifier = Modifier.width(12.dp))
                trailing()
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            content()
        }
    }
}

private data class SettingsSearchEntry(val title: String, val keywords: List<String>) {
    fun matches(query: String): Boolean {
        val clean = query.trim()
        if (clean.isEmpty()) return true
        return title.contains(clean, ignoreCase = true) ||
            keywords.any { it.contains(clean, ignoreCase = true) }
    }
}

private fun soundDisplayName(context: Context, stored: String, type: Int): String {
    if (stored == "silent") return context.getString(R.string.silent_word)
    if (stored.isBlank()) return context.getString(R.string.default_sound)
    return try {
        RingtoneManager.getRingtone(context, Uri.parse(stored))?.getTitle(context)
            ?: context.getString(R.string.default_sound)
    } catch (e: Exception) {
        context.getString(R.string.default_sound)
    }
}

@Composable
fun SettingsScreen(
    repo: ToListRepository,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenThemes: () -> Unit,
    onPinChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resumeTick = rememberResumeTick()
    var message by remember(resumeTick) { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }
    var confirmRemovePin by remember { mutableStateOf(false) }
    var confirmDeleteCompleted by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showExportPinCheck by remember { mutableStateOf(false) }
    var plainExportArmed by remember { mutableStateOf(false) }
    var exportPassphrase by remember { mutableStateOf("") }
    var exportConfirm by remember { mutableStateOf("") }
    var exportBusy by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var importPassphrase by remember { mutableStateOf("") }
    var importErrorRes by remember { mutableIntStateOf(0) }
    var importBusy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showRecord by remember { mutableStateOf(false) }
    var showCalendarPicker by remember { mutableStateOf(false) }
    var deviceCalendars by remember { mutableStateOf<List<CalendarSync.DeviceCalendar>>(emptyList()) }
    var expandedFaq by remember { mutableIntStateOf(-1) }
    var searchQuery by remember { mutableStateOf("") }

    val exactAllowed = remember(resumeTick) { ReminderScheduler.canScheduleExact(context) }
    val biometricAvailable = remember(resumeTick) { BiometricUnlock.isAvailable(context) }
    val notifGranted = remember(resumeTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
    // Recomputed on each composition so a just-granted permission is seen
    // without waiting for a resume.
    val calendarGranted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
    // The list of calendars is only read while sync is on and allowed, off
    // the main thread, because the provider query can be slow.
    LaunchedEffect(settings.calendarSync, calendarGranted, resumeTick) {
        deviceCalendars = if (settings.calendarSync && calendarGranted) {
            withContext(Dispatchers.IO) { CalendarSync.writableCalendars(context) }
        } else {
            emptyList()
        }
    }

    val pickSoundLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val picked: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            val type = data?.getIntExtra("tolist_sound_type", RingtoneManager.TYPE_ALARM) ?: RingtoneManager.TYPE_ALARM
            scope.launch {
                if (type == RingtoneManager.TYPE_ALARM) {
                    repo.prefs.setAlarmSoundUri(picked?.toString() ?: "silent")
                } else {
                    repo.prefs.setNotificationSoundUri(picked?.toString() ?: "silent")
                }
            }
        }
    }

    fun launchSoundPicker(type: Int, existing: String, titleRes: Int) {
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, type)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, context.getString(titleRes))
            putExtra("tolist_sound_type", type)
            if (existing.isNotBlank()) {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(existing))
            }
        }
        pickSoundLauncher.launch(intent)
    }

    var notifRequested by remember { mutableStateOf(false) }
    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) notifRequested = true
    }
    val calendarPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.all { it }
        scope.launch {
            repo.prefs.setCalendarSync(granted)
            if (granted) repo.backfillCalendarEvents()
        }
        if (!granted) message = context.getString(R.string.calendar_perm_denied)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                if (repo.isEncryptedBackup(uri)) {
                    importPassphrase = ""
                    importErrorRes = 0
                    pendingImportUri = uri
                } else {
                    val ok = repo.importBackup(uri)
                    message = context.getString(if (ok) R.string.import_success else R.string.import_failed)
                }
            }
        }
    }

    fun shareBackupFile(file: java.io.File) {
        val uri = FileProvider.getUriForFile(context, "com.tolist.app.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (file.extension == "tlst") "application/octet-stream" else "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.export_backup)))
    }

    fun runExport(passphrase: CharArray?) {
        exportBusy = true
        scope.launch {
            try {
                val file = if (passphrase == null) repo.exportBackupFile() else repo.exportBackupFile(passphrase)
                shareBackupFile(file)
            } catch (e: BackupTooLargeException) {
                message = context.getString(R.string.export_too_large)
            } catch (e: Exception) {
                message = context.getString(R.string.export_failed)
            } finally {
                exportBusy = false
            }
        }
    }

    fun openExportDialog() {
        exportPassphrase = ""
        exportConfirm = ""
        plainExportArmed = false
        showExportDialog = true
    }

    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }
    val faqPairs = listOf(
        R.string.faq_q1 to R.string.faq_a1,
        R.string.faq_q2 to R.string.faq_a2,
        R.string.faq_q3 to R.string.faq_a3,
        R.string.faq_q4 to R.string.faq_a4,
    )
    val appearanceEntry = SettingsSearchEntry(
        title = stringResource(R.string.settings_appearance),
        keywords = listOf(
            stringResource(R.string.more_themes),
            stringResource(R.string.themes_title),
            stringResource(R.string.dark_mode_label),
            stringResource(R.string.settings_language),
            stringResource(R.string.pin_shortcut_label),
            stringResource(R.string.show_completed_label),
            stringResource(R.string.amoled_label),
            "theme", "tema", "dark", "gelap", "light", "terang", "language", "bahasa",
            "pin", "shortcut", "pintasan", "amoled", "completed", "selesai",
        ),
    )
    val smartEntry = SettingsSearchEntry(
        title = stringResource(R.string.settings_smart_input),
        keywords = listOf(
            stringResource(R.string.smart_opt_dates),
            stringResource(R.string.smart_opt_times),
            stringResource(R.string.smart_opt_categories),
            stringResource(R.string.smart_opt_priority),
            stringResource(R.string.smart_opt_repeat),
            "smart", "parser", "pintar", "date", "tanggal", "time", "jam",
            "category", "kategori", "priority", "prioritas", "repeat", "ulang",
        ),
    )
    val remindersEntry = SettingsSearchEntry(
        title = stringResource(R.string.settings_reminders),
        keywords = listOf(
            stringResource(R.string.snooze_label),
            stringResource(R.string.alarm_sound_label),
            stringResource(R.string.record_sound_label),
            stringResource(R.string.notification_sound_label),
            stringResource(R.string.exact_alarm_title),
            stringResource(R.string.notif_perm_title),
            "alarm", "sound", "suara", "snooze", "tunda", "notification", "notifikasi",
            "permission", "izin", "record", "rekam",
        ),
    )
    val lockEntry = SettingsSearchEntry(
        title = stringResource(R.string.settings_lock),
        keywords = listOf(
            stringResource(R.string.lock_set),
            stringResource(R.string.lock_change),
            stringResource(R.string.lock_remove),
            stringResource(R.string.biometric_settings_label),
            "pin", "lock", "kunci", "sandi", "password",
            "biometric", "fingerprint", "face", "sidik jari", "wajah",
        ),
    )
    val calendarEntry = SettingsSearchEntry(
        title = stringResource(R.string.settings_calendar),
        keywords = listOf(
            stringResource(R.string.calendar_sync_label),
            stringResource(R.string.calendar_sync_body),
            stringResource(R.string.calendar_reminders_label),
            stringResource(R.string.calendar_reminders_body),
            "calendar", "kalender", "sync", "sinkron", "agenda", "reminder", "pengingat",
        ),
    )
    val backupEntry = SettingsSearchEntry(
        title = stringResource(R.string.settings_backup),
        keywords = listOf(
            stringResource(R.string.export_backup),
            stringResource(R.string.import_backup),
            "backup", "cadangan", "export", "ekspor", "import", "impor",
            "restore", "pulihkan", "zip", "encrypt", "enkripsi", "passphrase", "frasa sandi",
        ),
    )
    val dataEntry = SettingsSearchEntry(
        title = stringResource(R.string.settings_danger),
        keywords = listOf(
            stringResource(R.string.delete_completed_word),
            stringResource(R.string.delete_all_data),
            "delete", "hapus", "reset", "clear", "bersihkan", "data",
        ),
    )
    val aboutEntry = SettingsSearchEntry(
        title = stringResource(R.string.settings_about),
        keywords = listOf(
            stringResource(R.string.about_version),
            stringResource(R.string.battery_title),
            stringResource(R.string.licenses_word),
            "version", "versi", "battery", "baterai", "license", "lisensi",
            "about", "tentang",
        ),
    )
    val faqEntry = SettingsSearchEntry(
        title = stringResource(R.string.faq_title),
        keywords = faqPairs.flatMap { (question, answer) ->
            listOf(stringResource(question), stringResource(answer))
        } + listOf("faq", "help", "bantuan", "question", "pertanyaan"),
    )
    val anySearchMatch = listOf(
        appearanceEntry,
        smartEntry,
        remindersEntry,
        lockEntry,
        calendarEntry,
        backupEntry,
        dataEntry,
        aboutEntry,
        faqEntry,
    ).any { it.matches(searchQuery) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.settings_title), onBack = onBack)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.settings_search_hint)) },
            leadingIcon = { Icon(imageVector = ToIcons.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(imageVector = ToIcons.Close, contentDescription = stringResource(R.string.clear_word))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                AnimatedVisibility(
                    visible = message.isNotEmpty(),
                    enter = expandVertically(animationSpec = Motion.enter()) + fadeIn(animationSpec = Motion.enter()),
                    exit = shrinkVertically(animationSpec = Motion.exit()) + fadeOut(animationSpec = Motion.exit()),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                if (appearanceEntry.matches(searchQuery)) {
                    SectionTitle(stringResource(R.string.settings_appearance))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsRow(
                            title = stringResource(R.string.more_themes),
                            subtitle = Skins.byId(settings.skinId).displayName,
                        ) {
                            TextButton(onClick = onOpenThemes) { Text(stringResource(R.string.choose_word)) }
                        }
                        SettingsRow(title = stringResource(R.string.dark_mode_label), stacked = true) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                AppChip(stringResource(R.string.dark_system), settings.darkMode == "SYSTEM", {
                                    scope.launch { repo.prefs.setDarkMode("SYSTEM") }
                                })
                                Spacer(modifier = Modifier.width(6.dp))
                                AppChip(stringResource(R.string.dark_light), settings.darkMode == "LIGHT", {
                                    scope.launch { repo.prefs.setDarkMode("LIGHT") }
                                })
                                Spacer(modifier = Modifier.width(6.dp))
                                AppChip(stringResource(R.string.dark_dark), settings.darkMode == "DARK", {
                                    scope.launch { repo.prefs.setDarkMode("DARK") }
                                })
                            }
                        }
                        SettingsRow(title = stringResource(R.string.settings_language), stacked = true) {
                            val currentLanguage = remember(resumeTick) { LanguagePrefs.current(context) }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf("SYSTEM" to R.string.lang_system, "EN" to R.string.lang_english, "ID" to R.string.lang_indonesian)
                                    .forEachIndexed { index, (value, labelRes) ->
                                        if (index > 0) Spacer(modifier = Modifier.width(6.dp))
                                        AppChip(stringResource(labelRes), currentLanguage == value, {
                                            if (currentLanguage != value) {
                                                LanguagePrefs.set(context, value)
                                                (context as? Activity)?.recreate()
                                            }
                                        })
                                    }
                            }
                        }
                        SettingsRow(
                            title = stringResource(R.string.pin_shortcut_label),
                            subtitle = stringResource(R.string.pin_shortcut_body),
                        ) {
                            TextButton(onClick = {
                                val shortcut = androidx.core.content.pm.ShortcutInfoCompat.Builder(context, "open_today_pin")
                                    .setShortLabel(context.getString(R.string.shortcut_today_short))
                                    .setLongLabel(context.getString(R.string.shortcut_today_long))
                                    .setIcon(
                                        androidx.core.graphics.drawable.IconCompat.createWithResource(
                                            context,
                                            R.mipmap.ic_launcher,
                                        ),
                                    )
                                    .setIntent(
                                        Intent(context, com.tolist.app.MainActivity::class.java)
                                            .setAction(Intent.ACTION_VIEW),
                                    )
                                    .build()
                                androidx.core.content.pm.ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
                            }) { Text(stringResource(R.string.pin_word)) }
                        }
                        SettingsRow(title = stringResource(R.string.show_completed_label)) {
                            Switch(
                                checked = settings.showCompletedOnToday,
                                onCheckedChange = { value -> scope.launch { repo.prefs.setShowCompletedOnToday(value) } },
                            )
                        }
                    }

                    SettingsCard {
                        SettingsRow(title = stringResource(R.string.amoled_label), subtitle = stringResource(R.string.amoled_body)) {
                            Switch(
                                checked = settings.amoled,
                                onCheckedChange = { value -> scope.launch { repo.prefs.setAmoled(value) } },
                            )
                        }
                    }
                }

                if (smartEntry.matches(searchQuery)) {
                    SectionTitle(stringResource(R.string.settings_smart_input))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsRow(title = stringResource(R.string.smart_opt_dates)) {
                            Switch(
                                checked = settings.smartDates,
                                onCheckedChange = { value -> scope.launch { repo.prefs.setSmartDates(value) } },
                            )
                        }
                        SettingsRow(title = stringResource(R.string.smart_opt_times)) {
                            Switch(
                                checked = settings.smartTimes,
                                onCheckedChange = { value -> scope.launch { repo.prefs.setSmartTimes(value) } },
                            )
                        }
                        SettingsRow(title = stringResource(R.string.smart_opt_categories)) {
                            Switch(
                                checked = settings.smartCategories,
                                onCheckedChange = { value -> scope.launch { repo.prefs.setSmartCategories(value) } },
                            )
                        }
                        SettingsRow(title = stringResource(R.string.smart_opt_priority)) {
                            Switch(
                                checked = settings.smartPriority,
                                onCheckedChange = { value -> scope.launch { repo.prefs.setSmartPriority(value) } },
                            )
                        }
                        SettingsRow(title = stringResource(R.string.smart_opt_repeat)) {
                            Switch(
                                checked = settings.smartRepeat,
                                onCheckedChange = { value -> scope.launch { repo.prefs.setSmartRepeat(value) } },
                            )
                        }
                    }
                }

                if (remindersEntry.matches(searchQuery)) {
                    SectionTitle(stringResource(R.string.settings_reminders))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsRow(title = stringResource(R.string.snooze_label), stacked = true) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf(5, 10, 15, 30, 60).forEachIndexed { index, value ->
                                    if (index > 0) Spacer(modifier = Modifier.width(6.dp))
                                    AppChip(
                                        text = stringResource(R.string.rem_minutes, value).substringBefore(" "),
                                        selected = settings.snoozeMinutes == value,
                                        onClick = { scope.launch { repo.prefs.setSnoozeMinutes(value) } },
                                    )
                                }
                            }
                        }
                        SettingsRow(
                            title = stringResource(R.string.alarm_sound_label),
                            subtitle = soundDisplayName(context, settings.alarmSoundUri, RingtoneManager.TYPE_ALARM),
                        ) {
                            TextButton(onClick = {
                                launchSoundPicker(RingtoneManager.TYPE_ALARM, settings.alarmSoundUri, R.string.alarm_sound_label)
                            }) { Text(stringResource(R.string.choose_word)) }
                        }
                        SettingsRow(title = stringResource(R.string.record_sound_label)) {
                            TextButton(onClick = { showRecord = true }) { Text(stringResource(R.string.record_word)) }
                        }
                        SettingsRow(
                            title = stringResource(R.string.notification_sound_label),
                            subtitle = soundDisplayName(context, settings.notificationSoundUri, RingtoneManager.TYPE_NOTIFICATION),
                        ) {
                            TextButton(onClick = {
                                launchSoundPicker(RingtoneManager.TYPE_NOTIFICATION, settings.notificationSoundUri, R.string.notification_sound_label)
                            }) { Text(stringResource(R.string.choose_word)) }
                        }
                        if (!exactAllowed) {
                            SettingsRow(
                                title = stringResource(R.string.exact_alarm_title),
                                subtitle = stringResource(R.string.exact_alarm_body),
                            ) {
                                TextButton(onClick = {
                                    try {
                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:" + context.packageName)
                                        }
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.parse("package:" + context.packageName)
                                        })
                                    }
                                }) { Text(stringResource(R.string.open_settings_word)) }
                            }
                        }
                        if (!notifGranted) {
                            SettingsRow(
                                title = stringResource(R.string.notif_perm_title),
                                subtitle = stringResource(R.string.notif_perm_body),
                            ) {
                                TextButton(onClick = {
                                    val activity = context as? Activity
                                    val permanentlyDenied = notifRequested &&
                                        activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false
                                    if (permanentlyDenied) {
                                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.parse("package:" + context.packageName)
                                        })
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }) { Text(stringResource(R.string.allow_word)) }
                            }
                        }
                    }
                }

                if (lockEntry.matches(searchQuery)) {
                    SectionTitle(stringResource(R.string.settings_lock))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        if (settings.pinHash.isBlank()) {
                            SettingsRow(title = stringResource(R.string.lock_set)) {
                                TextButton(onClick = { showPinDialog = true }) { Text(stringResource(R.string.choose_word)) }
                            }
                        } else {
                            SettingsRow(title = stringResource(R.string.lock_change)) {
                                TextButton(onClick = { showPinDialog = true }) { Text(stringResource(R.string.choose_word)) }
                            }
                            SettingsRow(title = stringResource(R.string.lock_remove)) {
                                TextButton(onClick = { confirmRemovePin = true }) {
                                    Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        // Only meaningful with a PIN, since the PIN stays
                        // the fallback, and only where biometrics exist.
                        if (settings.pinHash.isNotBlank() && biometricAvailable) {
                            SettingsRow(
                                title = stringResource(R.string.biometric_settings_label),
                                subtitle = stringResource(R.string.biometric_settings_body),
                            ) {
                                Switch(
                                    checked = settings.biometricUnlock,
                                    onCheckedChange = { enabled ->
                                        scope.launch { repo.prefs.setBiometricUnlock(enabled) }
                                    },
                                )
                            }
                        }
                    }
                }

                if (calendarEntry.matches(searchQuery)) {
                    SectionTitle(stringResource(R.string.settings_calendar))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsRow(
                            title = stringResource(R.string.calendar_sync_label),
                            subtitle = stringResource(R.string.calendar_sync_body),
                        ) {
                            Switch(
                                checked = settings.calendarSync,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        val readGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
                                        val writeGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
                                        if (readGranted && writeGranted) {
                                            scope.launch {
                                                repo.prefs.setCalendarSync(true)
                                                repo.backfillCalendarEvents()
                                            }
                                        } else {
                                            calendarPermLauncher.launch(
                                                arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR),
                                            )
                                        }
                                    } else {
                                        scope.launch {
                                            repo.prefs.setCalendarSync(false)
                                            repo.removeAllCalendarEvents()
                                        }
                                    }
                                },
                            )
                        }
                        // tolist already sends its own reminder, so the device
                        // calendar alert is a separate choice and off by default.
                        if (settings.calendarSync) {
                            SettingsRow(
                                title = stringResource(R.string.calendar_reminders_label),
                                subtitle = stringResource(R.string.calendar_reminders_body),
                            ) {
                                Switch(
                                    checked = settings.calendarReminders,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            repo.prefs.setCalendarReminders(enabled)
                                            repo.backfillCalendarEvents()
                                        }
                                    },
                                )
                            }
                            val chosenCalendar = deviceCalendars.firstOrNull { it.id == settings.calendarId }
                            SettingsRow(
                                title = stringResource(R.string.calendar_choose_label),
                                subtitle = chosenCalendar?.let { calendar ->
                                    if (calendar.account.isBlank()) {
                                        calendar.name
                                    } else {
                                        calendar.name + " (" + calendar.account + ")"
                                    }
                                } ?: stringResource(R.string.calendar_default_name),
                            ) {
                                TextButton(onClick = { showCalendarPicker = true }) {
                                    Text(stringResource(R.string.choose_word))
                                }
                            }
                        }
                        // Stated plainly, because a synced calendar account
                        // may upload the titles and notes written here.
                        Text(
                            text = stringResource(R.string.calendar_data_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                }

                if (backupEntry.matches(searchQuery)) {
                    SectionTitle(stringResource(R.string.settings_backup))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsRow(title = stringResource(R.string.export_backup), subtitle = stringResource(R.string.export_backup_body)) {
                            TextButton(onClick = {
                                // The PIN is asked again first, so an unattended
                                // unlocked app cannot export the data in one tap.
                                if (settings.pinHash.isNotBlank()) {
                                    showExportPinCheck = true
                                } else {
                                    openExportDialog()
                                }
                            }) { Text(stringResource(R.string.choose_word)) }
                        }
                        SettingsRow(title = stringResource(R.string.import_backup), subtitle = stringResource(R.string.import_backup_body)) {
                            TextButton(onClick = {
                                confirmImport = true
                            }) { Text(stringResource(R.string.choose_word)) }
                        }
                    }
                }

                if (dataEntry.matches(searchQuery)) {
                    SectionTitle(stringResource(R.string.settings_danger))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsRow(title = stringResource(R.string.delete_completed_word)) {
                            TextButton(onClick = { confirmDeleteCompleted = true }) {
                                Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                            }
                        }
                        SettingsRow(title = stringResource(R.string.delete_all_data)) {
                            TextButton(onClick = { confirmDeleteAll = true }) {
                                Text(stringResource(R.string.delete_word), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (aboutEntry.matches(searchQuery)) {
                    SectionTitle(stringResource(R.string.settings_about))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsRow(title = stringResource(R.string.about_version), subtitle = versionName)
                        SettingsRow(title = stringResource(R.string.battery_title), subtitle = stringResource(R.string.battery_body)) {
                            TextButton(onClick = {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                } catch (e: Exception) {
                                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.parse("package:" + context.packageName)
                                    })
                                }
                            }) { Text(stringResource(R.string.open_settings_word)) }
                        }
                        SettingsRow(title = stringResource(R.string.licenses_word)) {
                            TextButton(onClick = { showLicenses = true }) { Text(stringResource(R.string.choose_word)) }
                        }
                    }
                }

                if (faqEntry.matches(searchQuery)) {
                    SectionTitle(stringResource(R.string.faq_title))
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (!anySearchMatch) {
                    Text(
                        text = stringResource(R.string.settings_search_empty, searchQuery.trim()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
            if (faqEntry.matches(searchQuery)) {
                items(faqPairs.size) { index ->
                    val (questionRes, answerRes) = faqPairs[index]
                    val expanded = expandedFaq == index
                    val chevron by animateFloatAsState(
                        targetValue = if (expanded) 180f else 0f,
                        animationSpec = Motion.GentleSpring,
                        label = "faqChevron",
                    )
                    val cardColor by animateColorAsState(
                        targetValue = if (expanded) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        animationSpec = Motion.ColorChange,
                        label = "faqCard",
                    )
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = cardColor),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .clickable { expandedFaq = if (expanded) -1 else index }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(questionRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = ToIcons.ChevronDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { rotationZ = chevron },
                                )
                            }
                            AnimatedVisibility(
                                visible = expanded,
                                enter = expandVertically(animationSpec = Motion.enter()) + fadeIn(animationSpec = Motion.enter()),
                                exit = shrinkVertically(animationSpec = Motion.exit()) + fadeOut(animationSpec = Motion.exit()),
                            ) {
                                Column {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(answerRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column {
                HorizontalDivider()
                Button(onClick = onBack, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(stringResource(R.string.done_word))
                }
            }
        }
    }

    if (showPinDialog) {
        PinSetDialog(
            requireCurrent = settings.pinHash.isNotBlank(),
            remainingLockMs = { repo.prefs.pinLockRemainingMs(settings) },
            onCheckCurrent = { candidate -> repo.prefs.checkPin(candidate, settings.pinHash) },
            onWrongPin = { scope.launch { repo.prefs.registerPinFailure() } },
            onVerified = { scope.launch { repo.prefs.resetPinFailures() } },
            onDismiss = { showPinDialog = false },
            onSave = { pin ->
                scope.launch {
                    val hash = withContext(Dispatchers.Default) { repo.prefs.hashPin(pin) }
                    repo.prefs.setPinHash(hash)
                    onPinChanged()
                    message = context.getString(R.string.pin_saved)
                }
                showPinDialog = false
            },
        )
    }
    if (confirmRemovePin) {
        PinCheckDialog(
            titleRes = R.string.lock_remove_confirm_title,
            remainingLockMs = { repo.prefs.pinLockRemainingMs(settings) },
            onCheck = { candidate -> repo.prefs.checkPin(candidate, settings.pinHash) },
            onWrongPin = { scope.launch { repo.prefs.registerPinFailure() } },
            onVerified = { scope.launch { repo.prefs.resetPinFailures() } },
            onConfirm = {
                scope.launch { repo.prefs.setPinHash("") }
                confirmRemovePin = false
            },
            onDismiss = { confirmRemovePin = false },
        )
    }
    if (confirmImport) {
        ConfirmDialog(
            title = stringResource(R.string.import_confirm_title),
            body = stringResource(R.string.import_confirm_body),
            confirmLabel = stringResource(R.string.import_confirm_action),
            onConfirm = {
                confirmImport = false
                importLauncher.launch(arrayOf("*/*"))
            },
            onDismiss = { confirmImport = false },
        )
    }
    if (confirmDeleteCompleted) {
        ConfirmDialog(
            title = stringResource(R.string.delete_completed_confirm_title),
            body = stringResource(R.string.delete_completed_confirm_body),
            confirmLabel = stringResource(R.string.delete_word),
            onConfirm = {
                scope.launch { repo.deleteCompletedTasks() }
                confirmDeleteCompleted = false
            },
            onDismiss = { confirmDeleteCompleted = false },
        )
    }
    if (confirmDeleteAll) {
        ConfirmDialog(
            title = stringResource(R.string.delete_all_confirm_title),
            body = stringResource(R.string.delete_all_confirm_body),
            confirmLabel = stringResource(R.string.delete_all_data),
            onConfirm = {
                scope.launch {
                    repo.clearAllData()
                    repo.prefs.setPinHash("")
                    onPinChanged()
                }
                confirmDeleteAll = false
            },
            onDismiss = { confirmDeleteAll = false },
        )
    }
    if (showExportDialog) {
        AnimatedDialog { dialogModifier, close ->
            val mismatch = exportConfirm.isNotEmpty() && exportConfirm != exportPassphrase
            val strength = BackupPassphraseLogic.strength(exportPassphrase)
            val passphraseReady = exportPassphrase == exportConfirm &&
                BackupPassphraseLogic.isAcceptable(exportPassphrase)
            val plainNeedsConfirm = settings.pinHash.isNotBlank() && !plainExportArmed
            AlertDialog(
                modifier = dialogModifier,
                onDismissRequest = { if (!exportBusy) close { showExportDialog = false } },
                title = { Text(stringResource(R.string.export_backup)) },
                text = {
                    Column {
                        Text(stringResource(R.string.export_encrypt_body))
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = exportPassphrase,
                            onValueChange = { exportPassphrase = it },
                            label = { Text(stringResource(R.string.passphrase_label)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        )
                        if (exportPassphrase.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            PassphraseStrength(strength)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = exportConfirm,
                            onValueChange = { exportConfirm = it },
                            label = { Text(stringResource(R.string.passphrase_confirm_label)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            isError = mismatch,
                        )
                        if (mismatch) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.passphrase_mismatch),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            enabled = !exportBusy,
                            onClick = {
                                if (plainNeedsConfirm) {
                                    plainExportArmed = true
                                } else {
                                    close {
                                        showExportDialog = false
                                        runExport(null)
                                    }
                                }
                            },
                        ) {
                            Text(
                                text = stringResource(
                                    if (plainNeedsConfirm) {
                                        R.string.export_plain_confirm
                                    } else {
                                        R.string.export_without_encryption
                                    },
                                ),
                                color = if (plainNeedsConfirm) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !exportBusy && passphraseReady,
                        onClick = {
                            val passphrase = exportPassphrase.toCharArray()
                            close {
                                showExportDialog = false
                                runExport(passphrase)
                            }
                        },
                    ) { Text(stringResource(R.string.export_encrypted_action)) }
                },
                dismissButton = {
                    TextButton(enabled = !exportBusy, onClick = { close { showExportDialog = false } }) {
                        Text(stringResource(R.string.cancel_word))
                    }
                },
            )
        }
    }
    if (showExportPinCheck) {
        PinCheckDialog(
            titleRes = R.string.export_backup,
            bodyRes = R.string.export_pin_body,
            confirmLabelRes = R.string.export_pin_continue,
            remainingLockMs = { repo.prefs.pinLockRemainingMs(settings) },
            onCheck = { candidate -> repo.prefs.checkPin(candidate, settings.pinHash) },
            onWrongPin = { scope.launch { repo.prefs.registerPinFailure() } },
            onVerified = { scope.launch { repo.prefs.resetPinFailures() } },
            onConfirm = {
                showExportPinCheck = false
                openExportDialog()
            },
            onDismiss = { showExportPinCheck = false },
        )
    }
    if (showCalendarPicker) {
        AnimatedDialog { dialogModifier, close ->
            AlertDialog(
                modifier = dialogModifier,
                onDismissRequest = { close { showCalendarPicker = false } },
                title = { Text(stringResource(R.string.calendar_choose_title)) },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        if (deviceCalendars.isEmpty()) {
                            Text(stringResource(R.string.calendar_none_found))
                        } else {
                            deviceCalendars.forEach { calendar ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            scope.launch {
                                                repo.prefs.setCalendarId(calendar.id)
                                                // Events move to the new calendar
                                                // instead of staying behind.
                                                repo.removeAllCalendarEvents()
                                                repo.backfillCalendarEvents()
                                            }
                                            close { showCalendarPicker = false }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = calendar.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                        if (calendar.account.isNotBlank()) {
                                            Text(
                                                text = calendar.account,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (calendar.id == settings.calendarId) {
                                        Icon(
                                            imageVector = ToIcons.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { close { showCalendarPicker = false } }) {
                        Text(stringResource(R.string.cancel_word))
                    }
                },
            )
        }
    }
    val pendingUri = pendingImportUri
    if (pendingUri != null) {
        AnimatedDialog { dialogModifier, close ->
            AlertDialog(
                modifier = dialogModifier,
                onDismissRequest = { if (!importBusy) close { pendingImportUri = null } },
                title = { Text(stringResource(R.string.import_passphrase_title)) },
                text = {
                    Column {
                        Text(stringResource(R.string.import_passphrase_body))
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = importPassphrase,
                            onValueChange = {
                                importPassphrase = it
                                importErrorRes = 0
                            },
                            label = { Text(stringResource(R.string.passphrase_label)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            isError = importErrorRes != 0,
                        )
                        if (importErrorRes != 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(importErrorRes),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !importBusy && importPassphrase.isNotEmpty(),
                        onClick = {
                            importBusy = true
                            scope.launch {
                                when (repo.importBackup(pendingUri, importPassphrase.toCharArray())) {
                                    ImportResult.SUCCESS -> {
                                        importBusy = false
                                        message = context.getString(R.string.import_success)
                                        close { pendingImportUri = null; importPassphrase = "" }
                                    }
                                    ImportResult.WRONG_PASSPHRASE -> {
                                        importBusy = false
                                        importErrorRes = R.string.import_wrong_passphrase
                                    }
                                    ImportResult.PASSPHRASE_REQUIRED -> {
                                        importBusy = false
                                        importErrorRes = R.string.import_passphrase_required
                                    }
                                    ImportResult.INVALID -> {
                                        importBusy = false
                                        message = context.getString(R.string.import_failed)
                                        close { pendingImportUri = null; importPassphrase = "" }
                                    }
                                }
                            }
                        },
                    ) { Text(stringResource(R.string.import_confirm_action)) }
                },
                dismissButton = {
                    TextButton(
                        enabled = !importBusy,
                        onClick = { close { pendingImportUri = null; importPassphrase = "" } },
                    ) { Text(stringResource(R.string.cancel_word)) }
                },
            )
        }
    }
    if (showLicenses) {
        AnimatedDialog { dialogModifier, close ->
            AlertDialog(
                modifier = dialogModifier,
                onDismissRequest = { close { showLicenses = false } },
                title = { Text(stringResource(R.string.licenses_word)) },
                text = { Text(stringResource(R.string.licenses_body)) },
                confirmButton = {
                    TextButton(onClick = { close { showLicenses = false } }) { Text(stringResource(R.string.done_word)) }
                },
            )
        }
    }
    if (showRecord) {
        RecordSoundDialog(
            onDismiss = { showRecord = false },
            onSaved = { uri ->
                scope.launch { repo.prefs.setAlarmSoundUri(uri) }
                showRecord = false
            },
        )
    }
}

private fun saveRecordingAsRingtone(context: Context, file: java.io.File): String? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        return Uri.fromFile(file).toString()
    }
    return try {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Audio.Media.DISPLAY_NAME, file.name)
            put(android.provider.MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
            put(android.provider.MediaStore.Audio.Media.IS_RINGTONE, 1)
            put(android.provider.MediaStore.Audio.Media.IS_MUSIC, 0)
            put(
                android.provider.MediaStore.Audio.Media.RELATIVE_PATH,
                android.os.Environment.DIRECTORY_RINGTONES,
            )
        }
        val uri = context.contentResolver.insert(
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            values,
        )
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { it.copyTo(out) }
            }
            uri.toString()
        } else {
            null
        }
    } catch (e: Exception) {
        null
    }
}

@Composable
private fun RecordSoundDialog(onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    val context = LocalContext.current
    var recording by remember { mutableStateOf(false) }
    var recordedPath by remember { mutableStateOf<String?>(null) }
    var recorder by remember { mutableStateOf<android.media.MediaRecorder?>(null) }
    var error by remember { mutableStateOf("") }

    fun startRecording() {
        try {
            val dir = java.io.File(context.filesDir, "sounds").apply { mkdirs() }
            val file = java.io.File(dir, "alarm-${System.currentTimeMillis()}.m4a")
            val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                android.media.MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                android.media.MediaRecorder()
            }
            newRecorder.setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
            newRecorder.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
            newRecorder.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
            newRecorder.setOutputFile(file.absolutePath)
            newRecorder.prepare()
            newRecorder.start()
            recorder = newRecorder
            recordedPath = file.absolutePath
            recording = true
            error = ""
        } catch (e: Exception) {
            error = context.getString(R.string.record_failed)
        }
    }

    fun stopRecording() {
        try {
            recorder?.stop()
        } catch (e: Exception) {
            error = context.getString(R.string.record_failed)
        }
        try {
            recorder?.release()
        } catch (e: Exception) {
            // Already released.
        }
        recorder = null
        recording = false
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else error = context.getString(R.string.record_permission_denied)
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                recorder?.stop()
            } catch (e: Exception) {
                // Not started.
            }
            try {
                recorder?.release()
            } catch (e: Exception) {
                // Already released.
            }
        }
    }

    AnimatedDialog { dialogModifier, close ->
        AlertDialog(
            modifier = dialogModifier,
            onDismissRequest = {
                if (recording) stopRecording()
                close(onDismiss)
            },
            title = { Text(stringResource(R.string.record_sound_label)) },
            text = {
                Column {
                    if (recording) {
                        Text(stringResource(R.string.recording_word), color = MaterialTheme.colorScheme.error)
                    } else if (recordedPath != null) {
                        Text(stringResource(R.string.focus_saved))
                    }
                    if (error.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(error, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                if (recording) {
                    TextButton(onClick = { stopRecording() }) { Text(stringResource(R.string.stop_word)) }
                } else {
                    TextButton(
                        onClick = {
                            val path = recordedPath ?: return@TextButton
                            val file = java.io.File(path)
                            val uri = saveRecordingAsRingtone(context, file) ?: Uri.fromFile(file).toString()
                            close { onSaved(uri) }
                        },
                        enabled = recordedPath != null,
                    ) { Text(stringResource(R.string.use_word)) }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (recording) {
                        stopRecording()
                    } else {
                        val path = recordedPath
                        if (path != null) java.io.File(path).delete()
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }) {
                    Text(
                        if (recording) stringResource(R.string.cancel_word)
                        else stringResource(R.string.record_word),
                    )
                }
            },
        )
    }
}

/**
 * Milliseconds left on the PIN lock, re-read twice a second while a dialog is
 * open. A wrong attempt written to settings starts the countdown without the
 * dialog needing a recomposition key.
 */
@Composable
private fun rememberPinLockRemaining(remainingLockMs: () -> Long): Long {
    val current = rememberUpdatedState(remainingLockMs)
    var remaining by remember { mutableLongStateOf(remainingLockMs()) }
    LaunchedEffect(Unit) {
        while (true) {
            remaining = current.value()
            delay(500L)
        }
    }
    return remaining
}

@Composable
private fun PinCheckDialog(
    titleRes: Int,
    remainingLockMs: () -> Long,
    onCheck: (String) -> Boolean,
    onWrongPin: () -> Unit,
    onVerified: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    bodyRes: Int = R.string.lock_remove_confirm_body,
    confirmLabelRes: Int = R.string.lock_remove,
) {
    var pin by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val remainingMs = rememberPinLockRemaining(remainingLockMs)
    val isLocked = remainingMs > 0L
    val remainingSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
    AnimatedDialog { dialogModifier, close ->
        AlertDialog(
            modifier = dialogModifier,
            onDismissRequest = { if (!checking) close(onDismiss) },
            title = { Text(stringResource(titleRes)) },
            text = {
                Column {
                    Text(stringResource(bodyRes))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            pin = it.filter { ch -> ch.isDigit() }.take(6)
                            invalid = false
                        },
                        label = { Text(stringResource(R.string.lock_pin_hint)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                    )
                    if (isLocked) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.lock_wrong) + " (" + remainingSeconds + "s)",
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (invalid) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.lock_wrong), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !checking && !isLocked,
                    onClick = {
                        // PBKDF2 never runs on the main thread, and the
                        // button shows progress while it checks.
                        checking = true
                        scope.launch {
                            val matched = withContext(Dispatchers.Default) { onCheck(pin) }
                            checking = false
                            if (matched) {
                                onVerified()
                                close(onConfirm)
                            } else {
                                invalid = true
                                onWrongPin()
                            }
                        }
                    },
                ) {
                    if (checking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(confirmLabelRes))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { close(onDismiss) }, enabled = !checking) {
                    Text(stringResource(R.string.cancel_word))
                }
            },
        )
    }
}

@Composable
private fun PinSetDialog(
    requireCurrent: Boolean,
    remainingLockMs: () -> Long,
    onCheckCurrent: (String) -> Boolean,
    onWrongPin: () -> Unit,
    onVerified: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var currentPin by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val remainingMs = rememberPinLockRemaining(remainingLockMs)
    val isLocked = requireCurrent && remainingMs > 0L
    val remainingSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
    AnimatedDialog { dialogModifier, close ->
        AlertDialog(
            modifier = dialogModifier,
            onDismissRequest = { if (!checking) close(onDismiss) },
            title = { Text(stringResource(R.string.lock_set)) },
            text = {
                Column {
                    if (requireCurrent) {
                        OutlinedTextField(
                            value = currentPin,
                            onValueChange = {
                                currentPin = it.filter { ch -> ch.isDigit() }.take(6)
                                invalid = false
                            },
                            label = { Text(stringResource(R.string.lock_pin_hint)) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            pin = it.filter { ch -> ch.isDigit() }.take(6)
                            invalid = false
                        },
                        label = { Text(stringResource(R.string.pin_new_hint)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                    )
                    if (isLocked) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.lock_wrong) + " (" + remainingSeconds + "s)",
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (invalid) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.lock_wrong), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !checking && !isLocked,
                    onClick = {
                        when {
                            pin.length !in 4..6 -> invalid = true
                            !requireCurrent -> close { onSave(pin) }
                            else -> {
                                // PBKDF2 never runs on the main thread, and
                                // the button shows progress while it checks.
                                checking = true
                                scope.launch {
                                    val matched = withContext(Dispatchers.Default) { onCheckCurrent(currentPin) }
                                    checking = false
                                    if (matched) {
                                        onVerified()
                                        close { onSave(pin) }
                                    } else {
                                        invalid = true
                                        onWrongPin()
                                    }
                                }
                            }
                        }
                    },
                ) {
                    if (checking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.save_word))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { close(onDismiss) }, enabled = !checking) {
                    Text(stringResource(R.string.cancel_word))
                }
            },
        )
    }
}

/** Three segments and a short label that estimate a backup passphrase. */
@Composable
private fun PassphraseStrength(strength: BackupPassphraseLogic.Strength) {
    val active = when (strength) {
        BackupPassphraseLogic.Strength.TOO_SHORT,
        BackupPassphraseLogic.Strength.WEAK -> 1
        BackupPassphraseLogic.Strength.FAIR -> 2
        BackupPassphraseLogic.Strength.STRONG -> 3
    }
    val color = when (strength) {
        BackupPassphraseLogic.Strength.TOO_SHORT,
        BackupPassphraseLogic.Strength.WEAK -> MaterialTheme.colorScheme.error
        BackupPassphraseLogic.Strength.FAIR -> MaterialTheme.colorScheme.tertiary
        BackupPassphraseLogic.Strength.STRONG -> MaterialTheme.colorScheme.primary
    }
    val label = stringResource(
        when (strength) {
            BackupPassphraseLogic.Strength.TOO_SHORT -> R.string.passphrase_too_short
            BackupPassphraseLogic.Strength.WEAK -> R.string.passphrase_strength_weak
            BackupPassphraseLogic.Strength.FAIR -> R.string.passphrase_strength_fair
            BackupPassphraseLogic.Strength.STRONG -> R.string.passphrase_strength_strong
        },
    )
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (index < active) color else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = color)
    }
}
