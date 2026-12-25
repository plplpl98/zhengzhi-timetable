package cn.edu.zzy.timetable.data

import cn.edu.zzy.timetable.data.affairs.AffairsStored
import cn.edu.zzy.timetable.data.ilife.IlifeStored
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/** 一门课在某一周、某一天的安排。手动添加的课程会带 uid 与 custom 标记。 */
data class Course(
    val name: String,
    val teacher: String = "",
    val room: String = "",
    val campus: String = "",
    val day: Int,
    val startSection: Int,
    val endSection: Int,
    val weeks: Set<Int> = emptySet(),
    val rawWeeks: String = "",
    val courseCode: String = "",
    val uid: String = "",
    val custom: Boolean = false,
    val note: String = "",
    val colorIndex: Int? = null,
) {
    val sectionSpan: Int get() = (endSection - startSection + 1).coerceAtLeast(1)

    /** 空周次集合视为每周都有，避免异常数据导致整门课消失。 */
    fun inWeek(week: Int): Boolean = weeks.isEmpty() || weeks.contains(week)

    /** 教务课程的内容指纹，用于同步时识别同一门课。 */
    val id: String
        get() = "$name|$day|$startSection|$endSection|$rawWeeks|$room"

    /** 本地操作的稳定主键。 */
    val key: String get() = uid.ifBlank { id }

    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("teacher", teacher)
        put("room", room)
        put("campus", campus)
        put("day", day)
        put("startSection", startSection)
        put("endSection", endSection)
        put("weeks", JSONArray(weeks.sorted()))
        put("rawWeeks", rawWeeks)
        put("courseCode", courseCode)
        put("uid", uid)
        put("custom", custom)
        put("note", note)
        colorIndex?.let { put("colorIndex", it) }
    }

    companion object {
        fun fromCacheJson(o: JSONObject): Course? {
            val name = o.optString("name")
            if (name.isBlank()) return null
            val weeks = mutableSetOf<Int>()
            val arr = o.optJSONArray("weeks")
            if (arr != null) {
                for (i in 0 until arr.length()) weeks.add(arr.optInt(i))
            }
            val day = o.optInt("day", 0)
            if (day !in 1..7) return null
            return Course(
                name = name,
                teacher = o.optString("teacher"),
                room = o.optString("room"),
                campus = o.optString("campus"),
                day = day,
                startSection = o.optInt("startSection", 1).coerceAtLeast(1),
                endSection = o.optInt("endSection", 1).coerceAtLeast(1),
                weeks = weeks,
                rawWeeks = o.optString("rawWeeks"),
                courseCode = o.optString("courseCode"),
                uid = o.optString("uid"),
                custom = o.optBoolean("custom", false),
                note = o.optString("note"),
                colorIndex = o.optInt("colorIndex", -1).takeIf { it in 0..5 },
            )
        }
    }
}

/** 一整个学期的课表，同时也是本地缓存对象。 */
/** 第 n 节课的开始/结束时间，用于时间轴、日视图和当前课高亮。 */
data class SectionTime(val start: String, val end: String) {
    val label: String get() = "$start-$end"

    fun toJson(): JSONObject = JSONObject().apply {
        put("start", start)
        put("end", end)
    }

    companion object {
        fun fromJson(o: JSONObject): SectionTime? {
            val start = o.optString("start")
            val end = o.optString("end")
            if (!isTime(start) || !isTime(end)) return null
            return SectionTime(start, end)
        }

        fun listToJson(times: List<SectionTime>): String = JSONArray().apply {
            times.forEach { put(it.toJson()) }
        }.toString()

        fun listFromJson(text: String?): List<SectionTime>? {
            if (text.isNullOrBlank()) return null
            val arr = runCatching { JSONArray(text) }.getOrNull() ?: return null
            val result = mutableListOf<SectionTime>()
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { fromJson(it) }?.let(result::add)
            }
            return result.takeIf { it.isNotEmpty() }
        }

        private fun isTime(value: String): Boolean =
            Regex("""\d{1,2}:\d{2}""").matches(value)
    }
}

