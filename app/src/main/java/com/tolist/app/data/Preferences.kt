package com.tolist.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppSettings(
    val skinId: String = "ocean",
    val darkMode: String = "SYSTEM",
    val snoozeMinutes: Int = 10,
    val alarmSoundUri: String = "",
    val notificationSoundUri: String = "",
    val pinHash: String = "",
    val calendarSync: Boolean = false,
    val showCompletedOnToday: Boolean = true,
)

class PreferencesRepository(private val context: Context) {
    private val skinKey = stringPreferencesKey("skin_id")
    private val darkModeKey = stringPreferencesKey("dark_mode")
    private val snoozeKey = intPreferencesKey("snooze_minutes")
    private val alarmSoundKey = stringPreferencesKey("alarm_sound_uri")
    private val notificationSoundKey = stringPreferencesKey("notification_sound_uri")
    private val pinHashKey = stringPreferencesKey("pin_hash")
    private val calendarSyncKey = booleanPreferencesKey("calendar_sync")
    private val showCompletedKey = booleanPreferencesKey("show_completed_on_today")

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            skinId = prefs[skinKey] ?: "ocean",
            darkMode = prefs[darkModeKey] ?: "SYSTEM",
            snoozeMinutes = prefs[snoozeKey] ?: 10,
            alarmSoundUri = prefs[alarmSoundKey] ?: "",
            notificationSoundUri = prefs[notificationSoundKey] ?: "",
            pinHash = prefs[pinHashKey] ?: "",
            calendarSync = prefs[calendarSyncKey] ?: false,
            showCompletedOnToday = prefs[showCompletedKey] ?: true,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setSkinId(value: String) = context.dataStore.edit { it[skinKey] = value }

    suspend fun setDarkMode(value: String) = context.dataStore.edit { it[darkModeKey] = value }

    suspend fun setSnoozeMinutes(value: Int) = context.dataStore.edit { it[snoozeKey] = value }

    suspend fun setAlarmSoundUri(value: String) = context.dataStore.edit { it[alarmSoundKey] = value }

    suspend fun setNotificationSoundUri(value: String) =
        context.dataStore.edit { it[notificationSoundKey] = value }

    suspend fun setPinHash(value: String) = context.dataStore.edit { it[pinHashKey] = value }

    suspend fun setCalendarSync(value: Boolean) = context.dataStore.edit { it[calendarSyncKey] = value }

    suspend fun setShowCompletedOnToday(value: Boolean) =
        context.dataStore.edit { it[showCompletedKey] = value }

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(("tolist-pin:" + pin).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun checkPin(pin: String, expectedHash: String): Boolean = hashPin(pin) == expectedHash
}
