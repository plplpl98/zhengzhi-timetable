package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.ui.components.firstWeekOf
import cn.edu.zzy.timetable.ui.components.searchCourses
import cn.edu.zzy.timetable.data.Course
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseSearchTest {

    private fun course(name: String, teacher: String, room: String, day: Int, start: Int, weeks: Set<Int>) =
        Course(name = name, teacher = teacher, room = room, day = day, startSection = start,
            endSection = start + 1, weeks = weeks)

    private val courses = listOf(
        course("高等数学", "张伟", "教3-201", 1, 1, setOf(1, 2, 3)),
        course("大学英语", "李娜", "外语楼401", 2, 3, setOf(1, 2)),
        course("程序设计", "王强", "机房A", 3, 5, emptySet()),
        course("高等数学", "张伟", "教3-201", 4, 1, setOf(1, 2, 3)),
    )

    @Test
    fun blankQueryListsEverySlotOnce() {
        assertEquals(4, searchCourses(courses, "").size)
        assertEquals(4, searchCourses(courses, "   ").size)
    }

    @Test
    fun matchesCourseNameAndKeepsBothSlots() {
        val hits = searchCourses(courses, "数学")
        assertEquals(2, hits.size)
        assertEquals(listOf(1, 4), hits.map { it.day })
    }

    @Test
    fun matchesTeacherAndRoom() {
        assertEquals(listOf("高等数学", "高等数学"), searchCourses(courses, "张伟").map { it.name })
        assertEquals(listOf("大学英语"), searchCourses(courses, "外语楼").map { it.name })
    }

    @Test
    fun matchesCourseCodeIgnoringCase() {
        val coded = Course(name = "体育", teacher = "赵六", room = "操场", day = 5, startSection = 7,
            endSection = 8, weeks = setOf(1), courseCode = "PE-101")
        val withCoded = listOf(coded) + courses
        assertTrue(searchCourses(withCoded, "pe-1").contains(coded))
        assertTrue(searchCourses(withCoded, "PE-101").contains(coded))
    }

    @Test
    fun resultsAreOrderedByDayThenSection() {
        val ordered = searchCourses(courses.reversed(), "")
        assertEquals(listOf(1, 2, 3, 4), ordered.map { it.day })
        assertEquals(listOf(1, 3, 5, 1), ordered.map { it.startSection })
    }

    @Test
    fun firstWeekFallsBackWhenWeeksAreEmpty() {
        assertEquals(1, firstWeekOf(courses[0], 9))
        assertEquals(9, firstWeekOf(courses[2], 9))
    }
}