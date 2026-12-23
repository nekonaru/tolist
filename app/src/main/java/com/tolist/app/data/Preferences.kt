package com.tolist.app.data

import android.content.Context
import android.os.SystemClock
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tolist.app.domain.PinLockLogic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * A synchronous mirror of whether a PIN is set, kept in plain shared
 * preferences. DataStore loads asynchronously, so this is what lets the
 * window be secured on the very first frame instead of after the lock
 * screen's settings arrive.
 */
object PinState {
    private const val PREFS = "pin_state"
    private const val KEY_PIN_SET = "pin_set"

    fun isSet(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_PIN_SET, false)

    fun update(context: Context, pinSet: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_PIN_SET, false) != pinSet) {
            prefs.edit().putBoolean(KEY_PIN_SET, pinSet).apply()
        }
    }
}

data class AppSettings(
    val skinId: String = "ocean",
    val accentHex: Long = 0,
    val darkMode: String = "SYSTEM",
    val snoozeMinutes: Int = 10,
    val alarmSoundUri: String = "",
    val notificationSoundUri: String = "",
    val pinHash: String = "",
    val biometricUnlock: Boolean = true,
    val pinFailures: Int = 0,
    val pinLockedUntilMs: Long = 0,
    val pinLockDeadlineElapsed: Long = 0,
    val pinLockAnchorElapsed: Long = 0,
    val pinLockAnchorWall: Long = 0,
    val calendarSync: Boolean = false,
    val calendarReminders: Boolean = false,
    val calendarId: Long = 0L,
    val showCompletedOnToday: Boolean = true,
    val smartDates: Boolean = true,
    val smartTimes: Boolean = true,
    val smartCategories: Boolean = true,
    val smartPriority: Boolean = true,
    val smartRepeat: Boolean = true,
    val customPrimaryHex: Long = 0,
    val customBackgroundHex: Long = 0,
    val customThemeName: String = "",
    val amoled: Boolean = false,
    val todaySort: String = "TIME",
    val dynamicColor: Boolean = false,
)

