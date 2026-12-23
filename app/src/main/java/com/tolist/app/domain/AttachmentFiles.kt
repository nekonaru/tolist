package com.tolist.app.domain

import java.io.File

/**
 * Outcome of copying a picked file into the attachment folder. A failure is
 * reported to the user instead of being dropped as a null.
 */
sealed interface AttachmentCopyResult {
    data class Success(val path: String) : AttachmentCopyResult

    /** The picked file is over the attachment size limit. */
    data object TooLarge : AttachmentCopyResult

    /** The picked file could not be read or written. */
    data object ReadFailed : AttachmentCopyResult
}

/**
 * EXIF orientation as the transform that brings a decoded bitmap upright.
 */
data class ExifTransform(val rotation: Int, val mirrorHorizontal: Boolean)

/** Maps an EXIF orientation value to the transform applied after decoding. */
object ImageOrientation {
    // Values from ExifInterface.ORIENTATION_*, repeated here so the mapping
    // stays pure and testable on the JVM.
    private const val NORMAL = 1
    private const val FLIP_HORIZONTAL = 2
    private const val ROTATE_180 = 3
    private const val FLIP_VERTICAL = 4
    private const val TRANSPOSE = 5
    private const val ROTATE_90 = 6
    private const val TRANSVERSE = 7
    private const val ROTATE_270 = 8

    fun transform(orientation: Int): ExifTransform = when (orientation) {
        FLIP_HORIZONTAL -> ExifTransform(0, true)
        ROTATE_180 -> ExifTransform(180, false)
        // A vertical flip is a 180 turn plus a horizontal flip.
        FLIP_VERTICAL -> ExifTransform(180, true)
        TRANSPOSE -> ExifTransform(90, true)
        ROTATE_90 -> ExifTransform(90, false)
        TRANSVERSE -> ExifTransform(270, true)
        ROTATE_270 -> ExifTransform(270, false)
        else -> ExifTransform(0, false)
    }
}


/**
 * File name planning for duplicated tasks and backup archives. Kept pure so
 * every decision runs on the JVM before a file is copied or a ZIP is written.
 */
object AttachmentFiles {
    /**
     * Names for a copy of [names] into a folder that already holds [taken].
     * Each copy keeps its extension and gets a free "-N" suffix, and two
     * copies in the same batch never share a name, so a duplicate never
     * points at the original's file.
     */
    fun copyNames(names: List<String>, taken: Set<String>): List<String> {
        val used = taken.toMutableSet()
        return names.map { name ->
            val target = RestoreFiles.uniqueTargetName(name, used)
            used.add(target)
            target
        }
    }

    /**
     * The ZIP entries a backup needs for [paths], in order: one entry per
     * distinct file name, skipping files that do not exist. Two attachment
     * rows that share a file name are written once instead of failing the
     * archive with a duplicate entry.
     */
    fun zipEntries(paths: List<String>, exists: (String) -> Boolean): List<Pair<String, String>> {
        val seen = mutableSetOf<String>()
        val entries = mutableListOf<Pair<String, String>>()
        paths.forEach { path ->
            if (path.isBlank() || !exists(path)) return@forEach
            val name = File(path).name
            if (name.isBlank() || !seen.add(name)) return@forEach
            entries.add(path to name)
        }
        return entries
    }
}
