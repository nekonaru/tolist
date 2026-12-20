package com.tolist.app

import androidx.test.core.app.ApplicationProvider
import com.tolist.app.data.PreferencesRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.security.MessageDigest

/**
 * Covers the PIN hash formats the app must keep accepting: its own PBKDF2
 * hash and the legacy SHA-256 hash that is upgraded after a successful unlock.
 */
@RunWith(RobolectricTestRunner::class)
class PinHashingTest {
    private lateinit var preferences: PreferencesRepository

    @Before
    fun setUp() {
        preferences = PreferencesRepository(ApplicationProvider.getApplicationContext())
    }

    private fun legacySha256(pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(("tolist-pin:" + pin).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    @Test
    fun pbkdf2HashAcceptsThePinItWasMadeFrom() {
        val hash = preferences.hashPin("1234")
        assertTrue(hash.startsWith("pbkdf2:310000:"))
        assertTrue(preferences.checkPin("1234", hash))
    }

    @Test
    fun pbkdf2HashRejectsAWrongPin() {
        val hash = preferences.hashPin("1234")
        assertFalse(preferences.checkPin("1235", hash))
        assertFalse(preferences.checkPin("", hash))
    }

    @Test
    fun everyHashUsesAFreshSalt() {
        assertNotEquals(preferences.hashPin("1234"), preferences.hashPin("1234"))
    }

    @Test
    fun legacySha256HashStillUnlocks() {
        val legacy = legacySha256("4321")
        assertTrue(preferences.checkPin("4321", legacy))
        assertFalse(preferences.checkPin("1234", legacy))
    }

    @Test
    fun malformedHashIsRejected() {
        assertFalse(preferences.checkPin("1234", "pbkdf2:notanumber:aabb:ccdd"))
        assertFalse(preferences.checkPin("1234", "pbkdf2:310000:zzzz:ccdd"))
        assertFalse(preferences.checkPin("1234", "pbkdf2:310000:aabb"))
        assertFalse(preferences.checkPin("1234", ""))
    }
}
