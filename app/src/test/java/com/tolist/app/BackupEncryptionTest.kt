package com.tolist.app

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.data.ImportResult
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListDatabase
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.BackupCrypto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Round trips the real backup code through the optional passphrase encryption. */
@RunWith(RobolectricTestRunner::class)
class BackupEncryptionTest {
    private lateinit var context: Context
    private lateinit var repository: ToListRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        resetDatabaseSingleton()
        repository = ToListRepository(context)
    }

    @After
    fun tearDown() {
        resetDatabaseSingleton()
    }

    private fun resetDatabaseSingleton() {
        val field = ToListDatabase::class.java.getDeclaredField("instance")
        field.isAccessible = true
        (field.get(null) as? ToListDatabase)?.close()
        field.set(null, null)
    }

    private fun registerBackup(uri: Uri, file: java.io.File) {
        shadowOf(context.contentResolver).registerInputStream(uri, file.inputStream())
    }

    @Test
    fun encryptedExportImportsWithItsPassphrase() = runTest {
        val db = repository.database()
        val taskId = db.taskDao().insert(TaskEntity(title = "Secret plan", dateEpochDay = 20_000))

        val backup = repository.exportBackupFile("open sesame".toCharArray())
        assertEquals("tlst", backup.extension)
        assertTrue(BackupCrypto.isEncrypted(backup))

        db.taskDao().deleteAll()
        assertTrue(db.taskDao().observeAll().first().isEmpty())

        val uri = Uri.parse("content://com.tolist.app.test/encrypted")
        registerBackup(uri, backup)
        assertEquals(ImportResult.SUCCESS, repository.importBackup(uri, "open sesame".toCharArray()))

        val restored = db.taskDao().getById(taskId)
        assertNotNull(restored)
        assertEquals("Secret plan", restored!!.title)
    }

    @Test
    fun wrongPassphraseChangesNothing() = runTest {
        val db = repository.database()
        db.taskDao().insert(TaskEntity(title = "In the backup", dateEpochDay = 20_000))
        val backup = repository.exportBackupFile("right passphrase".toCharArray())
        db.taskDao().insert(TaskEntity(title = "Added later", dateEpochDay = 20_001))
        val countBefore = db.taskDao().observeAll().first().size

        val uri = Uri.parse("content://com.tolist.app.test/wrong-pass")
        registerBackup(uri, backup)
        assertEquals(ImportResult.WRONG_PASSPHRASE, repository.importBackup(uri, "wrong passphrase".toCharArray()))

        val tasks = db.taskDao().observeAll().first()
        assertEquals(countBefore, tasks.size)
        assertTrue(tasks.any { it.title == "Added later" })
        assertTrue(tasks.any { it.title == "In the backup" })
    }

    @Test
    fun encryptedImportWithoutPassphraseAsksForIt() = runTest {
        val taskId = repository.database().taskDao().insert(TaskEntity(title = "Keep me", dateEpochDay = 20_000))
        val backup = repository.exportBackupFile("some passphrase".toCharArray())
        val uri = Uri.parse("content://com.tolist.app.test/no-pass")
        registerBackup(uri, backup)

        assertEquals(ImportResult.PASSPHRASE_REQUIRED, repository.importBackup(uri, null))

        // The Boolean entry point keeps its old contract and changes nothing.
        registerBackup(uri, backup)
        assertFalse(repository.importBackup(uri))
        assertNotNull(repository.database().taskDao().getById(taskId))
        assertNull(repository.database().taskDao().getById(taskId + 1))
    }
}
