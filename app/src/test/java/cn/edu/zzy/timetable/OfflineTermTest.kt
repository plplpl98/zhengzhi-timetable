package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.StoredState
import cn.edu.zzy.timetable.data.TermOption
import cn.edu.zzy.timetable.data.TermRow
import cn.edu.zzy.timetable.data.Timetable
import org.junit.Assert.*
import org.junit.Test

class OfflineTermTest {
    private val tables = listOf(Timetable(emptyList(), 2025, 3), Timetable(emptyList(), 2025, 12), Timetable(emptyList(), 2026, 3))
    private val offline = StoredState(username = "student", termTimetables = tables.associateBy { TermRow(it).termKey })

    @Test fun offlineAccessDoesNotRequirePasswordOrSession() {
        assertFalse(offline.hasCredentials)
        assertTrue(offline.canOpenTimetable)
        assertFalse(StoredState().canOpenTimetable)
        assertTrue(StoredState(localMode = true).canOpenTimetable)
    }

    @Test fun sessionAndPasswordAreIndependent() {
        val session = StoredState(username = "student", sessionCookie = "test")
        assertTrue(session.canOpenTimetable)
        assertFalse(session.hasCredentials)
        assertTrue(session.copy(password = "example").hasCredentials)
    }

    @Test fun lookupSeparatesAcademicYearsAndSemesters() {
        assertEquals(3, offline.cachedTerms.size)
        tables.forEach {
            assertTrue(TermOption(it.year, it.term) in offline.cachedTerms)
            assertEquals(it, offline.timetableFor(it.year, it.term))
        }
        assertNull(offline.timetableFor(2026, 12))
    }
}
