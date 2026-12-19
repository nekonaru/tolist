package com.tolist.app.widget

import android.content.Context

/**
 * Per-widget look saved from [WidgetConfigActivity]: an accent color and a
 * light or dark background, keyed by appWidgetId. A widget without an entry
 * keeps the original look of its layout.
 */
object WidgetAppearance {
    const val PREFS = "widget_appearance"
    private const val KEY_ACCENT = "accent_"
    private const val KEY_DARK = "dark_"

    fun accentKey(widgetId: Int): String = "$KEY_ACCENT$widgetId"

    fun darkKey(widgetId: Int): String = "$KEY_DARK$widgetId"

    /** Saved ARGB accent, or 0 for the default accent. */
    fun accent(context: Context, widgetId: Int): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(accentKey(widgetId), 0)

    fun darkBackground(context: Context, widgetId: Int): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(darkKey(widgetId), false)

    fun save(context: Context, widgetId: Int, accent: Int, darkBackground: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(accentKey(widgetId), accent)
            .putBoolean(darkKey(widgetId), darkBackground)
            .apply()
    }

    fun delete(context: Context, widgetId: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(accentKey(widgetId))
            .remove(darkKey(widgetId))
            .apply()
    }
}
