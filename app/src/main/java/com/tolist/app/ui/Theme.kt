package com.tolist.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tolist.app.data.AppSettings

data class Skin(
    val id: String,
    val displayName: String,
    val primary: Color,
    val secondary: Color,
    val lightBackground: Color,
    val darkBackground: Color,
)

internal fun lightScheme(skin: Skin): ColorScheme = lightColorScheme(
    primary = skin.primary,
    onPrimary = Color.White,
    primaryContainer = lerp(skin.primary, Color.White, 0.82f),
    onPrimaryContainer = lerp(skin.primary, Color.Black, 0.35f),
    secondary = skin.secondary,
    onSecondary = Color.White,
    secondaryContainer = lerp(skin.secondary, Color.White, 0.82f),
    onSecondaryContainer = lerp(skin.secondary, Color.Black, 0.35f),
    tertiary = skin.secondary,
    tertiaryContainer = lerp(skin.secondary, Color.White, 0.82f),
    onTertiaryContainer = lerp(skin.secondary, Color.Black, 0.35f),
    background = skin.lightBackground,
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = lerp(skin.primary, Color.White, 0.92f),
    onSurfaceVariant = Color(0xFF4B5563),
    surfaceDim = lerp(skin.primary, Color.White, 0.88f),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = lerp(skin.primary, Color.White, 0.965f),
    surfaceContainer = lerp(skin.primary, Color.White, 0.94f),
    surfaceContainerHigh = lerp(skin.primary, Color.White, 0.915f),
    surfaceContainerHighest = lerp(skin.primary, Color.White, 0.885f),
    outline = Color(0xFFCBD5E1),
    outlineVariant = lerp(skin.primary, Color.White, 0.82f),
    error = Color(0xFFDC2626),
)

internal fun darkScheme(skin: Skin): ColorScheme {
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
        tertiaryContainer = lerp(skin.secondary, Color.Black, 0.45f),
        onTertiaryContainer = Color.White,
        background = skin.darkBackground,
        onBackground = Color(0xFFE5E7EB),
        surface = lerp(skin.darkBackground, Color.White, 0.07f),
        onSurface = Color(0xFFE5E7EB),
        surfaceVariant = lerp(skin.darkBackground, Color.White, 0.12f),
        onSurfaceVariant = Color(0xFF9CA3AF),
        surfaceDim = skin.darkBackground,
        surfaceBright = lerp(skin.darkBackground, Color.White, 0.16f),
        surfaceContainerLowest = skin.darkBackground,
        surfaceContainerLow = lerp(skin.darkBackground, Color.White, 0.045f),
        surfaceContainer = lerp(skin.darkBackground, Color.White, 0.08f),
        surfaceContainerHigh = lerp(skin.darkBackground, Color.White, 0.115f),
        surfaceContainerHighest = lerp(skin.darkBackground, Color.White, 0.15f),
        outline = Color(0xFF475569),
        outlineVariant = lerp(skin.darkBackground, Color.White, 0.2f),
        error = Color(0xFFF87171),
    )
}

