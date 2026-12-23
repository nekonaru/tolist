package com.tolist.app

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.tolist.app.data.RepositoryProvider
import com.tolist.app.domain.ShareText
import com.tolist.app.reminder.ReminderIntents
import com.tolist.app.ui.ToListApp
import com.tolist.app.ui.isDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle

/** Time the splash stays before handing over, and its fade duration. */
private const val SPLASH_HOLD_MS = 650L
private const val SPLASH_EXIT_MS = 280

/**
 * Hosts the Compose app. It is a FragmentActivity because the biometric
 * prompt on older Android versions shows its dialog through the support
 * fragment manager.
 */
class MainActivity : FragmentActivity() {
    private val repo by lazy { RepositoryProvider.get(applicationContext) }

    private var pendingTaskId by mutableStateOf(0L)
    private var pendingAction by mutableStateOf<String?>(null)
    private var pendingFocus by mutableStateOf(false)
    private var pendingShareText by mutableStateOf("")

    /** Last PIN state seen here, so widgets refresh only when it changes. */
    private var lastPinSet: Boolean? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.tolist.app.data.LanguagePrefs.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        // The PIN mirror is plain preferences, readable synchronously, so the
        // window is secure on the first frame instead of after DataStore loads.
        applySecureWindow(com.tolist.app.data.PinState.isSet(applicationContext))
        // One lifecycle aware collector drives the system bar style, the
        // secure window flag and the widget refresh on a PIN change.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repo.settings.collect { settings ->
                    val systemDark = resources.configuration.uiMode and
                        Configuration.UI_MODE_NIGHT_MASK ==
                        Configuration.UI_MODE_NIGHT_YES
                    applySystemBarStyle(isDarkTheme(settings.darkMode, systemDark))
                    val pinSet = settings.pinHash.isNotBlank()
                    com.tolist.app.data.PinState.update(applicationContext, pinSet)
                    applySecureWindow(pinSet)
                    if (lastPinSet != null && lastPinSet != pinSet) {
                        // Setting or removing a PIN changes what widgets may
                        // show, so they are refreshed right away.
                        lifecycleScope.launch(Dispatchers.IO) {
                            com.tolist.app.widget.WidgetUpdater.refreshFromTasks(
                                applicationContext,
                                repo.openTasksOnce(),
                                pinSet,
                            )
                            com.tolist.app.widget.WidgetUpdater.updateAll(applicationContext)
                        }
                    }
                    lastPinSet = pinSet
                }
            }
        }
        lifecycleScope.launch(Dispatchers.IO) {
            repo.initSeed()
            // Trash rows past their 30 days go first, so the orphan cleanup
            // below sees exactly the files the remaining rows still use.
            repo.purgeExpiredTrash()
            repo.cleanupOrphanedAttachments()
            repo.cleanupBackupCache()
            val pinSet = repo.prefs.current().pinHash.isNotBlank()
            com.tolist.app.widget.WidgetUpdater.refreshFromTasks(
                applicationContext,
                repo.openTasksOnce(),
                pinSet,
            )
            com.tolist.app.widget.WidgetUpdater.updateAll(applicationContext)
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
                    pendingShareText = pendingShareText,
                    onConsumePending = {
                        pendingTaskId = 0L
                        pendingAction = null
                        pendingFocus = false
                        pendingShareText = ""
                        intent?.removeExtra(ReminderIntents.EXTRA_TASK_ID)
                        intent?.removeExtra("shortcut_action")
                        intent?.removeExtra("open_focus")
                        intent?.removeExtra(Intent.EXTRA_TEXT)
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

    /** Blocks screenshots and the app switcher preview while a PIN is set. */
    private fun applySecureWindow(secure: Boolean) {
        if (secure) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE,
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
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
        // A text share becomes a quick add draft. Any other intent clears it,
        // like the extras above default to their empty values.
        pendingShareText = if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            ShareText.extract(intent.getStringExtra(Intent.EXTRA_TEXT))
        } else {
            ""
        }
    }
}
