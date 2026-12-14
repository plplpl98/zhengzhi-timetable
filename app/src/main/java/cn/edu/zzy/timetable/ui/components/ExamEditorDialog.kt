package cn.edu.zzy.timetable.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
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
    var name by rememberSaveable(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var date by rememberSaveable(initial) { mutableStateOf(initial?.date.orEmpty()) }
    var startTime by rememberSaveable(initial) { mutableStateOf(initial?.startTime.orEmpty()) }
    var endTime by rememberSaveable(initial) { mutableStateOf(initial?.endTime.orEmpty()) }
    var location by rememberSaveable(initial) { mutableStateOf(initial?.location.orEmpty()) }
    var seat by rememberSaveable(initial) { mutableStateOf(initial?.seat.orEmpty()) }
    var note by rememberSaveable(initial) { mutableStateOf(initial?.note.orEmpty()) }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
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
                    label = { Text("考试日期") },
                    trailingIcon = {
                        TextButton(onClick = {
                            val selected = runCatching { LocalDate.parse(date.trim()) }.getOrDefault(LocalDate.now())
                            DatePickerDialog(context, { _, year, month, day ->
                                date = LocalDate.of(year, month + 1, day).toString()
                            }, selected.year, selected.monthValue - 1, selected.dayOfMonth).show()
                        }) { Text("选日期") }
                    },
                    placeholder = { Text("2026-06-20") },
                    singleLine = true,
                    isError = showErrors && !dateOk,
                    supportingText = if (showErrors && !dateOk) {
                        { Text("日期格式应为 2026-06-20") }
                    } else null,
                    shape = RoundedCornerShape(13.dp),
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("开始时间") },
                        trailingIcon = {
                            ExamTimePickerButton(parsedStart ?: java.time.LocalTime.of(9, 0)) { startTime = it }
                        },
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
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("结束时间") },
                        trailingIcon = {
                            ExamTimePickerButton(parsedEnd ?: parsedStart?.plusHours(1) ?: java.time.LocalTime.of(11, 0)) { endTime = it }
                        },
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
@Composable

private fun ExamTimePickerButton(initial: java.time.LocalTime, onPick: (String) -> Unit) {

    val context = LocalContext.current

    TextButton(onClick = {

        TimePickerDialog(context, { _, hour, minute ->

            onPick(java.time.LocalTime.of(hour, minute).toString())

        }, initial.hour, initial.minute, true).show()

    }) { Text("选时间") }

}
