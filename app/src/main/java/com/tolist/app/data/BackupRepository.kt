package com.tolist.app.data

import android.net.Uri
import androidx.room.withTransaction
import com.tolist.app.domain.AttachmentFiles
import com.tolist.app.domain.BackupCrypto
import com.tolist.app.domain.BackupLimits
import com.tolist.app.domain.BackupPassphraseLogic
import com.tolist.app.domain.BackupTooLargeException
import com.tolist.app.domain.BackupValidation
import com.tolist.app.domain.RestoreFiles
import com.tolist.app.reminder.NotifHelper
import com.tolist.app.reminder.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/** Outcome of a backup import, so the UI can tell a wrong passphrase apart. */
enum class ImportResult { SUCCESS, INVALID, PASSPHRASE_REQUIRED, WRONG_PASSPHRASE }

/**
 * The backup domain: export and import of every table, validation of a
 * restored file, and cleanup of the shared backup cache.
 */
class BackupRepository(private val core: RepositoryCore) {
    private val db = core.db
    private val appContext = core.appContext

    /**
     * Drops old backup files from the cache. The latest export is shared from
     * the same folder, so this only runs at app start and before a new export
     * writes its file.
     */
    suspend fun cleanupBackupCache() = withContext(Dispatchers.IO) {
        File(appContext.cacheDir, "backup").listFiles()?.forEach { file ->
            try {
                file.delete()
            } catch (e: Exception) {
                // Locked or already gone, the next start tries again.
            }
        }
    }

    suspend fun exportBackupFile(): File =
        withContext(Dispatchers.IO) { exportBackupFileBlocking(null) }

    /**
     * Exports the backup and, when [passphrase] is not empty, encrypts it into
     * a .tlst file. The passphrase array is wiped before this returns.
     */
    suspend fun exportBackupFile(passphrase: CharArray?): File =
        withContext(Dispatchers.IO) {
            try {
                if (passphrase != null && passphrase.size < BackupPassphraseLogic.MIN_LENGTH) {
                    throw IllegalArgumentException("The backup passphrase is too short.")
                }
                exportBackupFileBlocking(passphrase)
            } finally {
                passphrase?.fill('\u0000')
            }
        }

