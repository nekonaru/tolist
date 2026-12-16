package com.tolist.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tolist.app.data.ToListRepository
import com.tolist.app.reminder.ReminderIntents
import com.tolist.app.ui.ToListApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle

class MainActivity : ComponentActivity() {
    private val repo by lazy { ToListRepository(applicationContext) }

    private var pendingTaskId by mutableStateOf(0L)
    private var pendingAction by mutableStateOf<String?>(null)
    private var pendingFocus by mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.tolist.app.data.LanguagePrefs.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                repo.settings.collect { settings ->
                    if (settings.pinHash.isNotBlank()) {
                        window.setFlags(
                            WindowManager.LayoutParams.FLAG_SECURE,
                            WindowManager.LayoutParams.FLAG_SECURE,
                        )
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            }
        }
        lifecycleScope.launch(Dispatchers.IO) {
            repo.initSeed()
            com.tolist.app.widget.WidgetUpdater.refreshFromTasks(
                applicationContext,
                repo.tasks.first(),
            )
        }
        setContent {
            ToListApp(
                repo = repo,
                pendingTaskId = pendingTaskId,
                pendingAction = pendingAction,
                pendingFocus = pendingFocus,
                onConsumePending = {
                    pendingTaskId = 0L
                    pendingAction = null
                    pendingFocus = false
                    intent?.removeExtra(ReminderIntents.EXTRA_TASK_ID)
                    intent?.removeExtra("shortcut_action")
                    intent?.removeExtra("open_focus")
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        pendingTaskId = intent.getLongExtra(ReminderIntents.EXTRA_TASK_ID, 0L)
        pendingAction = intent.getStringExtra("shortcut_action")
        pendingFocus = intent.getBooleanExtra("open_focus", false)
    }
}
