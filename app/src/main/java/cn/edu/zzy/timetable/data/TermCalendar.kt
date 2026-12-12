package cn.edu.zzy.timetable.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object TermCalendar {

    private val monthDayFormatter = DateTimeFormatter.ofPattern("M/d")

    fun estimateStartDate(year: Int, term: Int): LocalDate {
        val base = when (term) {
            12 -> LocalDate.of(year + 1, 2, 24)
            16 -> LocalDate.of(year + 1, 7, 1)
            else -> LocalDate.of(year, 9, 1)
        }
        return mondayOf(base)
    }

    fun mondayOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun parseDate(value: String?): LocalDate? = runCatching {
        if (value.isNullOrBlank()) null else LocalDate.parse(value)
    }.getOrNull()

    fun startDateFor(year: Int, term: Int, previous: Timetable?): LocalDate {
        if (previous != null && previous.year == year && previous.term == term) {
            parseDate(previous.startDate)?.let { return mondayOf(it) }
        }
        return estimateStartDate(year, term)
    }

    fun currentWeek(startDate: String?, maxWeek: Int, today: LocalDate = LocalDate.now()): Int {
        val start = parseDate(startDate) ?: return 1
        val days = ChronoUnit.DAYS.between(mondayOf(start), mondayOf(today))
        return (days / 7 + 1).toInt().coerceIn(1, maxWeek.coerceAtLeast(1))
    }

    fun weekStart(startDate: String?, week: Int): LocalDate {
        val start = parseDate(startDate) ?: mondayOf(LocalDate.now())
        return mondayOf(start).plusWeeks((week - 1).toLong())
    }

    fun weekDates(startDate: String?, week: Int): List<LocalDate> {
        val monday = weekStart(startDate, week)
        return (0L..6L).map(monday::plusDays)
    }

    fun monthDay(date: LocalDate): String = date.format(monthDayFormatter)

    fun dateRange(startDate: String?, week: Int): String {
        val dates = weekDates(startDate, week)
        val first = dates.firstOrNull() ?: return ""
        val last = dates.lastOrNull() ?: return ""
        val sameMonth = first.month == last.month
        val right = if (sameMonth) "${last.dayOfMonth}日" else monthDay(last)
        return "${first.monthValue}月${first.dayOfMonth}日 - $right"
    }

    fun todayIndex(today: LocalDate = LocalDate.now()): Int = today.dayOfWeek.value

    fun formatChinese(date: LocalDate): String =
        "${date.year}年${date.monthValue}月${date.dayOfMonth}日"

    fun formatIso(date: LocalDate): String = date.toString()
}