package cn.edu.zzy.timetable.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.MainUiState
import cn.edu.zzy.timetable.data.TermCalendar
import cn.edu.zzy.timetable.data.TimetableStats
import cn.edu.zzy.timetable.data.statistics
import cn.edu.zzy.timetable.ui.components.courseColors
import cn.edu.zzy.timetable.ui.theme.LocalTimetableDarkTheme
import java.util.Locale

private val panelShape = RoundedCornerShape(16.dp)

@Composable
fun StatsScreen(state: MainUiState, onSelectWeek: (Int) -> Unit) {
    val table = state.timetable
    if (table == null || table.courses.isEmpty()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            Icon(Icons.Rounded.BarChart, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Text("暂无课程数据", style = MaterialTheme.typography.titleMedium)
            Text("同步课表或手动添加课程后，即可查看统计。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val stats = remember(table, state.selectedWeek) { table.statistics(state.selectedWeek) }
    val current = state.currentWeek
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 720.dp * scale
        Column(
            Modifier.widthIn(max = 960.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            StatsPanel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (current == stats.week) "本周 · 第 $current 周" else "第 ${stats.week} 周",
                            style = MaterialTheme.typography.titleLarge)
                        Text(TermCalendar.dateRange(table.startDate, stats.week),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (current != stats.week) TextButton(onClick = { onSelectWeek(current) }) { Text("回本周") }
                }
                val metrics = listOf(
                    "课程数（次）" to stats.meetings.toString(),
                    "总课时" to stats.sections.toString(),
                    "日均课时" to String.format(Locale.CHINA, "%.1f", stats.dailyAverage),
                )
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth >= 250.dp * scale) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            metrics.forEach { (label, value) ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    MetricValue(value)
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    } else {
                        Column {
                            metrics.forEach { (label, value) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    MetricValue(value)
                                }
                            }
                        }
                    }
                }
            }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    DailyCounts(stats, Modifier.weight(1f))
                    SubjectShares(stats, Modifier.weight(1f))
                }
            } else {
                DailyCounts(stats)
                SubjectShares(stats)
            }
            StatsPanel {
                Text("每周课程统计", style = MaterialTheme.typography.titleMedium)
                Text("单位：次 · 左右滑动，点击柱形切换周次", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val scroll = rememberScrollState()
                val barWidth = 48.dp * scale
                val step = with(LocalDensity.current) { barWidth.roundToPx() }
                LaunchedEffect(stats.week, step, scroll.viewportSize) {
                    if (scroll.viewportSize > 0) {
                        scroll.scrollTo((stats.week - 1) * step - (scroll.viewportSize - step) / 2)
                    }
                }
                val peak = stats.meetingsByWeek.maxOrNull()?.coerceAtLeast(1) ?: 1
                Row(Modifier.horizontalScroll(scroll)) {
                    stats.meetingsByWeek.forEachIndexed { index, count ->
                        val week = index + 1
                        val active = stats.week == week
                        CountBar("$week", count, peak, active,
                            Modifier.width(barWidth).clip(MaterialTheme.shapes.small)
                                .selectable(active, role = Role.RadioButton) { onSelectWeek(week) }
                                .semantics { contentDescription = "第 $week 周，$count 次课" })
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = panelShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun MetricValue(value: String) {
    Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold)
}

@Composable
private fun DailyCounts(stats: TimetableStats, modifier: Modifier = Modifier) {
    StatsPanel(modifier) {
        Text("每日课程分布 · 次", style = MaterialTheme.typography.titleMedium)
        val peak = stats.meetingsByDay.maxOrNull()?.coerceAtLeast(1) ?: 1
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = maxOf(maxWidth / 7, 34.dp * scale)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                stats.meetingsByDay.forEachIndexed { i, count ->
                    val label = "周${"一二三四五六日"[i]}"
                    CountBar(label, count, peak, count == peak, Modifier.width(width)
                        .semantics { contentDescription = "$label，$count 次课" })
                }
            }
        }
    }
}

@Composable
private fun CountBar(label: String, count: Int, peak: Int, active: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$count", style = MaterialTheme.typography.labelLarge, color = if (active) colors.primary else colors.onSurface)
        Box(Modifier.width(18.dp).height(88.dp).background(colors.surfaceContainerHighest, CircleShape), Alignment.BottomCenter) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(count.toFloat() / peak)
                .background(if (active) colors.primary else colors.secondary, CircleShape))
        }
        Text(label, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.background(if (active) colors.primaryContainer else colors.surfaceContainerLow, CircleShape)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant)
    }
}

@Composable
private fun SubjectShares(stats: TimetableStats, modifier: Modifier = Modifier) {
    val dark = LocalTimetableDarkTheme.current
    StatsPanel(modifier) {
        Text("科目课时占比", style = MaterialTheme.typography.titleMedium)
        if (stats.sections == 0) {
            Text("本周没有课程", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@StatsPanel
        }
        Row(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)) {
            stats.subjects.forEach { subject ->
                Box(Modifier.fillMaxHeight().weight(subject.sections.toFloat())
                    .background(courseColors(subject.course, dark).bar))
            }
        }
        stats.subjects.forEach { subject ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(10.dp).background(courseColors(subject.course, dark).bar, CircleShape))
                Text(subject.course.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text("${subject.sections} 课时", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(String.format(Locale.CHINA, "%.1f%%", subject.sections * 100.0 / stats.sections),
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
