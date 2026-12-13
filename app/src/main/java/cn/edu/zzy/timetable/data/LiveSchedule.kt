package cn.edu.zzy.timetable.data

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** 正在上课的课程与它在当天的时间区间。 */
data class LiveCourse(
    val course: Course,
    val start: LocalTime,
    val end: LocalTime,
)

/** 依据自定义作息时间判断“当前正在上哪节课”。 */
object LiveSchedule {

    data class Occurrence(val course: Course, val start: LocalDateTime, val end: LocalDateTime) {
        fun minutesUntilEnd(now: LocalDateTime): Long =
            (Duration.between(now, end).toMillis() + 59_999).div(60_000).coerceAtLeast(1)
    }

    fun occurrences(timetable: Timetable, times: List<SectionTime>, maxWeek: Int): List<Occurrence> {
        val monday = TermCalendar.parseDate(timetable.startDate)?.let(TermCalendar::mondayOf)
            ?: TermCalendar.estimateStartDate(timetable.year, timetable.term)
        return buildList {
            for (course in timetable.courses) {
                if (course.day !in 1..7) continue
                val start = sectionStart(course, times) ?: continue
                val end = sectionEnd(course, times) ?: continue
                if (end <= start) continue
                for (week in 1..maxWeek) {
                    if (!course.inWeek(week)) continue
                    val date = monday.plusWeeks(week - 1L).plusDays(course.day - 1L)
                    add(Occurrence(course, date.atTime(start), date.atTime(end)))
                }
            }
        }.sortedBy { it.start }
    }

    // Entries are ordered by start time. Prefer an ongoing class over any future class.
    fun currentOrNext(occurrences: List<Occurrence>, now: LocalDateTime): Occurrence? =
        occurrences.firstOrNull { now < it.end }

    fun current(
        courses: List<Course>,
        week: Int,
        currentWeek: Int,
        times: List<SectionTime>,
        now: LocalDateTime = LocalDateTime.now(),
    ): LiveCourse? {
        if (week != currentWeek) return null
        val today = now.dayOfWeek.value
        val clock = now.toLocalTime()
        return courses
            .asSequence()
            .filter { it.day == today && it.inWeek(week) }
            .mapNotNull { course ->
                val start = sectionStart(course, times) ?: return@mapNotNull null
                val end = sectionEnd(course, times) ?: return@mapNotNull null
                if (!clock.isBefore(start) && clock.isBefore(end)) LiveCourse(course, start, end) else null
            }
            .firstOrNull()
    }

    fun sectionStart(course: Course, times: List<SectionTime>): LocalTime? =
        parse(times.getOrNull(course.startSection - 1)?.start)

    fun sectionEnd(course: Course, times: List<SectionTime>): LocalTime? =
        parse(times.getOrNull(course.endSection - 1)?.end)

    fun rangeText(course: Course, times: List<SectionTime>): String {
        val start = sectionStart(course, times) ?: return ""
        val end = sectionEnd(course, times) ?: return ""
        return "${start} - $end"
    }

    fun parse(text: String?): LocalTime? {
        if (text.isNullOrBlank()) return null
        val parts = text.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime.of(hour, minute)
    }
}