object Skins {
    val all: List<Skin> = listOf(
        Skin("ocean", "Ocean", Color(0xFF2563EB), Color(0xFF0891B2), Color(0xFFF4F7FE), Color(0xFF0B1220)),
        Skin("forest", "Forest", Color(0xFF047857), Color(0xFF65A30D), Color(0xFFF1F8F3), Color(0xFF0A1710)),
        Skin("sunset", "Sunset", Color(0xFFC2410C), Color(0xFFBE185D), Color(0xFFFFF6EC), Color(0xFF1A0F08)),
        Skin("sakura", "Sakura", Color(0xFFDB2777), Color(0xFF9333EA), Color(0xFFFFF1F6), Color(0xFF1A0B14)),
        Skin("grape", "Grape", Color(0xFF7C3AED), Color(0xFF2563EB), Color(0xFFF6F2FF), Color(0xFF120A24)),
        Skin("teal", "Teal", Color(0xFF0F766E), Color(0xFF0284C7), Color(0xFFEFF9F8), Color(0xFF081A18)),
        Skin("coffee", "Coffee", Color(0xFF92400E), Color(0xFFB45309), Color(0xFFFAF3EB), Color(0xFF1A120A)),
        Skin("mono", "Mono", Color(0xFF475569), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFF0F172A)),
    )

    fun byId(id: String): Skin = all.firstOrNull { it.id == id } ?: all.first()

    fun light(id: String): ColorScheme = lightScheme(byId(id))

    fun dark(id: String): ColorScheme = darkScheme(byId(id))

    fun resolve(settings: AppSettings): Skin {
        if (settings.skinId == "custom" && settings.customPrimaryHex != 0L) {
            val primary = Color(settings.customPrimaryHex)
            val lightBg = if (settings.customBackgroundHex != 0L) {
                Color(settings.customBackgroundHex)
            } else {
                lerp(primary, Color.White, 0.94f)
            }
            val darkBg = lerp(
                if (settings.customBackgroundHex != 0L) Color(settings.customBackgroundHex) else primary,
                Color(0xFF0B1220),
                0.85f,
            )
            val secondary = shiftHue(primary, 40f)
            return Skin(
                id = "custom",
                displayName = settings.customThemeName.ifBlank { "Custom" },
                primary = primary,
                secondary = secondary,
                lightBackground = lightBg,
                darkBackground = darkBg,
            )
        }
        return byId(settings.skinId)
    }

    private fun shiftHue(color: Color, degrees: Float): Color {
        val argb = android.graphics.Color.rgb(
            (color.red * 255f).toInt().coerceIn(0, 255),
            (color.green * 255f).toInt().coerceIn(0, 255),
            (color.blue * 255f).toInt().coerceIn(0, 255),
        )
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb, hsv)
        hsv[0] = (hsv[0] + degrees) % 360f
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
}

private fun ColorScheme.withAccent(accent: Color, dark: Boolean): ColorScheme {
    return copy(
        primary = accent,
        onPrimary = if (dark) Color(0xFF0B1220) else Color.White,
        primaryContainer = lerp(accent, if (dark) Color.Black else Color.White, if (dark) 0.45f else 0.82f),
        onPrimaryContainer = if (dark) Color.White else lerp(accent, Color.Black, 0.35f),
    )
}

private val ToListShapes = androidx.compose.material3.Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(36.dp),
)

private val ToListTypography = androidx.compose.material3.Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(
            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
            letterSpacing = androidx.compose.ui.unit.TextUnit(-0.5f, androidx.compose.ui.unit.TextUnitType.Sp),
        ),
        headlineSmall = base.headlineSmall.copy(
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        ),
        headlineMedium = base.headlineMedium.copy(
            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
        ),
        titleLarge = base.titleLarge.copy(
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        ),
        titleMedium = base.titleMedium.copy(
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        ),
        titleSmall = base.titleSmall.copy(
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        ),
        labelLarge = base.labelLarge.copy(
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            letterSpacing = androidx.compose.ui.unit.TextUnit(0.2f, androidx.compose.ui.unit.TextUnitType.Sp),
        ),
    )
}

@Composable
fun ToListTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = isDarkTheme(settings.darkMode, isSystemInDarkTheme())
    val skin = Skins.resolve(settings)
    val context = LocalContext.current
    // Material You is an extra choice next to the skins: on Android 12+ the
    // wallpaper supplies the scheme, and older versions keep the skin.
    val usesDynamic = settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val base = when {
        usesDynamic && dark -> dynamicDarkColorScheme(context)
        usesDynamic -> dynamicLightColorScheme(context)
        dark -> darkScheme(skin)
        else -> lightScheme(skin)
    }
    var scheme = if (settings.accentHex != 0L) {
        base.withAccent(Color(settings.accentHex), dark)
    } else {
        base
    }
    if (dark && settings.amoled) {
        scheme = scheme.copy(
            background = Color.Black,
            surface = Color(0xFF0A0A0A),
            surfaceVariant = Color(0xFF141414),
            surfaceDim = Color.Black,
            surfaceBright = Color(0xFF1C1C1C),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF050505),
            surfaceContainer = Color(0xFF0A0A0A),
            surfaceContainerHigh = Color(0xFF141414),
            surfaceContainerHighest = Color(0xFF1C1C1C),
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        shapes = ToListShapes,
        typography = ToListTypography,
        content = content,
    )
}

val paletteColors: List<Long> = listOf(
    0xFF2563EB,
    0xFF7C3AED,
    0xFF059669,
    0xFFDC2626,
    0xFFD97706,
    0xFFDB2777,
    0xFF0891B2,
    0xFF475569,
)
