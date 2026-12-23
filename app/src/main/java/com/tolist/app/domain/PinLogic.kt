package com.tolist.app.domain

/**
 * PIN lock timing. The lock is measured on the monotonic clock so changing
 * the device time cannot skip the wait, and the anchor lets the wait be
 * rebuilt after a reboot instead of disappearing.
 */
object PinLockLogic {
    /** Wrong attempts before any wait is applied. */
    const val FREE_ATTEMPTS = 4

    const val BASE_BACKOFF_MS: Long = 30_000L

    /** One hour, the longest wait a wrong PIN can cause. */
    const val MAX_BACKOFF_MS: Long = 60L * 60L * 1000L

    /** The wall clock may drift this much within one boot before it counts as a reboot. */
    const val BOOT_TOLERANCE_MS: Long = 2L * 60L * 1000L

    /** Wait after [failures] wrong attempts: none up to [FREE_ATTEMPTS], then 30 s per extra attempt, capped at [MAX_BACKOFF_MS]. */
    fun backoffMs(failures: Int): Long {
        if (failures <= FREE_ATTEMPTS) return 0L
        return (BASE_BACKOFF_MS * (failures - FREE_ATTEMPTS)).coerceAtMost(MAX_BACKOFF_MS)
    }

    /**
     * Milliseconds left on a lock that was saved as a monotonic [deadlineElapsedMs]
     * at [anchorElapsedMs] (with [anchorWallMs] as the wall time at that moment).
     *
     * While the boot anchor still matches, only the monotonic clock counts, so
     * moving the wall clock changes nothing. After a reboot (or a large clock
     * change) the wait is never shorter than what was left when it was saved,
     * and never longer than [MAX_BACKOFF_MS].
     */
    fun remainingMs(
        deadlineElapsedMs: Long,
        anchorElapsedMs: Long,
        nowElapsedMs: Long,
        anchorWallMs: Long,
        nowWallMs: Long,
    ): Long {
        if (deadlineElapsedMs <= 0L || anchorElapsedMs <= 0L) return 0L
        val savedBootWallMs = anchorWallMs - anchorElapsedMs
        val currentBootWallMs = nowWallMs - nowElapsedMs
        val sameBoot = kotlin.math.abs(currentBootWallMs - savedBootWallMs) <= BOOT_TOLERANCE_MS
        if (sameBoot) return (deadlineElapsedMs - nowElapsedMs).coerceAtLeast(0L)
        val remainingAtSave = (deadlineElapsedMs - anchorElapsedMs).coerceAtLeast(0L)
        val wallRemaining = (savedBootWallMs + deadlineElapsedMs - nowWallMs).coerceAtLeast(0L)
        return minOf(MAX_BACKOFF_MS, maxOf(remainingAtSave, wallRemaining))
    }
}

/**
 * Guards the forgot-PIN reset, which deletes every task, habit and note.
 * The word is typed by hand and the button waits out a countdown, so a
 * single accidental tap can never wipe the device.
 */
object ForgotPinLogic {
    /** Seconds the wipe button stays disabled after the dialog opens. */
    const val COUNTDOWN_SECONDS = 10

    /** True only for the confirmation word, ignoring case and outer spaces. */
    fun matchesWord(typed: String, requiredWord: String): Boolean =
        requiredWord.isNotBlank() && typed.trim().equals(requiredWord, ignoreCase = true)

    /** The wipe button is enabled only after the countdown and with the word typed. */
    fun canWipe(secondsLeft: Int, typed: String, requiredWord: String): Boolean =
        secondsLeft <= 0 && matchesWord(typed, requiredWord)
}

/** Decides whether a stored PIN hash is the old SHA-256 form and may be upgraded. */
object PinHashLogic {
    const val PBKDF2_PREFIX = "pbkdf2:"

    fun isLegacy(hash: String): Boolean = hash.isNotBlank() && !hash.startsWith(PBKDF2_PREFIX)

    /** True only when the PIN was just verified against a legacy hash. */
    fun shouldUpgrade(hash: String, matched: Boolean): Boolean = matched && isLegacy(hash)
}
