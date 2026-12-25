package cn.edu.zzy.timetable.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 教学周快速跳转：一格一周，当前周高亮，右上角可一键回到本周。
 * 二十周以上的学期不必再靠左右箭头一点点挪。
 */
@Composable
fun WeekPickerDialog(
    week: Int,
    maxWeek: Int,
    currentTermWeek: Int?,
    term: String,
    onDismiss: () -> Unit,
    onSelectWeek: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val weeks = (1..maxWeek.coerceAtLeast(1)).toList()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(horizontal = 24.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            tonalElevation = 6.dp,
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("选择教学周", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(term, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    weeks.chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { number ->
                                WeekChip(
                                    number = number,
                                    selected = number == week,
                                    isCurrent = number == currentTermWeek,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSelectWeek(number)
                                    onDismiss()
                                }
                            }
                            repeat(5 - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                    val jump = currentTermWeek?.takeIf { it != null && it in weeks }
                    TextButton(
                        onClick = { if (jump != null) { onSelectWeek(jump); onDismiss() } },
                        enabled = jump != null,
                        modifier = Modifier.weight(1f),
                    ) { Text(if (jump == null) "不在学期内" else "回到第 $jump 周") }
                }
            }
        }
    }
}

@Composable
private fun WeekChip(
    number: Int,
    selected: Boolean,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background = when {
        selected -> colors.primary
        isCurrent -> colors.primaryContainer
        else -> colors.surfaceContainerHigh
    }
    val ink = when {
        selected -> colors.onPrimary
        isCurrent -> colors.onPrimaryContainer
        else -> colors.onSurface
    }
    val label = buildString {
        append("第 $number 周")
        if (isCurrent) append("，当前周")
        if (selected) append("，已选中")
    }
    Surface(
        modifier = modifier
            .semantics {
                contentDescription = label
                stateDescription = if (selected) "已选中" else "未选中"
            }
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = background,
        contentColor = ink,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected || isCurrent) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (isCurrent) "本周" else "周",
                style = MaterialTheme.typography.labelSmall,
                color = ink.copy(alpha = 0.75f),
            )
        }
    }
}
