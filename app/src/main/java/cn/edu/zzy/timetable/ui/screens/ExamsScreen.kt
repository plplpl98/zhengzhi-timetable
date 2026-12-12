package cn.edu.zzy.timetable.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.zzy.timetable.MainUiState
import cn.edu.zzy.timetable.data.Exam
import cn.edu.zzy.timetable.data.LiveSchedule
import cn.edu.zzy.timetable.data.TermOption
import cn.edu.zzy.timetable.ui.components.ExamEditorDialog
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

@Composable
fun ExamsScreen(
    state: MainUiState,
    onSaveExam: (Exam) -> Unit,
    onDeleteExam: (String) -> Unit,
) {
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Exam?>(null) }
    var pendingDelete by remember { mutableStateOf<Exam?>(null) }
    val today = LocalDate.now()
    val examGroups = remember(state.exams, today) {
        val (dated, undated) = state.exams
            .map { exam -> exam to runCatching { LocalDate.parse(exam.date.trim()) }.getOrNull() }
            .sortedWith(
                compareBy(
                    { it.second },
                    { LiveSchedule.parse(it.first.startTime.trim()) ?: LocalTime.MAX },
                    { it.first.name },
                ),
            )
            .partition { (_, date) -> date != null }
        val (upcoming, past) = dated.partition { (_, date) -> date?.isBefore(today) == false }
        listOf("即将考试" to upcoming, "日期待定" to undated, "已结束" to past.asReversed())
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ExamHeader(state, state.exams.size)
            if (state.exams.isEmpty()) {
                EmptyExams(
                    onAdd = {
                        editing = null
                        editorOpen = true
                    },
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 4.dp,
                        bottom = 100.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    examGroups.forEach { (label, entries) ->
                        if (entries.isNotEmpty()) {
                            item(key = "section:$label") {
                                Text(
                                    text = "$label · ${entries.size}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                                )
                            }
                            items(entries, key = { (exam, _) -> "exam:${exam.id}" }) { (exam, date) ->
                                ExamCard(
                                    exam = exam,
                                    date = date,
                                    today = today,
                                    onClick = {
                                        editing = exam
                                        editorOpen = true
                                    },
                                    onDelete = { pendingDelete = exam },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.exams.isNotEmpty()) ExtendedFloatingActionButton(
            onClick = {
                editing = null
                editorOpen = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("添加考试", fontWeight = FontWeight.SemiBold) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp),
        )
    }

    if (editorOpen) {
        ExamEditorDialog(
            initial = editing,
            onDismiss = { editorOpen = false },
            onConfirm = {
                editorOpen = false
                onSaveExam(it)
            },
        )
    }

    val deleteTarget = pendingDelete
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除考试？") },
            text = { Text("「${deleteTarget.name}」的记录会从本机删除，此操作无法撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteExam(deleteTarget.id)
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun ExamHeader(state: MainUiState, count: Int) {
    val colors = MaterialTheme.colorScheme
    val termLabel = if (state.selectedYear > 0) {
        TermOption(state.selectedYear, state.selectedTerm).shortLabel
    } else {
        "本机考试"
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        shadowElevation = 1.dp,
    ) {
        Box(
            Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.secondaryContainer,
                            colors.secondaryContainer.copy(alpha = 0.7f),
                            colors.primaryContainer.copy(alpha = 0.4f),
                        ),
                    ),
                )
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface.copy(alpha = 0.55f),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Event,
                            contentDescription = null,
                            tint = colors.onSecondaryContainer,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "考试安排",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSecondaryContainer,
                    )
                    Text(
                        text = "$termLabel · 共 $count 场考试",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSecondaryContainer.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "手动记录，只保存在本机",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSecondaryContainer.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyExams(onAdd: () -> Unit, modifier: Modifier = Modifier) {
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
                    Icons.Rounded.Event,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "还没有考试安排",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = "把考试科目、时间、考场和座位记在这里，考前一眼就能看到。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAdd) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("添加考试")
        }
    }
}

@Composable
private fun ExamCard(
    exam: Exam,
    date: LocalDate?,
    today: LocalDate,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val days = date?.let { ChronoUnit.DAYS.between(today, it) }
    val countdown = when {
        days == null -> ""
        days == 0L -> "今天"
        days == 1L -> "明天"
        days > 1L -> "$days 天后"
        else -> "已结束"
    }
    val upcoming = days != null && days >= 0
    val accent = if (upcoming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        shadowElevation = 1.dp,
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier
                    .width(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primaryContainer.copy(alpha = if (upcoming) 0.75f else 0.3f))
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (date != null) {
                    Text(
                        text = "${date.monthValue}月",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                    Text(
                        text = "${date.dayOfMonth}",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onPrimaryContainer,
                    )
                } else {
                    Text(
                        text = "待定",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onPrimaryContainer,
                    )
                }
                if (countdown.isNotBlank()) {
                    Text(
                        text = countdown,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (upcoming) accent else colors.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = exam.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (exam.seat.isNotBlank()) {
                    Text(
                        text = "座位 ${exam.seat}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                val timeText = listOf(exam.startTime, exam.endTime)
                    .filter { it.isNotBlank() }
                    .joinToString(" - ")
                if (timeText.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                if (exam.location.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.MeetingRoom,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = exam.location,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                if (exam.note.isNotBlank()) {
                    Text(
                        text = exam.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "删除考试",
                    tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}