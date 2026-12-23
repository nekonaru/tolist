package com.tolist.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.tolist.app.R
import com.tolist.app.data.LanguagePrefs
import com.tolist.app.data.RepositoryProvider
import com.tolist.app.ui.AppChip
import com.tolist.app.ui.Skins
import com.tolist.app.ui.ToListTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Launcher setup screen for a widget. Saves an accent and a light or dark
 * background per appWidgetId, then returns RESULT_OK with that id. Backing
 * out leaves the default RESULT_CANCELED, which tells the launcher to drop
 * the widget.
 */
class WidgetConfigActivity : ComponentActivity() {
    private val repo by lazy { RepositoryProvider.get(applicationContext) }
    private val appWidgetId by lazy {
        intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguagePrefs.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(RESULT_CANCELED)
        // A missing or invalid id means there is nothing to configure. Cancel
        // so the launcher drops the widget instead of showing a broken screen.
        if (appWidgetId <= 0) {
            finish()
            return
        }
        lifecycleScope.launch {
            val settings = repo.settings.first()
            setContent {
                ToListTheme(settings) {
                    WidgetConfigScreen(
                        initialAccent = WidgetAppearance.accent(this@WidgetConfigActivity, appWidgetId),
                        initialDark = WidgetAppearance.darkBackground(this@WidgetConfigActivity, appWidgetId),
                        onSave = { accent, dark ->
                            if (appWidgetId > 0) {
                                WidgetAppearance.save(this@WidgetConfigActivity, appWidgetId, accent, dark)
                                WidgetUpdater.updateAll(this@WidgetConfigActivity)
                                setResult(
                                    RESULT_OK,
                                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                                )
                            }
                            finish()
                        },
                        onCancel = { finish() },
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    initialAccent: Int,
    initialDark: Boolean,
    onSave: (Int, Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    var accent by rememberSaveable { mutableStateOf(initialAccent) }
    var dark by rememberSaveable { mutableStateOf(initialDark) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.widget_config_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.widget_config_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(18.dp))
            WidgetPreview(accent = accent, dark = dark)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.accent_color_label),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppChip(
                    text = stringResource(R.string.accent_default),
                    selected = accent == 0,
                    onClick = { accent = 0 },
                )
                Skins.all.forEach { skin ->
                    Spacer(modifier = Modifier.width(8.dp))
                    val value = skin.primary.toArgb()
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(skin.primary)
                            .border(
                                width = if (accent == value) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.onSurface,
                                shape = CircleShape,
                            )
                            .clickable { accent = value },
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.widget_background_label),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row {
                AppChip(
                    text = stringResource(R.string.dark_light),
                    selected = !dark,
                    onClick = { dark = false },
                )
                Spacer(modifier = Modifier.width(8.dp))
                AppChip(
                    text = stringResource(R.string.dark_dark),
                    selected = dark,
                    onClick = { dark = true },
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.cancel_word))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = { onSave(accent, dark) }) {
                    Text(stringResource(R.string.save_word))
                }
            }
        }
    }
}

@Composable
private fun WidgetPreview(accent: Int, dark: Boolean) {
    val accentColor = if (accent != 0) Color(accent) else Color(0xFF2563EB)
    val background = if (dark) Color(0xFF0F172A) else Color.White
    val title = if (dark) Color(0xFFF1F5F9) else Color(0xFF111827)
    val body = if (dark) Color(0xFFE2E8F0) else Color(0xFF374151)
    val warning = if (dark) Color(0xFFF87171) else Color(0xFFDC2626)
    val stroke = if (dark) Color(0xFF334155) else Color(0xFFE2E8F0)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .border(1.dp, stroke, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Text(
            text = stringResource(R.string.widget_today_title),
            color = accentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "3", color = accentColor, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = stringResource(R.string.widget_count_title), color = title, fontSize = 13.sp)
                Text(
                    text = pluralStringResource(R.plurals.widget_count_overdue, 1, 1),
                    color = warning,
                    fontSize = 11.sp,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.widget_empty),
            color = body,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
}
