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
 * Size limits shared by the backup exporter and importer, so a backup that
 * can be written is always one the importer accepts.
 *
 * Import checks the picked file, the backup.json entry, every attachment and
 * the attachment total separately. Export therefore has to satisfy all of
 * them at once: it is rejected before writing when the result could not be
 * restored.
 */
object BackupLimits {
    /** The whole backup file, plain ZIP or encrypted, that import reads. */
    const val MAX_BACKUP_BYTES = 250_000_000L

    /** The backup.json entry inside the archive, or a plain JSON backup. */
    const val MAX_JSON_BYTES = 10_000_000L

    /** One attachment entry. */
    const val MAX_ATTACHMENT_BYTES = 50_000_000L

    /** All attachment entries together. */
    const val MAX_TOTAL_ATTACHMENT_BYTES = 250_000_000L

    /** ZIP entry headers plus the encryption header and tags. */
    const val ARCHIVE_OVERHEAD_BYTES = 1_000_000L

    /** The limit an export would break. */
    enum class ExportLimit { JSON, ATTACHMENT, TOTAL_ATTACHMENTS, BACKUP }

    /**
     * Null when a backup with [attachmentSizes] and a JSON document of
     * [jsonBytes] fits every import limit, otherwise the first limit it
     * breaks. The file check keeps headroom for the archive overhead, so a
     * file this accepts is never rejected by the importer for its size.
     */
    fun exportLimit(attachmentSizes: List<Long>, jsonBytes: Long): ExportLimit? {
        if (jsonBytes > MAX_JSON_BYTES) return ExportLimit.JSON
        if (attachmentSizes.any { it > MAX_ATTACHMENT_BYTES }) return ExportLimit.ATTACHMENT
        val total = attachmentSizes.sum()
        if (total > MAX_TOTAL_ATTACHMENT_BYTES) return ExportLimit.TOTAL_ATTACHMENTS
        if (jsonBytes + total + ARCHIVE_OVERHEAD_BYTES > MAX_BACKUP_BYTES) return ExportLimit.BACKUP
        return null
    }
}

/** Thrown when a backup would be too large for the importer to restore. */
class BackupTooLargeException(val limit: BackupLimits.ExportLimit) :
    java.io.IOException("Backup too large: $limit")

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
