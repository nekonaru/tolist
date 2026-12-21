package com.tolist.app

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tolist.app.data.RepositoryProvider
import com.tolist.app.reminder.ReminderIntents
import com.tolist.app.ui.ToListApp
import com.tolist.app.ui.isDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle

/** Time the splash stays before handing over, and its fade duration. */
private const val SPLASH_HOLD_MS = 650L
private const val SPLASH_EXIT_MS = 280

class MainActivity : ComponentActivity() {
    private val repo by lazy { RepositoryProvider.get(applicationContext) }

    private var pendingTaskId by mutableStateOf(0L)
    private var pendingAction by mutableStateOf<String?>(null)
    private var pendingFocus by mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.tolist.app.data.LanguagePrefs.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        // One lifecycle aware collector drives both the system bar style and
        // the secure window flag, instead of two collectors on the same flow.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repo.settings.collect { settings ->
                    val systemDark = resources.configuration.uiMode and
                        Configuration.UI_MODE_NIGHT_MASK ==
                        Configuration.UI_MODE_NIGHT_YES
                    applySystemBarStyle(isDarkTheme(settings.darkMode, systemDark))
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
            repo.cleanupOrphanedAttachments()
            com.tolist.app.widget.WidgetUpdater.refreshFromTasks(
                applicationContext,
                repo.tasks.first(),
            )
        }
        setContent {
            var showSplash by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(true) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(SPLASH_HOLD_MS)
                showSplash = false
            }
            androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
                // Splash sits above the app until it fades out.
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
                androidx.compose.animation.AnimatedVisibility(
                    visible = showSplash,
                    exit = androidx.compose.animation.fadeOut(
                        androidx.compose.animation.core.tween(SPLASH_EXIT_MS),
                    ) + androidx.compose.animation.scaleOut(
                        targetScale = 1.04f,
                        animationSpec = androidx.compose.animation.core.tween(SPLASH_EXIT_MS),
                    ),
                ) {
                    com.tolist.app.ui.SplashScreen()
                }
            }
        }
    }

    /**
     * Status bar icon colour must follow the app theme, not only the system
     * mode, otherwise a forced dark theme keeps dark icons on a dark header.
     */
    private fun applySystemBarStyle(dark: Boolean) {
        val style = if (dark) {
            androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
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
