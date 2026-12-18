package com.tolist.app

import androidx.compose.ui.graphics.Color
import com.tolist.app.ui.Skins
import com.tolist.app.ui.darkScheme
import com.tolist.app.ui.lightScheme
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * WCAG 2.1 relative luminance and contrast ratio, applied to every skin so a
 * new theme cannot ship with unreadable text.
 */
class ContrastTest {
    private fun channel(value: Double): Double {
        return if (value <= 0.03928) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(color: Color): Double =
        0.2126 * channel(color.red.toDouble()) +
            0.7152 * channel(color.green.toDouble()) +
            0.0722 * channel(color.blue.toDouble())

    private fun ratio(first: Color, second: Color): Double {
        val a = luminance(first)
        val b = luminance(second)
        val high = maxOf(a, b)
        val low = minOf(a, b)
        return (high + 0.05) / (low + 0.05)
    }

    private fun assertPair(skinId: String, name: String, foreground: Color, background: Color) {
        val value = ratio(foreground, background)
        assertTrue(
            "$skinId $name contrast was $value, needs at least 4.5",
            value >= 4.5,
        )
    }

    @Test
    fun lightSchemesMeetAaContrast() {
        Skins.all.forEach { skin ->
            val scheme = lightScheme(skin)
            assertPair(skin.id, "onPrimary/primary", scheme.onPrimary, scheme.primary)
            assertPair(skin.id, "onBackground/background", scheme.onBackground, scheme.background)
            assertPair(skin.id, "onSurface/surface", scheme.onSurface, scheme.surface)
            assertPair(skin.id, "onSurfaceVariant/surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant)
        }
    }

    @Test
    fun darkSchemesMeetAaContrast() {
        Skins.all.forEach { skin ->
            val scheme = darkScheme(skin)
            assertPair(skin.id, "onPrimary/primary", scheme.onPrimary, scheme.primary)
            assertPair(skin.id, "onBackground/background", scheme.onBackground, scheme.background)
            assertPair(skin.id, "onSurface/surface", scheme.onSurface, scheme.surface)
            assertPair(skin.id, "onSurfaceVariant/surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant)
        }
    }
}
