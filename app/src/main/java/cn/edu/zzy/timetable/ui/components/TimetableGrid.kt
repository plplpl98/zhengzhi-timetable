package cn.edu.zzy.timetable.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import cn.edu.zzy.timetable.ui.theme.LocalTimetableDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
    onOverlapClick: (List<Course>) -> Unit,
    onEmptySlotClick: (CourseSlot) -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    val dark = LocalTimetableDarkTheme.current
    val dayCourses = remember(courses) { courses.groupBy { it.day } }
    val days = if (showWeekend || 6 in dayCourses || 7 in dayCourses) 1..7 else 1..5
    val maxSection = remember(classTimes.size, courses) {
        maxOf(classTimes.size, courses.maxOfOrNull { it.endSection } ?: 0)
    }
    val density = LocalDensity.current
    val fontScale = density.fontScale.coerceAtLeast(1f)
    val cellHeight = density.snappedSectionHeight()
    val timeColumnWidth = (44 * fontScale).dp
    val dates = remember(startDate, week, today) { TermCalendar.weekDates(startDate, week) }
    val todayColumn = dates.indexOf(today) + 1
    val colors = MaterialTheme.colorScheme
    val lineColor = colors.outlineVariant.copy(alpha = 0.45f)

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().background(colors.surfaceContainerLow)) {
            Box(Modifier.width(timeColumnWidth).height(50.dp), contentAlignment = Alignment.Center) {
                Text("节次", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            days.forEach { day ->
                DayHeader(
                    day = day,
                    date = dates.getOrNull(day - 1),
                    isToday = day == todayColumn,
                    modifier = Modifier.weight(1f).then(
                        if (onDayClick == null) Modifier else Modifier.clickable(
                            onClickLabel = "查看当天课程",
                        ) { onDayClick(day) },
                    ),
                )
            }
        }

        Spacer(Modifier.height(2.dp))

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
                        courses = dayCourses[day].orEmpty(),
                        day = day,
                        week = week,
                        onOverlapClick = onOverlapClick,
                        onEmptySlotClick = onEmptySlotClick,
                        cellHeight = cellHeight,
                        maxSection = maxSection,
                        isToday = day == todayColumn,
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
    val groupTint = androidx.compose.ui.graphics.lerp(colors.surfaceContainerLow, colors.primaryContainer, 0.25f)
    Column(modifier.background(colors.surfaceContainerLowest)) {
        for (section in 1..sections) {
            Column(
                Modifier
                    .height(cellHeight)
                    .fillMaxWidth()
                    .background(if (isShadedSection(section)) groupTint else Color.Transparent),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = section.toString(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurfaceVariant.copy(alpha = 0.85f),
                )
                val time = classTimes.getOrNull(section - 1)
                listOfNotNull(time?.start, time?.end).forEach { label ->
                    Text(
                        text = label,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun DayColumn(
    courses: List<Course>,
    day: Int,
    week: Int,
    onOverlapClick: (List<Course>) -> Unit,
    onEmptySlotClick: (CourseSlot) -> Unit,
    cellHeight: androidx.compose.ui.unit.Dp,
    maxSection: Int,
    isToday: Boolean,
    dark: Boolean,
    lineColor: Color,
    liveKey: String?,
    onCourseClick: (Course) -> Unit,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(courses) { layoutDay(courses) }
    val freeSections = remember(blocks, maxSection) { emptySections(blocks, maxSection) }
    val colors = MaterialTheme.colorScheme
    val todayTint = colors.primary.copy(alpha = if (dark) 0.16f else 0.09f)
    val groupTint = colors.surfaceContainerLow
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            for (section in 1..maxSection) {
                if (isShadedSection(section)) {
                    drawRect(
                        color = groupTint,
                        topLeft = Offset(0f, (section - 1) * cellHeight.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, cellHeight.toPx()),
                    )
                }
            }
            if (isToday) drawRect(todayTint)
            for (i in 1 until maxSection) {
                val y = i * cellHeight.toPx()
                drawLine(
                    color = lineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = (if (i % 2 == 0) 1.dp else 0.5.dp).toPx(),
                )
            }
            drawLine(
                color = lineColor,
                start = Offset(size.width, 0f),
                end = Offset(size.width, size.height),
                strokeWidth = 0.6.dp.toPx(),
            )
        }

        for (section in freeSections) {
            Box(
                Modifier
                    .offset(y = cellHeight * (section - 1))
                    .fillMaxWidth()
                    .height(cellHeight)
                    .semantics { contentDescription = "周${"一二三四五六日"[day - 1]}第${section}节，空课位" }
                    .clickable(role = Role.Button, onClickLabel = "添加课程") {
                        onEmptySlotClick(CourseSlot(day, section, week))
                    },
            )
        }

        blocks.forEach { block ->
            val course = block.courses.firstOrNull { it.key == liveKey } ?: block.courses.first()
            val overlap = block.courses.size > 1
            val palette = if (overlap) {
                CourseColors(colors.secondaryContainer, colors.onSecondaryContainer, colors.secondary)
            } else courseColors(course.name, dark)
            val shape = RoundedCornerShape(8.dp)
            val live = course.key == liveKey
            Row(
                modifier = Modifier
                    .offset(y = cellHeight * (block.startSection - 1))
                    .fillMaxWidth()
                    .height(cellHeight * (block.endSection - block.startSection + 1))
                    .padding(horizontal = 1.dp, vertical = 2.dp)
                    .clip(shape)
                    .background(palette.container)
                    .then(
                        if (live) Modifier.border(1.5.dp, palette.bar, shape) else Modifier,
                    )
                    .semantics {
                        if (live) stateDescription = "上课中"
                    }
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (overlap) "选择重叠课程" else "查看课程详情",
                    ) {
                        if (overlap) onOverlapClick(block.courses) else onCourseClick(course)
                    },
            ) {
                Box(Modifier.width(2.dp).fillMaxHeight().background(palette.bar))
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 3.dp, vertical = 3.dp),
                ) {
                    if (overlap) {
                        Text(
                            text = "${block.courses.size} 门",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.content,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = course.name,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.content,
                        maxLines = if (overlap) 1 else if (course.sectionSpan >= 2) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!overlap && course.room.isNotBlank()) {
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = course.room,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            color = palette.content,
                            maxLines = if (course.sectionSpan >= 2) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (live && block.endSection > block.startSection) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "上课中",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// Round once so stacking single rows and placing multi-row blocks use the same pixel grid.
internal fun androidx.compose.ui.unit.Density.snappedSectionHeight() =
    (52 * fontScale.coerceAtLeast(1f)).dp.roundToPx().toDp()

private fun isShadedSection(section: Int): Boolean = (section - 1) / 2 % 2 == 1

internal data class CourseBlock(val courses: List<Course>, val endSection: Int) {
    val startSection: Int get() = courses.first().startSection
}

/** Collapse connected overlaps, but keep back-to-back (non-overlapping) classes separate. */
internal fun layoutDay(courses: List<Course>): List<CourseBlock> = buildList {
    val sorted = courses.sortedWith(compareBy({ it.startSection }, { it.endSection }, { it.name }))
    var group = mutableListOf<Course>()
    var groupEnd = 0
    for (course in sorted) {
        if (group.isNotEmpty() && course.startSection > groupEnd) {
            add(CourseBlock(group, groupEnd))
            group = mutableListOf()
        }
        group.add(course)
        groupEnd = maxOf(groupEnd, course.endSection)
    }
    if (group.isNotEmpty()) add(CourseBlock(group, groupEnd))
}

internal fun emptySections(blocks: List<CourseBlock>, maxSection: Int): List<Int> = buildList {
    var nextSection = 1
    for (block in blocks) {
        addAll(nextSection until minOf(block.startSection, maxSection + 1))
        nextSection = block.endSection + 1
    }
    addAll(nextSection..maxSection)
}