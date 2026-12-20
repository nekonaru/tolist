package com.tolist.app.domain

/**
 * Decides which attachment files on disk are safe to delete at app start.
 *
 * A file is only an orphan when no task references it and it is older than the
 * safety window, so a file the open editor just staged is never removed.
 */
object AttachmentCleanup {
    /** One file on disk: its absolute path and when it was last written. */
    data class FileEntry(val path: String, val lastModifiedMs: Long)

    /** One hour, long enough for a staged attachment to be saved or discarded. */
    const val SAFETY_WINDOW_MS: Long = 60L * 60L * 1000L

    /**
     * Returns the paths to delete: files whose path is not in [referencedPaths]
     * and that are at least [safetyWindowMs] old. A file with a last-modified
     * time in the future (clock skew) is treated as recent and kept.
     */
    fun orphansToDelete(
        referencedPaths: Set<String>,
        files: List<FileEntry>,
        nowMs: Long,
        safetyWindowMs: Long = SAFETY_WINDOW_MS,
    ): List<String> {
        return files
            .filter { it.path !in referencedPaths }
            .filter { nowMs - it.lastModifiedMs >= safetyWindowMs }
            .map { it.path }
    }
}
