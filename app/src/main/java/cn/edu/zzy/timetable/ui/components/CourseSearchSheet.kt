package cn.edu.zzy.timetable.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.ui.theme.LocalTimetableDarkTheme

/**
 * 课程检索：按课程名 / 教师 / 教室 / 课程代码过滤，结果点一下就跳到那门课所在的周与日。
 * 纯函数便于单元测试（见 CourseSearchTest）。
 */
internal fun searchCourses(courses: List<Course>, query: String): List<Course> {
    val trimmed = query.trim()
    val matched = if (trimmed.isEmpty()) courses else courses.filter { course ->
        course.name.contains(trimmed, ignoreCase = true) ||
            course.teacher.contains(trimmed, ignoreCase = true) ||
            course.room.contains(trimmed, ignoreCase = true) ||
            course.courseCode.contains(trimmed, ignoreCase = true)
    }
    return matched
        .distinctBy { it.key }
        .sortedWith(compareBy({ it.day }, { it.startSection }, { it.name }))
}

/** 课程第一次出现在第几周，用于检索跳转。 */
internal fun firstWeekOf(course: Course, fallback: Int): Int = course.weeks.minOrNull() ?: fallback

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseSearchSheet(
    courses: List<Course>,
    currentWeek: Int,
    onDismiss: () -> Unit,
    onPick: (Course) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(courses, query) { searchCourses(courses, query) }
    val focus = remember { FocusRequester() }
    val haptics = LocalHapticFeedback.current
    val dark = LocalTimetableDarkTheme.current
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = colors.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 16.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                placeholder = { Text("搜索课程、教师或教室") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(20.dp)) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, "清空搜索")
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.requestFocus() }),
            )
            Text(
                text = if (query.isBlank()) "共 ${results.size} 门课程" else "${results.size} 条匹配",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            if (results.isEmpty()) {
                Box(Modifier.fillMaxWidth().heightIn(min = 180.dp), contentAlignment = Alignment.Center) {
                    Text("没有找到相关课程", style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(results, key = { it.key }) { course ->
                        val palette = courseColors(course, dark)
                        val targetWeek = if (course.inWeek(currentWeek)) currentWeek else firstWeekOf(course, currentWeek)
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPick(course)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = palette.container,
                            contentColor = palette.content,
                        ) {
                            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).background(palette.bar, CircleShape))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(course.name, style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = listOf(
                                            "周${"一二三四五六日"[course.day.coerceIn(1, 7) - 1]}",
                                            "第 ${course.startSection}–${course.endSection} 节",
                                            course.room,
                                            course.teacher,
                                        ).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text("第 $targetWeek 周", style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
