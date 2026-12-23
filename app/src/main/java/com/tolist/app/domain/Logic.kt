package com.tolist.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object RepeatLogic {
    fun weekdayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

    /**
     * Day of month a new repeating task is anchored to. Zero for no repeat
     * and custom weekdays, where a month anchor means nothing.
     */
    fun startAnchor(repeatType: String, date: LocalDate): Int = when (repeatType) {
        "DAILY", "WEEKLY", "MONTHLY", "YEARLY" -> date.dayOfMonth
        else -> 0
    }

    /**
     * Day of month a monthly or yearly series is pinned to. A stored anchor
     * wins; without one (tasks saved by an older version) the day of the
     * given date is used.
     */
    private fun anchorFor(start: LocalDate, anchorDay: Int): Int =
        if (anchorDay in 1..31) anchorDay else start.dayOfMonth

    private fun anchored(date: LocalDate, anchor: Int): LocalDate =
        date.withDayOfMonth(anchor.coerceAtMost(date.lengthOfMonth()))

    fun nextOccurrence(
        current: LocalDate,
        repeatType: String,
        interval: Int,
        anchorDay: Int = 0,
    ): LocalDate? {
        val step = interval.coerceAtLeast(1)
        return addSteps(current, repeatType, step.toLong(), anchorDay)
    }

    /**
     * The next date of a repeating task that was just completed on [current].
     *
     * The result is always at least one step after [current]. When the task is
     * overdue the result is also never before [today], so completing
     * yesterday's daily task keeps today's occurrence instead of jumping to
     * tomorrow. The step is computed from the date distance instead of
     * walking one day at a time, so an ancient task moves to the future no
     * matter how far behind it is.
     *
     * [anchorDay] keeps a monthly series on its start day: a task created on
     * Jan 31 gives Feb 28, then Mar 31, instead of Feb 28 and then Mar 28.
     * Yearly repeats keep the leap day for the same reason.
     *
     * Returns null only when there is nothing to reschedule: no repeat, or a
     * custom repeat with no weekday selected.
     */
    fun nextAfterCompletion(
        current: LocalDate,
        today: LocalDate,
        repeatType: String,
        interval: Int,
        weekdaysBitmask: Int = 0,
        anchorDay: Int = 0,
    ): LocalDate? {
        val step = interval.coerceAtLeast(1)
        // The first date the next occurrence may fall on: today for an
        // overdue task (its occurrence today is still due), else the day
        // after the one just completed.
        val floor = if (current.isBefore(today)) today else current.plusDays(1)
        if (repeatType == "CUSTOM") {
            if (weekdaysBitmask == 0) return null
            var cursor = maxOf(current.plusDays(1), floor)
            var guard = 0
            while (weekdaysBitmask and weekdayBit(cursor.dayOfWeek) == 0) {
                cursor = cursor.plusDays(1)
                guard++
                if (guard > 370) return null
            }
            return cursor
        }
        if (repeatType == "NONE") return null
        var steps = stepsBetween(current, floor, repeatType).coerceAtLeast(0L) / step
        var candidate = addSteps(current, repeatType, steps * step, anchorDay) ?: return null
        // Month and year arithmetic clamps (Jan 31 plus one month is Feb 28),
        // so adjust one step at a time until the date really reaches the floor.
        var guard = 0
        while (candidate.isBefore(floor) && guard < 200) {
            steps++
            candidate = addSteps(current, repeatType, steps * step, anchorDay) ?: return null
            guard++
        }
        // And never skip an occurrence when the estimate landed too far.
        guard = 0
        while (steps > 0L && guard < 200) {
            val previous = addSteps(current, repeatType, (steps - 1L) * step, anchorDay) ?: break
            if (previous.isBefore(floor)) break
            steps--
            candidate = previous
            guard++
        }
        return candidate
    }

    private fun addSteps(start: LocalDate, repeatType: String, steps: Long, anchorDay: Int): LocalDate? = try {
        val anchor = anchorFor(start, anchorDay)
        when (repeatType) {
            "DAILY" -> start.plusDays(steps)
            "WEEKLY" -> start.plusWeeks(steps)
            // Every step is measured from the anchored day, never from the
            // previous (possibly clamped) result.
            "MONTHLY" -> anchored(anchored(start, anchor).plusMonths(steps), anchor)
            "YEARLY" -> anchored(anchored(start, anchor).plusYears(steps), anchor)
            else -> null
        }
    } catch (e: java.time.DateTimeException) {
        // Only a date outside the representable range can fail, which no
        // stored task can reach.
        null
    }

    private fun stepsBetween(from: LocalDate, to: LocalDate, repeatType: String): Long = when (repeatType) {
        "DAILY" -> ChronoUnit.DAYS.between(from, to)
        "WEEKLY" -> ChronoUnit.WEEKS.between(from, to)
        "MONTHLY" -> ChronoUnit.MONTHS.between(from, to)
        "YEARLY" -> ChronoUnit.YEARS.between(from, to)
        else -> 0L
    }

    fun expand(
        start: LocalDate,
        repeatType: String,
        interval: Int,
        weekdaysBitmask: Int,
        fromInclusive: LocalDate,
        toInclusive: LocalDate,
        anchorDay: Int = 0,
    ): List<LocalDate> {
        if (toInclusive.isBefore(fromInclusive)) return emptyList()
        return when (repeatType) {
            "NONE" -> if (!start.isBefore(fromInclusive) && !start.isAfter(toInclusive)) {
                listOf(start)
            } else {
                emptyList()
            }
            "CUSTOM" -> {
                val result = mutableListOf<LocalDate>()
                var cursor = maxOf(start, fromInclusive)
                var guard = 0
                while (!cursor.isAfter(toInclusive) && guard < 4000) {
                    if (weekdaysBitmask and weekdayBit(cursor.dayOfWeek) != 0) result.add(cursor)
                    cursor = cursor.plusDays(1)
                    guard++
                }
                result
            }
            else -> {
                val step = interval.coerceAtLeast(1)
                val result = mutableListOf<LocalDate>()
                var index = 0L
                var guard = 0
                while (guard < 100000) {
                    // Every occurrence comes from the start date, so a month
                    // without the anchor day does not shift the rest.
                    val occurrence = addSteps(start, repeatType, index * step, anchorDay) ?: break
                    if (occurrence.isAfter(toInclusive)) break
                    if (!occurrence.isBefore(fromInclusive)) result.add(occurrence)
                    index++
                    guard++
                }
                result
            }
        }
    }
}

