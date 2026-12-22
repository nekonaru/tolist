package com.tolist.app.domain

import java.io.File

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
