package cn.edu.zzy.timetable.ui.screens

import androidx.compose.material.icons.outlined.Lock

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.runtime.saveable.rememberSaveable
import cn.edu.zzy.timetable.ui.theme.LocalTimetableDarkTheme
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
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.BuildConfig
import cn.edu.zzy.timetable.MainUiState
import cn.edu.zzy.timetable.data.CalendarExport
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.TermCalendar
import cn.edu.zzy.timetable.data.TermOption
import cn.edu.zzy.timetable.data.ThemeMode
import cn.edu.zzy.timetable.data.ThemePalette
import cn.edu.zzy.timetable.ui.components.ClassTimesDialog
import cn.edu.zzy.timetable.ui.components.HiddenCoursesDialog
import cn.edu.zzy.timetable.ui.components.UpdateAvailablePill
import cn.edu.zzy.timetable.ui.theme.spacing
import cn.edu.zzy.timetable.ui.theme.timetableColorScheme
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
    onDownloadTerm: (TermOption) -> Unit,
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
    onOpenExams: () -> Unit,
    onForgetPassword: () -> Unit,
) {
    var imageWeek by rememberSaveable { mutableStateOf<Int?>(null) }
    var showTermPicker by remember { mutableStateOf(false) }
    var pendingDownload by remember { mutableStateOf<TermOption?>(null) }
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
                .padding(horizontal = MaterialTheme.spacing.screen)
                .padding(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sm),
        ) {
            ProfileCard(state)
            SectionLabel("学校")
            SettingsCard {
                SettingsRow(
                    icon = Icons.Outlined.School,
                    title = "郑州职业技术学院",
                    subtitle = if (state.localMode) "登录教务账号" else "重新认证教务账号",
                    onClick = onBindAccount,
                    enabled = !state.syncing,
                    trailing = { Icon(Icons.AutoMirrored.Outlined.Login, null) },
                )
                RowDivider()
                if (!state.localMode) {
                    SettingsRow(
                        icon = Icons.Outlined.Lock,
                        title = "教务密码",
                        subtitle = if (state.passwordSaved) "已加密保存，仅用于自动登录" else "未保存，重新认证时可选择保存",
                        enabled = !state.syncing,
                        onClick = if (state.passwordSaved) onForgetPassword else onBindAccount,
                        trailing = { Text(if (state.passwordSaved) "删除密码" else "设置", color = MaterialTheme.colorScheme.primary) },
                    )
                    RowDivider()
                }
                SettingsRow(
                    icon = Icons.Outlined.EventNote,
                    title = "考试安排",
                    subtitle = "本学期 ${state.exams.size} 场考试",
                    onClick = onOpenExams,
                )
            }
            SectionLabel("学期设置")
            SettingsCard {
                SettingsRow(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "当前学期",
                    subtitle = if (state.selectedYear > 0) {
                        TermOption(state.selectedYear, state.selectedTerm).label
                    } else {
                        "未选择"
                    },
                    onClick = { showTermPicker = true },
                    enabled = !state.syncing,
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.DateRange,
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
                    icon = Icons.Outlined.CalendarMonth,
                    title = "学期总周数",
                    subtitle = if (timetable != null) {
                        "当前第 ${state.currentWeek} 周"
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
            }
            SectionLabel("课表管理")
            SettingsCard {
                SettingsRow(
                    icon = Icons.Outlined.Schedule,
                    title = "上课时间",
                    subtitle = "第 1 节 ${state.classTimes.firstOrNull()?.start ?: "08:00"} 开始 · 共 ${state.classTimes.size} 节",
                    onClick = { showClassTimes = true },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.Weekend,
                    title = "显示周末",
                    subtitle = "周六、周日有课时会自动显示",
                    modifier = Modifier.toggleable(state.showWeekend, role = Role.Switch, onValueChange = onToggleWeekend),
                    trailing = { Switch(checked = state.showWeekend, onCheckedChange = null) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = "已隐藏课程",
                    subtitle = if (timetable?.hiddenCourses.isNullOrEmpty()) "暂无隐藏课程"
                        else "共 ${timetable?.hiddenCourses?.size} 门，可随时恢复",
                    onClick = { showHiddenCourses = true },
                )
            }
            SectionLabel("导入导出")
            SettingsCard {
                SettingsRow(
                    icon = Icons.Outlined.Refresh,
                    title = if (state.localMode) "从教务导入课表" else "立即同步课表",
                    subtitle = when {
                        state.localMode -> "登录后同步，保留手动课程"
                        state.syncing -> "正在同步…"
                        else -> "上次同步：${formatSyncTime(timetable?.updatedAt ?: 0L)}"
                    },
                    onClick = if (state.localMode) onBindAccount else onRefresh,
                    enabled = !state.syncing,
                    trailing = {
                        if (state.syncing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.ChevronRight, null)
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.Image,
                    title = "导出课表图片",
                    subtitle = if (timetable != null) "第 ${state.selectedWeek} 周 · 高清 PNG" else "同步或添加课程后可导出",
                    onClick = { imageWeek = state.selectedWeek },
                    enabled = timetable != null,
                )
                RowDivider()
                val canExport = !timetable?.courses.isNullOrEmpty()
                SettingsRow(
                    icon = Icons.Outlined.Download,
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
                )
            }
            SectionLabel("主题与外观")
            SettingsCard {
                SettingsRow(
                    icon = Icons.Outlined.Palette,
                    title = "外观",
                    subtitle = "${state.themeMode.label} · ${state.themePalette.label}",
                    onClick = onOpenAppearance,
                )
            }

            SectionLabel("关于")
            SettingsCard {
                SettingsRow(
                    icon = Icons.Outlined.Info,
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
                    icon = Icons.Outlined.SystemUpdate,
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
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Logout,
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

    imageWeek?.let { week ->
        if (timetable != null) WeekImageDialog(timetable, week, state.classTimes, state.showWeekend) {
            imageWeek = null
        }
    }

    pendingDownload?.let { option ->
        AlertDialog(
            onDismissRequest = { pendingDownload = null },
            title = { Text("联网获取课表？") },
            text = { Text("${option.label}尚未缓存。确认后将连接教务系统获取该学期课表。") },
            confirmButton = {
                TextButton(onClick = { pendingDownload = null; onDownloadTerm(option) }) { Text("联网获取") }
            },
            dismissButton = { TextButton(onClick = { pendingDownload = null }) { Text("取消") } },
        )
    }
    if (showTermPicker) {
        val cached = state.cachedTerms + listOfNotNull(timetable?.let { TermOption(it.year, it.term) })
        TermPickerDialog(
            selected = TermOption(state.selectedYear, state.selectedTerm),
            cached = cached,
            localMode = state.localMode,
            onSelect = {
                showTermPicker = false
                if (state.localMode || it in cached) onSelectTerm(it) else pendingDownload = it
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

    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = colors.surfaceContainerLow) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = colors.primaryContainer,
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("个人资料", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (state.localMode) {
                        "未登录教务 · 手动排课"
                    } else {
                        state.session?.username.orEmpty().ifBlank { "未获取学号" }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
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
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = MaterialTheme.spacing.sm, top = MaterialTheme.spacing.section - MaterialTheme.spacing.sm),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp),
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
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(horizontal = MaterialTheme.spacing.lg, vertical = MaterialTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.45f))
        Spacer(Modifier.width(16.dp))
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
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (enabled) 1f else 0.65f,
                ),
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else if (onClick != null && enabled) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}

@Composable
private fun TermPickerDialog(
    selected: TermOption,
    cached: Set<TermOption>,
    localMode: Boolean,
    onSelect: (TermOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember(selected, cached) {
        val list = (TermOption.recent() + cached).distinct().toMutableList()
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
                        Column(Modifier.weight(1f)) {
                            Text(option.label, style = MaterialTheme.typography.bodyMedium)
                            Text(when {
                                option in cached -> "已缓存 · 可离线查看"
                                localMode -> "创建本地课表"
                                else -> "未缓存 · 需联网同步"
                            }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = MaterialTheme.spacing.screen, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppearancePreview()
        AppearancePanel(mode, palette, onSetThemeMode, onSetThemePalette)
    }
}

@Composable
private fun AppearancePreview() {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = colors.primary, contentColor = colors.onPrimary) {
                Text("课表预览", Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge)
            }
            Text("高等数学", style = MaterialTheme.typography.titleLarge)
            Text("08:00 – 09:40  ·  教学楼 201", style = MaterialTheme.typography.bodyMedium)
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
    SectionLabel("显示模式")
    SettingsCard {
        androidx.compose.foundation.layout.FlowRow(
            Modifier.selectableGroup().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemeMode.entries.forEach { option ->
                FilterChip(selected = mode == option, onClick = { onSetThemeMode(option) }, label = { Text(option.label) })
            }
        }
    }
    SectionLabel("主题色")
    val dynamic = ThemePalette.supportsDynamic()
    val active = if (!dynamic && palette == ThemePalette.DYNAMIC) ThemePalette.INDIGO else palette
    SettingsCard {
        Column(Modifier.selectableGroup()) {
            ThemePalette.entries.filter { it != ThemePalette.DYNAMIC || dynamic }.forEachIndexed { index, option ->
                if (index > 0) RowDivider()
                val scheme = timetableColorScheme(option, LocalTimetableDarkTheme.current)
                Row(
                    Modifier.fillMaxWidth().selectable(active == option, role = Role.RadioButton) { onSetThemePalette(option) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(shape = CircleShape, color = scheme.primary, modifier = Modifier.size(24.dp)) {
                        if (active == option) Icon(Icons.Outlined.Check, null, Modifier.padding(3.dp), tint = scheme.onPrimary)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(option.label, style = MaterialTheme.typography.bodyLarge)
                        if (option == ThemePalette.DYNAMIC) {
                            Text("跟随系统壁纸配色", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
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
                    IconButton(onClick = { value -= 1f }, enabled = value > 1f) {
                        Icon(Icons.Outlined.Remove, "减少一周")
                    }
                    Text(
                        text = "${value.toInt()} 周",
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = { value += 1f }, enabled = value < 30f) {
                        Icon(Icons.Outlined.Add, "增加一周")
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
