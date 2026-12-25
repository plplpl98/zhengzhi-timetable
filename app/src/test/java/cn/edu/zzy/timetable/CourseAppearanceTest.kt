package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.Timetable
import cn.edu.zzy.timetable.ui.components.editorWeeks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseAppearanceTest {
    private val monday = Course("概率论", day = 1, startSection = 1, endSection = 2)
    private val friday = monday.copy(day = 5)
    private val other = monday.copy(name = "线性代数")
    private val table = Timetable(listOf(monday, friday, other), 2026, 3)

    @Test fun metadataEditsKeepSyncAndOnlyColorIsShared() {
        val local = table.upsertCourse(monday, monday.copy(note = "带计算器", colorIndex = 3, custom = true))
        assertTrue(local.hiddenKeys.isEmpty())
        assertFalse(local.courses.first().custom)
        val restored = requireNotNull(Timetable.fromJson(local.toJson().toString()))
        val fresh = table.copy(courses = table.courses + monday.copy(day = 6)).mergeCustoms(restored)
        assertEquals(listOf(3, 3, null, 3), fresh.courses.map { it.colorIndex })
        assertEquals(listOf("带计算器", "", "", ""), fresh.courses.map { it.note })
        assertEquals(table, table.copy(term = 12).mergeCustoms(restored).copy(term = 3))
    }

    @Test fun customEditsAndRestorationRespectNameColor() {
        val hidden = table.removeCourse(friday)
        val edited = hidden.upsertCourse(monday, monday.copy(room = "101", colorIndex = 5, note = "实验"))
        val local = table.mergeCustoms(edited)
        val manual = local.courses.single { it.custom }
        assertEquals("实验", manual.note)
        val restored = local.restoreCourse(local.hiddenCourses.single { it.id == friday.id })
        assertEquals(5, restored.courses.single { it.day == 5 }.colorIndex)
        val added = restored.upsertCourse(null, monday.copy(day = 3))
        assertEquals(5, added.courses.last().colorIndex)
        val reset = added.upsertCourse(manual, manual.copy(colorIndex = null))
        assertTrue((reset.courses + reset.hiddenCourses).all { it.colorIndex == null })
    }

    @Test fun legacyCacheAndInvalidPaletteUseAutomaticColor() {
        val json = monday.toJson().apply { remove("note"); remove("colorIndex") }
        assertEquals(monday, Course.fromCacheJson(json))
        assertNull(Course.fromCacheJson(json.put("colorIndex", 6))?.colorIndex)
    }

    @Test fun editorRejectsIncompleteOrOutOfTermRanges() {
        assertEquals(setOf(1, 3, 5, 8, 10), editorWeeks("1-6周（单），8-10(双)", 10))
        for (invalid in listOf("", "1-8,", "0-2", "2-1", "1-11", "1,错", "2(单)")) {
            assertTrue(invalid, editorWeeks(invalid, 10).isEmpty())
        }
    }
}