    private suspend fun exportBackupFileBlocking(passphrase: CharArray?): File {
        val root = JSONObject()
        root.put("app", "tolist")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val taskList = core.tasksOnce()
        val tasksJson = JSONArray()
        taskList.forEach { task ->
            tasksJson.put(JSONObject().apply {
                put("id", task.id)
                put("title", task.title)
                put("notes", task.notes)
                put("categoryId", task.categoryId)
                put("priority", task.priority)
                put("starred", task.starred)
                put("dateEpochDay", task.dateEpochDay)
                put("timeMinutes", task.timeMinutes)
                put("deadlineEpochDay", task.deadlineEpochDay)
                put("reminderMinutesBefore", task.reminderMinutesBefore)
                put("repeatType", task.repeatType)
                put("repeatInterval", task.repeatInterval)
                put("repeatWeekdays", task.repeatWeekdays)
                put("repeatAnchorDay", task.repeatAnchorDay)
                put("completed", task.completed)
                put("completedAtEpochMs", task.completedAtEpochMs)
                put("createdAtEpochMs", task.createdAtEpochMs)
                put("updatedAtEpochMs", task.updatedAtEpochMs)
                put("sortOrder", task.sortOrder)
                put("deletedAtEpochMs", task.deletedAtEpochMs)
            })
        }
        root.put("tasks", tasksJson)

        val subtasksJson = JSONArray()
        taskList.forEach { task ->
            db.subTaskDao().getByTask(task.id).forEach { sub ->
                subtasksJson.put(JSONObject().apply {
                    put("taskId", sub.taskId)
                    put("title", sub.title)
                    put("done", sub.done)
                    put("sortOrder", sub.sortOrder)
                })
            }
        }
        root.put("subtasks", subtasksJson)

        val completionsJson = JSONArray()
        db.taskCompletionDao().observeAll().first().forEach { completion ->
            completionsJson.put(JSONObject().apply {
                put("taskId", completion.taskId)
                put("dateEpochDay", completion.dateEpochDay)
                put("completedAtEpochMs", completion.completedAtEpochMs)
            })
        }
        root.put("taskCompletions", completionsJson)

        val remindersJson = JSONArray()
        db.taskReminderDao().observeAll().first().forEach { reminder ->
            remindersJson.put(JSONObject().apply {
                put("taskId", reminder.taskId)
                put("minutesBefore", reminder.minutesBefore)
            })
        }
        root.put("taskReminders", remindersJson)

        val attachmentsJson = JSONArray()
        db.attachmentDao().observeAll().first().forEach { attachment ->
            attachmentsJson.put(JSONObject().apply {
                put("taskId", attachment.taskId)
                put("path", File(attachment.path).name)
                put("kind", attachment.kind)
                put("sortOrder", attachment.sortOrder)
            })
        }
        root.put("attachments", attachmentsJson)

        val categoriesJson = JSONArray()
        db.categoryDao().observeAll().first().forEach { category ->
            categoriesJson.put(JSONObject().apply {
                put("id", category.id)
                put("name", category.name)
                put("colorHex", category.colorHex)
                put("sortOrder", category.sortOrder)
            })
        }
        root.put("categories", categoriesJson)

        val habitsJson = JSONArray()
        db.habitDao().observeAll().first().forEach { habit ->
            habitsJson.put(JSONObject().apply {
                put("id", habit.id)
                put("name", habit.name)
                put("colorHex", habit.colorHex)
                put("targetPerWeek", habit.targetPerWeek)
                put("createdAtEpochMs", habit.createdAtEpochMs)
            })
        }
        root.put("habits", habitsJson)

        val habitLogsJson = JSONArray()
        db.habitLogDao().observeAll().first().forEach { log ->
            habitLogsJson.put(JSONObject().apply {
                put("habitId", log.habitId)
                put("dateEpochDay", log.dateEpochDay)
                put("done", log.done)
            })
        }
        root.put("habitLogs", habitLogsJson)

        val notesJson = JSONArray()
        db.noteDao().observeAll().first().forEach { note ->
            notesJson.put(JSONObject().apply {
                put("id", note.id)
                put("title", note.title)
                put("body", note.body)
                put("pinned", note.pinned)
                put("colorHex", note.colorHex)
                put("createdAtEpochMs", note.createdAtEpochMs)
                put("updatedAtEpochMs", note.updatedAtEpochMs)
            })
        }
        root.put("notes", notesJson)

        val focusJson = JSONArray()
        db.focusSessionDao().observeAllSessions().first().forEach { session ->
            focusJson.put(JSONObject().apply {
                put("label", session.label)
                put("plannedMinutes", session.plannedMinutes)
                put("elapsedSeconds", session.elapsedSeconds)
                put("startedAtEpochMs", session.startedAtEpochMs)
                put("finishedAtEpochMs", session.finishedAtEpochMs)
                put("completed", session.completed)
            })
        }
        root.put("focusSessions", focusJson)

        val templatesJson = JSONArray()
        db.templateDao().observeAll().first().forEach { template ->
            templatesJson.put(JSONObject().apply {
                put("id", template.id)
                put("title", template.title)
                put("notes", template.notes)
                put("categoryId", template.categoryId)
                put("priority", template.priority)
                put("reminderMinutesBefore", template.reminderMinutesBefore)
                put("repeatType", template.repeatType)
                put("repeatInterval", template.repeatInterval)
                put("repeatWeekdays", template.repeatWeekdays)
                put("subtaskTitles", template.subtaskTitles)
            })
        }
        root.put("templates", templatesJson)

        val routineJson = JSONArray()
        db.routineItemDao().observeAll().first().forEach { item ->
            routineJson.put(JSONObject().apply {
                put("dateEpochDay", item.dateEpochDay)
                put("phase", item.phase)
                put("title", item.title)
                put("done", item.done)
                put("sortOrder", item.sortOrder)
            })
        }
        root.put("routineItems", routineJson)

        val dir = File(appContext.cacheDir, "backup").apply { mkdirs() }
        // Only the newest export is kept: older ZIPs are already shared or
        // stale, and they pile up in the cache otherwise.
        dir.listFiles()?.forEach { it.delete() }
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(java.util.Date())
        val zipFile = File(dir, "tolist-backup-$stamp.zip")

        // One entry per distinct file name: two rows that share a file would
        // otherwise fail the archive with a duplicate entry.
        val attachmentEntries = AttachmentFiles.zipEntries(
            db.attachmentDao().observeAll().first().map { it.path },
        ) { File(it).exists() }
        // The JSON is written without indentation: one copy instead of a
        // second pretty-printed one, and it stays under the import limit.
        val json = root.toString().toByteArray(Charsets.UTF_8)
        BackupLimits.exportLimit(attachmentEntries.map { File(it.first).length() }, json.size.toLong())
            ?.let { throw BackupTooLargeException(it) }

        java.util.zip.ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("backup.json"))
            zip.write(json)
            zip.closeEntry()
            // Attachments are copied with a fixed buffer, never loaded whole.
            attachmentEntries.forEach { (path, name) ->
                zip.putNextEntry(java.util.zip.ZipEntry("attachments/$name"))
                File(path).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        // Read the archive back: a backup that cannot be restored is worse
        // than an export that fails here.
        verifyBackupArchive(zipFile, attachmentEntries.associate { "attachments/${it.second}" to File(it.first).length() })
        if (passphrase == null || passphrase.isEmpty()) return zipFile
        // The plain ZIP only exists for the moment it takes to encrypt it.
        val encryptedFile = File(dir, "tolist-backup-$stamp.tlst")
        val encrypted = encryptedFile.outputStream().buffered().use { out ->
            zipFile.inputStream().buffered().use { input ->
                BackupCrypto.encrypt(input, out, passphrase)
            }
        }
        zipFile.delete()
        if (!encrypted) {
            encryptedFile.delete()
            throw java.io.IOException("Could not encrypt the backup")
        }
        return encryptedFile
    }

