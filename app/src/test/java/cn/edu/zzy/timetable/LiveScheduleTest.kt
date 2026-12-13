package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.LiveSchedule
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.Timetable
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveScheduleTest {
    private val times = listOf(SectionTime("08:00", "08:45"))
    private val monday = Course("周一课程", day = 1, startSection = 1, endSection = 1, weeks = setOf(1, 3))
    private val timetable = Timetable(listOf(monday), 2026, 3, startDate = "2026-09-07")
    private val occurrences = LiveSchedule.occurrences(timetable, times, 3)

    @Test fun skipsFinishedClassAndWeeksWithoutThisCourse() {
        val next = LiveSchedule.currentOrNext(occurrences, LocalDateTime.parse("2026-09-07T08:45"))
        assertEquals(LocalDateTime.parse("2026-09-21T08:00"), next?.start)
        assertNull(LiveSchedule.currentOrNext(occurrences, LocalDateTime.parse("2026-09-21T08:45")))
    }

    @Test fun returnsOngoingClassAndRoundsCountdownUp() {
        val now = LocalDateTime.parse("2026-09-07T08:43:45")
        val occurrence = requireNotNull(LiveSchedule.currentOrNext(occurrences, now))
        assertEquals(monday, occurrence.course)
        assertEquals(2L, occurrence.minutesUntilEnd(now))
    }

    @Test fun searchesBeforeSemesterStartAndSkipsInvalidTimeRanges() {
        val invalid = monday.copy(startSection = 2, endSection = 2)
        val index = LiveSchedule.occurrences(timetable.copy(courses = listOf(invalid, monday)), times, 3)
        assertEquals(2, index.size)
        val next = LiveSchedule.currentOrNext(index, LocalDateTime.parse("2026-09-06T09:00"))
        assertEquals(LocalDateTime.parse("2026-09-07T08:00"), next?.start)
    }
}
