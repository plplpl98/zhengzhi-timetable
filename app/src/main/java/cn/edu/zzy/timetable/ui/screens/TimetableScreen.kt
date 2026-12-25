package cn.edu.zzy.timetable.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.MainUiState
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.LiveSchedule
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.TermCalendar
import cn.edu.zzy.timetable.data.TermOption
import cn.edu.zzy.timetable.ui.components.CourseEditorDialog
import cn.edu.zzy.timetable.ui.components.CourseSearchSheet
import cn.edu.zzy.timetable.ui.components.CourseSlot
import cn.edu.zzy.timetable.ui.components.TimetableGrid
import cn.edu.zzy.timetable.ui.components.WeekPickerDialog
import cn.edu.zzy.timetable.ui.components.courseColors
import cn.edu.zzy.timetable.ui.components.firstWeekOf
import cn.edu.zzy.timetable.ui.theme.LocalTimetableDarkTheme
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    state: MainUiState,
    agenda: Boolean,
    selectedDay: Int,
    onSelectDay: (Int) -> Unit,
    onOpenAgenda: () -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onCurrentWeek: () -> Unit,
    onRefresh: () -> Unit,
    onSelectWeek: (Int) -> Unit = {},
    onSaveCourse: (Course?, Course) -> Unit = { _, _ -> },
    onDeleteCourse: (Course) -> Unit = {},
) {
    val timetable = state.timetable
    var exportWeek by rememberSaveable { mutableStateOf<Int?>(null) }
    exportWeek?.let { week ->
        if (timetable != null) WeekImageDialog(timetable, week, state.classTimes, state.showWeekend) {
            exportWeek = null
        }
    }
    var detail by remember { mutableStateOf<Course?>(null) }
    var weekPickerOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var overlaps by remember { mutableStateOf<List<Course>>(emptyList()) }
    val haptics = LocalHapticFeedback.current
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Course?>(null) }
    var slot by remember { mutableStateOf<CourseSlot?>(null) }
    fun edit(course: Course? = null, at: CourseSlot? = null) {
        editing = course
        slot = at
        detail = null
        editorOpen = true
    }
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            val clock = LocalDateTime.now()
            value = clock
            delay((60 - clock.second) * 1_000L - clock.nano / 1_000_000)
        }
    }
    val today = now.toLocalDate()
    val week = state.selectedWeek
    val dates = remember(timetable?.startDate, week, today) { TermCalendar.weekDates(timetable?.startDate, week) }
    val weekCourses = remember(timetable, week) { timetable?.coursesOfWeek(week).orEmpty() }
    val todaySchedule = remember(timetable, state.classTimes, state.maxWeek, today) {
        timetable?.let { table ->
            LiveSchedule.occurrences(table, state.classTimes, state.maxWeek).filter { it.start.toLocalDate() == today }
        }.orEmpty()
    }
    val currentOrNext = LiveSchedule.currentOrNext(todaySchedule, now)
    val ongoing = currentOrNext?.takeIf { now >= it.start }
    val goToday = {
        onSelectDay(today.dayOfWeek.value)
        onCurrentWeek()
    }
    Column(Modifier.fillMaxSize()) {
        if (state.syncing) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
        if (timetable == null) {
            EmptySchedule(
                title = if (state.syncing) "正在同步课表" else "还没有课表",
                description = if (state.localMode) "手动添加课程，或登录教务同步课表。" else "可重新同步教务课表，或手动添加课程。",
                onAdd = { edit() },
                retry = if (state.localMode || state.syncing) null else onRefresh,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            )
        } else {
            val heading: @Composable () -> Unit = {
                WeekNavigation(
                    week = week,
                    maxWeek = state.maxWeek,
                    currentTermWeek = state.currentWeek,
                    onPreviousWeek = onPreviousWeek,
                    onNextWeek = onNextWeek,
                    onToday = goToday,
                    onAdd = { edit() },
                    onOpenWeekPicker = { weekPickerOpen = true },
                    onSearch = { searchOpen = true },
                )
            }
            if (agenda) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    heading()
                    AgendaDates(dates, today, selectedDay, onSelectDay)
                    val date = dates[selectedDay - 1]
                    if (date == today) {
                        NextCourseCard(currentOrNext, todaySchedule.isNotEmpty(), now) { detail = it }
                    }
                    val courses = weekCourses.filter { it.day == selectedDay }
                    DayAgenda(date, courses, state.classTimes, now, { detail = it }, { edit() })
                }
            } else {
                val pager = rememberPagerState(initialPage = (week - 1).coerceIn(0, state.maxWeek - 1)) { state.maxWeek }
                val selectWeek by rememberUpdatedState(onSelectWeek)
                LaunchedEffect(week, state.maxWeek) {
                    val target = (week - 1).coerceIn(0, state.maxWeek - 1)
                    if (pager.settledPage != target || pager.isScrollInProgress) pager.scrollToPage(target)
                    snapshotFlow { pager.settledPage }.collect {
                        if (it != target) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectWeek(it + 1)
                        }
                    }
                }
                val summary: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier.verticalScroll(rememberScrollState())) {
                        heading()
                        Text("${TermCalendar.dateRange(timetable.startDate, week)}  ·  ${weekCourses.size} 堂课",
                            Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                    }
                }
                val grid: @Composable (Modifier) -> Unit = { modifier ->
                    HorizontalPager(state = pager, modifier = modifier, pageSpacing = 16.dp) { page ->
                        val pageWeek = page + 1
                        val courses = remember(timetable, pageWeek) { timetable.coursesOfWeek(pageWeek) }
                        TimetableGrid(
                            courses = courses,
                            week = pageWeek,
                            startDate = timetable.startDate,
                            showWeekend = state.showWeekend,
                            classTimes = state.classTimes,
                            liveKey = ongoing?.course?.key?.takeIf { pageWeek == week && today in dates },
                            today = today,
                            now = now,
                            selectedDay = selectedDay,
                            onDayClick = { day ->
                                onSelectWeek(pageWeek)
                                onSelectDay(day)
                                onOpenAgenda()
                            },
                            onCourseClick = { detail = it },
                            onOverlapClick = { overlaps = it },
                            onEmptySlotClick = { edit(at = it) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    if (maxWidth >= 840.dp || (maxWidth >= 620.dp && maxHeight < 430.dp)) {
                        val panelWidth = (maxWidth * 0.37f).coerceIn(280.dp, 384.dp)
                        Row(Modifier.fillMaxSize()) {
                            summary(Modifier.width(panelWidth))
                            grid(Modifier.weight(1f))
                        }
                    } else {
                        val limit = maxHeight * 0.52f
                        PullToRefreshBox(
                            isRefreshing = state.syncing,
                            onRefresh = onRefresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Column(Modifier.fillMaxSize()) {
                                summary(Modifier.heightIn(max = limit))
                                grid(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
    if (editorOpen) {
        CourseEditorDialog(
            initial = editing,
            slot = slot,
            maxWeek = state.maxWeek,
            defaultDay = selectedDay,
            existing = timetable?.courses.orEmpty(),
            onDismiss = { editorOpen = false },
            onConfirm = { draft ->
                onSaveCourse(editing, draft)
                editorOpen = false
            },
        )
    }
    if (overlaps.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { overlaps = emptyList() },
            title = { Text("${overlaps.size} 门课程时间重叠") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    overlaps.forEach { course ->
                        Surface(
                            onClick = { overlaps = emptyList(); detail = course },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(course.name, style = MaterialTheme.typography.titleSmall)
                                Text(listOf(sectionText(course), course.room, course.teacher).filter(String::isNotBlank).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { overlaps = emptyList() }) { Text("关闭") } },
        )
    }
    if (weekPickerOpen) {
        WeekPickerDialog(
            week = week,
            maxWeek = state.maxWeek,
            currentTermWeek = state.currentWeek.takeIf { it in 1..state.maxWeek },
            term = timetable?.let { TermOption(it.year, it.term).label }.orEmpty(),
            onDismiss = { weekPickerOpen = false },
            onSelectWeek = { onSelectWeek(it) },
        )
    }
    if (searchOpen && timetable != null) {
        CourseSearchSheet(
            courses = timetable.courses,
            currentWeek = week,
            onDismiss = { searchOpen = false },
            onPick = { course ->
                searchOpen = false
                val target = if (course.inWeek(week)) week else firstWeekOf(course, week)
                onSelectWeek(target)
                onSelectDay(course.day)
                detail = course
            },
        )
    }
    detail?.let { course ->
        CourseDetailSheet(course, state.classTimes, { detail = null }, { edit(course) }, {
            detail = null
            onDeleteCourse(course)
        })
    }
}

@Composable
private fun WeekNavigation(
    week: Int,
    maxWeek: Int,
    currentTermWeek: Int,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onToday: () -> Unit,
    onAdd: () -> Unit,
    onOpenWeekPicker: () -> Unit,
    onSearch: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPreviousWeek()
            },
            enabled = week > 1,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(Icons.Rounded.ChevronLeft, "上一周", Modifier.size(22.dp))
        }
        Surface(
            onClick = onOpenWeekPicker,
            shape = RoundedCornerShape(50),
            color = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
            modifier = Modifier.semantics {
                contentDescription = "切换教学周，当前第 $week 周，共 $maxWeek 周"
                stateDescription = if (week == currentTermWeek) "当前周" else "非当前周"
            },
        ) {
            Row(
                Modifier.padding(start = 14.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Crossfade(targetState = week, animationSpec = tween(150), label = "教学周") { number ->
                    Text("第 $number 周", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Icon(Icons.Rounded.ExpandMore, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            }
        }
        IconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onNextWeek()
            },
            enabled = week < maxWeek,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(Icons.Rounded.ChevronRight, "下一周", Modifier.size(22.dp))
        }
        if (week != currentTermWeek && currentTermWeek in 1..maxWeek) {
            Text(
                text = "回本周",
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onToday)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSearch, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.Search, "搜索课程", Modifier.size(20.dp))
        }
        FilledIconButton(onClick = onAdd, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.Add, "添加课程", Modifier.size(20.dp))
        }
    }
}

private fun remaining(until: LocalDateTime, now: LocalDateTime): String {
    val mins = ((Duration.between(now, until).toMillis() + 59_999) / 60_000).coerceAtLeast(1)
    return if (mins <= 60) "$mins 分钟" else "${mins / 60} 小时 ${mins % 60} 分钟"
}

@Composable
private fun NextCourseCard(
    occurrence: LiveSchedule.Occurrence?,
    hadClasses: Boolean,
    now: LocalDateTime,
    onOpen: (Course) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val active = occurrence != null && now >= occurrence.start
    val heading = when {
        active -> "正在上课"
        occurrence != null -> "下一节课程"
        hadClasses -> "今日课程已结束"
        else -> "今天没有课，好好休息吧"
    }
    Surface(
        onClick = { occurrence?.course?.let(onOpen) },
        enabled = occurrence != null,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).animateContentSize(),
        shape = RoundedCornerShape(20.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(if (occurrence == null) Icons.Rounded.CheckCircle else Icons.Rounded.AccessTime, null, Modifier.size(20.dp))
                Text(heading, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                if (occurrence != null) {
                    val countdown = if (active) "${remaining(occurrence.end, now)}后下课" else "${remaining(occurrence.start, now)}后上课"
                    Text(countdown, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
                }
            }
            if (occurrence != null) {
                val course = occurrence.course
                Text(course.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${occurrence.start.toLocalTime()} – ${occurrence.end.toLocalTime()}  ·  ${sectionText(course)}",
                    style = MaterialTheme.typography.bodyMedium)
                Text("${course.room.ifBlank { "教室待定" }}  ·  ${course.teacher.ifBlank { "教师待定" }}",
                    style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun AgendaDates(dates: List<LocalDate>, today: LocalDate, selectedDay: Int, onSelectDay: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup()) {
        dates.forEach { date ->
            val day = date.dayOfWeek.value
            val selected = selectedDay == day
            val isToday = date == today
            val tint by animateColorAsState(if (selected) colors.primaryContainer else colors.background, tween(160), label = "选中日期")
            val text = if (selected) colors.onPrimaryContainer else if (isToday) colors.primary else colors.onSurface
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(tint)
                    .selectable(selected, role = Role.Tab) { onSelectDay(day) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (isToday) "今" else "一二三四五六日"[day - 1].toString(), color = text, style = MaterialTheme.typography.labelMedium)
                Text(date.dayOfMonth.toString(), color = text, style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isToday || selected) FontWeight.Bold else FontWeight.Normal)
                Box(Modifier.size(5.dp).background(if (isToday) colors.primary else tint, CircleShape))
            }
        }
    }
}

@Composable
private fun DayAgenda(
    date: LocalDate,
    courses: List<Course>,
    times: List<SectionTime>,
    now: LocalDateTime,
    onOpen: (Course) -> Unit,
    onAdd: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalTimetableDarkTheme.current
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${date.monthValue} 月 ${date.dayOfMonth} 日  周${"一二三四五六日"[date.dayOfWeek.value - 1]}  ·  ${courses.size} 堂课",
            style = MaterialTheme.typography.titleMedium)
        if (courses.isEmpty()) {
            EmptySchedule("这天没有课", "切换日期，或安排一节新课程。", onAdd)
        }
        courses.sortedBy { LiveSchedule.sectionStart(it, times) ?: java.time.LocalTime.MAX }.forEachIndexed { index, course ->
            val palette = courseColors(course, dark)
            val start = LiveSchedule.sectionStart(course, times)?.let { date.atTime(it) }
            val end = LiveSchedule.sectionEnd(course, times)?.let { date.atTime(it) }
            val status = when {
                start == null || end == null -> "时间待定"
                now >= end -> "已结束"
                now >= start -> "正在进行"
                start <= now.plusMinutes(30) -> "即将开始"
                else -> "待上课"
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.width((54 * scale).dp).padding(top = 16.dp)) {
                    Text(start?.toLocalTime()?.toString() ?: "--:--", style = MaterialTheme.typography.titleSmall)
                    Text(end?.toLocalTime()?.toString() ?: "--:--", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Column(Modifier.fillMaxHeight().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(10.dp).background(palette.bar, CircleShape))
                    if (index < courses.lastIndex) Spacer(Modifier.width(2.dp).weight(1f).background(colors.outlineVariant))
                }
                Surface(onClick = { onOpen(course) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp),
                    color = palette.container, contentColor = palette.content) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("$status  ·  ${sectionText(course)}", style = MaterialTheme.typography.labelMedium)
                        Text(course.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val meta = listOf(course.room, course.teacher).filter(String::isNotBlank).joinToString(" · ")
                        if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodyMedium)
                        if (course.note.isNotBlank()) Text(course.note, style = MaterialTheme.typography.bodySmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySchedule(title: String, description: String, onAdd: () -> Unit, retry: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
        Icon(Icons.Rounded.EventBusy, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(description, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        FilledTonalButton(onClick = onAdd) { Text("添加课程") }
        if (retry != null) TextButton(onClick = retry) { Text("重新同步") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseDetailSheet(
    course: Course,
    times: List<SectionTime>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = courseColors(course, LocalTimetableDarkTheme.current)
    var confirmDelete by remember { mutableStateOf(false) }
    val action = if (course.custom) "删除" else "隐藏"
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(12.dp).background(palette.bar, CircleShape))
                Text(course.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (course.custom) Text("自定义", style = MaterialTheme.typography.labelMedium)
            }
            HorizontalDivider()
            DetailRow(Icons.Rounded.Person, "教师", course.teacher.ifBlank { "待定" })
            DetailRow(Icons.Rounded.MeetingRoom, "教室", course.room.ifBlank { "待定" })
            if (course.campus.isNotBlank()) DetailRow(Icons.Rounded.School, "校区", course.campus)
            DetailRow(Icons.Rounded.AccessTime, "时间", "周${"一二三四五六日"[course.day - 1]}  ${LiveSchedule.rangeText(course, times)}  ${sectionText(course)}")
            DetailRow(Icons.Rounded.CalendarMonth, "周次", weeksText(course))
            if (course.courseCode.isNotBlank()) DetailRow(Icons.Rounded.Tag, "课程代码", course.courseCode)
            DetailRow(Icons.AutoMirrored.Rounded.Notes, "备注", course.note.ifBlank { "暂无备注" })
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("编辑")
                }
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(action)
                }
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("${action}课程？") },
        text = { Text(if (course.custom) "「${course.name}」将从课表中移除，此操作无法撤销。" else "「${course.name}」将从课表中隐藏，之后可在设置中恢复。") },
        confirmButton = { TextButton(onClick = onDelete) { Text(action, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
    )
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Text(label, Modifier.width(68.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun sectionText(course: Course): String = if (course.startSection == course.endSection) "第 ${course.startSection} 节"
    else "第 ${course.startSection}–${course.endSection} 节"

private fun weeksText(course: Course): String {
    val weeks = course.weeks.sorted()
    if (weeks.isEmpty()) return course.rawWeeks.ifBlank { "每周" }
    val parity = when {
        weeks.size == 1 -> ""
        weeks.all { it % 2 == 1 } -> "单周"
        weeks.all { it % 2 == 0 } -> "双周"
        else -> ""
    }
    val step = if (parity.isEmpty()) 1 else 2
    val ranges = mutableListOf<String>()
    var first = weeks.first()
    weeks.forEachIndexed { index, week ->
        if (weeks.getOrNull(index + 1) != week + step) {
            ranges += if (first == week) "$week" else "$first–$week"
            first = weeks.getOrNull(index + 1) ?: week
        }
    }
    val label = course.rawWeeks.ifBlank { "第 ${ranges.joinToString("、")} 周" }
    return if (parity.isEmpty() || parity.first() in label) label else "$label · $parity"
}
