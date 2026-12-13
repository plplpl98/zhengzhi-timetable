package cn.edu.zzy.timetable.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.zzy.timetable.MainUiState
import cn.edu.zzy.timetable.data.ClassTimeDefaults
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.LiveSchedule
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.TermCalendar
import cn.edu.zzy.timetable.ui.components.CourseEditorDialog
import cn.edu.zzy.timetable.ui.components.CourseSlot
import cn.edu.zzy.timetable.ui.components.TimetableGrid
import cn.edu.zzy.timetable.ui.components.courseColors
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    state: MainUiState,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onCurrentWeek: () -> Unit,
    onRefresh: () -> Unit,
    onSelectWeek: (Int) -> Unit = {},
    onBindAccount: () -> Unit = {},
    onSaveCourse: (Course?, Course) -> Unit = { _, _ -> },
    onDeleteCourse: (Course) -> Unit = {},
) {
    val timetable = state.timetable
    val weekCourses = remember(timetable, state.selectedWeek) {
        timetable?.coursesOfWeek(state.selectedWeek).orEmpty()
    }
    var detailCourse by remember { mutableStateOf<Course?>(null) }
    var overlappingCourses by remember { mutableStateOf<List<Course>>(emptyList()) }
    var editorOpen by remember { mutableStateOf(false) }
    var editingCourse by remember { mutableStateOf<Course?>(null) }
    var editorSlot by remember { mutableStateOf<CourseSlot?>(null) }
    val openAddCourse: (CourseSlot?) -> Unit = { slot ->
        editingCourse = null
        editorSlot = slot
        editorOpen = true
    }
    var dayView by rememberSaveable { mutableStateOf(false) }
    var preferredDay by rememberSaveable { mutableIntStateOf(LocalDate.now().dayOfWeek.value) }
    val selectedDay = preferredDay
    val maxWeek = remember(timetable) { state.maxWeek }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val today = now.toLocalDate()
    val occurrences = remember(timetable, state.classTimes, maxWeek) {
        timetable?.let { LiveSchedule.occurrences(it, state.classTimes, maxWeek) }.orEmpty()
    }
    val upcoming = remember(occurrences, now) { LiveSchedule.currentOrNext(occurrences, now) }
    val currentWeek = remember(timetable?.startDate, maxWeek, today) {
        TermCalendar.currentWeek(timetable?.startDate, maxWeek, today)
    }
    LaunchedEffect(Unit) {
        while (true) {
            val clock = LocalDateTime.now()
            now = clock
            delay((60 - clock.second) * 1_000L - clock.nano / 1_000_000)
        }
    }
    val ongoing = upcoming?.takeIf { now >= it.start }
    val selectedLive = ongoing?.takeIf { state.selectedWeek == currentWeek }
    val defaultAddDay = if (dayView) selectedDay else 1

    val pagerState = rememberPagerState(
        initialPage = (state.selectedWeek - 1).coerceAtLeast(0),
        pageCount = { maxWeek },
    )
    val latestOnSelectWeek by rememberUpdatedState(onSelectWeek)
    LaunchedEffect(state.selectedWeek, maxWeek, dayView, timetable != null) {
        if (dayView || timetable == null) return@LaunchedEffect
        val target = (state.selectedWeek - 1).coerceIn(0, maxWeek - 1)
        if (pagerState.settledPage != target || pagerState.isScrollInProgress) {
            pagerState.scrollToPage(target)
        }
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != target) latestOnSelectWeek(page + 1)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            WeekCard(
                selectedWeek = state.selectedWeek,
                currentWeek = currentWeek,
                maxWeek = maxWeek,
                startDate = timetable?.startDate,
                weekCourseCount = weekCourses.size,
                onPreviousWeek = onPreviousWeek,
                onNextWeek = onNextWeek,
                onCurrentWeek = onCurrentWeek,
            )

            if (timetable != null && timetable.courses.isNotEmpty()) {
                val message = when {
                    ongoing != null -> "正在上课 · 还有 ${ongoing.minutesUntilEnd(now)} 分钟下课"
                    upcoming != null -> {
                        val date = upcoming.start.toLocalDate()
                        val day = when (date) {
                            today -> "今天"
                            today.plusDays(1) -> "明天"
                            else -> TermCalendar.monthDay(date)
                        }
                        "下一门课 · $day ${upcoming.start.toLocalTime()}"
                    }
                    occurrences.isNotEmpty() -> "恭喜！这个学期后面没有课啦 🎉"
                    else -> null
                }
                if (message != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(message, style = MaterialTheme.typography.labelLarge)
                            if (upcoming != null) Text(
                                upcoming.course.name, style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (state.localMode) {
                LocalModeBanner(onBindAccount = onBindAccount)
            }

            if (state.syncing) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                )
            }

            if (timetable == null) {
                NoTimetable(
                    onRefresh = onRefresh,
                    onAddCourse = { openAddCourse(null) },
                    localMode = state.localMode,
                    syncing = state.syncing,
                    modifier = Modifier.weight(1f),
                )
            } else {
                ViewModeRow(
                    dayView = dayView,
                    selectedDay = selectedDay,
                    today = today.dayOfWeek.value.takeIf { state.selectedWeek == currentWeek },
                    onToggle = { dayView = it },
                    onSelectDay = { preferredDay = it },
                    onAddCourse = { openAddCourse(null) },
                )
                if (weekCourses.isEmpty() && !dayView) {
                    val allEmpty = timetable.courses.isEmpty()
                    EmptyWeekBanner(
                        title = if (allEmpty) "这个学期还没有课程" else "本周没有课程",
                        subtitle = if (allEmpty) "手动添加课程，或登录教务同步课表" else "试试切换周次，或添加一节课程",
                        onAddCourse = { openAddCourse(null) },
                    )
                }
                if (dayView) {
                    DayAgenda(
                        courses = remember(weekCourses, selectedDay) { weekCourses.filter { it.day == selectedDay } },
                        day = selectedDay,
                        classTimes = state.classTimes,
                        liveKey = selectedLive?.course?.key,
                        onCourseClick = { detailCourse = it },
                        onAddCourse = { openAddCourse(null) },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.weight(1f),
                        pageSpacing = 10.dp,
                        beyondViewportPageCount = 1,
                    ) { page ->
                        val week = page + 1
                        val courses = remember(timetable, week) { timetable.coursesOfWeek(week) }
                        TimetableGrid(
                            courses = courses,
                            onDayClick = { day ->
                                onSelectWeek(week)
                                preferredDay = day
                                dayView = true
                            },
                            week = week,
                            startDate = timetable.startDate,
                            showWeekend = state.showWeekend,
                            classTimes = state.classTimes,
                            liveKey = ongoing?.course?.key?.takeIf { week == currentWeek },
                            today = today,
                            onCourseClick = { detailCourse = it },
                            onOverlapClick = { overlappingCourses = it },
                            onEmptySlotClick = { openAddCourse(it) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }


    }

    if (editorOpen) {
        CourseEditorDialog(
            initial = editingCourse,
            slot = editorSlot,
            maxWeek = maxWeek,
            defaultDay = defaultAddDay,
            existing = timetable?.courses.orEmpty(),
            onDismiss = { editorOpen = false },
            onConfirm = { draft ->
                onSaveCourse(editingCourse, draft)
                editorOpen = false
                detailCourse = null
            },
        )
    }

    if (overlappingCourses.isNotEmpty()) {
        OverlappingCoursesDialog(
            courses = overlappingCourses,
            onDismiss = { overlappingCourses = emptyList() },
            onSelect = { course ->
                overlappingCourses = emptyList()
                detailCourse = course
            },
        )
    }

    val detail = detailCourse
    if (detail != null) {
        CourseDetailSheet(
            course = detail,
            classTimes = state.classTimes,
            onDismiss = { detailCourse = null },
            onEdit = {
                editingCourse = detail
                editorSlot = null
                editorOpen = true
                detailCourse = null
            },
            onDelete = {
                detailCourse = null
                onDeleteCourse(detail)
            },
        )
    }
}

@Composable
private fun OverlappingCoursesDialog(
    courses: List<Course>,
    onDismiss: () -> Unit,
    onSelect: (Course) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${courses.size} 门课程时间重叠") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                courses.forEach { course ->
                    Surface(
                        onClick = { onSelect(course) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(course.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                listOf(dayText(course.day) + " 第 ${sectionText(course)} 节", course.room, course.teacher)
                                    .filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun ViewModeRow(
    dayView: Boolean,
    selectedDay: Int,
    today: Int?,
    onToggle: (Boolean) -> Unit,
    onSelectDay: (Int) -> Unit,
    onAddCourse: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FilterChip(selected = !dayView, onClick = { onToggle(false) }, label = { Text("周视图") })
        FilterChip(selected = dayView, onClick = { onToggle(true) }, label = { Text("日视图") })
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onAddCourse) {
            Icon(Icons.Rounded.Add, contentDescription = "添加课程")
        }
    }
    if (dayView) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (day in 1..7) {
                FilterChip(
                    selected = selectedDay == day,
                    onClick = { onSelectDay(day) },
                    label = { Text(if (day == today) "今天" else dayText(day)) },
                )
            }
        }
    }
}

@Composable
private fun DayAgenda(
    courses: List<Course>,
    day: Int,
    classTimes: List<SectionTime>,
    liveKey: String?,
    onCourseClick: (Course) -> Unit,
    onAddCourse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = "周${"一二三四五六日"[(day - 1).coerceIn(0, 6)]}的安排",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp, start = 4.dp),
        )
        if (courses.isEmpty()) {
            Surface(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Rounded.EventBusy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("这天没有课", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "可以添加一节，或切换到别的日子看看",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = onAddCourse) { Text("添加课程") }
                }
            }
        } else {
            courses.sortedWith(compareBy({ it.startSection }, { it.name })).forEach { course ->
                val palette = courseColors(course.name, dark)
                val live = course.key == liveKey
                val time = LiveSchedule.rangeText(course, classTimes)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clickable { onCourseClick(course) },
                    shape = RoundedCornerShape(18.dp),
                    color = palette.container,
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier.width(66.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = palette.bar,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = time.ifBlank { "第${course.startSection}节" },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.content,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "第 ${sectionText(course)} 节",
                                fontSize = 9.sp,
                                color = palette.content.copy(alpha = 0.7f),
                            )
                        }
                        Box(
                            Modifier
                                .width(1.dp)
                                .height(44.dp)
                                .background(palette.bar.copy(alpha = 0.35f)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = course.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (live) {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.bar,
                                    ) {
                                        Text(
                                            text = "上课中",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            if (course.room.isNotBlank()) {
                                Text(
                                    text = course.room,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.content.copy(alpha = 0.75f),
                                )
                            }
                            if (course.teacher.isNotBlank()) {
                                Text(
                                    text = course.teacher,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.content.copy(alpha = 0.65f),
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LocalModeBanner(onBindAccount: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        shape = RoundedCornerShape(14.dp),
        color = colors.secondaryContainer.copy(alpha = 0.7f),
    ) {
        Row(
            Modifier.padding(start = 13.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = colors.onSecondaryContainer,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "本地模式",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSecondaryContainer,
                )
                Text(
                    text = "课表仅保存在本机，可随时登录同步",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSecondaryContainer.copy(alpha = 0.75f),
                )
            }
            TextButton(onClick = onBindAccount) {
                Icon(
                    Icons.AutoMirrored.Rounded.Login,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("登录同步", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun WeekCard(
    selectedWeek: Int,
    currentWeek: Int,
    maxWeek: Int,
    startDate: String?,
    weekCourseCount: Int,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onCurrentWeek: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isCurrentWeek = selectedWeek == currentWeek
    val dateRange = remember(startDate, selectedWeek, currentWeek) {
        TermCalendar.dateRange(startDate, selectedWeek)
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPreviousWeek, enabled = selectedWeek > 1) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一周")
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (isCurrentWeek) "本周 · 第 $selectedWeek 周" else "第 $selectedWeek 周",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(dateRange, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onNextWeek, enabled = selectedWeek < maxWeek) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "下一周")
                }
            }
            if (!isCurrentWeek || weekCourseCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "$weekCourseCount 节安排",
                        modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!isCurrentWeek) {
                        TextButton(onClick = onCurrentWeek) { Text("回到本周") }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyWeekBanner(
    title: String,
    subtitle: String,
    onAddCourse: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
    ) {
        Row(
            Modifier.padding(start = 13.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.EventBusy,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.75f),
                )
            }
            TextButton(onClick = onAddCourse) {
                Text("添加", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun NoTimetable(
    onRefresh: () -> Unit,
    onAddCourse: () -> Unit,
    localMode: Boolean,
    syncing: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(76.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "还没有课表",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = if (localMode) {
                "先手动添加课程，或登录教务账号同步完整课表。"
            } else {
                "登录成功，但暂时没有拿到课表数据。检查网络后再试一次。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAddCourse) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("添加课程")
        }
        if (!localMode) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onRefresh, enabled = !syncing) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (syncing) "正在同步…" else "重新同步")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseDetailSheet(
    course: Course,
    classTimes: List<SectionTime>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val palette = courseColors(course.name, dark)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmDelete by remember { mutableStateOf(false) }
    val timeRange = LiveSchedule.rangeText(course, classTimes)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(5.dp)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(palette.bar),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = course.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = weeksText(course),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (course.custom) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "自定义",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(Modifier.height(6.dp))
            DetailRow(Icons.Rounded.AccessTime, "时间", dayText(course.day) + " 第 ${sectionText(course)} 节")
            if (timeRange.isNotBlank()) {
                DetailRow(Icons.Rounded.AccessTime, "节次时间", timeRange)
            }
            if (course.teacher.isNotBlank()) {
                DetailRow(Icons.Rounded.Person, "教师", course.teacher)
            }
            if (course.room.isNotBlank()) {
                DetailRow(Icons.Rounded.MeetingRoom, "地点", course.room)
            }
            if (course.campus.isNotBlank()) {
                DetailRow(Icons.Rounded.School, "校区", course.campus)
            }
            if (course.rawWeeks.isNotBlank()) {
                DetailRow(Icons.Rounded.CalendarMonth, "周次", course.rawWeeks)
            }
            if (course.courseCode.isNotBlank()) {
                DetailRow(Icons.Rounded.LocationOn, "课程代码", course.courseCode)
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("编辑")
                }
                TextButton(
                    onClick = { confirmDelete = true },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (course.custom) "删除" else "隐藏")
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (course.custom) {
                    "这是你手动添加的课程，同步教务课表时会保留。"
                } else {
                    "课表信息来自学校教务系统，已缓存到本机。删除后可在「我的 → 已隐藏课程」恢复。"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
            Spacer(Modifier.height(22.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(if (course.custom) "删除课程？" else "隐藏这门课？") },
            text = {
                Text(
                    if (course.custom) {
                        "「${course.name}」将从课表中移除，此操作无法撤销。"
                    } else {
                        "「${course.name}」会从课表中隐藏，之后同步也不会再出现，可在设置中恢复。"
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text(if (course.custom) "删除" else "隐藏") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp).padding(top = 1.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(58.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun dayText(day: Int): String = "周${"一二三四五六日"[(day - 1).coerceIn(0, 6)]}"

private fun sectionText(course: Course): String =
    if (course.startSection == course.endSection) "${course.startSection}"
    else "${course.startSection}-${course.endSection}"

private fun weeksText(course: Course): String {
    if (course.rawWeeks.isNotBlank()) return course.rawWeeks
    if (course.weeks.isEmpty()) return "每周"
    val sorted = course.weeks.sorted()
    val parts = mutableListOf<String>()
    var start = sorted.first()
    var previous = start
    for (week in sorted.drop(1)) {
        if (week == previous + 1) {
            previous = week
        } else {
            parts.add(if (start == previous) "$start" else "$start-$previous")
            start = week
            previous = week
        }
    }
    parts.add(if (start == previous) "$start" else "$start-$previous")
    return "第 ${parts.joinToString(",")} 周"
}