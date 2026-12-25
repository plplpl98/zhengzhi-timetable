package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class TermSyncTest {
    private val account = StoredState(sessionCookie = "test", selectedYear = 2025, selectedTerm = 3)
    private val spring = TermOption(2025, 12)
    private val today = LocalDate.of(2026, 3, 1)

    @Test fun missingNewSemesterDoesNotTriggerASwitch() {
        val previous = Timetable(emptyList(), 2025, 3)
        val stored = account.copy(termTimetables = mapOf("2025_3" to previous))
        assertNull(TermSync.cachedTarget(stored, today))
        assertEquals(TermOption(2025, 3), TermSync.cachedTarget(stored.copy(pinnedTerm = "2025_3"), today))
    }

    @Test fun followsNewSemesterOnlyWhenAlreadyCached() {
        val stored = account.copy(termTimetables = mapOf(spring.storageKey to Timetable(emptyList(), 2025, 12)))
        assertEquals(spring, TermSync.cachedTarget(stored, today))
        assertNull(TermSync.cachedTarget(stored.copy(localMode = true), today))
    }

    @Test fun followsTeachingWeeksAcrossYearBoundary() {
        assertEquals(TermOption(2025, 3), TermSync.target(account, LocalDate.of(2026, 1, 20)))
        assertEquals(spring, TermSync.target(account, today))
        assertEquals(TermOption(2026, 3), TermSync.target(account, LocalDate.of(2026, 8, 31)))
    }

    @Test fun calibratedStartOverridesEstimate() {
        val table = Timetable(emptyList(), 2025, 12, startDate = "2026-03-09")
        val stored = account.copy(termTimetables = mapOf(spring.storageKey to table))
        assertEquals(TermOption(2025, 3), TermSync.target(stored, today))
        assertEquals(spring, TermSync.target(stored, today.plusDays(8)))
    }

    @Test fun preservesSelectedHistoryButIgnoresStalePins() {
        assertEquals(TermOption(2025, 3), TermSync.target(account.copy(pinnedTerm = "2025_3"), today))
        assertEquals(spring, TermSync.target(account.copy(pinnedTerm = "2024_3"), today))
    }

    @Test fun doesNotSyncManualOrSignedOutUsers() {
        assertNull(TermSync.target(account.copy(localMode = true), today))
        assertNull(TermSync.target(StoredState(), today))
    }
}
