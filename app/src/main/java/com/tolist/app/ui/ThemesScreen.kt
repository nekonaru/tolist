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
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.launch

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
