package cn.edu.zzy.timetable.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.zzy.timetable.data.ClassTimeDefaults
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.TermCalendar
import java.time.LocalDate

/** 课程配色：容器色、文字色、左侧色条。 */
data class CourseColors(val container: Color, val content: Color, val bar: Color)

private val LightCourseSets = listOf(
    CourseColors(Color(0xFFE7EEFF), Color(0xFF1A4291), Color(0xFF3F6BE0)),
    CourseColors(Color(0xFFE2F6EC), Color(0xFF1B5E3B), Color(0xFF3FA371)),
    CourseColors(Color(0xFFFFEBDD), Color(0xFF8A4A16), Color(0xFFE07A32)),
    CourseColors(Color(0xFFEFE6FF), Color(0xFF56309A), Color(0xFF8B63D9)),
    CourseColors(Color(0xFFFFE6EE), Color(0xFF8F2F52), Color(0xFFD7658C)),
    CourseColors(Color(0xFFDFF4F5), Color(0xFF14565C), Color(0xFF2FA6B0)),
    CourseColors(Color(0xFFFFF4D4), Color(0xFF6C5200), Color(0xFFD1A52A)),
    CourseColors(Color(0xFFFFE7E3), Color(0xFF8A2B24), Color(0xFFDB6A5F)),
)

private val DarkCourseSets = listOf(
    CourseColors(Color(0xFF1B2A4A), Color(0xFFBFD0FF), Color(0xFF7E9CFF)),
    CourseColors(Color(0xFF17332B), Color(0xFFB7E3D0), Color(0xFF63C9A8)),
    CourseColors(Color(0xFF3A2818), Color(0xFFFFD2AE), Color(0xFFFF9E58)),
    CourseColors(Color(0xFF2B2140), Color(0xFFDCC8FF), Color(0xFFB790FF)),
    CourseColors(Color(0xFF3A1F2A), Color(0xFFFFC9D8), Color(0xFFF278A0)),
    CourseColors(Color(0xFF153034), Color(0xFFB7E7EC), Color(0xFF5BC8D4)),
    CourseColors(Color(0xFF332A12), Color(0xFFFFE7A8), Color(0xFFE7C05A)),
    CourseColors(Color(0xFF3A1F1F), Color(0xFFFFCAC4), Color(0xFFF07F72)),
)

fun courseColors(name: String, dark: Boolean): CourseColors {
    val palette = if (dark) DarkCourseSets else LightCourseSets
    val hash = name.hashCode()
    val index = ((hash % palette.size) + palette.size) % palette.size
    return palette[index]
}

