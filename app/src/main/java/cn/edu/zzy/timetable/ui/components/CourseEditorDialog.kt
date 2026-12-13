package cn.edu.zzy.timetable.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.CourseParser

private enum class WeekMode(val label: String) {
    ALL("每周"),
    ODD("单周"),
    EVEN("双周"),
    CUSTOM("自定义"),
}

data class CourseSlot(val day: Int, val section: Int, val week: Int)

@Composable
fun CourseEditorDialog(
    initial: Course?,
    maxWeek: Int,
    existing: List<Course>,
    onDismiss: () -> Unit,
    onConfirm: (Course) -> Unit,
    slot: CourseSlot? = null,
    defaultDay: Int = 1,
) {
    val safeMax = maxWeek.coerceIn(1, 30)
    val oddWeeks = remember(safeMax) { (1..safeMax step 2).toSet() }
    val evenWeeks = remember(safeMax) { (2..safeMax step 2).toSet() }
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var teacher by remember(initial) { mutableStateOf(initial?.teacher.orEmpty()) }
    var room by remember(initial) { mutableStateOf(initial?.room.orEmpty()) }
    var campus by remember(initial) { mutableStateOf(initial?.campus.orEmpty()) }
    var day by remember(initial, slot) { mutableIntStateOf(initial?.day ?: slot?.day ?: defaultDay) }
    var startSection by remember(initial, slot) {
        mutableIntStateOf(initial?.startSection ?: slot?.section ?: 1)
    }
    var endSection by remember(initial, slot) {
        mutableIntStateOf(initial?.endSection ?: slot?.section ?: 2)
    }
    var mode by remember(initial, slot) {
        mutableStateOf(
            when {
                initial == null -> if (slot == null) WeekMode.ALL else WeekMode.CUSTOM
                initial.weeks.isEmpty() -> WeekMode.ALL
                initial.weeks == oddWeeks && initial.rawWeeks.contains("单") -> WeekMode.ODD
                initial.weeks == evenWeeks && initial.rawWeeks.contains("双") -> WeekMode.EVEN
                else -> WeekMode.CUSTOM
            },
        )
    }
    var customWeeks by remember(initial, slot) {
        mutableStateOf(
            if (initial == null) slot?.week?.toString().orEmpty()
            else initial.rawWeeks.takeIf { CourseParser.parseWeeks(it) == initial.weeks }
                ?: initial.weeks.sorted().joinToString(","),
        )
    }
    var showErrors by remember { mutableStateOf(false) }
    val parsedWeeks = remember(customWeeks) { CourseParser.parseWeeks(customWeeks) }
    val weeks = when (mode) {
        WeekMode.ALL -> emptySet()
        WeekMode.ODD -> oddWeeks
        WeekMode.EVEN -> evenWeeks
        WeekMode.CUSTOM -> parsedWeeks
    }
    val rawWeeks = when (mode) {
        WeekMode.ALL -> ""
        WeekMode.ODD -> "1-$safeMax(单)"
        WeekMode.EVEN -> "2-$safeMax(双)"
        WeekMode.CUSTOM -> customWeeks.trim()
    }

    val nameError = showErrors && name.isBlank()
    val weekError = showErrors && mode == WeekMode.CUSTOM && weeks.isEmpty()
    val hasWeeks = mode == WeekMode.ALL || weeks.isNotEmpty()
    val valid = name.isNotBlank() && hasWeeks

    val conflict = remember(day, startSection, endSection, weeks, hasWeeks, existing, initial) {
        if (!hasWeeks) return@remember null
        existing.firstOrNull { other ->
            other.key != initial?.key &&
                other.day == day &&
                other.startSection <= endSection &&
                other.endSection >= startSection &&
                weekOverlap(other.weeks, weeks)
        }
    }

    fun submit() {
        if (!valid) {
            showErrors = true
            return
        }
        val draft = Course(
            name = name.trim(),
            teacher = teacher.trim(),
            room = room.trim(),
            campus = campus.trim(),
            day = day,
            startSection = startSection,
            endSection = maxOf(startSection, endSection),
            weeks = weeks,
            rawWeeks = rawWeeks,
            courseCode = initial?.courseCode.orEmpty(),
            uid = initial?.uid.orEmpty(),
            custom = true,
        )
        onConfirm(draft)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "添加课程" else "编辑课程",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("课程名称") },
                    placeholder = { Text("如 高等数学") },
                    singleLine = true,
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text("请输入课程名称") }
                    } else null,
                    shape = RoundedCornerShape(13.dp),
                )

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "上课时间",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp),
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (d in 1..7) {
                        FilterChip(
                            selected = day == d,
                            onClick = { day = d },
                            label = { Text("周${"一二三四五六日"[d - 1]}") },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionStepper(
                        label = "开始节次",
                        value = startSection,
                        onChange = { next ->
                            startSection = next.coerceIn(1, 20)
                            if (endSection < startSection) endSection = startSection
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SectionStepper(
                        label = "结束节次",
                        value = endSection,
                        onChange = { next ->
                            endSection = next.coerceIn(startSection, 20)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "上课周次",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp),
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WeekMode.entries.forEach { item ->
                        FilterChip(
                            selected = mode == item,
                            enabled = item != WeekMode.EVEN || evenWeeks.isNotEmpty(),
                            onClick = { mode = item },
                            label = { Text(item.label) },
                        )
                    }
                }
                if (mode == WeekMode.CUSTOM) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customWeeks,
                        onValueChange = { customWeeks = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("周次范围") },
                        placeholder = { Text("如 1-16 或 1-8,10-16") },
                        singleLine = true,
                        isError = weekError,
                        supportingText = {
                            Text(
                                when {
                                    weekError -> "周次格式无法识别"
                                    weeks.isEmpty() -> "支持 1-16、1-8,10-16、(单)/(双)"
                                    else -> "共 ${weeks.size} 周"
                                },
                            )
                        },
                        shape = RoundedCornerShape(13.dp),
                    )
                } else {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when (mode) {
                            WeekMode.ALL -> "本学期的每一周都上课"
                            WeekMode.ODD -> "第 1、3、5… 周，共 ${weeks.size} 周"
                            WeekMode.EVEN -> "第 2、4、6… 周，共 ${weeks.size} 周"
                            WeekMode.CUSTOM -> ""
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }

                if (conflict != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = "时间与「${conflict.name}」重叠，仍可保存",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("教师（可选）") },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("地点（可选）") },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = campus,
                    onValueChange = { campus = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("校区（可选）") },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = ::submit) {
                Text(if (initial == null) "添加" else "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun SectionStepper(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(vertical = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onChange(value - 1) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Rounded.Remove,
                        contentDescription = "减少",
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                IconButton(
                    onClick = { onChange(value + 1) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "增加",
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

private fun weekOverlap(a: Set<Int>, b: Set<Int>): Boolean =
    a.isEmpty() || b.isEmpty() || a.any { it in b }