/**
 * Today list ordering. The list sorts by completion, then time, then the
 * manual order a drag writes to sortOrder, then id. A sortOrder of 0 means
 * "never reordered", so it sorts after every manual rank instead of jumping
 * to the top.
 */
object TaskOrder {
    fun timeRank(timeMinutes: Int): Int = if (timeMinutes < 0) Int.MAX_VALUE else timeMinutes

    fun manualRank(sortOrder: Int): Int = if (sortOrder <= 0) Int.MAX_VALUE else sortOrder

    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from == to || from !in list.indices || to !in list.indices) return list
        val result = list.toMutableList()
        result.add(to, result.removeAt(from))
        return result
    }

    /**
     * Walks a vertical drag [offsetPx] across the rows of [order] starting at
     * [fromIndex] and returns the index the dragged row now covers plus the
     * offset left over inside that row.
     */
    fun dragTarget(order: List<Long>, fromIndex: Int, offsetPx: Float, heightPx: Map<Long, Int>): Pair<Int, Float> {
        if (fromIndex !in order.indices) return fromIndex to offsetPx
        var index = fromIndex
        var offset = offsetPx
        var guard = 0
        while (guard++ <= order.size) {
            val step = when {
                offset > 0f && index < order.lastIndex -> heightPx[order[index + 1]] ?: 0
                offset < 0f && index > 0 -> heightPx[order[index - 1]] ?: 0
                else -> 0
            }
            if (step <= 0 || kotlin.math.abs(offset) <= step / 2f) break
            if (offset > 0f) {
                index++
                offset -= step
            } else {
                index--
                offset += step
            }
        }
        return index to offset
    }
}

/**
 * Rules shared by the global search screen: a query only searches from two
 * characters on, and matching ignores case and surrounding spaces.
 */
object SearchLogic {
    const val MIN_QUERY_LENGTH = 2

    fun normalize(query: String): String = query.trim()

    fun isActive(query: String): Boolean = normalize(query).length >= MIN_QUERY_LENGTH

    fun matches(text: String, query: String): Boolean {
        val clean = normalize(query)
        return clean.isNotEmpty() && text.contains(clean, ignoreCase = true)
    }
}