    /**
     * Reads a written archive back: every entry must be present once and
     * complete, and the JSON must parse as a tolist backup. Throws when the
     * backup could not be restored, so a broken file is never shared.
     */
    private fun verifyBackupArchive(zipFile: File, attachmentSizes: Map<String, Long>) {
        val jsonOut = java.io.ByteArrayOutputStream()
        val seen = mutableSetOf<String>()
        java.util.zip.ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (!seen.add(name)) throw java.io.IOException("Duplicate backup entry: $name")
                val buffer = ByteArray(64 * 1024)
                var size = 0L
                while (true) {
                    val read = zip.read(buffer)
                    if (read < 0) break
                    size += read
                    if (name == "backup.json") {
                        if (size > BackupLimits.MAX_JSON_BYTES) throw java.io.IOException("Backup JSON is too large")
                        jsonOut.write(buffer, 0, read)
                    }
                }
                when {
                    name == "backup.json" -> Unit
                    attachmentSizes.containsKey(name) -> {
                        if (size != attachmentSizes.getValue(name)) {
                            throw java.io.IOException("Backup entry is incomplete: $name")
                        }
                    }
                    else -> throw java.io.IOException("Unexpected backup entry: $name")
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        if (seen != attachmentSizes.keys + "backup.json") throw java.io.IOException("Backup is missing entries")
        val root = JSONObject(String(jsonOut.toByteArray(), Charsets.UTF_8))
        if (root.optString("app") != "tolist" || root.optInt("version", 0) != 1) {
            throw java.io.IOException("Backup JSON is not a tolist backup")
        }
    }

    suspend fun importBackup(uri: Uri): Boolean =
        withContext(Dispatchers.IO) { importBackupBlocking(uri, null) == ImportResult.SUCCESS }

    /**
     * Imports a backup, decrypting it first when [passphrase] is not empty.
     * The passphrase array is wiped before this returns.
     */
    suspend fun importBackup(uri: Uri, passphrase: CharArray?): ImportResult =
        withContext(Dispatchers.IO) {
            try {
                importBackupBlocking(uri, passphrase)
            } finally {
                passphrase?.fill('\u0000')
            }
        }

    /** True when [uri] starts with the encrypted backup header. Reads only a few bytes. */
    suspend fun isEncryptedBackup(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            val header = ByteArray(BackupCrypto.MAGIC.size)
            var offset = 0
            while (offset < header.size) {
                val read = input.read(header, offset, header.size - offset)
                if (read < 0) break
                offset += read
            }
            BackupCrypto.hasMagicHeader(header.copyOf(offset))
        } ?: false
    }

    private data class PreparedBackup(
        val categories: List<CategoryEntity>,
        val habits: List<HabitEntity>,
        val tasks: List<TaskEntity>,
        val subtasks: List<SubTaskEntity>,
        val taskCompletions: List<TaskCompletionEntity>,
        val taskReminders: List<TaskReminderEntity>,
        val habitLogs: List<HabitLogEntity>,
        val notes: List<NoteEntity>,
        val focusSessions: List<FocusSessionEntity>,
        val templates: List<TemplateEntity>,
        val routineItems: List<RoutineItemEntity>,
        val attachments: List<TaskAttachmentEntity>,
    )

    private fun stagingAttachmentDir(stagingDir: File): File = File(stagingDir, "attachments")

    private fun stagedAttachmentFiles(stagingDir: File): Map<String, File> {
        val dir = stagingAttachmentDir(stagingDir)
        if (!dir.isDirectory) return emptyMap()
        return dir.listFiles()?.filter { it.isFile }?.associateBy { it.name } ?: emptyMap()
    }

