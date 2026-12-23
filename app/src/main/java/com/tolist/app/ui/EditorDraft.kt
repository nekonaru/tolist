package com.tolist.app.ui

import androidx.lifecycle.SavedStateHandle

/**
 * The unsaved field values of one editor session, written to the
 * [SavedStateHandle] as they change so a process death does not lose them.
 * Only plain values are stored, since the saved state becomes a Bundle on
 * Android: row keys are not kept, and subtasks and attachments get fresh keys
 * when the draft is restored.
 */
data class EditorDraft(
    val taskId: Long,
    val title: String,
    val notes: String,
    val categoryId: Long,
    val priority: Int,
    val starred: Boolean,
    val dateEpochDay: Long,
    val hasTime: Boolean,
    val timeMinutes: Int,
    val hasDeadline: Boolean,
    val deadlineEpochDay: Long,
    val reminders: List<Int>,
    val repeatType: String,
    val repeatInterval: Int,
    val repeatWeekdays: Int,
    val subtasks: List<Pair<String, Boolean>>,
    val attachments: List<Pair<String, String>>,
) {
    /** Writes every field under its own key, replacing an older draft. */
    fun writeTo(handle: SavedStateHandle) {
        handle[KEY_TASK_ID] = taskId
        handle[KEY_TITLE] = title
        handle[KEY_NOTES] = notes
        handle[KEY_CATEGORY_ID] = categoryId
        handle[KEY_PRIORITY] = priority
        handle[KEY_STARRED] = starred
        handle[KEY_DATE] = dateEpochDay
        handle[KEY_HAS_TIME] = hasTime
        handle[KEY_TIME] = timeMinutes
        handle[KEY_HAS_DEADLINE] = hasDeadline
        handle[KEY_DEADLINE] = deadlineEpochDay
        handle[KEY_REMINDERS] = ArrayList(reminders)
        handle[KEY_REPEAT_TYPE] = repeatType
        handle[KEY_REPEAT_INTERVAL] = repeatInterval
        handle[KEY_REPEAT_WEEKDAYS] = repeatWeekdays
        handle[KEY_SUBTASKS] = ArrayList(subtasks.map { (title, done) -> (if (done) "1" else "0") + SEP + title })
        handle[KEY_ATTACHMENTS] = ArrayList(attachments.map { (path, kind) -> kind + SEP + path })
    }

    companion object {
        private const val PREFIX = "editorDraft."
        private const val SEP = '|'

        private const val KEY_TASK_ID = PREFIX + "taskId"
        private const val KEY_TITLE = PREFIX + "title"
        private const val KEY_NOTES = PREFIX + "notes"
        private const val KEY_CATEGORY_ID = PREFIX + "categoryId"
        private const val KEY_PRIORITY = PREFIX + "priority"
        private const val KEY_STARRED = PREFIX + "starred"
        private const val KEY_DATE = PREFIX + "date"
        private const val KEY_HAS_TIME = PREFIX + "hasTime"
        private const val KEY_TIME = PREFIX + "time"
        private const val KEY_HAS_DEADLINE = PREFIX + "hasDeadline"
        private const val KEY_DEADLINE = PREFIX + "deadline"
        private const val KEY_REMINDERS = PREFIX + "reminders"
        private const val KEY_REPEAT_TYPE = PREFIX + "repeatType"
        private const val KEY_REPEAT_INTERVAL = PREFIX + "repeatInterval"
        private const val KEY_REPEAT_WEEKDAYS = PREFIX + "repeatWeekdays"
        private const val KEY_SUBTASKS = PREFIX + "subtasks"
        private const val KEY_ATTACHMENTS = PREFIX + "attachments"

        /**
         * The stored draft when it belongs to [taskId]. A draft of another
         * task never applies: its fields would leak into a different row.
         */
        fun forTask(taskId: Long, stored: EditorDraft?): EditorDraft? = stored?.takeIf { it.taskId == taskId }

        /** Reads the draft back, or null when no draft was stored. */
        fun readFrom(handle: SavedStateHandle): EditorDraft? {
            val taskId = handle.get<Any?>(KEY_TASK_ID) as? Long ?: return null
            return EditorDraft(
                taskId = taskId,
                title = handle.string(KEY_TITLE),
                notes = handle.string(KEY_NOTES),
                categoryId = handle.long(KEY_CATEGORY_ID),
                priority = handle.int(KEY_PRIORITY),
                starred = handle.flag(KEY_STARRED),
                dateEpochDay = handle.long(KEY_DATE),
                hasTime = handle.flag(KEY_HAS_TIME),
                timeMinutes = handle.int(KEY_TIME),
                hasDeadline = handle.flag(KEY_HAS_DEADLINE),
                deadlineEpochDay = handle.long(KEY_DEADLINE),
                reminders = handle.ints(KEY_REMINDERS),
                repeatType = handle.string(KEY_REPEAT_TYPE),
                repeatInterval = handle.int(KEY_REPEAT_INTERVAL),
                repeatWeekdays = handle.int(KEY_REPEAT_WEEKDAYS),
                subtasks = handle.strings(KEY_SUBTASKS).map { entry ->
                    entry.drop(2) to (entry.firstOrNull() == '1')
                },
                attachments = handle.strings(KEY_ATTACHMENTS).map { entry ->
                    entry.substringAfter(SEP) to entry.substringBefore(SEP)
                },
            )
        }

        /** Removes every stored draft key, so a finished session restores nothing. */
        fun clearFrom(handle: SavedStateHandle) {
            handle.keys().filter { it.startsWith(PREFIX) }.forEach { handle.remove<Any>(it) }
        }

        private fun SavedStateHandle.string(key: String): String = get<Any?>(key) as? String ?: ""

        private fun SavedStateHandle.long(key: String): Long = get<Any?>(key) as? Long ?: 0L

        private fun SavedStateHandle.int(key: String): Int = get<Any?>(key) as? Int ?: 0

        private fun SavedStateHandle.ints(key: String): List<Int> =
            (get<Any?>(key) as? List<*>)?.mapNotNull { it as? Int } ?: emptyList()

        private fun SavedStateHandle.flag(key: String): Boolean = get<Any?>(key) as? Boolean ?: false

        @Suppress("UNCHECKED_CAST")
        private fun SavedStateHandle.strings(key: String): List<String> =
            (get<Any?>(key) as? List<String>) ?: emptyList()
    }
}