/** 默认作息：10 小节，每两小节为一个课次（按郑州职业技术学院实际时间）。 */
object ClassTimeDefaults {
    val times: List<SectionTime> = listOf(
        // 第一、二节 08:10 - 09:40
        SectionTime("08:10", "08:50"),
        SectionTime("09:00", "09:40"),
        // 第三、四节 10:00 - 11:30
        SectionTime("10:00", "10:40"),
        SectionTime("10:50", "11:30"),
        // 第五、六节 13:40 - 15:10
        SectionTime("13:40", "14:20"),
        SectionTime("14:30", "15:10"),
        // 第七、八节 15:30 - 17:00
        SectionTime("15:30", "16:10"),
        SectionTime("16:20", "17:00"),
        // 第九、十节 18:50 - 20:20
        SectionTime("18:50", "19:30"),
        SectionTime("19:40", "20:20"),
    )

    /** 补齐/截断到 10 节，保证按节次取时间不会越界。 */
    fun normalize(input: List<SectionTime>): List<SectionTime> =
        (0 until 10).map { index ->
            input.getOrNull(index)?.takeIf { isTime(it.start) && isTime(it.end) } ?: times[index]
        }

    private fun isTime(value: String): Boolean =
        Regex("""\d{1,2}:\d{2}""").matches(value)
}

/** 手动记录的考试。所有考试都只保存在本机。 */
data class Exam(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val date: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val location: String = "",
    val seat: String = "",
    val note: String = "",
    val custom: Boolean = true,
) {
    /** yyyy-MM-ddTHH:mm，用于排序；无法解析时排到最后。 */
    val sortKey: String get() = "${date}T${startTime.ifBlank { "99:99" }}"

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("date", date)
        put("startTime", startTime)
        put("endTime", endTime)
        put("location", location)
        put("seat", seat)
        put("note", note)
        put("custom", custom)
    }

    companion object {
        fun fromJson(o: JSONObject): Exam? {
            val name = o.optString("name")
            if (name.isBlank()) return null
            return Exam(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                name = name,
                date = o.optString("date"),
                startTime = o.optString("startTime"),
                endTime = o.optString("endTime"),
                location = o.optString("location"),
                seat = o.optString("seat"),
                note = o.optString("note"),
                custom = o.optBoolean("custom", true),
            )
        }

        fun listToJson(exams: List<Exam>): String = JSONArray().apply {
            exams.forEach { put(it.toJson()) }
        }.toString()

        fun listFromJson(text: String?): List<Exam> {
            if (text.isNullOrBlank()) return emptyList()
            val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
            val result = mutableListOf<Exam>()
            root.keys().forEach { key ->
                val arr = root.optJSONArray(key) ?: return@forEach
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { fromJson(it) }?.let(result::add)
                }
            }
            return result
        }

        fun mapToJson(map: Map<String, List<Exam>>): String = JSONObject().apply {
            map.forEach { (key, list) ->
                put(key, JSONArray().apply { list.forEach { put(it.toJson()) } })
            }
        }.toString()

        fun mapFromJson(text: String?): Map<String, List<Exam>> {
            if (text.isNullOrBlank()) return emptyMap()
            val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyMap()
            val result = mutableMapOf<String, List<Exam>>()
            root.keys().forEach { key ->
                val arr = root.optJSONArray(key) ?: return@forEach
                val list = mutableListOf<Exam>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { fromJson(it) }?.let(list::add)
                }
                result[key] = list.sortedBy { it.sortKey }
            }
            return result
        }
    }
}

