package cn.edu.zzy.timetable.data

import java.time.LocalDate

internal object TermSync {
    fun cachedTarget(stored: StoredState, today: LocalDate): TermOption? =
        target(stored, today)?.takeIf { stored.timetableFor(it.year, it.term) != null }

    // January still belongs to the autumn semester. Prefer a calibrated start date.
    fun active(today: LocalDate, cached: Collection<Timetable>): TermOption {
        val year = today.year
        fun started(option: TermOption): Boolean {
            val table = cached.firstOrNull { it.year == option.year && it.term == option.term }
            return !today.isBefore(TermCalendar.startDateFor(option.year, option.term, table))
        }
        val autumn = TermOption(year, 3)
        val spring = TermOption(year - 1, 12)
        return when {
            started(autumn) -> autumn
            started(spring) -> spring
            else -> TermOption(year - 1, 3)
        }
    }

    fun target(stored: StoredState, today: LocalDate): TermOption? {
        if (stored.localMode || !stored.canOpenTimetable) return null
        val selected = TermOption(stored.selectedYear, stored.selectedTerm)
        return if (stored.pinnedTerm == selected.storageKey) selected else active(today, stored.termTimetables.values)
    }
}
