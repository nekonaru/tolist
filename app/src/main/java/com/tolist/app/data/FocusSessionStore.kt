package com.tolist.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tolist.app.domain.FocusSessionLogic
import com.tolist.app.domain.FocusSessionState
import com.tolist.app.reminder.ReminderScheduler
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.focusSessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "focus_session")

/**
 * The one focus timer of the app, stored outside the composition so it
 * survives a tab switch, a PIN lock, an editor and process death. The UI only
 * observes it, and the end alarm is scheduled from here, so a second session
 * can never silently replace the alarm of the first.
 */
class FocusSessionController(private val context: Context) {
    // Lazy, so a unit test that never touches focus never opens the file.
    private val store by lazy { context.focusSessionDataStore }

    private val startedAtKey = longPreferencesKey("started_at")
    private val endAtKey = longPreferencesKey("end_at")
    private val remainingKey = longPreferencesKey("remaining")
    private val pausedKey = booleanPreferencesKey("paused")
    private val labelKey = stringPreferencesKey("label")
    private val taskIdKey = longPreferencesKey("task_id")
    private val plannedKey = intPreferencesKey("planned_minutes")

    val session: Flow<FocusSessionState?> = store.data.map { prefs -> prefs.toSession() }

    suspend fun current(): FocusSessionState? = session.first()

    private fun Preferences.toSession(): FocusSessionState? {
        val startedAt = this[startedAtKey] ?: return null
        val planned = this[plannedKey] ?: return null
        if (startedAt <= 0L || planned <= 0) return null
        return FocusSessionState(
            startedAtEpochMs = startedAt,
            endAtEpochMs = this[endAtKey] ?: 0L,
            remainingMs = this[remainingKey] ?: (planned * 60_000L),
            paused = this[pausedKey] ?: false,
            label = this[labelKey] ?: "",
            taskId = this[taskIdKey] ?: 0L,
            plannedMinutes = planned,
        )
    }

    /**
     * Starts a timer. Returns false when one is already running or paused, so
     * the end alarm of the running session is never overwritten.
     */
    suspend fun start(taskId: Long, label: String, plannedMinutes: Int, nowMs: Long): Boolean {
        if (plannedMinutes <= 0) return false
        var started: FocusSessionState? = null
        store.edit { prefs ->
            if (prefs.toSession()?.isActive(nowMs) == true) return@edit
            val endAt = nowMs + plannedMinutes * 60_000L
            prefs[startedAtKey] = nowMs
            prefs[endAtKey] = endAt
            prefs[remainingKey] = plannedMinutes * 60_000L
            prefs[pausedKey] = false
            prefs[labelKey] = label
            prefs[taskIdKey] = taskId
            prefs[plannedKey] = plannedMinutes
            started = FocusSessionState(
                startedAtEpochMs = nowMs,
                endAtEpochMs = endAt,
                remainingMs = plannedMinutes * 60_000L,
                paused = false,
                label = label,
                taskId = taskId,
                plannedMinutes = plannedMinutes,
            )
        }
        val saved = started ?: return false
        scheduleAlarm(saved)
        return true
    }

    suspend fun pause(nowMs: Long) {
        store.edit { prefs ->
            val saved = prefs.toSession() ?: return@edit
            if (saved.paused) return@edit
            prefs[remainingKey] = FocusSessionLogic.remainingMs(saved, nowMs)
            prefs[pausedKey] = true
        }
        cancelAlarm()
    }

    suspend fun resume(nowMs: Long) {
        var resumed: FocusSessionState? = null
        store.edit { prefs ->
            val saved = prefs.toSession() ?: return@edit
            if (!saved.paused) return@edit
            val endAt = FocusSessionLogic.endAtAfterResume(saved, nowMs)
            prefs[endAtKey] = endAt
            prefs[pausedKey] = false
            resumed = saved.copy(endAtEpochMs = endAt, paused = false)
        }
        resumed?.let { scheduleAlarm(it) }
    }

    /** Ends the timer for good and drops its alarm. */
    suspend fun clear() {
        store.edit { it.clear() }
        cancelAlarm()
    }

    /** Drops the saved timer when its end alarm has already delivered it. */
    suspend fun clearFromAlarm() {
        store.edit { it.clear() }
    }

    private suspend fun scheduleAlarm(saved: FocusSessionState) = withContext(NonCancellable) {
        if (saved.endAtEpochMs > System.currentTimeMillis()) {
            ReminderScheduler.scheduleFocusEnd(
                context = context,
                triggerMs = saved.endAtEpochMs,
                label = saved.label,
                plannedMinutes = saved.plannedMinutes,
                startedAtMs = saved.startedAtEpochMs,
            )
        }
    }

    private suspend fun cancelAlarm() = withContext(NonCancellable) {
        ReminderScheduler.cancelFocus(context)
    }
}
