package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.TermCalendar
import cn.edu.zzy.timetable.data.Timetable
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class TermCalendarTest {

    @Test
    fun `estimated start is a monday`() {
        val start = TermCalendar.estimateStartDate(2026, 3)
        assertEquals(DayOfWeek.MONDAY, start.dayOfWeek)
        assertEquals(LocalDate.of(2026, 8, 31), start)
    }

    @Test
    fun `current week counts from first monday`() {
        val start = "2026-08-31"
        assertEquals(1, TermCalendar.currentWeek(start, 20, LocalDate.of(2026, 8, 31)))
        assertEquals(1, TermCalendar.currentWeek(start, 20, LocalDate.of(2026, 9, 6)))
        assertEquals(2, TermCalendar.currentWeek(start, 20, LocalDate.of(2026, 9, 7)))
        assertEquals(15, TermCalendar.currentWeek(start, 20, LocalDate.of(2026, 12, 7)))
    }

    @Test
    fun `start date is preserved only for the same term`() {
        val previous = Timetable(
            courses = emptyList(),
            year = 2026,
            term = 3,
            startDate = "2026-09-07",
        )
        assertEquals(LocalDate.of(2026, 9, 7), TermCalendar.startDateFor(2026, 3, previous))
        assertEquals(LocalDate.of(2027, 2, 22), TermCalendar.startDateFor(2026, 12, previous))
    }

    @Test
    fun `max week respects courses and floor`() {
        val timetable = Timetable(
            courses = listOf(
                Course("高数", day = 1, startSection = 1, endSection = 2, weeks = (1..18).toSet()),
                Course("体育", day = 3, startSection = 3, endSection = 4, weeks = (1..22).toSet()),
            ),
            year = 2026,
            term = 3,
            weeksInTerm = 20,
        )
        assertEquals(22, timetable.maxWeek)
        assertEquals(2, timetable.coursesOfWeek(1).size)
        assertEquals(0, timetable.coursesOfWeek(23).size)
    }
}