    /**
     * Reads backup.json and stages every attachment entry inside [stagingDir]
     * instead of the real attachment folder, so nothing on disk changes until
     * the JSON has been validated and the database has been replaced.
     */
    private fun extractBackupZip(zipFile: File, stagingDir: File): String? {
        var json: String? = null
        val attachmentDir = stagingAttachmentDir(stagingDir).apply { mkdirs() }
        var total = 0L
        java.util.zip.ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name == "backup.json" -> {
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var read = zip.read(buffer)
                        var size = 0L
                        while (read >= 0) {
                            size += read
                            if (size > BackupLimits.MAX_JSON_BYTES) return null
                            out.write(buffer, 0, read)
                            read = zip.read(buffer)
                        }
                        json = String(out.toByteArray(), Charsets.UTF_8)
                    }
                    name.startsWith("attachments/") -> {
                        val fileName = name.removePrefix("attachments/")
                        if (!BackupValidation.isSafeAttachmentName(fileName)) {
                            return null
                        }
                        val target = File(attachmentDir, fileName)
                        if (!target.exists()) {
                            target.outputStream().use { out ->
                                val buffer = ByteArray(8192)
                                var read = zip.read(buffer)
                                var size = 0L
                                while (read >= 0) {
                                    size += read
                                    total += read
                                    if (size > BackupLimits.MAX_ATTACHMENT_BYTES ||
                                        total > BackupLimits.MAX_TOTAL_ATTACHMENT_BYTES
                                    ) {
                                        target.delete()
                                        return null
                                    }
                                    out.write(buffer, 0, read)
                                    read = zip.read(buffer)
                                }
                            }
                        }
                    }
                    else -> return null
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return json
    }

    /**
     * Moves every staged file into the attachment folder under a name no
     * existing file uses, so a file the old data still references is never
     * overwritten. Returns the old name to new name map and the files created
     * (deleted again if the restore fails).
     */
    private fun moveStagedAttachments(
        stagingDir: File,
        attachmentDir: File,
    ): Pair<Map<String, String>, List<File>> {
        val staged = stagedAttachmentFiles(stagingDir)
        val mapping = mutableMapOf<String, String>()
        val moved = mutableListOf<File>()
        val taken = attachmentDir.listFiles()?.map { it.name }?.toMutableSet() ?: mutableSetOf()
        try {
            staged.keys.sorted().forEach { name ->
                val targetName = RestoreFiles.uniqueTargetName(name, taken)
                val source = staged.getValue(name)
                val target = File(attachmentDir, targetName)
                if (!source.renameTo(target)) {
                    source.copyTo(target, overwrite = false)
                    source.delete()
                }
                taken.add(targetName)
                mapping[name] = targetName
                moved.add(target)
            }
        } catch (e: Exception) {
            moved.forEach { it.delete() }
            throw e
        }
        return mapping to moved
    }

    private fun remapAttachmentPath(path: String, mapping: Map<String, String>): String {
        val file = File(path)
        val newName = mapping[file.name] ?: return path
        return File(file.parentFile, newName).absolutePath
    }

