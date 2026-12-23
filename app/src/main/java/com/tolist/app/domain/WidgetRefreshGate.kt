package com.tolist.app.domain

/**
 * Coalesces a burst of widget refreshes into one. The first caller wins and
 * holds the slot until it calls [end]; callers that arrive meanwhile only mark
 * the slot dirty, and [end] reports that one more pass is needed so their
 * change is never left out.
 *
 * A refresh runs in a coroutine that can be cancelled (the app scope is
 * cleared, the process goes away), and a cancellation skips the rest of the
 * loop. [abort] is the release for that path: it frees the slot and reports
 * whether a dirty change still needs one more pass, so the gate can never
 * stay stuck at running.
 */
class WidgetRefreshGate {
    private val lock = Any()
    private var running = false
    private var dirty = false

    /** True when this caller owns the refresh and must call [end] afterwards. */
    fun begin(): Boolean = synchronized(lock) {
        if (running) {
            dirty = true
            false
        } else {
            running = true
            dirty = false
            true
        }
    }

    /** True when a caller arrived during the refresh, so it must run again. */
    fun end(): Boolean = synchronized(lock) {
        if (dirty) {
            dirty = false
            true
        } else {
            running = false
            false
        }
    }

    /**
     * Releases the slot after a cancelled pass. True when a caller arrived
     * during it, so one more pass is still owed.
     */
    fun abort(): Boolean = synchronized(lock) {
        val owed = dirty
        dirty = false
        running = false
        owed
    }

    /** True while a caller owns the refresh. Only for tests and diagnostics. */
    fun isRunning(): Boolean = synchronized(lock) { running }
}