object HabitLogic {
    /** Monday of the week [day] belongs to. */
    private fun weekStartOf(day: LocalDate): LocalDate =
        day.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /**
     * Current streak. A habit with a full week target counts consecutive done
     * days, with yesterday as a grace day. A habit whose target is fewer than
     * seven days counts consecutive weeks that reached the target, and the
     * week in progress only breaks the streak once it is over, since it can
     * still reach the target.
     */
    fun streak(doneDays: Set<LocalDate>, today: LocalDate, targetPerWeek: Int = 7): Int {
        if (targetPerWeek in 1..6) return weekStreak(doneDays, today, targetPerWeek)
        var cursor = when {
            doneDays.contains(today) -> today
            doneDays.contains(today.minusDays(1)) -> today.minusDays(1)
            else -> return 0
        }
        var count = 0
        while (doneDays.contains(cursor)) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }

    /** Consecutive weeks that reached [targetPerWeek], newest week first. */
    fun weekStreak(doneDays: Set<LocalDate>, today: LocalDate, targetPerWeek: Int): Int {
        if (targetPerWeek <= 0) return 0
        var weekStart = weekStartOf(today)
        var weeks = 0
        // The current week is still running: it counts once it is reached, but
        // a short count today does not end the streak.
        if (countInWeek(doneDays, weekStart) >= targetPerWeek) weeks++
        weekStart = weekStart.minusWeeks(1)
        var guard = 0
        while (countInWeek(doneDays, weekStart) >= targetPerWeek && guard < 10000) {
            weeks++
            weekStart = weekStart.minusWeeks(1)
            guard++
        }
        return weeks
    }

    /** Longest run of consecutive weeks that reached [targetPerWeek]. */
    fun bestWeekStreak(doneDays: Set<LocalDate>, targetPerWeek: Int): Int {
        if (targetPerWeek <= 0 || doneDays.isEmpty()) return 0
        var cursor = weekStartOf(doneDays.min())
        val last = weekStartOf(doneDays.max())
        var best = 0
        var run = 0
        var guard = 0
        while (!cursor.isAfter(last) && guard < 10000) {
            if (countInWeek(doneDays, cursor) >= targetPerWeek) {
                run++
                if (run > best) best = run
            } else {
                run = 0
            }
            cursor = cursor.plusWeeks(1)
            guard++
        }
        return best
    }

    fun countInWeek(doneDays: Set<LocalDate>, weekStart: LocalDate): Int {
        val weekEnd = weekStart.plusDays(6)
        return doneDays.count { !it.isBefore(weekStart) && !it.isAfter(weekEnd) }
    }

    /** Longest run of consecutive done days in the whole history. */
    fun bestStreak(doneDays: Set<LocalDate>): Int {
        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for (day in doneDays.sorted()) {
            run = if (previous != null && previous.plusDays(1) == day) run + 1 else 1
            if (run > best) best = run
            previous = day
        }
        return best
    }
}

data class NoteChecklistItem(
    val lineIndex: Int,
    val text: String,
    val done: Boolean,
)

/**
 * Reads markdown style checklist lines ("- [ ] text", "- [x] text") from a
 * note body and flips a single line without touching the rest of the text.
 */
object NoteChecklist {
    private val pattern = Regex("""^\s*-\s*\[( |x|X)]\s+(.+)$""")

    fun parse(body: String): List<NoteChecklistItem> =
        body.split("\n").mapIndexedNotNull { index, line ->
            val match = pattern.matchEntire(line) ?: return@mapIndexedNotNull null
            NoteChecklistItem(
                lineIndex = index,
                text = match.groupValues[2].trim(),
                done = match.groupValues[1].equals("x", ignoreCase = true),
            )
        }

    fun toggle(body: String, lineIndex: Int): String {
        val lines = body.split("\n").toMutableList()
        val line = lines.getOrNull(lineIndex) ?: return body
        val match = pattern.matchEntire(line) ?: return body
        val open = line.indexOf('[', match.range.first)
        val close = line.indexOf(']', open + 1)
        if (open < 0 || close < 0) return body
        val marker = if (match.groupValues[1].equals("x", ignoreCase = true)) " " else "x"
        lines[lineIndex] = line.substring(0, open + 1) + marker + line.substring(close)
        return lines.joinToString("\n")
    }
}

data class SmartOptions(
    val dates: Boolean = true,
    val times: Boolean = true,
    val categories: Boolean = true,
    val priority: Boolean = true,
    val repeat: Boolean = true,
)