data class Timetable(
    val courses: List<Course>,
    val year: Int,
    val term: Int,
    val studentName: String = "",
    val startDate: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val weeksInTerm: Int = 20,
    /** 被用户删除/覆盖的教务课程指纹，下次同步时不再出现。 */
    val hiddenKeys: Set<String> = emptySet(),
    /** 被隐藏的教务课程快照，用于在设置里恢复。 */
    val hiddenCourses: List<Course> = emptyList(),
) {
    val maxWeek: Int
        get() = maxOf(weeksInTerm, courses.flatMap { it.weeks }.maxOrNull() ?: 0)
            .coerceIn(1, 30)

    fun coursesOfWeek(week: Int): List<Course> =
        courses.filter { it.inWeek(week) }
            .sortedWith(compareBy({ it.day }, { it.startSection }, { it.name }))

    fun withStartDate(date: LocalDate): Timetable = copy(startDate = date.toString())

    /** 同名课程共用配色；仅修改备注或配色时，仍保留教务课程的同步身份。 */
    fun upsertCourse(
        original: Course?,
        draft: Course,
        newUid: String = UUID.randomUUID().toString(),
    ): Timetable {
        val color = draft.colorIndex ?: if (original?.name != draft.name) {
            courses.firstOrNull { it.name == draft.name }?.colorIndex
        } else null
        fun Course.recolor() = if (name == draft.name) copy(colorIndex = color) else this

        val metadataOnly = original != null && !original.custom &&
            draft.copy(note = original.note, colorIndex = original.colorIndex, custom = false) == original
        val base = if (original != null && !original.custom && !metadataOnly) removeCourse(original) else this
        val updated = base.courses.map { it.recolor() }.toMutableList()
        val index = updated.indexOfFirst { it.key == original?.key }
        val replacement = if (metadataOnly) draft.copy(custom = false) else draft.copy(
            uid = original?.uid.orEmpty().ifBlank { draft.uid.ifBlank { newUid } },
            custom = true,
        )
        if (index >= 0) updated[index] = replacement.recolor() else updated += replacement.recolor()
        return base.copy(courses = updated, hiddenCourses = base.hiddenCourses.map { it.recolor() })
    }

    /** 删除课程。删除教务课程时记录指纹与快照，避免下次同步又回来，并支持恢复。 */
    fun removeCourse(course: Course): Timetable {
        val updated = courses.filterNot { it.key == course.key }
        if (course.custom) {
            return copy(courses = updated)
        }
        val hidden = hiddenKeys + course.id
        val snapshots = if (hiddenCourses.none { it.id == course.id }) {
            hiddenCourses + course
        } else {
            hiddenCourses
        }
        return copy(courses = updated, hiddenKeys = hidden, hiddenCourses = snapshots)
    }

    /** 恢复被删除/覆盖的教务课程。 */
    fun restoreCourse(course: Course): Timetable {
        val hidden = hiddenKeys - course.id
        val snapshots = hiddenCourses.filterNot { it.id == course.id }
        val restored = if (courses.any { it.id == course.id || it.key == course.key }) {
            courses
        } else {
            courses + course.copy(custom = false)
        }
        return copy(courses = restored, hiddenKeys = hidden, hiddenCourses = snapshots)
    }

    /** 同步结果与本地手动课程合并，手动课程、删除记录和隐藏快照优先。 */
    fun mergeCustoms(previous: Timetable?): Timetable {
        if (previous == null || previous.year != year || previous.term != term) return this
        val manual = previous.courses.filter { it.custom }
        val hidden = previous.hiddenKeys
        val previousById = previous.courses.filterNot { it.custom }.associateBy { it.id }
        val colors = (previous.hiddenCourses + previous.courses).associate { it.name to it.colorIndex }
        val synced = courses.filter { !it.custom && it.id !in hidden }.map { course ->
            course.copy(
                note = previousById[course.id]?.note ?: course.note,
                colorIndex = colors[course.name] ?: course.colorIndex,
            )
        }
        return copy(
            courses = synced + manual,
            hiddenKeys = hidden,
            hiddenCourses = previous.hiddenCourses,
        )
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 3)
        put("year", year)
        put("term", term)
        put("studentName", studentName)
        put("startDate", startDate)
        put("updatedAt", updatedAt)
        put("weeksInTerm", weeksInTerm)
        put("courses", JSONArray().apply { courses.forEach { put(it.toJson()) } })
        put("hiddenKeys", JSONArray(hiddenKeys.toList()))
        put("hiddenCourses", JSONArray().apply { hiddenCourses.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(text: String): Timetable? = runCatching {
            val o = JSONObject(text)
            val courses = mutableListOf<Course>()
            val arr = o.optJSONArray("courses") ?: JSONArray()
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { Course.fromCacheJson(it) }?.let(courses::add)
            }
            val hidden = mutableSetOf<String>()
            val hiddenArr = o.optJSONArray("hiddenKeys")
            if (hiddenArr != null) {
                for (i in 0 until hiddenArr.length()) {
                    val value = hiddenArr.optString(i)
                    if (value.isNotBlank()) hidden.add(value)
                }
            }
            val hiddenCourses = mutableListOf<Course>()
            val snapshots = o.optJSONArray("hiddenCourses")
            if (snapshots != null) {
                for (i in 0 until snapshots.length()) {
                    snapshots.optJSONObject(i)?.let { Course.fromCacheJson(it) }?.let(hiddenCourses::add)
                }
            }
            Timetable(
                courses = courses,
                year = o.optInt("year"),
                term = o.optInt("term"),
                studentName = o.optString("studentName"),
                startDate = o.optString("startDate"),
                updatedAt = o.optLong("updatedAt"),
                weeksInTerm = o.optInt("weeksInTerm", 20).coerceIn(1, 30),
                hiddenKeys = hidden,
                hiddenCourses = hiddenCourses,
            )
        }.getOrNull()
    }
}

