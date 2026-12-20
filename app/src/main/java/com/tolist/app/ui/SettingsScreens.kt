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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.tolist.app.data.LanguagePrefs
import com.tolist.app.data.ToListRepository
import com.tolist.app.reminder.ReminderScheduler
import kotlinx.coroutines.launch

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
fun MoreScreen(
    onOpenSearch: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenPerfectDay: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSmart: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenTodayReview: () -> Unit,
) {
    val context = LocalContext.current
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }
    val entries = listOf(
        Triple(ToIcons.Search, R.string.more_search, onOpenSearch),
        Triple(ToIcons.Template, R.string.more_templates, onOpenTemplates),
        Triple(ToIcons.Note, R.string.more_notes, onOpenNotes),
        Triple(ToIcons.Target, R.string.more_perfect_day, onOpenPerfectDay),
        Triple(ToIcons.Check, R.string.more_today_review, onOpenTodayReview),
        Triple(ToIcons.Image, R.string.more_gallery, onOpenGallery),
        Triple(ToIcons.Sparkles, R.string.more_smart, onOpenSmart),
        Triple(ToIcons.Menu, R.string.more_categories, onOpenCategories),
        Triple(ToIcons.Sun, R.string.more_themes, onOpenThemes),
        Triple(ToIcons.Settings, R.string.settings_title, onOpenSettings),
    )
    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = "tolist", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            if (versionName.isNotBlank()) {
                Text(
                    text = stringResource(R.string.about_version) + " " + versionName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }
        }
        entries.forEach { (glyph, titleRes, action) ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable { action() },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = glyph,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(36.dp),
                        )
                        Text(
                            text = stringResource(titleRes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(18.dp)) }
    }
}

@Composable
fun ThemesScreen(repo: ToListRepository, settings: AppSettings, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var showCustom by remember { mutableStateOf(false) }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            ScreenHeader(title = stringResource(R.string.themes_title), onBack = onBack)
            SectionTitle(stringResource(R.string.dark_mode_label))
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                AppChip(stringResource(R.string.dark_system), settings.darkMode == "SYSTEM", {
                    scope.launch { repo.prefs.setDarkMode("SYSTEM") }
                })
                Spacer(modifier = Modifier.width(8.dp))
                AppChip(stringResource(R.string.dark_light), settings.darkMode == "LIGHT", {
                    scope.launch { repo.prefs.setDarkMode("LIGHT") }
                })
                Spacer(modifier = Modifier.width(8.dp))
                AppChip(stringResource(R.string.dark_dark), settings.darkMode == "DARK", {
                    scope.launch { repo.prefs.setDarkMode("DARK") }
                })
            }
            Spacer(modifier = Modifier.height(14.dp))
            SectionTitle(stringResource(R.string.accent_color_label))
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                AppChip(
                    text = stringResource(R.string.accent_default),
                    selected = settings.accentHex == 0L,
                    onClick = { scope.launch { repo.prefs.setAccentHex(0L) } },
                )
                paletteColors.forEach { colorValue ->
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colorValue.toComposeColor())
                            .border(
                                if (settings.accentHex == colorValue) 3.dp else 0.dp,
                                MaterialTheme.colorScheme.onSurface,
                                CircleShape,
                            )
                            .clickable { scope.launch { repo.prefs.setAccentHex(colorValue) } },
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            val customSkin = Skins.resolve(settings.copy(skinId = "custom"))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        if (settings.skinId == "custom") 3.dp else 0.dp,
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(18.dp),
                    )
                    .clickable { showCustom = true },
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(customSkin.primary),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.custom_theme),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = customSkin.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { showCustom = true }) { Text(stringResource(R.string.edit_word)) }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
        items(Skins.all.chunked(2)) { rowSkins ->
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                rowSkins.forEachIndexed { index, skin ->
                    if (index > 0) Spacer(modifier = Modifier.width(12.dp))
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                if (settings.skinId == skin.id) 3.dp else 0.dp,
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(18.dp),
                            )
                            .clickable { scope.launch { repo.prefs.setSkinId(skin.id) } },
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(skin.primary),
                            ) {
                                Row(
                                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.size(22.dp).clip(CircleShape).background(skin.secondary),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier.size(22.dp).clip(CircleShape).background(Color.White),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier.size(22.dp).clip(CircleShape).background(skin.lightBackground),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = skin.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (settings.skinId == skin.id) {
                                Text(
                                    text = stringResource(R.string.skin_selected),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
                if (rowSkins.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }

    if (showCustom) {
        CustomThemeDialog(
            repo = repo,
            settings = settings,
            onDismiss = { showCustom = false },
        )
    }
}

@Composable
private fun CustomThemeDialog(repo: ToListRepository, settings: AppSettings, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(settings.customThemeName) }
    var primary by remember {
        mutableLongStateOf(if (settings.customPrimaryHex != 0L) settings.customPrimaryHex else paletteColors[0])
    }
    var background by remember { mutableLongStateOf(settings.customBackgroundHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_theme)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.custom_theme_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.custom_primary_label), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    paletteColors.forEachIndexed { index, colorValue ->
                        if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorValue.toComposeColor())
                                .border(
                                    if (primary == colorValue) 3.dp else 0.dp,
                                    MaterialTheme.colorScheme.onSurface,
                                    CircleShape,
                                )
                                .clickable { primary = colorValue },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.custom_background_label), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    AppChip(
                        text = stringResource(R.string.custom_bg_auto),
                        selected = background == 0L,
                        onClick = { background = 0L },
                    )
                    paletteColors.forEach { colorValue ->
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorValue.toComposeColor())
                                .border(
                                    if (background == colorValue) 3.dp else 0.dp,
                                    MaterialTheme.colorScheme.onSurface,
                                    CircleShape,
                                )
                                .clickable { background = colorValue },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(primary)),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = name.ifBlank { stringResource(R.string.custom_theme) },
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    repo.prefs.setCustomTheme(name.trim().ifBlank { "Custom" }, primary, background)
                    onDismiss()
                }
            }) { Text(stringResource(R.string.save_word)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_word)) }
        },
    )
}