data class ParsedTask(
    val title: String,
    val dateEpochDay: Long,
    val timeMinutes: Int = -1,
    val reminderMinutesBefore: Int = -1,
    val categoryName: String = "",
    val priority: Int = 1,
    val repeatType: String = "NONE",
    val repeatInterval: Int = 1,
    val repeatWeekdays: Int = 0,
) : java.io.Serializable

object SmartParser {
    private val weekdayNames = mapOf(
        "senin" to DayOfWeek.MONDAY,
        "monday" to DayOfWeek.MONDAY,
        "selasa" to DayOfWeek.TUESDAY,
        "tuesday" to DayOfWeek.TUESDAY,
        "rabu" to DayOfWeek.WEDNESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY,
        "kamis" to DayOfWeek.THURSDAY,
        "thursday" to DayOfWeek.THURSDAY,
        "jumat" to DayOfWeek.FRIDAY,
        "friday" to DayOfWeek.FRIDAY,
        "sabtu" to DayOfWeek.SATURDAY,
        "saturday" to DayOfWeek.SATURDAY,
        "minggu" to DayOfWeek.SUNDAY,
        "sunday" to DayOfWeek.SUNDAY,
    )

    private const val weekdayAlt =
        "senin|selasa|rabu|kamis|jumat|sabtu|minggu|monday|tuesday|wednesday|thursday|friday|saturday|sunday"

    private val monthNames = mapOf(
        "januari" to 1, "january" to 1, "jan" to 1,
        "februari" to 2, "february" to 2, "feb" to 2,
        "maret" to 3, "march" to 3, "mar" to 3,
        "april" to 4, "apr" to 4,
        "mei" to 5, "may" to 5,
        "juni" to 6, "june" to 6, "jun" to 6,
        "juli" to 7, "july" to 7, "jul" to 7,
        "agustus" to 8, "august" to 8, "aug" to 8,
        "september" to 9, "sept" to 9, "sep" to 9,
        "oktober" to 10, "october" to 10, "oct" to 10,
        "november" to 11, "nov" to 11,
        "desember" to 12, "december" to 12, "dec" to 12,
    )

