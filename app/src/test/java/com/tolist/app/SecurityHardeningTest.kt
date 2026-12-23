package com.tolist.app

import com.tolist.app.domain.BackupPassphraseLogic
import com.tolist.app.domain.CalendarLogic
import com.tolist.app.domain.ForgotPinLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules behind the forgot-PIN wipe, export passphrases and calendar choice. */
class SecurityHardeningTest {
    @Test
    fun forgotPinWordMustMatchExactly() {
        assertTrue(ForgotPinLogic.matchesWord("DELETE", "DELETE"))
        assertTrue(ForgotPinLogic.matchesWord("  delete  ", "DELETE"))
        assertTrue(ForgotPinLogic.matchesWord("hapus", "HAPUS"))
        assertFalse(ForgotPinLogic.matchesWord("DELET", "DELETE"))
        assertFalse(ForgotPinLogic.matchesWord("DELETE NOW", "DELETE"))
        assertFalse(ForgotPinLogic.matchesWord("", "DELETE"))
    }

    @Test
    fun forgotPinWipeWaitsForCountdownAndWord() {
        assertFalse(ForgotPinLogic.canWipe(10, "DELETE", "DELETE"))
        assertFalse(ForgotPinLogic.canWipe(1, "DELETE", "DELETE"))
        assertFalse(ForgotPinLogic.canWipe(0, "delete all", "DELETE"))
        assertTrue(ForgotPinLogic.canWipe(0, "DELETE", "DELETE"))
        assertTrue(ForgotPinLogic.canWipe(-1, "hapus", "HAPUS"))
    }

    @Test
    fun forgotPinCountdownIsTenSeconds() {
        assertEquals(10, ForgotPinLogic.COUNTDOWN_SECONDS)
    }

    @Test
    fun exportPassphraseNeedsEightCharacters() {
        assertFalse(BackupPassphraseLogic.isAcceptable("1234567"))
        assertTrue(BackupPassphraseLogic.isAcceptable("12345678"))
        assertEquals(
            BackupPassphraseLogic.Strength.TOO_SHORT,
            BackupPassphraseLogic.strength("short"),
        )
    }

    @Test
    fun exportPassphraseStrengthGrowsWithLengthAndVariety() {
        assertEquals(
            BackupPassphraseLogic.Strength.WEAK,
            BackupPassphraseLogic.strength("abcdefgh"),
        )
        assertEquals(
            BackupPassphraseLogic.Strength.FAIR,
            BackupPassphraseLogic.strength("abcdefghijkl"),
        )
        assertEquals(
            BackupPassphraseLogic.Strength.FAIR,
            BackupPassphraseLogic.strength("Abcdefg1"),
        )
        assertEquals(
            BackupPassphraseLogic.Strength.STRONG,
            BackupPassphraseLogic.strength("Abcdefgh1234"),
        )
    }

    @Test
    fun preferredCalendarIsUsedWhileItIsWritable() {
        val rows = listOf(
            CalendarLogic.CalendarRow(3L, 700),
            CalendarLogic.CalendarRow(9L, 500),
        )
        assertEquals(9L, CalendarLogic.chooseCalendarId(9L, rows))
    }

    @Test
    fun staleOrReadOnlyCalendarFallsBackToTheFirstWritable() {
        val rows = listOf(
            CalendarLogic.CalendarRow(3L, 700),
            CalendarLogic.CalendarRow(9L, 500),
            CalendarLogic.CalendarRow(12L, 200),
        )
        assertEquals(3L, CalendarLogic.chooseCalendarId(12L, rows))
        assertEquals(3L, CalendarLogic.chooseCalendarId(99L, rows))
        assertEquals(0L, CalendarLogic.chooseCalendarId(99L, emptyList()))
    }

    @Test
    fun readOnlyCalendarsAreNotListed() {
        val rows = listOf(
            CalendarLogic.CalendarRow(3L, 700),
            CalendarLogic.CalendarRow(12L, 200),
            CalendarLogic.CalendarRow(0L, 700),
        )
        assertEquals(listOf(3L), CalendarLogic.writableCalendars(rows).map { it.id })
    }
}
