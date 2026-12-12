package cn.edu.zzy.timetable.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.data.ClassTimeDefaults
import cn.edu.zzy.timetable.data.LiveSchedule
import cn.edu.zzy.timetable.data.SectionTime

@Composable
fun ClassTimesDialog(
    initial: List<SectionTime>,
    onDismiss: () -> Unit,
    onConfirm: (List<SectionTime>) -> Unit,
) {
    val times = remember(initial) {
        mutableStateListOf<SectionTime>().apply { addAll(ClassTimeDefaults.normalize(initial)) }
    }
    var showErrors by remember { mutableStateOf(false) }

    val validity = times.map { time ->
        val start = LiveSchedule.parse(time.start)
        val end = LiveSchedule.parse(time.end)
        start != null && end != null && end.isAfter(start)
    }
    val valid = validity.all { it }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "上课时间",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "按自己的作息调整每一节的起止时间，时间轴和「上课中」高亮会跟着变化。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                times.forEachIndexed { index, time ->
                    val ok = validity[index]
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "第${index + 1}节",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(54.dp),
                        )
                        OutlinedTextField(
                            value = time.start,
                            onValueChange = { times[index] = times[index].copy(start = it) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("08:00") },
                            isError = showErrors && !ok,
                            shape = RoundedCornerShape(11.dp),
                            textStyle = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "至",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = time.end,
                            onValueChange = { times[index] = times[index].copy(end = it) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("08:45") },
                            isError = showErrors && !ok,
                            shape = RoundedCornerShape(11.dp),
                            textStyle = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = {
                    times.clear()
                    times.addAll(ClassTimeDefaults.times)
                }) {
                    Text("恢复默认作息")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!valid) {
                        showErrors = true
                        return@TextButton
                    }
                    onConfirm(times.toList())
                },
                enabled = valid,
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}