    fun parse(rawInput: String, today: LocalDate, options: SmartOptions = SmartOptions()): ParsedTask {
        var text = rawInput.trim()
        var date: LocalDate? = null
        var timeMinutes = -1
        var reminderMinutes = -1
        var categoryName = ""
        var priority = 1
        var repeatType = "NONE"
        var repeatInterval = 1
        var repeatWeekdays = 0

        if (options.categories) {
            // A leading letter, digit, underscore or dot means the @ belongs
            // to an email address or a word, not to a category.
            Regex("""(?<![\p{L}\p{N}_.])@([\p{L}\p{N}_-]+)""").find(text)?.let { match ->
                categoryName = match.groupValues[1]
                text = removeRange(text, match.range)
            }
        }

        if (options.priority) {
            Regex("""#\s*(urgent|darurat|penting|high|prioritas|tinggi)\b""", RegexOption.IGNORE_CASE)
                .find(text)?.let { match ->
                    val word = match.groupValues[1].lowercase()
                    priority = if (word == "urgent" || word == "darurat") 3 else 2
                    text = removeRange(text, match.range)
                }
        }

        val reminderRegex = Regex(
            """(?i)\b(?:ingatkan|remind(?:er)?(?:\s+me)?)\s+(?:dalam\s+)?(\d+)\s*(menit|jam|hari|minutes?|hours?|days?)\b""",
        )
        reminderRegex.find(text)?.let { match ->
            val amount = match.groupValues[1].toIntOrNull()
            reminderMinutes = if (amount == null) -1 else toMinutes(amount, match.groupValues[2])
            text = removeRange(text, match.range)
        }
        if (reminderMinutes < 0) {
            Regex("""(?i)\b(\d+)\s*(menit|jam|hari|minutes?|hours?|days?)\s+sebelum\b""")
                .find(text)?.let { match ->
                    val amount = match.groupValues[1].toIntOrNull()
                    reminderMinutes = if (amount == null) -1 else toMinutes(amount, match.groupValues[2])
                    text = removeRange(text, match.range)
                }
        }
        if (reminderMinutes >= 0) {
            text = Regex("""(?i)\b(?:sebelum|before)\b""").replace(text, " ")
        }

        if (options.repeat) {
            // "setiap 3 hari", "every 2 weeks": an amount before the unit.
            Regex("""(?i)\b(?:setiap|tiap|every)\s+(\d+)\s*(hari|minggu|bulan|tahun|days?|weeks?|months?|years?)\b""")
                .find(text)?.let { match ->
                    val amount = match.groupValues[1].toIntOrNull()
                    val type = when (match.groupValues[2].lowercase()) {
                        "hari", "day", "days" -> "DAILY"
                        "minggu", "week", "weeks" -> "WEEKLY"
                        "bulan", "month", "months" -> "MONTHLY"
                        else -> "YEARLY"
                    }
                    if (amount != null && amount > 0) {
                        repeatType = type
                        repeatInterval = amount.coerceAtMost(99)
                        text = removeRange(text, match.range)
                    }
                }
        }

        val customRegex = Regex(
            """(?i)\b(?:setiap|tiap|every)\s+(?:(hari|day)\s+)?((?:$weekdayAlt)(?:\s*,\s*(?:$weekdayAlt)|\s+(?:dan|and)\s+(?:$weekdayAlt)|\s+(?:$weekdayAlt))*)""",
        )
        if (repeatType == "NONE" && options.repeat) {
            customRegex.find(text)?.let { match ->
                val words = Regex(weekdayAlt, RegexOption.IGNORE_CASE)
                    .findAll(match.groupValues[2])
                    .map { it.value.lowercase() }
                    .toList()
                // "setiap minggu" means every week, not every Sunday. A
                // leading "hari" ("setiap hari minggu") or another weekday
                // next to it keeps the custom reading.
                val weekOnly = match.groupValues[1].isBlank() && words == listOf("minggu")
                if (!weekOnly) {
                    var bitmask = 0
                    words.forEach { bitmask = bitmask or RepeatLogic.weekdayBit(weekdayNames.getValue(it)) }
                    if (bitmask != 0) {
                        repeatType = "CUSTOM"
                        repeatWeekdays = bitmask
                        text = removeRange(text, match.range)
                    }
                }
            }
        }

        if (repeatType == "NONE" && options.repeat) {
            val simpleRepeats = listOf(
                "DAILY" to Regex("""(?i)\b(?:setiap|tiap|every)\s+(hari|day|pagi|malam)\b|\b(?:daily|harian)\b"""),
                "WEEKLY" to Regex("""(?i)\b(?:setiap|tiap|every)\s+minggu\b|\b(?:every\s+week|weekly|mingguan)\b"""),
                "MONTHLY" to Regex("""(?i)\b(?:setiap|tiap|every)\s+bulan\b|\b(?:every\s+month|monthly|bulanan)\b"""),
                "YEARLY" to Regex("""(?i)\b(?:setiap|tiap|every)\s+tahun\b|\b(?:every\s+year|yearly|tahunan)\b"""),
            )
            for ((type, regex) in simpleRepeats) {
                val match = regex.find(text)
                if (match != null) {
                    repeatType = type
                    text = removeRange(text, match.range)
                    break
                }
            }
        }

        if (options.dates) {
            Regex("""\b(\d{4})-(\d{2})-(\d{2})\b""").find(text)?.let { match ->
                date = safeDate(
                    match.groupValues[1].toIntOrNull() ?: 0,
                    match.groupValues[2].toIntOrNull() ?: 0,
                    match.groupValues[3].toIntOrNull() ?: 0,
                )
                if (date != null) text = removeRange(text, match.range)
            }
        }

        if (date == null && options.dates) {
            Regex("""\b(\d{1,2})[/-](\d{1,2})[/-](\d{4})\b""").find(text)?.let { match ->
                date = safeDate(
                    match.groupValues[3].toIntOrNull() ?: 0,
                    match.groupValues[2].toIntOrNull() ?: 0,
                    match.groupValues[1].toIntOrNull() ?: 0,
                )
                if (date != null) text = removeRange(text, match.range)
            }
        }

        if (date == null && options.dates) {
            val monthAlt = monthNames.keys.joinToString("|")
            Regex("""(?i)\b(\d{1,2})\s+($monthAlt)\s+(\d{4})\b""").find(text)?.let { match ->
                val month = monthNames[match.groupValues[2].lowercase()]
                if (month != null) {
                    date = safeDate(
                        match.groupValues[3].toIntOrNull() ?: 0,
                        month,
                        match.groupValues[1].toIntOrNull() ?: 0,
                    )
                    if (date != null) text = removeRange(text, match.range)
                }
            }
        }

        if (date == null && options.dates) {
            val monthAlt = monthNames.keys.joinToString("|")
            // "25 desember" without a year: take the nearest upcoming one.
            Regex("""(?i)\b(\d{1,2})\s+($monthAlt)\b""").find(text)?.let { match ->
                val month = monthNames[match.groupValues[2].lowercase()]
                val day = match.groupValues[1].toIntOrNull() ?: 0
                if (month != null && day in 1..31) {
                    var candidate = safeDate(today.year, month, day)
                    if (candidate == null) candidate = safeDate(today.year + 1, month, day)
                    if (candidate != null && candidate.isBefore(today)) candidate = safeDate(today.year + 1, month, day)
                    if (candidate != null) {
                        date = candidate
                        text = removeRange(text, match.range)
                    }
                }
            }
        }

        if (date == null && options.dates) {
            // "3 hari lagi", "in 2 weeks": an amount counted from today.
            val amountRegexes = listOf(
                Regex("""(?i)\b(\d+)\s*(hari|minggu|bulan|tahun|days?|weeks?|months?|years?)\s+lagi\b"""),
                Regex("""(?i)\bin\s+(\d+)\s*(days?|weeks?|months?|years?)\b"""),
            )
            for (regex in amountRegexes) {
                if (date != null) break
                val match = regex.find(text) ?: continue
                val value = addAmount(today, match.groupValues[1].toIntOrNull() ?: 0, match.groupValues[2])
                if (value != null) {
                    date = value
                    text = removeRange(text, match.range)
                }
            }
        }

        if (date == null && options.dates) {
            val relatives = listOf(
                Regex("""(?i)\bminggu\s+depan\b""") to today.plusWeeks(1),
                Regex("""(?i)\bnext\s+week\b""") to today.plusWeeks(1),
                Regex("""(?i)\blusa\b""") to today.plusDays(2),
                Regex("""(?i)\bbesok\b""") to today.plusDays(1),
                Regex("""(?i)\btomorrow\b""") to today.plusDays(1),
                Regex("""(?i)\bhari\s+ini\b""") to today,
                Regex("""(?i)\btoday\b""") to today,
            )
            for ((regex, value) in relatives) {
                val match = regex.find(text)
                if (match != null) {
                    date = value
                    text = removeRange(text, match.range)
                    break
                }
            }
        }

        if (date == null && options.dates) {
            // "jumat depan", "next friday": the next such weekday, never today.
            val aheadRegexes = listOf(
                Regex("""(?i)\b($weekdayAlt)\s+depan\b"""),
                Regex("""(?i)\bnext\s+($weekdayAlt)\b"""),
            )
            for (regex in aheadRegexes) {
                if (date != null) break
                val match = regex.find(text) ?: continue
                val target = weekdayNames.getValue(match.groupValues[1].lowercase())
                var offset = (target.value - today.dayOfWeek.value + 7) % 7
                if (offset == 0) offset = 7
                date = today.plusDays(offset.toLong())
                text = removeRange(text, match.range)
            }
        }

        if (date == null && options.dates) {
            Regex("""(?i)\b($weekdayAlt)\b""").find(text)?.let { match ->
                val target = weekdayNames.getValue(match.groupValues[1].lowercase())
                var offset = (target.value - today.dayOfWeek.value + 7) % 7
                if (offset == 0 && repeatType == "NONE") offset = 0
                date = today.plusDays(offset.toLong())
                text = removeRange(text, match.range)
            }
        }

        timeMinutes = if (options.times) {
            extractTime(text)?.let { found ->
                text = removeRange(text, found.range)
                found.minutes
            } ?: -1
        } else {
            -1
        }

        val title = text.replace(Regex("""\s+"""), " ").trim().trim('-', ',', '.', ' ')
        return ParsedTask(
            title = title.ifBlank { rawInput.trim() },
            dateEpochDay = (date ?: today).toEpochDay(),
            timeMinutes = timeMinutes,
            reminderMinutesBefore = reminderMinutes,
            categoryName = categoryName,
            priority = priority,
            repeatType = repeatType,
            repeatInterval = repeatInterval,
            repeatWeekdays = repeatWeekdays,
        )
    }

