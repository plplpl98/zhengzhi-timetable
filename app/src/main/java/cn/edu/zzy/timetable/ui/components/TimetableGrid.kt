package cn.edu.zzy.timetable.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import cn.edu.zzy.timetable.ui.theme.LocalTimetableDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import cn.edu.zzy.timetable.data.ClassTimeDefaults
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.LiveSchedule
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.TermCalendar
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 课程配色：容器色、文字色、左侧色条。 */
data class CourseColors(val container: Color, val content: Color, val bar: Color)

private val LightCourseSets = listOf(
    CourseColors(Color(0xFFE3EDFA), Color(0xFF315D91), Color(0xFF5281BA)),
    CourseColors(Color(0xFFEEE7F8), Color(0xFF684C8D), Color(0xFF8B6CB5)),
    CourseColors(Color(0xFFE3F1E8), Color(0xFF356D4C), Color(0xFF538C69)),
    CourseColors(Color(0xFFF9EBDD), Color(0xFF925B2C), Color(0xFFB47A47)),
    CourseColors(Color(0xFFF7E5E9), Color(0xFF925163), Color(0xFFB57387)),
    CourseColors(Color(0xFFDFF0EF), Color(0xFF326C69), Color(0xFF4C8E87)),
)

private val DarkCourseSets = listOf(
    CourseColors(Color(0xFF223449), Color(0xFFC2D9F4), Color(0xFF89ADD5)),
    CourseColors(Color(0xFF362E45), Color(0xFFDDCFF2), Color(0xFFB19ACD)),
    CourseColors(Color(0xFF243B30), Color(0xFFC1E2CE), Color(0xFF86B69B)),
    CourseColors(Color(0xFF433326), Color(0xFFF1D5BB), Color(0xFFD0A479)),
    CourseColors(Color(0xFF422C35), Color(0xFFF4CBD7), Color(0xFFCC94A6)),
    CourseColors(Color(0xFF213939), Color(0xFFBEE3E1), Color(0xFF86B9B3)),
)

fun courseColors(course: Course, dark: Boolean): CourseColors =
    courseColors(course.name, dark, course.colorIndex)

fun courseColors(name: String, dark: Boolean, index: Int? = null): CourseColors {
    val palette = if (dark) DarkCourseSets else LightCourseSets
    val resolved = index?.takeIf { it in palette.indices } ?: Math.floorMod(name.hashCode(), palette.size)
    return palette[resolved]
}