/** 正方 xqm：3 = 第一学期，12 = 第二学期，16 = 短学期。 */
data class TermOption(val year: Int, val term: Int) {
    val label: String
        get() = when (term) {
            12 -> "$year-${year + 1} 学年 · 第二学期"
            16 -> "$year-${year + 1} 学年 · 短学期"
            else -> "$year-${year + 1} 学年 · 第一学期"
        }

    val shortLabel: String
        get() = when (term) {
            12 -> "第二学期"
            16 -> "短学期"
            else -> "第一学期"
        }

    val storageKey: String get() = "${year}_$term"

    companion object {
        fun current(now: LocalDate = LocalDate.now()): TermOption {
            val academicYear = if (now.monthValue >= 8) now.year else now.year - 1
            val term = if (now.monthValue >= 8) 3 else 12
            return TermOption(academicYear, term)
        }

        fun recent(now: LocalDate = LocalDate.now(), count: Int = 4): List<TermOption> {
            val current = current(now)
            return buildList {
                for (i in 0 until count) {
                    val y = current.year - i
                    add(TermOption(y, 3))
                    add(TermOption(y, 12))
                }
            }
        }
    }
}

data class SessionInfo(
    val username: String,
    val studentName: String,
    val baseUrl: String,
)

data class StoredState(
    val username: String = "",
    val password: String = "",
    val baseUrl: String = "",
    val sessionCookie: String = "",
    val studentName: String = "",
    val selectedYear: Int = 0,
    val selectedTerm: Int = 0,
    val pinnedTerm: String? = null,
    val timetable: Timetable? = null,
    val showWeekend: Boolean = false,
    val lastSyncAt: Long = 0L,
    val lastUpdateCheckAt: Long = 0L,
    val skippedUpdateVersion: Long = 0L,
    /** 跳过登录、只在本地手动排课。 */
    val localMode: Boolean = false,
    /** 按 "year_term" 缓存的多个学期课表。 */
    val termTimetables: Map<String, Timetable> = emptyMap(),
    /** 自定义作息时间，始终为 10 节。 */
    val classTimes: List<SectionTime> = ClassTimeDefaults.times,
    /** 按 "year_term" 保存的手动考试。 */
    val exams: Map<String, List<Exam>> = emptyMap(),
    /** 惠生活798 的本机登录状态。 */
    val ilife: IlifeStored = IlifeStored(),
    /** 学工平台在本机保存的账号（不含密码）。 */
    val affairs: AffairsStored = AffairsStored(),
    /** 明暗模式。 */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** 主题强调色。 */
    val themePalette: ThemePalette = ThemePalette.INDIGO,
) {
    val hasCredentials: Boolean get() = username.isNotBlank() && password.isNotBlank()
    val canOpenTimetable: Boolean get() = localMode || hasCredentials || sessionCookie.isNotBlank() ||
        (username.isNotBlank() && (timetable != null || termTimetables.isNotEmpty()))

    val cachedTerms: Set<TermOption> get() = termTimetables.values.mapTo(mutableSetOf()) { TermOption(it.year, it.term) }

    fun timetableFor(year: Int, term: Int): Timetable? =
        termTimetables[TermOption(year, term).storageKey]

    fun examsFor(year: Int, term: Int): List<Exam> =
        exams[TermOption(year, term).storageKey].orEmpty()
}

data class UpdateInfo(
    val latestVersionCode: Long,
    val latestVersionName: String,
    val downloadUrl: String,
    val releaseNotes: String = "",
    val force: Boolean = false,
)
