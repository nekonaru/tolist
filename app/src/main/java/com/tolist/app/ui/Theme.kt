package com.tolist.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.tolist.app.data.AppSettings

data class Skin(
    val id: String,
    val displayName: String,
    val primary: Color,
    val secondary: Color,
    val lightBackground: Color,
    val darkBackground: Color,
)

private fun lightScheme(skin: Skin): ColorScheme = lightColorScheme(
    primary = skin.primary,
    onPrimary = Color.White,
    primaryContainer = lerp(skin.primary, Color.White, 0.82f),
    onPrimaryContainer = lerp(skin.primary, Color.Black, 0.35f),
    secondary = skin.secondary,
    onSecondary = Color.White,
    secondaryContainer = lerp(skin.secondary, Color.White, 0.82f),
    onSecondaryContainer = lerp(skin.secondary, Color.Black, 0.35f),
    tertiary = skin.secondary,
    background = skin.lightBackground,
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = lerp(skin.primary, Color.White, 0.92f),
    onSurfaceVariant = Color(0xFF4B5563),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626),
)

private fun darkScheme(skin: Skin): ColorScheme {
    val primaryLight = lerp(skin.primary, Color.White, 0.28f)
    return darkColorScheme(
        primary = primaryLight,
        onPrimary = Color(0xFF0B1220),
        primaryContainer = lerp(skin.primary, Color.Black, 0.45f),
        onPrimaryContainer = Color.White,
        secondary = lerp(skin.secondary, Color.White, 0.22f),
        onSecondary = Color(0xFF0B1220),
        secondaryContainer = lerp(skin.secondary, Color.Black, 0.45f),
        onSecondaryContainer = Color.White,
        tertiary = lerp(skin.secondary, Color.White, 0.22f),
        background = skin.darkBackground,
        onBackground = Color(0xFFE5E7EB),
        surface = lerp(skin.darkBackground, Color.White, 0.07f),
        onSurface = Color(0xFFE5E7EB),
        surfaceVariant = lerp(skin.darkBackground, Color.White, 0.12f),
        onSurfaceVariant = Color(0xFF9CA3AF),
        outline = Color(0xFF475569),
        error = Color(0xFFF87171),
    )
}

object Skins {
    val all: List<Skin> = listOf(
        Skin("ocean", "Ocean", Color(0xFF2563EB), Color(0xFF0891B2), Color(0xFFF4F7FE), Color(0xFF0B1220)),
        Skin("forest", "Forest", Color(0xFF059669), Color(0xFF84CC16), Color(0xFFF1F8F3), Color(0xFF0A1710)),
        Skin("sunset", "Sunset", Color(0xFFEA580C), Color(0xFFDB2777), Color(0xFFFFF6EC), Color(0xFF1A0F08)),
        Skin("sakura", "Sakura", Color(0xFFDB2777), Color(0xFF9333EA), Color(0xFFFFF1F6), Color(0xFF1A0B14)),
        Skin("grape", "Grape", Color(0xFF7C3AED), Color(0xFF2563EB), Color(0xFFF6F2FF), Color(0xFF120A24)),
        Skin("teal", "Teal", Color(0xFF0F766E), Color(0xFF0284C7), Color(0xFFEFF9F8), Color(0xFF081A18)),
        Skin("coffee", "Coffee", Color(0xFF92400E), Color(0xFFB45309), Color(0xFFFAF3EB), Color(0xFF1A120A)),
        Skin("mono", "Mono", Color(0xFF475569), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFF0F172A)),
    )

    fun byId(id: String): Skin = all.firstOrNull { it.id == id } ?: all.first()

    fun light(id: String): ColorScheme = lightScheme(byId(id))

    fun dark(id: String): ColorScheme = darkScheme(byId(id))
}

private fun ColorScheme.withAccent(accent: Color, dark: Boolean): ColorScheme {
    return copy(
        primary = accent,
        onPrimary = if (dark) Color(0xFF0B1220) else Color.White,
        primaryContainer = lerp(accent, if (dark) Color.Black else Color.White, if (dark) 0.45f else 0.82f),
        onPrimaryContainer = if (dark) Color.White else lerp(accent, Color.Black, 0.35f),
    )
}

@Composable
fun ToListTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.darkMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }
    val base = if (dark) Skins.dark(settings.skinId) else Skins.light(settings.skinId)
    val scheme = if (settings.accentHex != 0L) {
        base.withAccent(Color(settings.accentHex), dark)
    } else {
        base
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
