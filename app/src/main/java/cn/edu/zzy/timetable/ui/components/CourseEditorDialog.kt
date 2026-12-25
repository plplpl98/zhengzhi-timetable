package cn.edu.zzy.timetable.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.CourseParser
import cn.edu.zzy.timetable.ui.theme.LocalTimetableDarkTheme

private enum class WeekMode(val label: String) {
    ALL("每周"), ODD("单周"), EVEN("双周"), CUSTOM("自定义"),
}

private val fieldShape = RoundedCornerShape(12.dp)
private val weekPart = Regex("""(\d{1,2})(?:[-~－—](\d{1,2}))?周?(?:[(（][单双]周?[)）])?""")

// 教务解析器会容忍残缺数据，手动输入则需要逐段验证，防止悄悄丢掉部分周次。
internal fun editorWeeks(text: String, maxWeek: Int): Set<Int> {
    val weeks = sortedSetOf<Int>()
    for (part in text.filterNot(Char::isWhitespace).split(',', '，', ';', '；')) {
        val match = weekPart.matchEntire(part) ?: return emptySet()
        val start = match.groupValues[1].toInt()
        val end = match.groupValues[2].toIntOrNull() ?: start
        if (start !in 1..maxWeek || end !in start..maxWeek) return emptySet()
        val parsed = CourseParser.parseWeeks(part)
        if (parsed.isEmpty()) return emptySet()
        weeks.addAll(parsed)
    }
    return weeks
}

data class CourseSlot(val day: Int, val section: Int, val week: Int)

@OptIn(ExperimentalMaterial3Api::class)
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
    var name by rememberSaveable(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var teacher by rememberSaveable(initial) { mutableStateOf(initial?.teacher.orEmpty()) }
    var room by rememberSaveable(initial) { mutableStateOf(initial?.room.orEmpty()) }
    var campus by rememberSaveable(initial) { mutableStateOf(initial?.campus.orEmpty()) }
    var note by rememberSaveable(initial) { mutableStateOf(initial?.note.orEmpty()) }
    var color by rememberSaveable(initial) { mutableStateOf(initial?.colorIndex) }
    var day by rememberSaveable(initial, slot) { mutableIntStateOf(initial?.day ?: slot?.day ?: defaultDay) }
    var start by rememberSaveable(initial, slot) { mutableIntStateOf(initial?.startSection ?: slot?.section ?: 1) }
    var end by rememberSaveable(initial, slot) { mutableIntStateOf(initial?.endSection ?: slot?.section ?: 2) }
    var mode by rememberSaveable(initial, slot) {
        mutableStateOf(when {
            initial == null -> if (slot == null) WeekMode.ALL else WeekMode.CUSTOM
            initial.weeks.isEmpty() -> WeekMode.ALL
            initial.weeks == oddWeeks && initial.rawWeeks.contains("单") -> WeekMode.ODD
            initial.weeks == evenWeeks && initial.rawWeeks.contains("双") -> WeekMode.EVEN
            else -> WeekMode.CUSTOM
        })
    }
    var customWeeks by rememberSaveable(initial, slot) {
        mutableStateOf(if (initial == null) slot?.week?.toString().orEmpty()
            else initial.rawWeeks.takeIf { editorWeeks(it, safeMax) == initial.weeks }
                ?: initial.weeks.sorted().joinToString(","))
    }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val weeks = when (mode) {
        WeekMode.ALL -> emptySet()
        WeekMode.ODD -> oddWeeks
        WeekMode.EVEN -> evenWeeks
        WeekMode.CUSTOM -> remember(customWeeks, safeMax) { editorWeeks(customWeeks, safeMax) }
    }
    val weekInvalid = mode != WeekMode.ALL && weeks.isEmpty()
    val error = when {
        name.isBlank() -> "请输入课程名称"
        weekInvalid -> "请输入第 1 至 $safeMax 周内的有效周次"
        else -> null
    }
    val conflict = existing.firstOrNull { other ->
        !weekInvalid && other.key != initial?.key && other.day == day &&
            other.startSection <= end && other.endSection >= start &&
            (other.weeks.isEmpty() || weeks.isEmpty() || other.weeks.any { it in weeks })
    }
    fun submit() {
        attempted = true
        if (error != null) return
        val rawWeeks = if (initial != null && weeks == initial.weeks) initial.rawWeeks else when (mode) {
            WeekMode.ALL -> ""
            WeekMode.ODD -> "1-$safeMax(单)"
            WeekMode.EVEN -> "2-$safeMax(双)"
            WeekMode.CUSTOM -> customWeeks.trim()
        }
        onConfirm(Course(
            name = name.trim(), teacher = teacher.trim(), room = room.trim(), campus = campus.trim(),
            day = day, startSection = start, endSection = end, weeks = weeks, rawWeeks = rawWeeks,
            courseCode = initial?.courseCode.orEmpty(), uid = initial?.uid.orEmpty(), custom = true,
            note = note.trim(), colorIndex = color,
        ))
    }
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.84f).imePadding(), contentAlignment = Alignment.Center) {
        Surface(Modifier.padding(16.dp).widthIn(max = 560.dp).fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (initial == null) "添加课程" else "编辑课程", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = name, onValueChange = { value ->
                            name = value
                            existing.firstOrNull { it.name == value.trim() && it.key != initial?.key }?.let {
                                color = it.colorIndex
                            }
                        },
                        label = { Text("课程名称") }, singleLine = true, isError = attempted && name.isBlank(),
                        shape = fieldShape, modifier = Modifier.fillMaxWidth(),
                    )
                    CourseColorPicker(name.trim(), color) { color = it }
                    ChoiceField("星期", day, 1..7, { "周${"一二三四五六日"[it - 1]}" }) { day = it }
                    ColumnOrRow(fontScale) { modifier, first ->
                        if (first) ChoiceField("开始节次", start, 1..20, { "第 $it 节" }, modifier) {
                            start = it
                            end = maxOf(end, it)
                        } else ChoiceField("结束节次", end, start..20, { "第 $it 节" }, modifier) { end = it }
                    }
                    Text("上课周次", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        SingleChoiceSegmentedButtonRow(Modifier.width((304 * fontScale).dp)) {
                            WeekMode.entries.forEachIndexed { i, option ->
                                SegmentedButton(
                                    selected = mode == option, enabled = option != WeekMode.EVEN || evenWeeks.isNotEmpty(),
                                    onClick = { mode = option }, icon = {},
                                    shape = SegmentedButtonDefaults.itemShape(i, WeekMode.entries.size, fieldShape),
                                ) { Text(option.label) }
                            }
                        }
                    }
                    if (mode == WeekMode.CUSTOM) {
                        OutlinedTextField(value = customWeeks, onValueChange = { customWeeks = it },
                            modifier = Modifier.fillMaxWidth(), label = { Text("周次范围") },
                            supportingText = { Text("例如 1-8,10-16 或 1-15(单)") },
                            shape = fieldShape, singleLine = true, isError = attempted && weekInvalid)
                    }
                    if (conflict != null) {
                        Text("时间与「${conflict.name}」重叠，仍可保存", color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    EditorField("教师（可选）", teacher) { teacher = it }
                    EditorField("地点（可选）", room) { room = it }
                    EditorField("校区（可选）", campus) { campus = it }
                    OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("备注（可选）") },
                        minLines = 2, maxLines = 5, shape = fieldShape)
                }
                if (attempted && error != null) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Button(onClick = ::submit, shape = fieldShape) { Text("保存") }
                }
            }
        }
        }
    }
}