    private data class TimeHit(val minutes: Int, val range: IntRange)

    private fun extractTime(text: String): TimeHit? {
        // "HH:mm" is always a time.
        Regex("""(?i)\b(?:jam|pukul|at)?\s*(\d{1,2}):(\d{2})\s*(pagi|siang|sore|malam|am|pm)?\b""")
            .find(text)?.let { match ->
                val converted = convertTime(
                    match.groupValues[1].toIntOrNull() ?: -1,
                    match.groupValues[2].toIntOrNull() ?: -1,
                    match.groupValues[3],
                )
                if (converted >= 0) return TimeHit(converted, match.range)
            }
        // "H.mm" is a time only with a clock word before it or a suffix after,
        // so version numbers and weights keep their dots.
        Regex("""(?i)\b(?:jam|pukul|at)\s*(\d{1,2})\.(\d{2})\s*(pagi|siang|sore|malam|am|pm)?\b""")
            .find(text)?.let { match ->
                val converted = convertTime(
                    match.groupValues[1].toIntOrNull() ?: -1,
                    match.groupValues[2].toIntOrNull() ?: -1,
                    match.groupValues[3],
                )
                if (converted >= 0) return TimeHit(converted, match.range)
            }
        Regex("""(?i)\b(\d{1,2})\.(\d{2})\s*(pagi|siang|sore|malam|am|pm)\b""")
            .find(text)?.let { match ->
                val converted = convertTime(
                    match.groupValues[1].toIntOrNull() ?: -1,
                    match.groupValues[2].toIntOrNull() ?: -1,
                    match.groupValues[3],
                )
                if (converted >= 0) return TimeHit(converted, match.range)
            }
        Regex("""(?i)\b(\d{1,2})\s*(am|pm)\b""").find(text)?.let { match ->
            val converted = convertTime(match.groupValues[1].toIntOrNull() ?: -1, 0, match.groupValues[2])
            if (converted >= 0) return TimeHit(converted, match.range)
        }
        Regex("""(?i)\b(?:jam|pukul)\s*(\d{1,2})\b\s*(pagi|siang|sore|malam)?""").find(text)?.let { match ->
            val converted = convertTime(match.groupValues[1].toIntOrNull() ?: -1, 0, match.groupValues[2])
            if (converted >= 0) return TimeHit(converted, match.range)
        }
        return null
    }