    private suspend fun importBackupBlocking(uri: Uri, passphrase: CharArray?): ImportResult {
        val stagingDir = File(appContext.cacheDir, "restore-${System.currentTimeMillis()}")
        val attachmentDir = File(appContext.filesDir, "attachments").apply { mkdirs() }
        val tempDir = File(appContext.cacheDir, "backup").apply { mkdirs() }
        val temp = File(tempDir, "import-${System.currentTimeMillis()}.tmp")
        var decryptedTemp: File? = null
        var oldTasks: List<TaskEntity> = emptyList()
        var movedFiles: List<File> = emptyList()
        var committed = false
        return try {
            appContext.contentResolver.openInputStream(uri)?.use { source ->
                temp.outputStream().use { sink ->
                    val buffer = ByteArray(16384)
                    var total = 0L
                    var read = source.read(buffer)
                    while (read >= 0) {
                        total += read
                        if (total > BackupLimits.MAX_BACKUP_BYTES) return ImportResult.INVALID
                        sink.write(buffer, 0, read)
                        read = source.read(buffer)
                    }
                }
            } ?: return ImportResult.INVALID
            // An encrypted backup is decrypted into a second temp file first;
            // everything after this point reads the plain ZIP or JSON.
            var payload = temp
            if (BackupCrypto.isEncrypted(temp)) {
                if (passphrase == null || passphrase.isEmpty()) return ImportResult.PASSPHRASE_REQUIRED
                val plain = File(tempDir, "import-${System.currentTimeMillis()}-plain.tmp")
                decryptedTemp = plain
                val decrypted = plain.outputStream().buffered().use { out ->
                    temp.inputStream().buffered().use { input ->
                        BackupCrypto.decrypt(input, out, passphrase)
                    }
                }
                if (!decrypted) return ImportResult.WRONG_PASSPHRASE
                payload = plain
            }
            val isZip = java.io.RandomAccessFile(payload, "r").use { raf ->
                raf.read() == 'P'.code && raf.read() == 'K'.code
            }
            val jsonText = if (isZip) {
                extractBackupZip(payload, stagingDir)
            } else {
                if (payload.length() > BackupLimits.MAX_JSON_BYTES) null else payload.readText(Charsets.UTF_8)
            }
            if (jsonText == null) return ImportResult.INVALID
            val root = JSONObject(jsonText)
            if (root.optString("app") != "tolist") return ImportResult.INVALID
            if (root.optInt("version", 0) != 1) return ImportResult.INVALID

            // Validate everything first. The staged files plus the files
            // already on disk are what the restored data may reference.
            val existingNames = attachmentDir.listFiles()
                ?.filter { it.isFile }
                ?.map { it.name }
                ?.toSet()
                ?: emptySet()
            val availableNames = stagedAttachmentFiles(stagingDir).keys + existingNames
            val validated = validateBackup(root, availableNames) ?: return ImportResult.INVALID

            oldTasks = core.tasksOnce()
            val oldAttachmentPaths = db.attachmentDao().observeAll().first().map { it.path } +
                oldTasks.map { it.attachmentPath }

            // Copy the staged files in under free names before touching the
            // database. Nothing old is overwritten or deleted yet.
            val (mapping, moved) = moveStagedAttachments(stagingDir, attachmentDir)
            movedFiles = moved
            val prepared = validated.copy(
                attachments = validated.attachments.map { it.copy(path = remapAttachmentPath(it.path, mapping)) },
            )

            db.withTransaction {
                db.subTaskDao().deleteAll()
                db.taskCompletionDao().deleteAll()
                db.taskReminderDao().deleteAll()
                db.habitLogDao().deleteAll()
                db.taskDao().deleteAll()
                db.habitDao().deleteAll()
                db.noteDao().deleteAll()
                db.focusSessionDao().deleteAll()
                db.templateDao().deleteAll()
                db.routineItemDao().deleteAll()
                db.categoryDao().deleteAll()
                prepared.categories.forEach { db.categoryDao().insert(it) }
                prepared.habits.forEach { db.habitDao().insert(it) }
                prepared.tasks.forEach { db.taskDao().insert(it) }
                prepared.subtasks.forEach { db.subTaskDao().insert(it) }
                prepared.taskCompletions.forEach { db.taskCompletionDao().insert(it) }
                prepared.taskReminders.forEach { db.taskReminderDao().insert(it) }
                prepared.attachments.forEach { db.attachmentDao().insert(it) }
                prepared.habitLogs.forEach { db.habitLogDao().insert(it) }
                prepared.notes.forEach { db.noteDao().insert(it) }
                prepared.focusSessions.forEach { db.focusSessionDao().insert(it) }
                prepared.templates.forEach { db.templateDao().insert(it) }
                prepared.routineItems.forEach { db.routineItemDao().insert(it) }
            }
            committed = true

            // Routine items were just replaced, so their seeding flags no
            // longer describe what is stored.
            core.clearRoutineSeedFlags()

            // The database now holds the restored data. Remove what only the
            // old data used, then rebuild reminders and calendar entries.
            try {
                val keptNames = RestoreFiles.referencedNames(prepared.attachments.map { it.path })
                val keptPaths = prepared.attachments.mapNotNull { attachment ->
                    try {
                        File(attachment.path).canonicalPath
                    } catch (e: Exception) {
                        null
                    }
                }.toSet()
                oldAttachmentPaths.distinct().forEach { path ->
                    val canonical = try {
                        File(path).canonicalPath
                    } catch (e: Exception) {
                        null
                    }
                    if (canonical == null || canonical !in keptPaths) core.deleteAttachmentFile(path)
                }
                attachmentDir.listFiles()
                    ?.filter { it.isFile && it.name !in keptNames }
                    ?.forEach { core.deleteAttachmentFile(it.path) }
                oldTasks.forEach { task ->
                    ReminderScheduler.cancelTask(appContext, task.id)
                    NotifHelper.cancelTaskNotification(appContext, task.id)
                    if (task.calendarEventId > 0L) CalendarSync.delete(appContext, task.calendarEventId)
                }
                ReminderScheduler.cancelFocus(appContext)
                NotifHelper.cancelAll(appContext)
                db.taskDao().getOpen().forEach { task ->
                    core.rescheduleTask(task.id)
                }
                core.refreshWidgets()
                core.tasksOnce().forEach { core.syncCalendarFor(it.id) }
            } catch (e: Exception) {
                // The restore itself succeeded. A cleanup miss only leaves an
                // orphan file or a stale system entry behind.
            }
            ImportResult.SUCCESS
        } catch (e: Exception) {
            if (!committed) {
                movedFiles.forEach { it.delete() }
                // Keep the reminders of the old data working.
                oldTasks.filter { !it.completed }.forEach { task ->
                    core.rescheduleTask(task.id)
                }
            }
            ImportResult.INVALID
        } finally {
            temp.delete()
            decryptedTemp?.delete()
            stagingDir.deleteRecursively()
        }
    }

