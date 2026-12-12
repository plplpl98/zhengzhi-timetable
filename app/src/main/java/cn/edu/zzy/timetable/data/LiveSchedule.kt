package cn.edu.zzy.timetable.data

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
                if (!clock.isBefore(start) && !clock.isAfter(end)) LiveCourse(course, start, end) else null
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