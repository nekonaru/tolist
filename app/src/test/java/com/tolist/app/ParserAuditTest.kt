package com.tolist.app

import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.SmartOptions
import com.tolist.app.domain.SmartParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Focused regressions for the parser audit: hour suffixes, "minggu" as week
 * or Sunday, and text that the parser used to damage.
 */
class ParserAuditTest {
    private val today = LocalDate.of(2026, 1, 5)

    private fun parse(text: String, options: SmartOptions = SmartOptions()) =
        SmartParser.parse(text, today, options)

    @Test
    fun siangKeepsDaytimeHours() {
        assertEquals(10 * 60, parse("jam 10 siang").timeMinutes)
        assertEquals(11 * 60, parse("jam 11 siang").timeMinutes)
        assertEquals(12 * 60, parse("jam 12 siang").timeMinutes)
    }

    @Test
    fun malamWrapsToNight() {
        assertEquals(1 * 60, parse("jam 1 malam").timeMinutes)
        assertEquals(3 * 60, parse("jam 3 malam").timeMinutes)
        assertEquals(19 * 60, parse("jam 7 malam").timeMinutes)
        assertEquals(0, parse("jam 12 malam").timeMinutes)
    }

    @Test
    fun pagiStaysMorning() {
        assertEquals(7 * 60, parse("jam 7 pagi").timeMinutes)
        assertEquals(0, parse("jam 12 pagi").timeMinutes)
    }

    @Test
    fun soreAddsTwelveForAfternoonHours() {
        assertEquals(15 * 60, parse("jam 3 sore").timeMinutes)
        assertEquals(16 * 60, parse("jam 4 sore").timeMinutes)
    }

    @Test
    fun twentyFourHourInputIsUntouched() {
        assertEquals(14 * 60, parse("jam 14").timeMinutes)
        assertEquals(14 * 60 + 30, parse("at 14:30").timeMinutes)
    }

    @Test
    fun setiapMingguIsWeekly() {
        val parsed = parse("bersih rumah setiap minggu")
        assertEquals("WEEKLY", parsed.repeatType)
        assertEquals("bersih rumah", parsed.title)
    }

    @Test
    fun setiapHariMingguIsCustomSunday() {
        val parsed = parse("gereja setiap hari minggu")
        assertEquals("CUSTOM", parsed.repeatType)
        assertEquals(RepeatLogic.weekdayBit(DayOfWeek.SUNDAY), parsed.repeatWeekdays)
    }

    @Test
    fun mingguWithAnotherWeekdayStaysCustom() {
        val parsed = parse("olahraga setiap minggu dan senin")
        assertEquals("CUSTOM", parsed.repeatType)
        assertEquals(
            RepeatLogic.weekdayBit(DayOfWeek.SUNDAY) or RepeatLogic.weekdayBit(DayOfWeek.MONDAY),
            parsed.repeatWeekdays,
        )
    }

    @Test
    fun setiapHariIsDaily() {
        assertEquals("DAILY", parse("minum obat setiap hari").repeatType)
    }

    @Test
    fun categoryIgnoresEmailAddresses() {
        val parsed = parse("Email budi@example.com besok")
        assertEquals("", parsed.categoryName)
        assertTrue(parsed.title.contains("budi@example.com"))
    }

    @Test
    fun categoryStillReadsStandaloneAt() {
        val parsed = parse("Task @rumah")
        assertEquals("rumah", parsed.categoryName)
        assertEquals("Task", parsed.title)
    }

    @Test
    fun dottedNumberIsNotATimeWithoutContext() {
        val version = parse("upgrade versi 2.10")
        assertEquals(-1, version.timeMinutes)
        assertEquals("upgrade versi 2.10", version.title)

        val weight = parse("beli gula 1.50 kg")
        assertEquals(-1, weight.timeMinutes)
        assertEquals("beli gula 1.50 kg", weight.title)
    }

    @Test
    fun dottedTimeStillWorksWithContext() {
        assertEquals(19 * 60 + 30, parse("jam 7.30 malam").timeMinutes)
        assertEquals(7 * 60 + 30, parse("meeting at 7.30").timeMinutes)
        assertEquals(19 * 60 + 30, parse("call 7.30 pm").timeMinutes)
    }

    @Test
    fun unknownHashNumberStaysInTitle() {
        val parsed = parse("bayar invoice #12 besok")
        assertEquals("bayar invoice #12", parsed.title)
        assertEquals(today.plusDays(1).toEpochDay(), parsed.dateEpochDay)
    }

    @Test
    fun relativeAmountsParse() {
        assertEquals(today.plusDays(3).toEpochDay(), parse("3 hari lagi bayar").dateEpochDay)
        assertEquals(today.plusWeeks(2).toEpochDay(), parse("in 2 weeks review").dateEpochDay)
    }

    @Test
    fun dateWithoutYearPicksNearestUpcoming() {
        assertEquals(LocalDate.of(2026, 12, 25).toEpochDay(), parse("25 desember natal").dateEpochDay)
        val later = SmartParser.parse("25 desember natal", LocalDate.of(2026, 12, 30))
        assertEquals(LocalDate.of(2027, 12, 25).toEpochDay(), later.dateEpochDay)
    }

    @Test
    fun weekdayDepanIsStrictlyFuture() {
        assertEquals(LocalDate.of(2026, 1, 9).toEpochDay(), parse("jumat depan makan").dateEpochDay)
        assertEquals(LocalDate.of(2026, 1, 12).toEpochDay(), parse("senin depan rapat").dateEpochDay)
    }

    @Test
    fun repeatIntervalFromText() {
        val every3Days = parse("cek tanaman setiap 3 hari")
        assertEquals("DAILY", every3Days.repeatType)
        assertEquals(3, every3Days.repeatInterval)

        val every2Weeks = parse("report every 2 weeks")
        assertEquals("WEEKLY", every2Weeks.repeatType)
        assertEquals(2, every2Weeks.repeatInterval)
    }
}