    private fun convertTime(hourRaw: Int, minute: Int, suffix: String): Int {
        if (hourRaw < 0 || hourRaw > 23 || minute < 0 || minute > 59) return -1
        var hour = hourRaw
        when (suffix.lowercase()) {
            "pm" -> if (hour < 12) hour += 12
            "am" -> if (hour == 12) hour = 0
            "sore" -> if (hour in 1..11) hour += 12
            "malam" -> if (hour in 6..11) hour += 12 else if (hour == 12) hour = 0
            "siang" -> if (hour in 1..5) hour += 12
            "pagi" -> if (hour == 12) hour = 0
        }
        if (hour !in 0..23) return -1
        return hour * 60 + minute
    }

    /** Today moved forward by [amount] of [unit], or null when unreadable. */
    private fun addAmount(today: LocalDate, amount: Int, unit: String): LocalDate? {
        if (amount <= 0) return null
        val safe = amount.coerceAtMost(3650).toLong()
        return try {
            when (unit.lowercase()) {
                "hari", "day", "days" -> today.plusDays(safe)
                "minggu", "week", "weeks" -> today.plusWeeks(safe)
                "bulan", "month", "months" -> today.plusMonths(safe)
                "tahun", "year", "years" -> today.plusYears(safe)
                else -> null
            }
        } catch (e: java.time.DateTimeException) {
            null
        }
    }

    private fun toMinutes(amount: Int, unit: String): Int {
        if (amount <= 0) return 0
        val multiplier = when (unit.lowercase()) {
            "jam", "hour", "hours" -> 60L
            "hari", "day", "days" -> 1440L
            else -> 1L
        }
        return (amount.toLong() * multiplier).coerceAtMost(43200L).toInt()
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? {
        return try {
            LocalDate.of(year, month, day)
        } catch (e: Exception) {
            null
        }
    }

    private fun removeRange(text: String, range: IntRange): String {
        val safeStart = range.first.coerceIn(0, text.length)
        val safeEnd = (range.last + 1).coerceIn(safeStart, text.length)
        return text.substring(0, safeStart) + " " + text.substring(safeEnd)
    }
}