class PreferencesRepository(private val context: Context) {
    private val skinKey = stringPreferencesKey("skin_id")
    private val accentKey = longPreferencesKey("accent_hex")
    private val darkModeKey = stringPreferencesKey("dark_mode")
    private val snoozeKey = intPreferencesKey("snooze_minutes")
    private val alarmSoundKey = stringPreferencesKey("alarm_sound_uri")
    private val notificationSoundKey = stringPreferencesKey("notification_sound_uri")
    private val pinHashKey = stringPreferencesKey("pin_hash")
    private val biometricUnlockKey = booleanPreferencesKey("biometric_unlock")
    private val pinFailuresKey = intPreferencesKey("pin_failures")
    private val pinLockedUntilKey = longPreferencesKey("pin_locked_until_ms")
    private val pinLockDeadlineElapsedKey = longPreferencesKey("pin_lock_deadline_elapsed")
    private val pinLockAnchorElapsedKey = longPreferencesKey("pin_lock_anchor_elapsed")
    private val pinLockAnchorWallKey = longPreferencesKey("pin_lock_anchor_wall")
    private val calendarSyncKey = booleanPreferencesKey("calendar_sync")
    private val calendarRemindersKey = booleanPreferencesKey("calendar_reminders")
    private val calendarIdKey = longPreferencesKey("calendar_id")
    private val showCompletedKey = booleanPreferencesKey("show_completed_on_today")
    private val smartDatesKey = booleanPreferencesKey("smart_dates")
    private val smartTimesKey = booleanPreferencesKey("smart_times")
    private val smartCategoriesKey = booleanPreferencesKey("smart_categories")
    private val smartPriorityKey = booleanPreferencesKey("smart_priority")
    private val smartRepeatKey = booleanPreferencesKey("smart_repeat")
    private val customPrimaryKey = longPreferencesKey("custom_primary_hex")
    private val customBackgroundKey = longPreferencesKey("custom_background_hex")
    private val customNameKey = stringPreferencesKey("custom_theme_name")
    private val amoledKey = booleanPreferencesKey("amoled")
    private val todaySortKey = stringPreferencesKey("today_sort")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color")

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            skinId = prefs[skinKey] ?: "ocean",
            accentHex = prefs[accentKey] ?: 0L,
            darkMode = prefs[darkModeKey] ?: "SYSTEM",
            snoozeMinutes = prefs[snoozeKey] ?: 10,
            alarmSoundUri = prefs[alarmSoundKey] ?: "",
            notificationSoundUri = prefs[notificationSoundKey] ?: "",
            pinHash = prefs[pinHashKey] ?: "",
            biometricUnlock = prefs[biometricUnlockKey] ?: true,
            pinFailures = prefs[pinFailuresKey] ?: 0,
            pinLockedUntilMs = prefs[pinLockedUntilKey] ?: 0L,
            pinLockDeadlineElapsed = prefs[pinLockDeadlineElapsedKey] ?: 0L,
            pinLockAnchorElapsed = prefs[pinLockAnchorElapsedKey] ?: 0L,
            pinLockAnchorWall = prefs[pinLockAnchorWallKey] ?: 0L,
            calendarSync = prefs[calendarSyncKey] ?: false,
            calendarReminders = prefs[calendarRemindersKey] ?: false,
            calendarId = prefs[calendarIdKey] ?: 0L,
            showCompletedOnToday = prefs[showCompletedKey] ?: true,
            smartDates = prefs[smartDatesKey] ?: true,
            smartTimes = prefs[smartTimesKey] ?: true,
            smartCategories = prefs[smartCategoriesKey] ?: true,
            smartPriority = prefs[smartPriorityKey] ?: true,
            smartRepeat = prefs[smartRepeatKey] ?: true,
            customPrimaryHex = prefs[customPrimaryKey] ?: 0L,
            customBackgroundHex = prefs[customBackgroundKey] ?: 0L,
            customThemeName = prefs[customNameKey] ?: "",
            amoled = prefs[amoledKey] ?: false,
            todaySort = prefs[todaySortKey] ?: "TIME",
            dynamicColor = prefs[dynamicColorKey] ?: false,
        )
    }

    suspend fun setTodaySort(value: String) = context.dataStore.edit { it[todaySortKey] = value }

    suspend fun setAmoled(value: Boolean) = context.dataStore.edit { it[amoledKey] = value }

    suspend fun setCustomTheme(name: String, primaryHex: Long, backgroundHex: Long) = context.dataStore.edit {
        it[customNameKey] = name
        it[customPrimaryKey] = primaryHex
        it[customBackgroundKey] = backgroundHex
        it[skinKey] = "custom"
    }

    suspend fun setSmartDates(value: Boolean) = context.dataStore.edit { it[smartDatesKey] = value }

    suspend fun setSmartTimes(value: Boolean) = context.dataStore.edit { it[smartTimesKey] = value }

    suspend fun setSmartCategories(value: Boolean) = context.dataStore.edit { it[smartCategoriesKey] = value }

    suspend fun setSmartPriority(value: Boolean) = context.dataStore.edit { it[smartPriorityKey] = value }

    suspend fun setSmartRepeat(value: Boolean) = context.dataStore.edit { it[smartRepeatKey] = value }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setSkinId(value: String) = context.dataStore.edit { it[skinKey] = value }

    suspend fun setDynamicColor(value: Boolean) = context.dataStore.edit { it[dynamicColorKey] = value }

    suspend fun setAccentHex(value: Long) = context.dataStore.edit { it[accentKey] = value }

    suspend fun setDarkMode(value: String) = context.dataStore.edit { it[darkModeKey] = value }

    suspend fun setSnoozeMinutes(value: Int) = context.dataStore.edit { it[snoozeKey] = value }

    suspend fun setAlarmSoundUri(value: String) = context.dataStore.edit { it[alarmSoundKey] = value }

    suspend fun setNotificationSoundUri(value: String) =
        context.dataStore.edit { it[notificationSoundKey] = value }

    suspend fun setBiometricUnlock(value: Boolean) =
        context.dataStore.edit { it[biometricUnlockKey] = value }

    suspend fun setPinHash(value: String) {
        // Mirror first, so a window that starts while the write runs is
        // already secure and a widget refresh sees the new state.
        PinState.update(context, value.isNotBlank())
        context.dataStore.edit {
            it[pinHashKey] = value
            if (value.isBlank()) {
                it[pinFailuresKey] = 0
                it[pinLockedUntilKey] = 0L
                it[pinLockDeadlineElapsedKey] = 0L
                it[pinLockAnchorElapsedKey] = 0L
                it[pinLockAnchorWallKey] = 0L
            }
        }
    }

    suspend fun registerPinFailure() = context.dataStore.edit { prefs ->
        val failures = (prefs[pinFailuresKey] ?: 0) + 1
        prefs[pinFailuresKey] = failures
        val backoffMs = PinLockLogic.backoffMs(failures)
        if (backoffMs > 0L) {
            // Saved on the monotonic clock so a device time change cannot
            // shorten the wait, with a wall anchor for the reboot case.
            val nowElapsed = SystemClock.elapsedRealtime()
            val nowWall = System.currentTimeMillis()
            prefs[pinLockDeadlineElapsedKey] = nowElapsed + backoffMs
            prefs[pinLockAnchorElapsedKey] = nowElapsed
            prefs[pinLockAnchorWallKey] = nowWall
            prefs[pinLockedUntilKey] = nowWall + backoffMs
        }
    }

    suspend fun resetPinFailures() = context.dataStore.edit {
        it[pinFailuresKey] = 0
        it[pinLockedUntilKey] = 0L
        it[pinLockDeadlineElapsedKey] = 0L
        it[pinLockAnchorElapsedKey] = 0L
        it[pinLockAnchorWallKey] = 0L
    }

    /** Milliseconds left on the PIN lock, measured on the monotonic clock. */
    fun pinLockRemainingMs(settings: AppSettings): Long {
        if (settings.pinLockDeadlineElapsed > 0L && settings.pinLockAnchorElapsed > 0L) {
            return PinLockLogic.remainingMs(
                deadlineElapsedMs = settings.pinLockDeadlineElapsed,
                anchorElapsedMs = settings.pinLockAnchorElapsed,
                nowElapsedMs = SystemClock.elapsedRealtime(),
                anchorWallMs = settings.pinLockAnchorWall,
                nowWallMs = System.currentTimeMillis(),
            )
        }
        // Data saved by a version that only had the wall clock deadline.
        return (settings.pinLockedUntilMs - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    suspend fun setCalendarSync(value: Boolean) = context.dataStore.edit { it[calendarSyncKey] = value }

    suspend fun setCalendarReminders(value: Boolean) = context.dataStore.edit { it[calendarRemindersKey] = value }

    suspend fun setCalendarId(value: Long) = context.dataStore.edit { it[calendarIdKey] = value }

    suspend fun setShowCompletedOnToday(value: Boolean) =
        context.dataStore.edit { it[showCompletedKey] = value }

    fun hashPin(pin: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iterations = 310_000
        val hash = pbkdf2(pin, salt, iterations)
        return "pbkdf2:$iterations:${salt.toHex()}:${hash.toHex()}"
    }

    fun checkPin(pin: String, expectedHash: String): Boolean {
        if (expectedHash.startsWith("pbkdf2:")) {
            val parts = expectedHash.split(":")
            if (parts.size != 4) return false
            val iterations = parts[1].toIntOrNull() ?: return false
            val salt = parts[2].decodeHex() ?: return false
            val expected = parts[3].decodeHex() ?: return false
            val actual = pbkdf2(pin, salt, iterations)
            return MessageDigest.isEqual(actual, expected)
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(("tolist-pin:" + pin).toByteArray(Charsets.UTF_8))
        val legacy = bytes.joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(legacy.toByteArray(Charsets.UTF_8), expectedHash.toByteArray(Charsets.UTF_8))
    }

    private fun pbkdf2(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.decodeHex(): ByteArray? {
        if (length % 2 != 0) return null
        val result = ByteArray(length / 2)
        for (index in result.indices) {
            val high = Character.digit(this[index * 2], 16)
            val low = Character.digit(this[index * 2 + 1], 16)
            if (high < 0 || low < 0) return null
            result[index] = ((high shl 4) + low).toByte()
        }
        return result
    }
}
