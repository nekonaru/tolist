package com.tolist.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tolist.app.R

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