@Composable
private fun SettingsRow(title: String, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val titleBlock: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier = modifier) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (trailing != null && fontScale >= 1.3f) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            titleBlock(Modifier.fillMaxWidth())
            Box(modifier = Modifier.padding(top = 6.dp)) { trailing() }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            titleBlock(Modifier.weight(1f))
            if (trailing != null) trailing()
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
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
    var showLicenses by remember { mutableStateOf(false) }
    var showRecord by remember { mutableStateOf(false) }
    var expandedFaq by remember { mutableIntStateOf(-1) }
    var searchQuery by remember { mutableStateOf("") }

    val exactAllowed = remember(resumeTick) { ReminderScheduler.canScheduleExact(context) }
    val notifGranted = remember(resumeTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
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
                val ok = repo.importBackup(uri)
                message = context.getString(if (ok) R.string.import_success else R.string.import_failed)
            }
        }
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
            "pin", "lock", "kunci", "sandi", "password",
        ),
    )
    val calendarEntry = SettingsSearchEntry(
        title = stringResource(R.string.settings_calendar),
        keywords = listOf(
            stringResource(R.string.calendar_sync_label),
            stringResource(R.string.calendar_sync_body),
            "calendar", "kalender", "sync", "sinkron", "agenda",
        ),
    )
    val backupEntry = SettingsSearchEntry(
        title = stringResource(R.string.settings_backup),
        keywords = listOf(
            stringResource(R.string.export_backup),
            stringResource(R.string.import_backup),
            "backup", "cadangan", "export", "ekspor", "import", "impor",
            "restore", "pulihkan", "zip",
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                if (message.isNotEmpty()) {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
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
                        SettingsRow(title = stringResource(R.string.dark_mode_label)) {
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
                        SettingsRow(title = stringResource(R.string.settings_language)) {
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
                        SettingsRow(title = stringResource(R.string.snooze_label)) {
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
                    }
                }

                if (backupEntry.matches(searchQuery)) {
                    SectionTitle(stringResource(R.string.settings_backup))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsRow(title = stringResource(R.string.export_backup), subtitle = stringResource(R.string.export_backup_body)) {
                            TextButton(onClick = {
                                scope.launch {
                                    try {
                                        val file = repo.exportBackupFile()
                                        val uri = FileProvider.getUriForFile(context, "com.tolist.app.fileprovider", file)
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/zip"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, context.getString(R.string.export_backup)))
                                    } catch (e: Exception) {
                                        message = context.getString(R.string.export_failed)
                                    }
                                }
                            }) { Text(stringResource(R.string.choose_word)) }
                        }
                        SettingsRow(title = stringResource(R.string.import_backup), subtitle = stringResource(R.string.import_backup_body)) {
                            TextButton(onClick = {
                                importLauncher.launch(arrayOf("*/*"))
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
                    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = RoundedCornerShape(14.dp)) {
                        Column(
                            modifier = Modifier
                                .clickable { expandedFaq = if (expandedFaq == index) -1 else index }
                                .padding(14.dp),
                        ) {
                            Text(
                                text = stringResource(questionRes),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (expandedFaq == index) {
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
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(stringResource(R.string.done_word))
        }
    }

    if (showPinDialog) {
        PinSetDialog(
            requireCurrent = settings.pinHash.isNotBlank(),
            onCheckCurrent = { candidate -> repo.prefs.checkPin(candidate, settings.pinHash) },
            onDismiss = { showPinDialog = false },
            onSave = { pin ->
                scope.launch {
                    repo.prefs.setPinHash(repo.prefs.hashPin(pin))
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
            onCheck = { candidate -> repo.prefs.checkPin(candidate, settings.pinHash) },
            onConfirm = {
                scope.launch { repo.prefs.setPinHash("") }
                confirmRemovePin = false
            },
            onDismiss = { confirmRemovePin = false },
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
    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text(stringResource(R.string.licenses_word)) },
            text = { Text(stringResource(R.string.licenses_body)) },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) { Text(stringResource(R.string.done_word)) }
            },
        )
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

    AlertDialog(
        onDismissRequest = {
            if (recording) stopRecording()
            onDismiss()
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
                        onSaved(uri)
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

@Composable
private fun PinCheckDialog(
    titleRes: Int,
    onCheck: (String) -> Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column {
                Text(stringResource(R.string.lock_remove_confirm_body))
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
                if (invalid) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(stringResource(R.string.lock_wrong), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (onCheck(pin)) onConfirm() else invalid = true
            }) { Text(stringResource(R.string.lock_remove)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_word)) }
        },
    )
}

@Composable
private fun PinSetDialog(
    requireCurrent: Boolean,
    onCheckCurrent: (String) -> Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var currentPin by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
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
                if (invalid) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(stringResource(R.string.lock_wrong), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pin.length !in 4..6) {
                    invalid = true
                } else if (requireCurrent && !onCheckCurrent(currentPin)) {
                    invalid = true
                } else {
                    onSave(pin)
                }
            }) { Text(stringResource(R.string.save_word)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_word)) }
        },
    )
}
