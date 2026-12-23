package com.tolist.app.ui

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.tolist.app.R
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Completes tasks and offers Undo in the app snackbar. Both the completion and
 * the wait for the undo run on the repository's app scope, so leaving the tab
 * never commits the change before the undo can be chosen, and the undo puts
 * back the exact row that was completed: its date, completed state, subtasks
 * and completion history.
 */
class CompletionUndo(
    private val repo: ToListRepository,
    private val snackbar: SnackbarHostState,
    private val context: Context,
) {
    fun complete(tasks: List<TaskEntity>) {
        if (tasks.isEmpty()) return
        val message = if (tasks.size == 1) {
            context.getString(R.string.task_completed_message)
        } else {
            context.getString(R.string.tasks_completed_message, tasks.size)
        }
        val undoLabel = context.getString(R.string.undo_word)
        repo.appScope.launch {
            val snapshots = if (tasks.size == 1) {
                listOfNotNull(repo.setTaskCompleted(tasks[0], true))
            } else {
                repo.bulkComplete(tasks)
            }
            if (snapshots.isEmpty()) return@launch
            // The timeout keeps the undo from waiting forever when the host
            // leaves the screen (lock, editor) and the snackbar is never
            // dismissed.
            val result = withTimeoutOrNull(20_000L) {
                snackbar.showSnackbar(
                    message = message,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
            }
            if (result == SnackbarResult.ActionPerformed) {
                withContext(NonCancellable) { repo.undoCompletion(snapshots) }
            }
        }
    }
}
