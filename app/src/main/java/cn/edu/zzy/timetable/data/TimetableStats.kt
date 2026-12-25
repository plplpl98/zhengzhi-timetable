package cn.edu.zzy.timetable.data

internal data class SubjectLoad(val course: Course, val sections: Int)

/** Each meeting counts once; a double period counts as two teaching sections. */
internal data class TimetableStats(
    val week: Int,
    val meetingsByDay: List<Int>,
    val meetingsByWeek: List<Int>,
    val subjects: List<SubjectLoad>,
) {
    val meetings = meetingsByDay.sum()
    val sections = subjects.sumOf { it.sections }
    val dailyAverage = sections / 7.0
}

internal fun Timetable.statistics(selectedWeek: Int): TimetableStats {
    val week = selectedWeek.coerceIn(1, maxWeek)
    val selected = coursesOfWeek(week)
    val subjects = selected.groupBy { it.name.trim() }.values.map { meetings ->
        SubjectLoad(meetings.first(), meetings.sumOf { it.sectionSpan })
    }.sortedByDescending { it.sections }
    return TimetableStats(
        week = week,
        meetingsByDay = (1..7).map { day -> selected.count { it.day == day } },
        meetingsByWeek = (1..maxWeek).map { w -> courses.count { it.inWeek(w) } },
        subjects = subjects,
    )
}