@Composable
private fun ColumnOrRow(fontScale: Float, content: @Composable (Modifier, Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < (264 * fontScale).dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content(Modifier.fillMaxWidth(), true)
                content(Modifier.fillMaxWidth(), false)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                content(Modifier.weight(1f), true)
                content(Modifier.weight(1f), false)
            }
        }
    }
}

@Composable
private fun EditorField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, shape = fieldShape)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceField(
    label: String, value: Int, options: IntRange, format: (Int) -> String,
    modifier: Modifier = Modifier, onChange: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(open, { open = it }, modifier) {
        OutlinedTextField(
            value = format(value), onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) }, shape = fieldShape,
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { item ->
                DropdownMenuItem(text = { Text(format(item)) }, onClick = {
                    onChange(item)
                    open = false
                })
            }
        }
    }
}

@Composable
private fun CourseColorPicker(name: String, color: Int?, onChange: (Int?) -> Unit) {
    val dark = LocalTimetableDarkTheme.current
    val names = listOf("蓝色", "紫色", "绿色", "橙色", "粉色", "青色")
    Text("课程颜色 · 同名课程同步", style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        verticalAlignment = Alignment.CenterVertically) {
        FilterChip(selected = color == null, onClick = { onChange(null) }, label = { Text("自动") })
        names.forEachIndexed { index, label ->
            val palette = courseColors(name, dark, index)
            val selected = color == index
            Box(Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = label }
                .selectable(selected, role = Role.RadioButton) { onChange(index) }
                .padding(6.dp).background(palette.container, CircleShape), Alignment.Center) {
                if (selected) Icon(Icons.Rounded.Check, null, tint = palette.content)
                else Box(Modifier.size(16.dp).background(palette.bar, CircleShape))
            }
        }
    }
}
