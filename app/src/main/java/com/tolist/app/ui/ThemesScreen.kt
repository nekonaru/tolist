package com.tolist.app.ui

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tolist.app.R
import com.tolist.app.data.AppSettings
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.launch

@Composable
fun ThemesScreen(repo: ToListRepository, settings: AppSettings, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var showCustom by remember { mutableStateOf(false) }
    val dark = isDarkTheme(settings.darkMode, isSystemInDarkTheme())
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(title = stringResource(R.string.themes_title), onBack = onBack)
            Spacer(modifier = Modifier.height(4.dp))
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
            Spacer(modifier = Modifier.height(18.dp))
            SectionTitle(stringResource(R.string.accent_color_label))
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppChip(
                    text = stringResource(R.string.accent_default),
                    selected = settings.accentHex == 0L,
                    onClick = { scope.launch { repo.prefs.setAccentHex(0L) } },
                )
                paletteColors.forEach { colorValue ->
                    Spacer(modifier = Modifier.width(4.dp))
                    ColorSwatch(
                        color = colorValue.toComposeColor(),
                        selected = settings.accentHex == colorValue,
                        onClick = { scope.launch { repo.prefs.setAccentHex(colorValue) } },
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                DynamicColorCard(
                    selected = settings.dynamicColor,
                    dark = dark,
                    onClick = { scope.launch { repo.prefs.setDynamicColor(!settings.dynamicColor) } },
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
            val customSkin = Skins.resolve(settings.copy(skinId = "custom"))
            CustomThemeCard(
                skin = customSkin,
                selected = settings.skinId == "custom" && !settings.dynamicColor,
                onClick = { showCustom = true },
                onEdit = { showCustom = true },
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
        items(Skins.all.chunked(2)) { rowSkins ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                rowSkins.forEachIndexed { index, skin ->
                    if (index > 0) Spacer(modifier = Modifier.width(12.dp))
                    SkinCard(
                        skin = skin,
                        selected = settings.skinId == skin.id && !settings.dynamicColor,
                        dark = dark,
                        onClick = {
                            scope.launch {
                                repo.prefs.setSkinId(skin.id)
                                if (settings.dynamicColor) repo.prefs.setDynamicColor(false)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowSkins.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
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
private fun ColorSwatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = ToIcons.Check,
                    contentDescription = null,
                    tint = if (color.luminance() > 0.5f) Color(0xFF111827) else Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.S)
@Composable
private fun DynamicColorCard(selected: Boolean, dark: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = Motion.ColorChange,
        label = "dynamicColorBorder",
    )
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, borderColor, RoundedCornerShape(20.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.surfaceVariant).forEach { dot ->
                    Box(
                        modifier = Modifier
                            .padding(end = 3.dp)
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(dot),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.dynamic_color),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.dynamic_color_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Icon(
                    imageVector = ToIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CustomThemeCard(skin: Skin, selected: Boolean, onClick: () -> Unit, onEdit: () -> Unit) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = Motion.ColorChange,
        label = "customThemeBorder",
    )
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(skin.primary),
                contentAlignment = Alignment.BottomEnd,
            ) {
                Box(
                    modifier = Modifier
                        .padding(2.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(skin.secondary),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.custom_theme),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = skin.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onEdit) { Text(stringResource(R.string.edit_word)) }
        }
    }
}

@Composable
private fun SkinCard(
    skin: Skin,
    selected: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = Motion.ColorChange,
        label = "skinBorder",
    )
    Card(
        modifier = modifier
            .border(2.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            SkinPreview(skin = skin, dark = dark)
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = skin.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Text(
                        text = stringResource(R.string.skin_selected),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SkinPreview(skin: Skin, dark: Boolean) {
    val background = if (dark) skin.darkBackground else skin.lightBackground
    val content = if (dark) Color.White.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.14f)
    val surfaceTone = if (dark) Color.White.copy(alpha = 0.12f) else Color.White
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .background(skin.primary)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.9f)),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.7f)),
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(skin.secondary),
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp),
        ) {
            listOf(skin.primary, skin.secondary, surfaceTone).forEach { dot ->
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(dot))
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .width(54.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(content))
            Spacer(modifier = Modifier.height(4.dp))
            Box(modifier = Modifier.fillMaxWidth(0.7f).height(5.dp).clip(RoundedCornerShape(50)).background(content))
        }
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

    AnimatedDialog { dialogModifier, close ->
        AlertDialog(
            modifier = dialogModifier,
            onDismissRequest = { close(onDismiss) },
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        paletteColors.forEach { colorValue ->
                            ColorSwatch(
                                color = colorValue.toComposeColor(),
                                selected = primary == colorValue,
                                onClick = { primary = colorValue },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(stringResource(R.string.custom_background_label), style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppChip(
                            text = stringResource(R.string.custom_bg_auto),
                            selected = background == 0L,
                            onClick = { background = 0L },
                        )
                        paletteColors.forEach { colorValue ->
                            ColorSwatch(
                                color = colorValue.toComposeColor(),
                                selected = background == colorValue,
                                onClick = { background = colorValue },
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
                    close {
                        scope.launch {
                            repo.prefs.setCustomTheme(name.trim().ifBlank { "Custom" }, primary, background)
                            repo.prefs.setDynamicColor(false)
                            onDismiss()
                        }
                    }
                }) { Text(stringResource(R.string.save_word)) }
            },
            dismissButton = {
                TextButton(onClick = { close(onDismiss) }) { Text(stringResource(R.string.cancel_word)) }
            },
        )
    }
}
