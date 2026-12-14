package cn.edu.zzy.timetable.ui.screens

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.saveable.rememberSaveable
import cn.edu.zzy.timetable.ui.components.GlassNavigationBar
import cn.edu.zzy.timetable.ui.components.courseColors
import cn.edu.zzy.timetable.ui.theme.LocalTimetableDarkTheme
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.BuildConfig
import cn.edu.zzy.timetable.MainUiState
import cn.edu.zzy.timetable.data.CalendarExport
import cn.edu.zzy.timetable.data.ClassTimeDefaults
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.LiveSchedule
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.TermCalendar
import cn.edu.zzy.timetable.data.TermOption
import cn.edu.zzy.timetable.data.ThemeMode
import cn.edu.zzy.timetable.data.ThemePalette
import cn.edu.zzy.timetable.ui.components.ClassTimesDialog
import cn.edu.zzy.timetable.ui.components.HiddenCoursesDialog
import cn.edu.zzy.timetable.ui.components.UpdateAvailablePill
import cn.edu.zzy.timetable.ui.theme.accentFor
import cn.edu.zzy.timetable.ui.theme.glassPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    state: MainUiState,
    onSelectTerm: (TermOption) -> Unit,
    onSetStartDate: (LocalDate) -> Unit,
    onToggleWeekend: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onCheckUpdates: () -> Unit,
    onLogout: () -> Unit,
    onBindAccount: () -> Unit = {},
    onSaveClassTimes: (List<SectionTime>) -> Unit = {},
    onSaveWeeks: (Int) -> Unit = {},
    onRestoreCourse: (Course) -> Unit = {},
    onOpenAppearance: () -> Unit,
) {
    var showTermPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showClassTimes by remember { mutableStateOf(false) }
    var showWeeksPicker by remember { mutableStateOf(false) }
    var showHiddenCourses by remember { mutableStateOf(false) }
    val timetable = state.timetable
    val context = LocalContext.current
    val exportScope = rememberCoroutineScope()
    val calendarPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/calendar")) { uri ->
        if (uri != null && timetable != null) {
            exportScope.launch {
                val saved = withContext(Dispatchers.IO) {
                    try {
                        val calendar = CalendarExport.toIcs(timetable, state.classTimes)
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: throw IOException("无法打开目标文件")
                        output.bufferedWriter(Charsets.UTF_8).use { it.write(calendar) }
                        true
                    } catch (_: IOException) {
                        false
                    } catch (_: SecurityException) {
                        false
                    }
                }
                Toast.makeText(context, if (saved) "已导出课程日历" else "课程日历保存失败", Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (state.syncing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProfileCard(state)
            SectionLabel("个性化")
            SettingsCard {
                SettingsRow(
                    icon = Icons.Rounded.Wallpaper,
                    title = "外观",
                    subtitle = "${state.themeMode.label} · ${state.themePalette.label}",
                    onClick = onOpenAppearance,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                )
            }
            SectionLabel("教务账号")
            SettingsCard {
                SettingsRow(
                    icon = Icons.AutoMirrored.Rounded.Login,
                    title = if (state.localMode) "登录教务账号" else "重新认证",
                    subtitle = if (state.localMode) "同步完整课表，保留手动课程" else "重新登录教务，保留已有课表",
                    onClick = onBindAccount.takeUnless { state.syncing },
                    enabled = !state.syncing,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                )
            }
            SectionLabel("课表设置")
            SettingsCard {
                SettingsRow(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "当前学期",
                    subtitle = if (state.selectedYear > 0) {
                        TermOption(state.selectedYear, state.selectedTerm).label
                    } else {
                        "未选择"
                    },
                    onClick = { showTermPicker = true },
                    trailing = {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.DateRange,
                    title = "开学日期",
                    subtitle = if (timetable != null) {
                        val date = TermCalendar.parseDate(timetable.startDate)
                        if (date != null) "${TermCalendar.formatChinese(date)} · 第 1 周周一"
                        else "未设置"
                    } else {
                        "同步课表后可校准"
                    },
                    onClick = if (timetable != null) {
                        { showDatePicker = true }
                    } else null,
                    enabled = timetable != null,
                    trailing = {
                        Text(
                            text = "校准",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (timetable != null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        )
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "学期总周数",
                    subtitle = if (timetable != null) {
                        "共 ${timetable.weeksInTerm} 周，当前第 ${state.currentWeek} 周"
                    } else {
                        "同步或添加课程后可设置"
                    },
                    onClick = if (timetable != null) {
                        { showWeeksPicker = true }
                    } else null,
                    enabled = timetable != null,
                    trailing = {
                        Text(
                            text = if (timetable != null) "${timetable.weeksInTerm} 周" else "—",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Schedule,
                    title = "上课时间",
                    subtitle = "第 1 节 ${state.classTimes.firstOrNull()?.start ?: "08:00"} 开始 · 共 ${state.classTimes.size} 节",
                    onClick = { showClassTimes = true },
                    trailing = {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Weekend,
                    title = "显示周末",
                    subtitle = "周六、周日有课时会自动显示",
                    trailing = { Switch(checked = state.showWeekend, onCheckedChange = onToggleWeekend) },
                )
            }
            SectionLabel("课程管理")
            SettingsCard {
                val canExport = !timetable?.courses.isNullOrEmpty()
                SettingsRow(
                    icon = Icons.Rounded.Download,
                    title = "导出课程日历",
                    subtitle = if (canExport) "保存为 .ics 文件，可导入系统日历" else "同步或添加课程后可导出",
                    onClick = if (canExport) {
                        {
                            try {
                                calendarPicker.launch("郑职课表.ics")
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "系统文件选择器不可用", Toast.LENGTH_LONG).show()
                            }
                        }
                    } else null,
                    enabled = canExport,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "已隐藏课程",
                    subtitle = if (timetable?.hiddenCourses.isNullOrEmpty()) {
                        "删除的教务课程会留在这里，可随时恢复"
                    } else {
                        "共 ${timetable?.hiddenCourses?.size ?: 0} 门，点此恢复"
                    },
                    onClick = { showHiddenCourses = true },
                    trailing = {
                        Text(
                            text = "${timetable?.hiddenCourses?.size ?: 0}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )

                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.Refresh,
                    title = "同步课表",
                    subtitle = if (state.localMode) {
                        "未登录教务时不会联网同步"
                    } else {
                        "上次同步：${formatSyncTime(timetable?.updatedAt ?: 0L)}"
                    },
                    onClick = if (!state.syncing && !state.localMode) onRefresh else null,
                    enabled = !state.syncing && !state.localMode,
                    trailing = {
                        when {
                            state.syncing -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                            state.localMode -> Text(
                                text = "登录后可用",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                            else -> Text(
                                text = "立即刷新",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }

            SectionLabel("关于")
            SettingsCard {
                SettingsRow(
                    icon = Icons.Rounded.Info,
                    title = "当前版本",
                    subtitle = if (BuildConfig.UPDATE_MANIFEST_URL.isBlank()) {
                        "v${BuildConfig.VERSION_NAME} · 更新源未配置"
                    } else {
                        "v${BuildConfig.VERSION_NAME} · 支持检查更新"
                    },
                    trailing = {
                        if (state.updateAvailable != null) UpdateAvailablePill()
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "检查更新",
                    subtitle = "检查新版本，应用内下载后由系统确认安装",
                    onClick = if (!state.updateChecking) onCheckUpdates else null,
                    enabled = !state.updateChecking,
                    trailing = {
                        if (state.updateChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = "检查",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }

            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = { showLogoutConfirm = true },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(if (state.localMode) "清除课表数据" else "退出登录并清除数据")
            }
            Text(
                text = "非学校官方应用",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }

    if (showTermPicker) {
        TermPickerDialog(
            selected = TermOption(state.selectedYear, state.selectedTerm),
            onSelect = {
                showTermPicker = false
                onSelectTerm(it)
            },
            onDismiss = { showTermPicker = false },
        )
    }

    if (showDatePicker && timetable != null) {
        StartDatePickerDialog(
            initial = TermCalendar.parseDate(timetable.startDate)
                ?: TermCalendar.estimateStartDate(state.selectedYear, state.selectedTerm),
            onConfirm = {
                showDatePicker = false
                onSetStartDate(it)
            },
            onDismiss = { showDatePicker = false },
        )
    }

    if (showClassTimes) {
        ClassTimesDialog(
            initial = state.classTimes,
            onDismiss = { showClassTimes = false },
            onConfirm = {
                showClassTimes = false
                onSaveClassTimes(it)
            },
        )
    }

    if (showWeeksPicker && timetable != null) {
        WeeksDialog(
            initial = timetable.weeksInTerm,
            onDismiss = { showWeeksPicker = false },
            onConfirm = {
                showWeeksPicker = false
                onSaveWeeks(it)
            },
        )
    }

    if (showHiddenCourses) {
        HiddenCoursesDialog(
            hiddenCourses = timetable?.hiddenCourses.orEmpty(),
            onRestore = onRestoreCourse,
            onDismiss = { showHiddenCourses = false },
        )
    }


    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(if (state.localMode) "清除课表数据？" else "退出登录？") },
            text = {
                Text(
                    if (state.localMode) {
                        "将删除已保存的全部课表与手动课程，且无法恢复。"
                    } else {
                        "将删除已保存的账号、密码、会话和课表缓存，且无法恢复。"
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                ) {
                    Text("退出并清除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun ProfileCard(state: MainUiState) {
    val name = if (state.localMode) {
        "我的课表"
    } else {
        state.session?.studentName?.takeIf { it.isNotBlank() }
            ?: state.session?.username?.takeIf { it.isNotBlank() }
            ?: "同学"
    }
    val initial = if (state.localMode) "我" else (name.firstOrNull()?.toString() ?: "课")
    val colors = MaterialTheme.colorScheme

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(colors.primary, colors.primary.copy(alpha = 0.88f), colors.secondary),
                ),
            )
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = colors.onPrimary.copy(alpha = 0.18f),
                modifier = Modifier.size(58.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onPrimary,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (state.localMode) {
                        "未登录教务 · 手动排课"
                    } else {
                        state.session?.username.orEmpty().ifBlank { "未获取学号" }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onPrimary.copy(alpha = 0.78f),
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 4.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled && onClick != null) { onClick?.invoke() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(
                alpha = if (enabled) 0.55f else 0.22f,
            ),
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (enabled) 0.8f else 0.45f,
                ),
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 67.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}

@Composable
private fun TermPickerDialog(
    selected: TermOption,
    onSelect: (TermOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember(selected) {
        val list = TermOption.recent().toMutableList()
        if (list.none { it.year == selected.year && it.term == selected.term } && selected.year > 0) {
            list.add(0, selected)
        }
        list
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择学期") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                options.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(option) }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = option.year == selected.year && option.term == selected.term,
                            onClick = { onSelect(option) },
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
fun AppearanceScreen(
    mode: ThemeMode,
    palette: ThemePalette,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetThemePalette: (ThemePalette) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AppearancePreview()
        AppearancePanel(mode, palette, onSetThemeMode, onSetThemePalette)
    }
}

@Composable
private fun AppearancePreview() {
    val colors = MaterialTheme.colorScheme
    val course = courseColors("示例课程", LocalTimetableDarkTheme.current)
    var tab by rememberSaveable { mutableStateOf(0) }
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("实时预览", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(shape = RoundedCornerShape(12.dp), color = colors.primary, contentColor = colors.onPrimary) {
                    Text("今天", Modifier.padding(12.dp), style = MaterialTheme.typography.labelLarge)
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = course.container,
                    contentColor = course.content,
                ) {
                    Text("示例课程", Modifier.padding(12.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
            GlassNavigationBar(
                labels = listOf("课表", "考试", "我的"),
                icons = listOf(Icons.Rounded.CalendarMonth, Icons.Rounded.Event, Icons.Rounded.Person),
                selectedIndex = tab,
                onSelect = { tab = it },
                insetAware = false,
            )
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AppearancePanel(
    mode: ThemeMode,
    palette: ThemePalette,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetThemePalette: (ThemePalette) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth()
            .glassPanel(RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("主题与配色", style = MaterialTheme.typography.titleMedium)
        Text("更改即时生效", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        Text("显示模式", style = MaterialTheme.typography.labelLarge)
        androidx.compose.foundation.layout.FlowRow(
            Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemeMode.entries.forEach { option ->
                FilterChip(selected = mode == option, onClick = { onSetThemeMode(option) }, label = { Text(option.label) })
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Text("主题色", style = MaterialTheme.typography.labelLarge)
        androidx.compose.foundation.layout.FlowRow(
            Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemePalette.entries.forEach { option ->
                FilterChip(
                    selected = palette == option,
                    onClick = { onSetThemePalette(option) },
                    label = { Text(option.label) },
                    leadingIcon = { StatePaletteDot(option) },
                )
            }
        }
        if (palette == ThemePalette.DYNAMIC && !ThemePalette.supportsDynamic()) {
            Text("壁纸取色需要 Android 12 或更新版本，当前使用墨蓝。", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun StatePaletteDot(palette: ThemePalette) {
    if (palette == ThemePalette.DYNAMIC) {
        Icon(
            Icons.Rounded.Wallpaper,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
    } else {
        Surface(
            shape = CircleShape,
            color = accentFor(palette).lightPrimary,
            modifier = Modifier.size(14.dp),
        ) {}
    }
}

@Composable
private fun WeeksDialog(
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var value by remember { mutableStateOf(initial.coerceIn(1, 30).toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("学期总周数") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { value -= 1f }, enabled = value > 1f) {
                        Text("−1 周")
                    }
                    Text(
                        text = "${value.toInt()} 周",
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedButton(onClick = { value += 1f }, enabled = value < 30f) {
                        Text("+1 周")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    valueRange = 1f..30f,
                    steps = 28,
                )
                Text(
                    text = "设置后课表的最大周次会同步变化，已录入课程不受影响。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.toInt()) }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartDatePickerDialog(
    initial: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialMillis = remember(initial) {
        initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
        yearRange = (initial.year - 1)..(initial.year + 1),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        onConfirm(TermCalendar.mondayOf(date))
                    }
                },
                enabled = pickerState.selectedDateMillis != null,
            ) { Text("设为第 1 周周一") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    ) {
        DatePicker(
            state = pickerState,
            showModeToggle = false,
            title = {
                Text(
                    "选择开学第一周的周一",
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
    }
}

private fun formatSyncTime(timestamp: Long): String {
    if (timestamp <= 0) return "尚未同步"
    val delta = System.currentTimeMillis() - timestamp
    if (delta < 60_000) return "刚刚"
    if (delta < 3_600_000) return "${delta / 60_000} 分钟前"
    if (delta < 86_400_000) return "${delta / 3_600_000} 小时前"
    val formatter = DateTimeFormatter.ofPattern("M月d日 HH:mm")
        .withZone(ZoneId.systemDefault())
    return formatter.format(Instant.ofEpochMilli(timestamp))
}