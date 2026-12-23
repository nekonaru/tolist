package com.tolist.app.data

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * In-app language choice. Stored in plain SharedPreferences because
 * MainActivity.attachBaseContext must read it synchronously, before
 * Compose (and DataStore) exist.
 *
 * Values: SYSTEM (follow the device), EN, ID.
 *
 * Every context that builds user facing text wraps itself with [wrap]:
 * activities through attachBaseContext, and receivers, widgets and other
 * non-activity entry points at the start of their work. MainActivity is a
 * FragmentActivity (the biometric prompt needs the support fragment
 * manager), so the per-app language API of AppCompatDelegate is not
 * available; createConfigurationContext works on every supported API
 * level instead, including below 33.
 */
object LanguagePrefs {
    private const val PREFS = "language"
    private const val KEY = "app_language"

    fun current(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "SYSTEM") ?: "SYSTEM"

    fun set(context: Context, value: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, value).apply()
    }

    /** The locale an in-app language value selects, or [system] for SYSTEM. */
    fun localeFor(value: String, system: Locale): Locale = when (value) {
        "EN" -> Locale.ENGLISH
        "ID" -> Locale.forLanguageTag("id-ID")
        else -> system
    }

    private fun systemLocale(context: Context): Locale {
        val locales = context.resources.configuration.locales
        return if (locales.isEmpty()) Locale.getDefault() else locales[0]
    }

    /** Locale the app currently reads text in, for dates and numbers too. */
    fun locale(context: Context): Locale = localeFor(current(context), systemLocale(context))

    fun isIndonesian(context: Context): Boolean = locale(context).language == "id"

    fun wrap(base: Context): Context {
        val system = systemLocale(base)
        val locale = localeFor(current(base), system)
        if (locale == system) return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(android.os.LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}
