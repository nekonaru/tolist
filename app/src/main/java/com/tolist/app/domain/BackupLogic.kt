package com.tolist.app.domain

import java.io.File
import java.time.LocalDate

/**
 * Limits and checks shared by the backup importer. Everything here is pure
 * so a malformed backup is rejected on the JVM before the database or the
 * attachment folder is touched.
 */
object BackupValidation {
    val MIN_DAY: Long = LocalDate.of(1900, 1, 1).toEpochDay()
    val MAX_DAY: Long = LocalDate.of(2200, 12, 31).toEpochDay()
    val REPEAT_TYPES: Set<String> = setOf("NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY", "CUSTOM")
    val ATTACHMENT_KINDS: Set<String> = setOf("image", "audio", "video")
    val ROUTINE_PHASES: Set<String> = setOf("MORNING", "EVENING")

    fun isValidDay(value: Long): Boolean = value in MIN_DAY..MAX_DAY

    fun isValidTime(minutes: Int): Boolean = minutes == -1 || minutes in 0..1439

    fun isValidReminder(minutes: Int): Boolean = minutes == -1 || minutes in 0..43200

    fun isValidPriority(priority: Int): Boolean = priority in 0..3

    fun isValidRepeatType(type: String): Boolean = type in REPEAT_TYPES

    fun isValidRepeatInterval(interval: Int): Boolean = interval in 1..366

    fun isValidWeekdays(weekdays: Int): Boolean = weekdays in 0..127

    /**
     * An attachment entry may only be a plain file name: no folder, no
     * hidden file and no blank name, so it can never escape the attachment
     * folder when it is written.
     */
    fun isSafeAttachmentName(name: String): Boolean =
        name.isNotBlank() &&
            !name.startsWith(".") &&
            !name.contains('/') &&
            !name.contains('\\') &&
            !name.contains('\u0000')
}

/**
 * File name planning for a restore. Staged files never overwrite a file the
 * old data may still use, so a failed restore leaves every old file intact.
 */
object RestoreFiles {
    /**
     * Returns [name] when it is free, otherwise the first "base-N.ext" that
     * is not in [taken].
     */
    fun uniqueTargetName(name: String, taken: Set<String>): String {
        if (name !in taken) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while ("$base-$index$extension" in taken) index++
        return "$base-$index$extension"
    }

    /** File names referenced by a list of absolute attachment paths. */
    fun referencedNames(paths: List<String>): Set<String> =
        paths.mapNotNull { path -> if (path.isBlank()) null else File(path).name }.toSet()
}
