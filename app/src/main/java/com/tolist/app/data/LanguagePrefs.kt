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
 */
object LanguagePrefs {
    private const val PREFS = "language"
    private const val KEY = "app_language"

    fun current(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "SYSTEM") ?: "SYSTEM"

    fun set(context: Context, value: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, value).apply()
    }

    fun wrap(base: Context): Context {
        val value = current(base)
        val locale = when (value) {
            "EN" -> Locale.ENGLISH
            "ID" -> Locale("id", "ID")
            else -> return base
        }
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(android.os.LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}