internal fun timetableDays(courses: List<Course>, showWeekend: Boolean): IntRange =
    if (showWeekend || courses.any { it.day in 6..7 }) 1..7 else 1..5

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
    now: LocalDateTime = LocalDateTime.now(),
    selectedDay: Int? = null,
) {
    val dark = LocalTimetableDarkTheme.current
    val dayCourses = remember(courses) { courses.groupBy { it.day } }
    val days = timetableDays(courses, showWeekend)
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
    val lineColor = colors.outlineVariant.copy(alpha = 0.30f)
    val clock = now.toLocalTime()
    val progress = remember(classTimes, clock) { sectionProgress(classTimes, clock) }

    AdaptiveWeekContent(modifier, timeColumnWidth, days.count(), fontScale) { titleSize ->
        Row(Modifier.fillMaxWidth().background(colors.surface)) {
            Box(Modifier.width(timeColumnWidth).height((54 * fontScale).dp), contentAlignment = Alignment.Center) {
                Text("节次", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            days.forEach { day ->
                DayHeader(
                    day = day,
                    date = dates[day - 1],
                    isToday = day == todayColumn,
                    selected = selectedDay == day,
                    modifier = Modifier.weight(1f).height((54 * fontScale).dp).then(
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
                        date = dates[day - 1],
                        today = today,
                        clock = clock,
                        classTimes = classTimes,
                        progress = if (day == todayColumn) progress else null,
                        titleSize = titleSize,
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
private fun AdaptiveWeekContent(
    modifier: Modifier,
    timeColumnWidth: Dp,
    dayCount: Int,
    fontScale: Float,
    content: @Composable ColumnScope.(Int) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Keep dates and cells on one scroll surface at large accessibility scales.
        val minWidth = timeColumnWidth + (45 * fontScale).dp * dayCount
        val width = maxOf(maxWidth, minWidth)
        val dayWidth = (width - timeColumnWidth).value / dayCount / fontScale
        val titleSize = when {
            dayWidth >= 86f -> 15
            dayWidth >= 62f -> 14
            else -> 13
        }
        val scroll = rememberScrollState()
        Column(Modifier.horizontalScroll(scroll, enabled = minWidth > maxWidth).width(width)) {
            content(titleSize)
        }
    }
}

@Composable
private fun DayHeader(
    day: Int,
    date: LocalDate,
    isToday: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val background = when {
        isToday -> colors.primary
        selected -> colors.primaryContainer
        else -> Color.Transparent
    }
    val ink = when {
        isToday -> colors.onPrimary
        selected -> colors.onPrimaryContainer
        else -> colors.onSurfaceVariant
    }
    Column(
        modifier = modifier.padding(2.dp).background(background, RoundedCornerShape(14.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(if (isToday) "今天" else "周${"一二三四五六日"[day - 1]}",
            style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1)
        Text(TermCalendar.monthDay(date), fontSize = 13.sp, lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
    }
}

@Composable
private fun SectionRail(
    sections: Int,
    cellHeight: Dp,
    classTimes: List<SectionTime>,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val groupTint = lerp(colors.surfaceContainerLow, colors.primaryContainer, 0.25f)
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
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurfaceVariant.copy(alpha = 0.85f),
                )
                val time = classTimes.getOrNull(section - 1)
                listOfNotNull(time?.start, time?.end).forEach { label ->
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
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
    cellHeight: Dp,
    maxSection: Int,
    isToday: Boolean,
    dark: Boolean,
    lineColor: Color,
    liveKey: String?,
    date: LocalDate,
    today: LocalDate,
    clock: LocalTime,
    classTimes: List<SectionTime>,
    progress: Float?,
    titleSize: Int,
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
            val palette = courseColors(course, dark)
            val shape = RoundedCornerShape(10.dp)
            val span = block.endSection - block.startSection + 1
            val status = courseStatus(course, date, today, clock, classTimes, liveKey)
            val live = status == "进行中"
            val ended = status == "已结束"
            val fill = if (ended) lerp(palette.container, colors.surface, 0.36f) else palette.container
            Row(
                modifier = Modifier
                    .offset(y = cellHeight * (block.startSection - 1))
                    .fillMaxWidth()
                    .height(cellHeight * span)
                    .padding(2.dp)
                    .clip(shape)
                    .background(fill)
                    .then(
                        if (live) Modifier.border(1.5.dp, palette.bar, shape) else Modifier,
                    )
                    .semantics {
                        if (status != null) stateDescription = status
                        if (overlap) contentDescription = "${block.courses.size} 门课程冲突，${course.name}等"
                    }
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (overlap) "选择重叠课程" else "查看课程详情",
                    ) {
                        if (overlap) onOverlapClick(block.courses) else onCourseClick(course)
                    },
            ) {
                Box(Modifier.width(2.dp).fillMaxHeight().background(if (overlap) colors.error else palette.bar))
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                ) {
                    if (overlap) {
                        Text(
                            text = "冲突×${block.courses.size}",
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.error,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = course.name,
                        fontSize = titleSize.sp,
                        lineHeight = (titleSize + 3).sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.content,
                        maxLines = when {
                            span == 1 && (status != null || overlap || course.room.isNotBlank()) -> 1
                            span == 1 -> 2
                            span == 2 -> 3
                            else -> 5
                        },
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (course.room.isNotBlank() && (span > 1 || !overlap && status == null)) {
                        Text(
                            text = course.room,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = palette.content,
                            maxLines = if (span >= 2 && !overlap) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (span > 1 && course.teacher.isNotBlank()) {
                        Text(course.teacher, fontSize = 11.sp, lineHeight = 14.sp,
                            color = palette.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (status != null) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = status,
                            fontSize = if (status == "即将开始" && titleSize == 13) 9.sp else 11.sp,
                            letterSpacing = 0.sp,
                            lineHeight = 14.sp,
                            fontWeight = if (live) FontWeight.Bold else FontWeight.Medium,
                            color = palette.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (progress != null) {
            val marker = colors.primary
            Canvas(Modifier.fillMaxSize()) {
                val y = cellHeight.toPx() * progress
                drawLine(marker.copy(alpha = 0.65f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                drawCircle(marker, 3.dp.toPx(), Offset(3.dp.toPx(), y))
            }
        }
    }
}

internal fun sectionProgress(times: List<SectionTime>, clock: LocalTime): Float? {
    for ((index, time) in times.withIndex()) {
        val start = LiveSchedule.parse(time.start) ?: continue
        val end = LiveSchedule.parse(time.end) ?: continue
        if (clock >= start && clock < end) {
            return index + (clock.toSecondOfDay() - start.toSecondOfDay()).toFloat() /
                (end.toSecondOfDay() - start.toSecondOfDay())
        }
    }
    return null
}

internal fun courseStatus(
    course: Course,
    date: LocalDate,
    today: LocalDate,
    clock: LocalTime,
    times: List<SectionTime>,
    liveKey: String?,
): String? {
    if (date < today) return "已结束"
    if (date > today) return null
    if (course.key == liveKey) return "进行中"
    val start = LiveSchedule.sectionStart(course, times) ?: return null
    val end = LiveSchedule.sectionEnd(course, times) ?: return null
    if (end <= start) return null
    return when {
        clock >= end -> "已结束"
        clock >= start -> "进行中"
        start.toSecondOfDay() - clock.toSecondOfDay() <= 30 * 60 -> "即将开始"
        else -> null
    }
}

// Round once so stacking single rows and placing multi-row blocks use the same pixel grid.
internal fun androidx.compose.ui.unit.Density.snappedSectionHeight() =
    (66 * fontScale.coerceAtLeast(1f)).dp.roundToPx().toDp()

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
