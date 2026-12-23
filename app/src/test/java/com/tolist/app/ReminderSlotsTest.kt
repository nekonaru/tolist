package com.tolist.app

import com.tolist.app.domain.ReminderSlots
import com.tolist.app.domain.ReminderTime
import com.tolist.app.domain.SnoozePresets
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** The pure slot rules behind multiple reminders: request codes and triggers. */
class ReminderSlotsTest {
    private val day = LocalDate.of(2026, 3, 10).toEpochDay()

    @Test
    fun everySlotOfEveryTaskHasItsOwnRequestCode() {
        val codes = (1L..50L).flatMap { taskId ->
            (0 until ReminderSlots.MAX).map { slot -> ReminderSlots.requestCode(taskId, slot) }
        }
        assertEquals(codes.size, codes.distinct().size)
    }

    @Test
    fun slotZeroKeepsTheCodeOfTheOldSingleReminder() {
        // An alarm scheduled by an older version is replaced, not left behind.
        assertEquals(ReminderSlots.legacyRequestCode(42L), ReminderSlots.requestCode(42L, 0))
    }

    @Test
    fun normalizedDropsNegativesAndDuplicatesAndSorts() {
        assertEquals(listOf(0, 10, 60), ReminderSlots.normalized(listOf(60, -1, 10, 0, 10)))
    }

    @Test
    fun normalizedKeepsAtMostTheSlotLimit() {
        val many = (1..20).toList()
        assertEquals(ReminderSlots.MAX, ReminderSlots.normalized(many).size)
    }

    @Test
    fun aLongerOffsetFiresEarlier() {
        // Slot order is the offset order, and a larger offset is an earlier
        // trigger for the same task time.
        val taskTime = LocalDateTime.of(2026, 3, 10, 10, 0)
        val offsets = ReminderSlots.normalized(listOf(1440, 0, 30, 10))
        val triggers = offsets.map { taskTime.minusMinutes(it.toLong()) }
        assertEquals(triggers.sortedDescending(), triggers)
    }
}

/** The pure snooze preset calculation: ten minutes, one hour, tomorrow at 09:00. */
class SnoozePresetsTest {
    private val now = LocalDateTime.of(2026, 3, 10, 22, 30)

    @Test
    fun tenMinutesAndOneHourAreRelativeToNow() {
        assertEquals(now.plusMinutes(10), SnoozePresets.trigger(SnoozePresets.Preset.TEN_MINUTES, now))
        assertEquals(now.plusHours(1), SnoozePresets.trigger(SnoozePresets.Preset.ONE_HOUR, now))
    }

    @Test
    fun tomorrowMorningIsNineOnTheNextDay() {
        assertEquals(
            LocalDateTime.of(2026, 3, 11, 9, 0),
            SnoozePresets.trigger(SnoozePresets.Preset.TOMORROW_MORNING, now),
        )
    }

    @Test
    fun tomorrowMorningBeforeNineStillWaitsADay() {
        assertEquals(
            LocalDateTime.of(2026, 3, 11, 9, 0),
            SnoozePresets.trigger(
                SnoozePresets.Preset.TOMORROW_MORNING,
                LocalDateTime.of(2026, 3, 10, 8, 0),
            ),
        )
    }

    @Test
    fun justAfterMidnightMeansTheNextDayToo() {
        assertEquals(
            LocalDateTime.of(2026, 3, 12, 9, 0),
            SnoozePresets.trigger(
                SnoozePresets.Preset.TOMORROW_MORNING,
                LocalDateTime.of(2026, 3, 11, 0, 5),
            ),
        )
    }

    @Test
    fun epochMillisMatchTheZone() {
        val zone = ZoneId.of("Asia/Jakarta")
        val nowMs = LocalDateTime.of(2026, 3, 10, 22, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(
            LocalDateTime.of(2026, 3, 11, 9, 0).atZone(zone).toInstant().toEpochMilli(),
            SnoozePresets.triggerMs(SnoozePresets.Preset.TOMORROW_MORNING, nowMs, zone),
        )
    }
}
