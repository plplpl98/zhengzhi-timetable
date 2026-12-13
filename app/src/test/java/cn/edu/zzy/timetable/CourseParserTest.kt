package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.CourseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseParserTest {

    @Test
    fun `parses plain week ranges`() {
        val weeks = CourseParser.parseWeeks("1-16周")
        assertEquals((1..16).toSet(), weeks)
    }

    @Test
    fun `parses comma separated ranges`() {
        val weeks = CourseParser.parseWeeks("1-8,10-16周")
        assertTrue(10 in weeks)
        assertFalse(9 in weeks)
        assertEquals(15, weeks.size)
    }

    @Test
    fun `odd and even are scoped to each segment`() {
        val weeks = CourseParser.parseWeeks("1-3周,6-8周(双),9-18周")
        assertEquals(setOf(1, 2, 3, 6, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18), weeks)
    }

    @Test
    fun `parses odd weeks`() {
        val weeks = CourseParser.parseWeeks("1-15周(单)")
        assertTrue(weeks.all { it % 2 == 1 })
        assertEquals(8, weeks.size)
    }

    @Test
    fun `empty or unreadable week string means every week`() {
        assertEquals(emptySet<Int>(), CourseParser.parseWeeks(""))
        assertEquals(emptySet<Int>(), CourseParser.parseWeeks("周次另行通知"))
    }

    @Test(timeout = 1_000)
    fun `clips large ranges before iterating through weeks`() {
        assertEquals(setOf(27, 29), CourseParser.parseWeeks("27-2147483647周(单)"))
        assertEquals(emptySet<Int>(), CourseParser.parseWeeks("31-2147483647周"))
    }

    @Test
    fun `parses compact section notation`() {
        assertEquals(5 to 6, CourseParser.parseSections("0506"))
        assertEquals(3 to 4, CourseParser.parseSections("3-4节"))
        assertEquals(5 to 5, CourseParser.parseSections("5"))
        assertEquals(1 to 2, CourseParser.parseSections("1-2"))
    }
}