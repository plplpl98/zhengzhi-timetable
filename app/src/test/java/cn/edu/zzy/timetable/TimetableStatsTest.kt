package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.Timetable
import cn.edu.zzy.timetable.data.statistics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableStatsTest {
    private val math = Course("高数", day = 1, startSection = 1, endSection = 2)
    private val table = Timetable(
        courses = listOf(
            math,
            math.copy(day = 7, weeks = setOf(1, 3), custom = true),
            math.copy(name = "英语", endSection = 3, weeks = setOf(1)),
        ),
        year = 2026, term = 3, weeksInTerm = 4,
    )

    @Test fun overlappingMeetingsAndWeekendCountSeparatelyButSubjectsAreGrouped() {
        val stats = table.statistics(1)
        assertEquals(3, stats.meetings)
        assertEquals(7, stats.sections)
        assertEquals(1.0, stats.dailyAverage, 0.0001)
        assertEquals(listOf(2, 0, 0, 0, 0, 0, 1), stats.meetingsByDay)
        assertEquals(listOf("高数" to 4, "英语" to 3), stats.subjects.map { it.course.name to it.sections })
    }

    @Test fun weeklyCountsRespectRecurrenceAndIncludeDaysOffInAverage() {
        val stats = table.statistics(2)
        assertEquals(listOf(3, 1, 2, 1), stats.meetingsByWeek)
        assertEquals(2.0 / 7, stats.dailyAverage, 0.0001)
        assertEquals(1, stats.meetings)
    }

    @Test fun emptyTimetableClampsWeekAndExcludesHiddenCourses() {
        val stats = table.copy(courses = emptyList(), hiddenCourses = listOf(math)).statistics(9)
        assertEquals(4, stats.week)
        assertTrue(stats.subjects.isEmpty())
        assertEquals(0, stats.meetings)
        assertEquals(0.0, stats.dailyAverage, 0.0001)
        assertEquals(List(4) { 0 }, stats.meetingsByWeek)
    }
}
