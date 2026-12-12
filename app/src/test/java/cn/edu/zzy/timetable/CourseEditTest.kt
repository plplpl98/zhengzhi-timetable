package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.Timetable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseEditTest {

    private val year = 2025
    private val term = 3

    private fun syncedCourse(name: String = "高等数学") = Course(
        name = name,
        teacher = "张老师",
        room = "1-201",
        day = 1,
        startSection = 1,
        endSection = 2,
        weeks = (1..16).toSet(),
        rawWeeks = "1-16周",
    )

    private fun base(courses: List<Course> = emptyList()) = Timetable(
        courses = courses,
        year = year,
        term = term,
        startDate = "2025-09-01",
    )

    @Test
    fun `manual course is kept after a remote sync`() {
        val manual = Course(
            name = "社团活动",
            room = "活动中心",
            day = 5,
            startSection = 9,
            endSection = 10,
        )
        val local = base().upsertCourse(null, manual)
        val added = local.courses.single()
        assertTrue(added.custom)
        assertTrue(added.uid.isNotBlank())

        val synced = base(listOf(syncedCourse())).mergeCustoms(local)
        assertEquals(2, synced.courses.size)
        assertTrue(synced.courses.any { it.name == "社团活动" && it.custom })
        assertTrue(synced.courses.any { it.name == "高等数学" && !it.custom })
    }

    @Test
    fun `editing a synced course hides the original across syncs`() {
        val original = syncedCourse()
        val local = base(listOf(original)).upsertCourse(
            original = original,
            draft = original.copy(room = "3-405", name = "高等数学A"),
        )

        assertEquals(1, local.courses.size)
        assertTrue(local.courses.single().custom)
        assertTrue(original.id in local.hiddenKeys)

        val synced = base(listOf(original)).mergeCustoms(local)
        assertEquals(1, synced.courses.size)
        assertEquals("高等数学A", synced.courses.single().name)
        assertEquals("3-405", synced.courses.single().room)
    }

    @Test
    fun `editing a manual course replaces it instead of duplicating`() {
        val manual = Course(name = "自习", day = 2, startSection = 3, endSection = 4)
        val local = base().upsertCourse(null, manual)
        val existing = local.courses.single()

        val edited = local.upsertCourse(existing, existing.copy(name = "自习（图书馆）"))
        assertEquals(1, edited.courses.size)
        assertEquals("自习（图书馆）", edited.courses.single().name)
        assertEquals(existing.uid, edited.courses.single().uid)
    }

    @Test
    fun `deleted synced course stays hidden after a sync`() {
        val original = syncedCourse()
        val local = base(listOf(original)).removeCourse(original)
        assertTrue(local.courses.isEmpty())
        assertTrue(original.id in local.hiddenKeys)

        val synced = base(listOf(original, syncedCourse("大学英语"))).mergeCustoms(local)
        assertEquals(1, synced.courses.size)
        assertEquals("大学英语", synced.courses.single().name)
        assertFalse(synced.courses.any { it.name == "高等数学" })
    }

    @Test
    fun `json roundtrip keeps custom flags uid and hidden keys`() {
        val original = syncedCourse()
        val local = base(listOf(original))
            .removeCourse(original)
            .upsertCourse(null, Course(name = "自习", day = 3, startSection = 5, endSection = 6))

        val restored = Timetable.fromJson(local.toJson().toString())
        assertEquals(local.courses, restored?.courses)
        assertEquals(local.hiddenKeys, restored?.hiddenKeys)
        assertEquals(year, restored?.year)
        assertEquals(term, restored?.term)
    }

    @Test
    fun `merging a different term is ignored`() {
        val previous = base(listOf(syncedCourse("旧课程")))
            .upsertCourse(null, Course(name = "旧手动课", day = 4, startSection = 1, endSection = 2))
        val otherTerm = Timetable(
            courses = listOf(syncedCourse()),
            year = year,
            term = 12,
            startDate = "2026-02-23",
        ).mergeCustoms(previous)

        assertEquals(1, otherTerm.courses.size)
        assertEquals("高等数学", otherTerm.courses.single().name)
    }
}