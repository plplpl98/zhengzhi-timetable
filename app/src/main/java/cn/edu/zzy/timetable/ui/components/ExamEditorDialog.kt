package cn.edu.zzy.timetable.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.data.Exam
import cn.edu.zzy.timetable.data.LiveSchedule
import java.time.LocalDate

@Composable
fun ExamEditorDialog(
    initial: Exam?,
    onDismiss: () -> Unit,
    onConfirm: (Exam) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var date by remember(initial) { mutableStateOf(initial?.date.orEmpty()) }
    var startTime by remember(initial) { mutableStateOf(initial?.startTime.orEmpty()) }
    var endTime by remember(initial) { mutableStateOf(initial?.endTime.orEmpty()) }
    var location by remember(initial) { mutableStateOf(initial?.location.orEmpty()) }
    var seat by remember(initial) { mutableStateOf(initial?.seat.orEmpty()) }
    var note by remember(initial) { mutableStateOf(initial?.note.orEmpty()) }
    var showErrors by remember { mutableStateOf(false) }

    val parsedStart = LiveSchedule.parse(startTime.trim())
    val parsedEnd = LiveSchedule.parse(endTime.trim())
    val dateOk = date.isBlank() || runCatching { LocalDate.parse(date.trim()) }.isSuccess
    val startOk = startTime.isBlank() || parsedStart != null
    val endError = when {
        endTime.isNotBlank() && parsedEnd == null -> "请输入有效时间，如 11:00"
        parsedStart != null && parsedEnd != null && parsedEnd <= parsedStart -> "结束时间必须晚于开始时间"
        else -> null
    }
    val valid = name.isNotBlank() && dateOk && startOk && endError == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "添加考试" else "编辑考试",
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
                    label = { Text("考试科目") },
                    placeholder = { Text("如 高等数学") },
                    singleLine = true,
                    isError = showErrors && name.isBlank(),
                    supportingText = if (showErrors && name.isBlank()) {
                        { Text("请输入考试科目") }
                    } else null,
                    shape = RoundedCornerShape(13.dp),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("日期（yyyy-MM-dd）") },
                    placeholder = { Text("2026-06-20") },
                    singleLine = true,
                    isError = showErrors && !dateOk,
                    supportingText = if (showErrors && !dateOk) {
                        { Text("日期格式应为 2026-06-20") }
                    } else null,
                    shape = RoundedCornerShape(13.dp),
                )
                Spacer(Modifier.height(10.dp))
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("开始") },
                        placeholder = { Text("09:00") },
                        singleLine = true,
                        isError = showErrors && !startOk,
                        supportingText = if (showErrors && !startOk) {
                            { Text("请输入有效时间，如 09:00") }
                        } else null,
                        shape = RoundedCornerShape(13.dp),
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("结束") },
                        placeholder = { Text("11:00") },
                        singleLine = true,
                        isError = showErrors && endError != null,
                        supportingText = if (showErrors && endError != null) {
                            { Text(endError) }
                        } else null,
                        shape = RoundedCornerShape(13.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("地点（可选）") },
                    placeholder = { Text("如 教学楼 A301") },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = seat,
                    onValueChange = { seat = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("座位号（可选）") },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("备注（可选）") },
                    placeholder = { Text("可带计算器") },
                    shape = RoundedCornerShape(13.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "考试信息只保存在本机，不会上传。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 2.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!valid) {
                        showErrors = true
                        return@TextButton
                    }
                    onConfirm(
                        Exam(
                            id = initial?.id.orEmpty().ifBlank { java.util.UUID.randomUUID().toString() },
                            name = name.trim(),
                            date = date.trim(),
                            startTime = parsedStart?.toString().orEmpty(),
                            endTime = parsedEnd?.toString().orEmpty(),
                            location = location.trim(),
                            seat = seat.trim(),
                            note = note.trim(),
                            custom = initial?.custom ?: true,
                        ),
                    )
                },
            ) { Text(if (initial == null) "添加" else "保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}