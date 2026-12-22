package com.tolist.app.domain

/**
 * Coalesces a burst of widget refreshes into one. The first caller wins and
 * holds the slot until it calls [end]; callers that arrive meanwhile only mark
 * the slot dirty, and [end] reports that one more pass is needed so their
 * change is never left out.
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
}
