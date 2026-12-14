package cn.edu.zzy.timetable.data

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.UUID

object CalendarExport {
    private val schoolZone = ZoneId.of("Asia/Shanghai")
    private val clockTime = DateTimeFormatter.ofPattern("H:mm", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)
    private val utcDateTime = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss'Z'", Locale.ROOT)
        .withZone(ZoneOffset.UTC)

    fun toIcs(timetable: Timetable, classTimes: List<SectionTime>): String {
        val semesterStart = TermCalendar.startDateFor(timetable.year, timetable.term, timetable)
        val times = ClassTimeDefaults.normalize(classTimes)
        val stamp = utcDateTime.format(Instant.ofEpochMilli(timetable.updatedAt))
        return buildString {
            appendLineFolded("BEGIN:VCALENDAR")
            appendLineFolded("VERSION:2.0")
            appendLineFolded("PRODID:-//Zzy Timetable//Course Calendar//ZH")
            appendLineFolded("CALSCALE:GREGORIAN")

            for (week in 1..timetable.maxWeek) {
                val monday = semesterStart.plusWeeks(week.toLong() - 1)
                for (course in timetable.coursesOfWeek(week).distinctBy { it.key }) {
                    if (course.day !in 1..7 || course.startSection !in 1..course.endSection) continue
                    val startSection = times.getOrNull(course.startSection - 1) ?: continue
                    val endSection = times.getOrNull(course.endSection - 1) ?: continue
                    val start = parseTime(startSection.start) ?: continue
                    val end = parseTime(endSection.end) ?: continue
                    if (end <= start) continue

                    val date = monday.plusDays(course.day.toLong() - 1)
                    val identity = "${timetable.year}/${timetable.term}/$date/${course.key}"
                    val uid = UUID.nameUUIDFromBytes(identity.toByteArray(Charsets.UTF_8))
                    val location = listOf(course.campus, course.room).filter { it.isNotBlank() }
                        .joinToString(" ")
                    appendLineFolded("BEGIN:VEVENT")
                    appendLineFolded("UID:$uid@zzy-timetable")
                    appendLineFolded("DTSTAMP:$stamp")
                    appendLineFolded("DTSTART:${utcDateTime.format(date.atTime(start).atZone(schoolZone))}")
                    appendLineFolded("DTEND:${utcDateTime.format(date.atTime(end).atZone(schoolZone))}")
                    appendLineFolded("SUMMARY:${escapeText(course.name)}")
                    if (location.isNotBlank()) appendLineFolded("LOCATION:${escapeText(location)}")
                    if (course.teacher.isNotBlank()) {
                        appendLineFolded("DESCRIPTION:${escapeText("教师：${course.teacher}")}")
                    }
                    appendLineFolded("END:VEVENT")
                }
            }
            appendLineFolded("END:VCALENDAR")
        }
    }

    private fun parseTime(value: String): LocalTime? =
        runCatching { LocalTime.parse(value, clockTime) }.getOrNull()

    private fun escapeText(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\r\n", "\\n")
        .replace("\r", "\\n")
        .replace("\n", "\\n")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .filter { it == '\t' || !it.isISOControl() }

    /** RFC 5545 limits content lines to 75 octets before the CRLF. */
    private fun StringBuilder.appendLineFolded(line: String) {
        var width = 0
        var index = 0
        while (index < line.length) {
            val codePoint = line.codePointAt(index)
            val bytes = when {
                codePoint <= 0x7f -> 1
                codePoint <= 0x7ff -> 2
                codePoint <= 0xffff -> 3
                else -> 4
            }
            if (width + bytes > 75) {
                append("\r\n ")
                width = 1
            }
            appendCodePoint(codePoint)
            width += bytes
            index += Character.charCount(codePoint)
        }
        append("\r\n")
    }
}