@Composable
fun TimetableGrid(
    courses: List<Course>,
    week: Int,
    startDate: String,
    showWeekend: Boolean,
    onCourseClick: (Course) -> Unit,
    modifier: Modifier = Modifier,
    classTimes: List<SectionTime> = ClassTimeDefaults.times,
    liveKey: String? = null,
    onDayClick: ((Int) -> Unit)? = null,
) {
    val dark = isSystemInDarkTheme()
    val hasWeekendCourse = courses.any { it.day > 5 }
    val showDays = showWeekend || hasWeekendCourse
    val days = if (showDays) (1..7).toList() else (1..5).toList()
    val maxSection = maxOf(classTimes.size, courses.maxOfOrNull { it.endSection } ?: 0)
    val cellHeight = 60.dp
    val timeColumnWidth = 40.dp
    val today = LocalDate.now()
    val dates = TermCalendar.weekDates(startDate, week)
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(timeColumnWidth))
            days.forEach { day ->
                DayHeader(
                    day = day,
                    date = dates.getOrNull(day - 1),
                    isToday = today.dayOfWeek.value == day && today in dates,
                    modifier = Modifier.weight(1f).then(
                        if (onDayClick == null) Modifier else Modifier.clickable(
                            onClickLabel = "查看当天课程",
                        ) { onDayClick(day) },
                    ),
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(cellHeight * maxSection),
            ) {
                SectionRail(
                    sections = maxSection,
                    cellHeight = cellHeight,
                    classTimes = classTimes,
                    modifier = Modifier.width(timeColumnWidth).fillMaxHeight(),
                )
                days.forEach { day ->
                    DayColumn(
                        courses = courses.filter { it.day == day },
                        cellHeight = cellHeight,
                        maxSection = maxSection,
                        isToday = today.dayOfWeek.value == day && today in dates,
                        dark = dark,
                        lineColor = lineColor,
                        liveKey = liveKey,
                        onCourseClick = onCourseClick,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DayHeader(
    day: Int,
    date: LocalDate?,
    isToday: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isToday) {
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = colors.primary,
                modifier = Modifier.width(40.dp).height(46.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "周${"一二三四五六日"[day - 1]}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = date?.let(TermCalendar::monthDay).orEmpty(),
                        fontSize = 9.sp,
                        color = colors.onPrimary.copy(alpha = 0.8f),
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(40.dp).height(46.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "周${"一二三四五六日"[day - 1]}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = date?.let(TermCalendar::monthDay).orEmpty(),
                    fontSize = 9.sp,
                    color = colors.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Composable
private fun SectionRail(
    sections: Int,
    cellHeight: androidx.compose.ui.unit.Dp,
    classTimes: List<SectionTime>,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        for (section in 1..sections) {
            Column(
                Modifier
                    .height(cellHeight)
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top,
            ) {
                Text(
                    text = section.toString(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurfaceVariant.copy(alpha = 0.85f),
                )
                Text(
                    text = classTimes.getOrNull(section - 1)?.start.orEmpty(),
                    fontSize = 7.sp,
                    lineHeight = 8.5.sp,
                    color = colors.onSurfaceVariant.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun DayColumn(
    courses: List<Course>,
    cellHeight: androidx.compose.ui.unit.Dp,
    maxSection: Int,
    isToday: Boolean,
    dark: Boolean,
    lineColor: Color,
    liveKey: String?,
    onCourseClick: (Course) -> Unit,
    modifier: Modifier = Modifier,
) {
    val laidCourses = remember(courses) { layoutDay(courses) }
    val todayTint = MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.07f else 0.035f)
    BoxWithConstraints(
        modifier = modifier.background(if (isToday) todayTint else Color.Transparent),
    ) {
        val maxWidth = this.maxWidth
        Canvas(Modifier.fillMaxSize()) {
            for (i in 1 until maxSection) {
                val y = i * cellHeight.toPx()
                drawLine(
                    color = lineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 0.6.dp.toPx(),
                )
            }
            drawLine(
                color = lineColor,
                start = Offset(size.width, 0f),
                end = Offset(size.width, size.height),
                strokeWidth = 0.6.dp.toPx(),
            )
        }

        laidCourses.forEach { laid ->
            val course = laid.course
            val laneWidth = maxWidth / laid.lanes
            val palette = courseColors(course.name, dark)
            val shape = RoundedCornerShape(11.dp)
            val live = course.key == liveKey
            Row(
                modifier = Modifier
                    .offset(
                        x = laneWidth * laid.lane + 1.dp,
                        y = cellHeight * (course.startSection - 1) + 2.dp,
                    )
                    .width(maxOf(1.dp, laneWidth - 2.dp))
                    .height(maxOf(1.dp, cellHeight * course.sectionSpan - 4.dp))
                    .clip(shape)
                    .background(palette.container)
                    .then(
                        if (live) Modifier.border(1.5.dp, palette.bar, shape) else Modifier,
                    )
                    .clickable { onCourseClick(course) },
            ) {
                Box(Modifier.width(3.dp).fillMaxHeight().background(palette.bar))
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(start = 4.dp, end = 3.dp, top = 4.dp, bottom = 2.dp),
                ) {
                    Text(
                        text = course.name,
                        fontSize = if (course.sectionSpan >= 2) 10.5.sp else 9.5.sp,
                        lineHeight = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.content,
                        maxLines = if (course.sectionSpan >= 3) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (course.sectionSpan >= 2 && course.room.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = course.room,
                            fontSize = 8.5.sp,
                            lineHeight = 10.sp,
                            color = palette.content.copy(alpha = 0.72f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (live) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "上课中",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.bar,
                        )
                    }
                }
            }
        }
    }
}

private data class LaidCourse(
    val course: Course,
    val lane: Int,
    val lanes: Int,
)

private fun layoutDay(courses: List<Course>): List<LaidCourse> {
    if (courses.isEmpty()) return emptyList()
    val sorted = courses.sortedWith(compareBy({ it.startSection }, { it.endSection }))
    val result = mutableListOf<LaidCourse>()
    var group = mutableListOf<Course>()
    var groupEnd = -1

    fun emitGroup() {
        if (group.isEmpty()) return
        val lanes = mutableListOf<MutableList<Course>>()
        group.forEach { course ->
            val lane = lanes.indexOfFirst { lane ->
                lane.none { existing -> overlaps(existing, course) }
            }.let { if (it >= 0) it else { lanes.add(mutableListOf()); lanes.lastIndex } }
            lanes[lane].add(course)
        }
        lanes.forEachIndexed { laneIndex, laneCourses ->
            laneCourses.forEach { course ->
                result.add(LaidCourse(course, laneIndex, lanes.size))
            }
        }
        group = mutableListOf()
        groupEnd = -1
    }

    sorted.forEach { course ->
        if (group.isNotEmpty() && course.startSection > groupEnd) emitGroup()
        group.add(course)
        groupEnd = maxOf(groupEnd, course.endSection)
    }
    emitGroup()
    return result
}

private fun overlaps(a: Course, b: Course): Boolean =
    a.startSection <= b.endSection && a.endSection >= b.startSection