    private fun validateBackup(root: JSONObject, availableAttachmentNames: Set<String>): PreparedBackup? {
        return try {
            fun requireDay(value: Long) {
                if (!BackupValidation.isValidDay(value)) throw IllegalArgumentException("date out of range")
            }
            // A category that is missing from the backup is not a reason to
            // reject the whole file: the task lands in the default category.
            fun mapCategoryRef(categoryId: Long, categoryIds: Set<Long>): Long =
                if (categoryId in categoryIds) categoryId else 0L

            val categoryIds = mutableSetOf<Long>()
            val categories = mutableListOf<CategoryEntity>()
            val categoriesJson = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until categoriesJson.length()) {
                val item = categoriesJson.getJSONObject(i)
                val id = item.getLong("id")
                val name = item.getString("name")
                if (id <= 0L || name.isBlank() || !categoryIds.add(id)) throw IllegalArgumentException("category")
                categories.add(
                    CategoryEntity(
                        id = id,
                        name = name,
                        colorHex = item.getLong("colorHex"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }

            val habitIds = mutableSetOf<Long>()
            val habits = mutableListOf<HabitEntity>()
            val habitsJson = root.optJSONArray("habits") ?: JSONArray()
            for (i in 0 until habitsJson.length()) {
                val item = habitsJson.getJSONObject(i)
                val id = item.getLong("id")
                val target = item.getInt("targetPerWeek")
                if (id <= 0L || !habitIds.add(id) || target !in 1..7) throw IllegalArgumentException("habit")
                habits.add(
                    HabitEntity(
                        id = id,
                        name = item.getString("name"),
                        colorHex = item.getLong("colorHex"),
                        targetPerWeek = target,
                        createdAtEpochMs = item.optLong("createdAtEpochMs"),
                    ),
                )
            }

            val taskIds = mutableSetOf<Long>()
            val tasks = mutableListOf<TaskEntity>()
            val tasksJson = root.optJSONArray("tasks") ?: JSONArray()
            for (i in 0 until tasksJson.length()) {
                val item = tasksJson.getJSONObject(i)
                val id = item.getLong("id")
                val title = item.getString("title")
                val categoryId = item.getLong("categoryId")
                val priority = item.getInt("priority")
                val dateDay = item.getLong("dateEpochDay")
                val timeMinutes = item.getInt("timeMinutes")
                val deadlineDay = item.getLong("deadlineEpochDay")
                val reminder = item.getInt("reminderMinutesBefore")
                val repeatType = item.getString("repeatType")
                val interval = item.getInt("repeatInterval")
                val weekdays = item.getInt("repeatWeekdays")
                if (id <= 0L || !taskIds.add(id) || title.isBlank()) throw IllegalArgumentException("task id/title")
                if (!BackupValidation.isValidPriority(priority)) throw IllegalArgumentException("priority")
                requireDay(dateDay)
                if (!BackupValidation.isValidTime(timeMinutes)) throw IllegalArgumentException("time")
                if (deadlineDay != -1L) requireDay(deadlineDay)
                if (!BackupValidation.isValidReminder(reminder)) throw IllegalArgumentException("reminder")
                if (!BackupValidation.isValidRepeatType(repeatType)) throw IllegalArgumentException("repeat type")
                if (!BackupValidation.isValidRepeatInterval(interval)) throw IllegalArgumentException("interval")
                if (!BackupValidation.isValidWeekdays(weekdays)) throw IllegalArgumentException("weekdays")
                val anchor = item.optInt("repeatAnchorDay")
                // Absent in an older backup, which holds no trashed rows.
                val deletedAt = item.optLong("deletedAtEpochMs")
                if (deletedAt < 0L) throw IllegalArgumentException("deleted at")
                tasks.add(
                    TaskEntity(
                        id = id,
                        title = title,
                        notes = item.optString("notes"),
                        categoryId = mapCategoryRef(categoryId, categoryIds),
                        priority = priority,
                        starred = item.optBoolean("starred"),
                        dateEpochDay = dateDay,
                        timeMinutes = timeMinutes,
                        deadlineEpochDay = deadlineDay,
                        reminderMinutesBefore = reminder,
                        repeatType = repeatType,
                        repeatInterval = interval,
                        repeatWeekdays = weekdays,
                        repeatAnchorDay = if (anchor in 1..31) anchor else 0,
                        completed = item.optBoolean("completed"),
                        completedAtEpochMs = item.optLong("completedAtEpochMs"),
                        createdAtEpochMs = item.optLong("createdAtEpochMs"),
                        updatedAtEpochMs = item.optLong("updatedAtEpochMs"),
                        sortOrder = item.optInt("sortOrder"),
                        deletedAtEpochMs = deletedAt,
                    ),
                )
            }

            val subtasks = mutableListOf<SubTaskEntity>()
            val subtasksJson = root.optJSONArray("subtasks") ?: JSONArray()
            for (i in 0 until subtasksJson.length()) {
                val item = subtasksJson.getJSONObject(i)
                val taskId = item.getLong("taskId")
                if (taskId !in taskIds) throw IllegalArgumentException("subtask parent")
                subtasks.add(
                    SubTaskEntity(
                        taskId = taskId,
                        title = item.getString("title"),
                        done = item.optBoolean("done"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }

            val taskCompletions = mutableListOf<TaskCompletionEntity>()
            val completionsJson = root.optJSONArray("taskCompletions") ?: JSONArray()
            for (i in 0 until completionsJson.length()) {
                val item = completionsJson.getJSONObject(i)
                val taskId = item.getLong("taskId")
                val day = item.getLong("dateEpochDay")
                if (taskId !in taskIds) throw IllegalArgumentException("completion parent")
                requireDay(day)
                taskCompletions.add(
                    TaskCompletionEntity(
                        taskId = taskId,
                        dateEpochDay = day,
                        completedAtEpochMs = item.optLong("completedAtEpochMs"),
                    ),
                )
            }

            // A task can hold several reminders. An older backup has no
            // array, so its single reminder on the task becomes the first row.
            val taskReminders = mutableListOf<TaskReminderEntity>()
            val seenReminders = mutableSetOf<Pair<Long, Int>>()
            if (root.has("taskReminders")) {
                val remindersJson = root.optJSONArray("taskReminders") ?: JSONArray()
                for (i in 0 until remindersJson.length()) {
                    val item = remindersJson.getJSONObject(i)
                    val taskId = item.getLong("taskId")
                    val minutes = item.getInt("minutesBefore")
                    if (taskId !in taskIds) throw IllegalArgumentException("reminder parent")
                    if (minutes < 0 || !BackupValidation.isValidReminder(minutes)) {
                        throw IllegalArgumentException("reminder minutes")
                    }
                    if (!seenReminders.add(taskId to minutes)) {
                        throw IllegalArgumentException("duplicate reminder")
                    }
                    taskReminders.add(TaskReminderEntity(taskId = taskId, minutesBefore = minutes))
                }
            } else {
                tasks.filter { it.reminderMinutesBefore >= 0 }.forEach { task ->
                    taskReminders.add(
                        TaskReminderEntity(taskId = task.id, minutesBefore = task.reminderMinutesBefore),
                    )
                }
            }

            val habitLogs = mutableListOf<HabitLogEntity>()
            val seenLogs = mutableSetOf<Pair<Long, Long>>()
            val habitLogsJson = root.optJSONArray("habitLogs") ?: JSONArray()
            for (i in 0 until habitLogsJson.length()) {
                val item = habitLogsJson.getJSONObject(i)
                val habitId = item.getLong("habitId")
                val day = item.getLong("dateEpochDay")
                if (habitId !in habitIds) throw IllegalArgumentException("log habit")
                requireDay(day)
                if (!seenLogs.add(habitId to day)) throw IllegalArgumentException("duplicate log")
                habitLogs.add(
                    HabitLogEntity(
                        habitId = habitId,
                        dateEpochDay = day,
                        done = item.optBoolean("done", true),
                    ),
                )
            }

            val noteIds = mutableSetOf<Long>()
            val notes = mutableListOf<NoteEntity>()
            val notesJson = root.optJSONArray("notes") ?: JSONArray()
            for (i in 0 until notesJson.length()) {
                val item = notesJson.getJSONObject(i)
                val id = item.getLong("id")
                if (id <= 0L || !noteIds.add(id)) throw IllegalArgumentException("note id")
                notes.add(
                    NoteEntity(
                        id = id,
                        title = item.getString("title"),
                        body = item.optString("body"),
                        pinned = item.optBoolean("pinned"),
                        colorHex = item.optLong("colorHex", 0xFFFFF3C4),
                        createdAtEpochMs = item.optLong("createdAtEpochMs"),
                        updatedAtEpochMs = item.optLong("updatedAtEpochMs"),
                    ),
                )
            }

            val focusSessions = mutableListOf<FocusSessionEntity>()
            val focusJson = root.optJSONArray("focusSessions") ?: JSONArray()
            for (i in 0 until focusJson.length()) {
                val item = focusJson.getJSONObject(i)
                val planned = item.getInt("plannedMinutes")
                val elapsed = item.getInt("elapsedSeconds")
                if (planned < 1 || elapsed < 0) throw IllegalArgumentException("focus session")
                focusSessions.add(
                    FocusSessionEntity(
                        label = item.optString("label"),
                        plannedMinutes = planned,
                        elapsedSeconds = elapsed,
                        startedAtEpochMs = item.optLong("startedAtEpochMs"),
                        finishedAtEpochMs = item.optLong("finishedAtEpochMs"),
                        completed = item.optBoolean("completed"),
                    ),
                )
            }

            val templateIds = mutableSetOf<Long>()
            val templates = mutableListOf<TemplateEntity>()
            val templatesJson = root.optJSONArray("templates") ?: JSONArray()
            for (i in 0 until templatesJson.length()) {
                val item = templatesJson.getJSONObject(i)
                val id = item.getLong("id")
                val priority = item.getInt("priority")
                val repeatType = item.getString("repeatType")
                val reminder = item.getInt("reminderMinutesBefore")
                val categoryId = item.getLong("categoryId")
                if (id <= 0L || !templateIds.add(id)) throw IllegalArgumentException("template id")
                if (!BackupValidation.isValidPriority(priority)) throw IllegalArgumentException("template priority")
                if (!BackupValidation.isValidRepeatType(repeatType)) throw IllegalArgumentException("template repeat")
                if (!BackupValidation.isValidReminder(reminder)) throw IllegalArgumentException("template reminder")
                templates.add(
                    TemplateEntity(
                        id = id,
                        title = item.getString("title"),
                        notes = item.optString("notes"),
                        categoryId = mapCategoryRef(categoryId, categoryIds),
                        priority = priority,
                        reminderMinutesBefore = reminder,
                        repeatType = repeatType,
                        repeatInterval = item.optInt("repeatInterval", 1),
                        repeatWeekdays = item.optInt("repeatWeekdays"),
                        subtaskTitles = item.optString("subtaskTitles"),
                    ),
                )
            }

            val routineItems = mutableListOf<RoutineItemEntity>()
            val seenRoutine = mutableSetOf<Triple<Long, String, String>>()
            val routineJson = root.optJSONArray("routineItems") ?: JSONArray()
            for (i in 0 until routineJson.length()) {
                val item = routineJson.getJSONObject(i)
                val day = item.getLong("dateEpochDay")
                val phase = item.getString("phase")
                val title = item.getString("title")
                if (phase !in BackupValidation.ROUTINE_PHASES) throw IllegalArgumentException("phase")
                requireDay(day)
                if (!seenRoutine.add(Triple(day, phase, title))) throw IllegalArgumentException("duplicate routine")
                routineItems.add(
                    RoutineItemEntity(
                        dateEpochDay = day,
                        phase = phase,
                        title = title,
                        done = item.optBoolean("done"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }

            val attachmentDir = File(appContext.filesDir, "attachments")
            val attachments = mutableListOf<TaskAttachmentEntity>()
            val attachmentsJson = root.optJSONArray("attachments") ?: JSONArray()
            for (i in 0 until attachmentsJson.length()) {
                val item = attachmentsJson.getJSONObject(i)
                val taskId = item.getLong("taskId")
                val path = item.getString("path")
                val kind = item.getString("kind")
                if (taskId !in taskIds) throw IllegalArgumentException("attachment parent")
                if (kind !in BackupValidation.ATTACHMENT_KINDS) throw IllegalArgumentException("attachment kind")
                if (!BackupValidation.isSafeAttachmentName(path)) throw IllegalArgumentException("attachment path")
                // A file is kept only when it exists on disk or was staged
                // from this backup. Everything else is dropped as before.
                if (path !in availableAttachmentNames) continue
                attachments.add(
                    TaskAttachmentEntity(
                        taskId = taskId,
                        path = File(attachmentDir, path).absolutePath,
                        kind = kind,
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }

            PreparedBackup(
                categories = categories,
                habits = habits,
                tasks = tasks,
                subtasks = subtasks,
                taskCompletions = taskCompletions,
                taskReminders = taskReminders,
                habitLogs = habitLogs,
                notes = notes,
                focusSessions = focusSessions,
                templates = templates,
                routineItems = routineItems,
                attachments = attachments,
            )
        } catch (e: Exception) {
            null
        }
    }
}
