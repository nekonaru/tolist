package com.tolist.app

import com.tolist.app.data.AppSettings
import com.tolist.app.domain.BiometricUnlockLogic
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The lock screen only offers biometrics when the PIN fallback exists, the
 * device is ready, the setting is on and the PIN is not in backoff.
 */
class BiometricUnlockTest {
    @Test
    fun offersWhenEveryConditionIsMet() {
        assertTrue(
            BiometricUnlockLogic.canOffer(
                hasPin = true,
                available = true,
                enabled = true,
                pinLocked = false,
            ),
        )
    }

    @Test
    fun neverOffersWithoutAPin() {
        assertFalse(
            BiometricUnlockLogic.canOffer(
                hasPin = false,
                available = true,
                enabled = true,
                pinLocked = false,
            ),
        )
    }

    @Test
    fun neverOffersWithoutHardwareOrEnrollment() {
        assertFalse(
            BiometricUnlockLogic.canOffer(
                hasPin = true,
                available = false,
                enabled = true,
                pinLocked = false,
            ),
        )
    }

    @Test
    fun respectsTheSetting() {
        assertFalse(
            BiometricUnlockLogic.canOffer(
                hasPin = true,
                available = true,
                enabled = false,
                pinLocked = false,
            ),
        )
    }

    @Test
    fun hidesDuringPinBackoff() {
        assertFalse(
            BiometricUnlockLogic.canOffer(
                hasPin = true,
                available = true,
                enabled = true,
                pinLocked = true,
            ),
        )
    }

    @Test
    fun biometricUnlockDefaultsOn() {
        assertTrue(AppSettings().biometricUnlock)
    }
}
