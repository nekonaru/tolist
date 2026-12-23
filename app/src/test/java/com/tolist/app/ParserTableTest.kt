package com.tolist.app

import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.SmartOptions
import com.tolist.app.domain.SmartParser
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * A wide table of mixed Indonesian and English sentences. Every non-null
 * expectation of a row is checked, so a row pins only the fields it cares
 * about. Rows cover the behavior before and after the parser audit.
 */
class ParserTableTest {
    private data class Case(
        val input: String,
        val today: LocalDate = DEFAULT_TODAY,
        val title: String? = null,
        val date: LocalDate? = null,
        val time: Int? = null,
        val reminder: Int? = null,
        val category: String? = null,
        val priority: Int? = null,
        val repeat: String? = null,
        val interval: Int? = null,
        val weekdays: Int? = null,
        val options: SmartOptions = SmartOptions(),
    )

    @Test
    fun parserTable() {
        for (case in cases) {
            val parsed = SmartParser.parse(case.input, case.today, case.options)
            case.title?.let { assertEquals("title of '${case.input}'", it, parsed.title) }
            case.date?.let { assertEquals("date of '${case.input}'", it.toEpochDay(), parsed.dateEpochDay) }
            case.time?.let { assertEquals("time of '${case.input}'", it, parsed.timeMinutes) }
            case.reminder?.let { assertEquals("reminder of '${case.input}'", it, parsed.reminderMinutesBefore) }
            case.category?.let { assertEquals("category of '${case.input}'", it, parsed.categoryName) }
            case.priority?.let { assertEquals("priority of '${case.input}'", it, parsed.priority) }
            case.repeat?.let { assertEquals("repeat of '${case.input}'", it, parsed.repeatType) }
            case.interval?.let { assertEquals("interval of '${case.input}'", it, parsed.repeatInterval) }
            case.weekdays?.let { assertEquals("weekdays of '${case.input}'", it, parsed.repeatWeekdays) }
        }
    }

    private fun mask(vararg days: DayOfWeek): Int =
        days.fold(0) { acc, day -> acc or RepeatLogic.weekdayBit(day) }

