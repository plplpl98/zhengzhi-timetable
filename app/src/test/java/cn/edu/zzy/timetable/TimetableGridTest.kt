package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.ui.components.emptySections
import cn.edu.zzy.timetable.ui.components.layoutDay
import org.junit.Assert.assertEquals
import org.junit.Test

class TimetableGridTest {
    @Test
    fun `chains overlapping courses and keeps the adjacent class separate`() {
        val first = course("First", 2, 3)
        val bridge = course("Bridge", 3, 5)
        val last = course("Last", 5, 6)
        val adjacent = course("Adjacent", 7, 7)
        val blocks = layoutDay(listOf(last, adjacent, first, bridge))

        assertEquals(listOf(listOf(first, bridge, last), listOf(adjacent)), blocks.map { it.courses })
        assertEquals(listOf(2..6, 7..7), blocks.map { it.startSection..it.endSection })
        assertEquals(listOf(1, 8, 9), emptySections(blocks, 9))
    }

    @Test
    fun `returns empty slots before between and after blocks`() {
        val blocks = layoutDay(listOf(course("First", 2, 2), course("Last", 4, 5)))

        assertEquals(listOf(1, 3, 6), emptySections(blocks, 6))
        assertEquals(listOf(1, 2, 3), emptySections(emptyList(), 3))
        assertEquals(emptyList<Int>(), emptySections(emptyList(), 0))
    }

    private fun course(name: String, start: Int, end: Int): Course =
        Course(name = name, day = 1, startSection = start, endSection = end)
}
