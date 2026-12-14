package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.CalendarExport
import cn.edu.zzy.timetable.data.ClassTimeDefaults
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.Timetable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarExportTest {
    private val course = Course("数学", day = 1, startSection = 1, endSection = 2)

    @Test
    fun exportsConfiguredWeeksAndClassTimesInUtc() {
        val timetable = timetable(course.copy(weeks = setOf(1, 3)))
        val times = listOf(SectionTime("8:15", "8:50"), SectionTime("9:00", "9:45"))
        val calendar = CalendarExport.toIcs(timetable, times)
        assertEquals(listOf("DTSTART:20260907T001500Z", "DTSTART:20260921T001500Z"),
            calendar.split("\r\n").filter { it.startsWith("DTSTART:") })
        assertTrue(calendar.contains("DTEND:20260907T014500Z\r\n"))
        assertTrue(calendar.contains("DTSTAMP:19700101T000000Z\r\n"))
        assertEquals(calendar, CalendarExport.toIcs(timetable, times))
        assertEquals(2, calendar.split("\r\n").filter { it.startsWith("UID:") }.toSet().size)
    }

    @Test
    fun includesLocalWeekendCoursesInTheSelectedTerm() {
        val localCourse = course.copy(day = 7, weeks = setOf(2), uid = "local", custom = true)
        val timetable = timetable(localCourse).copy(year = 2025, term = 12, startDate = "2026-03-02")
        val calendar = CalendarExport.toIcs(timetable, ClassTimeDefaults.times)
        assertEquals(listOf("DTSTART:20260315T001000Z"),
            calendar.split("\r\n").filter { it.startsWith("DTSTART:") })
    }

    @Test
    fun escapesTextAndFoldsAtUtf8Boundaries() {
        val name = "课程😀".repeat(25) + ",分号;反斜线\\\r\nBEGIN:VEVENT"
        val calendar = CalendarExport.toIcs(
            timetable(course.copy(name = name, teacher = "张老师", campus = "主校区", room = "A,101")),
            ClassTimeDefaults.times,
        )
        assertTrue(calendar.endsWith("END:VCALENDAR\r\n"))
        assertTrue(calendar.contains("\r\n "))
        assertTrue(calendar.split("\r\n").all { it.toByteArray(Charsets.UTF_8).size <= 75 })
        val unfolded = calendar.replace("\r\n ", "").split("\r\n")
        assertEquals("SUMMARY:${"课程😀".repeat(25)}\\,分号\\;反斜线\\\\\\nBEGIN:VEVENT",
            unfolded.first { it.startsWith("SUMMARY:") })
        assertTrue(unfolded.contains("DESCRIPTION:教师：张老师"))
        assertTrue(unfolded.contains("LOCATION:主校区 A\\,101"))
        assertEquals(3, unfolded.count { it == "BEGIN:VEVENT" })
    }

    @Test
    fun omitsInvalidOccurrencesAndHiddenSnapshots() {
        val invalid = course.copy(name = "错误节次", endSection = 11)
        val hidden = course.copy(name = "隐藏课程")
        val reversed = course.copy(name = "错误时间", startSection = 2, endSection = 2)
        val active = course.copy(name = "有效课程", startSection = 3, endSection = 3)
        val timetable = timetable(invalid, reversed, active).copy(hiddenCourses = listOf(hidden))
        val times = listOf(SectionTime("8:10", "8:50"), SectionTime("9:00", "8:55"))
        val calendar = CalendarExport.toIcs(timetable, times)
        assertFalse(calendar.contains("错误节次"))
        assertFalse(calendar.contains("错误时间"))
        assertFalse(calendar.contains("隐藏课程"))
        assertEquals(3, calendar.split("\r\n").count { it == "SUMMARY:有效课程" })
    }

    private fun timetable(vararg courses: Course) = Timetable(
        courses = courses.toList(), year = 2026, term = 3,
        startDate = "2026-09-09", updatedAt = 0, weeksInTerm = 3,
    )
}
