package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.ClassTimeDefaults
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.Timetable
import cn.edu.zzy.timetable.ui.components.WeekImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekImageTest {
    private val course = Course("软件工程", day = 1, startSection = 1, endSection = 2)
    private val table = Timetable(listOf(course), 2026, 3, startDate = "2026-09-07")
    private val times = ClassTimeDefaults.times

    @Test fun weekendFollowsSelectedWeekAndUserSetting() {
        val weekend = course.copy(day = 7, weeks = setOf(2))
        val data = table.copy(courses = listOf(course, weekend))
        assertEquals(5, WeekImage(data, 1, times, false).columns.size)
        assertEquals(7, WeekImage(data, 1, times, true).columns.size)
        val image = WeekImage(data, 2, times, false)
        assertEquals(weekend, image.columns[6].single().courses.single())
        assertEquals("课表_2026-09-14_第2周.png", image.fileName)
    }

    @Test fun collisionsGrowWithoutLosingLateSections() {
        val sameSlot = List(3) { course.copy(name = "课程$it", endSection = 1) }
        val late = course.copy(startSection = 14, endSection = 15)
        val image = WeekImage(table.copy(courses = sameSlot + late), 1, times.take(2), false)
        assertEquals(16, image.edges.size)
        assertTrue(image.edges[1] - image.edges[0] >= 3 * 202)
        assertEquals(sameSlot + late, image.columns.first().flatMap { it.courses })
        assertTrue(image.edges.zipWithNext().all { (a, b) -> b > a })
    }

    @Test fun emptyWeekKeepsAllConfiguredRows() {
        val image = WeekImage(table.copy(courses = emptyList()), 3, times, false)
        assertTrue(image.columns.all { it.isEmpty() })
        assertEquals(times.size + 1, image.edges.size)
    }
}
