package com.tolist.app.domain

/**
 * When the lock screen may offer biometric unlock. A PIN must stay set
 * because it is the fallback, and the PIN backoff hides biometrics just as
 * the platform lock screen does after too many attempts.
 */
object BiometricUnlockLogic {
    fun canOffer(
        hasPin: Boolean,
        available: Boolean,
        enabled: Boolean,
        pinLocked: Boolean,
    ): Boolean = hasPin && available && enabled && !pinLocked
}