    private val cases: List<Case> = listOf(
        // Plain titles and the default date.
        Case("Beli susu", title = "Beli susu", date = DEFAULT_TODAY, time = -1),
        Case("Buy milk", title = "Buy milk", time = -1),

        // Category, priority and reminder.
        Case(
            "Rapat tim jam 7 malam @Kerja #penting",
            title = "Rapat tim", time = 19 * 60, category = "Kerja", priority = 2,
        ),
        Case(
            "Dentist tomorrow 9 am @Health #urgent",
            title = "Dentist", date = DEFAULT_TODAY.plusDays(1), time = 9 * 60,
            category = "Health", priority = 3,
        ),
        Case(
            "Kirim laporan besok ingatkan 30 menit sebelum",
            title = "Kirim laporan", date = DEFAULT_TODAY.plusDays(1), reminder = 30,
        ),
        Case("Rapat besok ingatkan 2 jam", title = "Rapat", date = DEFAULT_TODAY.plusDays(1), reminder = 120),
        Case("Task @rumah #urgent", title = "Task", category = "rumah", priority = 3),
        Case("Fix bug #penting", title = "Fix bug", priority = 2),

        // Explicit dates.
        Case("Olahraga setiap senin rabu jumat", title = "Olahraga", repeat = "CUSTOM", weekdays = mask(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)),
        Case("Bayar tagihan 12/02/2026 9:30 pm", title = "Bayar tagihan", date = LocalDate.of(2026, 2, 12), time = 21 * 60 + 30),
        Case("Laporan 2026-02-12", title = "Laporan", date = LocalDate.of(2026, 2, 12)),
        Case("Meeting 5/2/2026", title = "Meeting", date = LocalDate.of(2026, 2, 5)),
        Case("Event 12 february 2026", title = "Event", date = LocalDate.of(2026, 2, 12)),

        // Relative days.
        Case("Besok belanja", title = "belanja", date = DEFAULT_TODAY.plusDays(1)),
        Case("Lusa meeting", title = "meeting", date = DEFAULT_TODAY.plusDays(2)),
        Case("Today standup", title = "standup", date = DEFAULT_TODAY),
        Case("Hari ini olahraga", title = "olahraga", date = DEFAULT_TODAY),
        Case("Next week review", title = "review", date = DEFAULT_TODAY.plusWeeks(1)),
        Case("Minggu depan libur", title = "libur", date = DEFAULT_TODAY.plusWeeks(1)),

        // Weekdays.
        Case("Senin rapat", title = "rapat", date = DEFAULT_TODAY),
        Case("Rabu call", title = "call", date = LocalDate.of(2026, 1, 7)),
        Case("friday party", title = "party", date = LocalDate.of(2026, 1, 9)),
        Case("jumat depan makan", title = "makan", date = LocalDate.of(2026, 1, 9)),
        Case("senin depan rapat", title = "rapat", date = LocalDate.of(2026, 1, 12)),
        Case("next friday demo", title = "demo", date = LocalDate.of(2026, 1, 9)),

        // Amounts relative to today.
        Case("3 hari lagi bayar", title = "bayar", date = DEFAULT_TODAY.plusDays(3)),
        Case("2 minggu lagi liburan", title = "liburan", date = DEFAULT_TODAY.plusWeeks(2)),
        Case("1 bulan lagi ulang tahun", title = "ulang tahun", date = DEFAULT_TODAY.plusMonths(1)),
        Case("in 5 days report", title = "report", date = DEFAULT_TODAY.plusDays(5)),
        Case("in 2 weeks review", title = "review", date = DEFAULT_TODAY.plusWeeks(2)),

        // Dates without a year pick the nearest upcoming date.
        Case("25 desember natal", title = "natal", date = LocalDate.of(2026, 12, 25)),
        Case("5 januari meeting", title = "meeting", date = LocalDate.of(2026, 1, 5)),
        Case("1 maret gaji", title = "gaji", date = LocalDate.of(2026, 3, 1)),
        Case("25 desember natal", today = LocalDate.of(2026, 12, 30), date = LocalDate.of(2027, 12, 25)),
        Case("5 januari meeting", today = LocalDate.of(2026, 1, 6), date = LocalDate.of(2027, 1, 5)),

        // Hours with a suffix.
        Case("jam 10 siang", time = 10 * 60),
        Case("jam 11 siang", time = 11 * 60),
        Case("jam 1 malam", time = 1 * 60),
        Case("jam 3 malam", time = 3 * 60),
        Case("jam 12 siang", time = 12 * 60),
        Case("jam 12 malam", time = 0),
        Case("jam 7 malam", time = 19 * 60),
        Case("jam 7 pagi", time = 7 * 60),
        Case("jam 10 pagi", time = 10 * 60),
        Case("jam 3 sore", time = 15 * 60),
        Case("jam 14", time = 14 * 60),

        // Other time shapes.
        Case("Meeting at 14:30", title = "Meeting", time = 14 * 60 + 30),
        Case("Dinner 8 pm", title = "Dinner", time = 20 * 60),
        Case("Kelas 9 am", title = "Kelas", time = 9 * 60),
        Case("12:30 lunch", title = "lunch", time = 12 * 60 + 30),
        Case("jam 7.30 malam", time = 19 * 60 + 30),
        Case("meeting at 7.30", title = "meeting", time = 7 * 60 + 30),
        Case("call 7.30 pm", title = "call", time = 19 * 60 + 30),

        // Dotted numbers that are not times stay in the title.
        Case("upgrade versi 2.10", title = "upgrade versi 2.10", time = -1),
        Case("beli gula 1.50 kg", title = "beli gula 1.50 kg", time = -1),

        // Repeats.
        Case("setiap minggu bersih rumah", title = "bersih rumah", repeat = "WEEKLY"),
        Case("setiap hari minggu gereja", title = "gereja", repeat = "CUSTOM", weekdays = mask(DayOfWeek.SUNDAY)),
        Case("setiap minggu dan senin olahraga", title = "olahraga", repeat = "CUSTOM", weekdays = mask(DayOfWeek.SUNDAY, DayOfWeek.MONDAY)),
        Case("setiap hari minum obat", title = "minum obat", repeat = "DAILY"),
        Case("setiap 3 hari cek tanaman", title = "cek tanaman", repeat = "DAILY", interval = 3),
        Case("every 2 weeks report", title = "report", repeat = "WEEKLY", interval = 2),
        Case("setiap 2 bulan ganti sikat", title = "ganti sikat", repeat = "MONTHLY", interval = 2),
        Case("tiap tahun ulang tahun", title = "ulang tahun", repeat = "YEARLY"),
        Case("weekly review", title = "review", repeat = "WEEKLY"),
        Case("daily journal", title = "journal", repeat = "DAILY"),
        Case("monthly report", title = "report", repeat = "MONTHLY"),

        // Text the parser must not damage.
        Case("Email budi@example.com besok", title = "Email budi@example.com", date = DEFAULT_TODAY.plusDays(1), category = ""),
        Case("bayar invoice #12 besok", title = "bayar invoice #12", date = DEFAULT_TODAY.plusDays(1)),

        // Options switch off one reader at a time.
        Case("Beli susu besok", title = "Beli susu besok", date = DEFAULT_TODAY, options = SmartOptions(dates = false)),
        Case("Task #urgent", title = "Task #urgent", priority = 1, options = SmartOptions(priority = false)),
    )

    private companion object {
        val DEFAULT_TODAY: LocalDate = LocalDate.of(2026, 1, 5)
    }
}
