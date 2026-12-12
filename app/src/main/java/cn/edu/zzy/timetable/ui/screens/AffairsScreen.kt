package cn.edu.zzy.timetable.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.MainUiState
import cn.edu.zzy.timetable.data.affairs.AffairsUiState
import cn.edu.zzy.timetable.data.affairs.FieldKind
import cn.edu.zzy.timetable.data.affairs.FormField
import cn.edu.zzy.timetable.data.affairs.FormOption
import cn.edu.zzy.timetable.data.affairs.LeaveForm
import cn.edu.zzy.timetable.data.affairs.LeaveFormRules
import cn.edu.zzy.timetable.data.affairs.LeaveRecord
import cn.edu.zzy.timetable.data.affairs.shareLeaveSlipPdf
import cn.edu.zzy.timetable.data.affairs.writeLeaveSlipPdf
import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 学工模块：原生登录、原生请假记录、原生申请表单。
 * 不创建 WebView，不打开系统浏览器。
 */
@Composable
fun AffairsScreen(
    state: MainUiState,
    onLogin: (String, String) -> Unit,
    onRefresh: () -> Unit,
    onOpenForm: () -> Unit,
    onSubmit: (Map<String, String>) -> Unit,
    onCloseForm: () -> Unit,
    onLogout: () -> Unit,
) {
    val affairs = state.affairs
    if (!affairs.loggedIn) {
        AffairsLogin(affairs = affairs, onLogin = onLogin)
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            AffairsHeader(
                affairs = affairs,
                onRefresh = onRefresh,
                onLogout = onLogout,
            )
        }
        affairs.error?.let { error ->
            item { MessageCard(error, isError = true) }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "我的请假",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = {
                        
                        onOpenForm()
                    },
                    enabled = affairs.loggedIn && !affairs.formLoading,
                ) {
                    if (affairs.formLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("请假申请")
                }
            }
        }
        if (affairs.loading && affairs.records.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (affairs.records.isEmpty()) {
            item {
                EmptyRecords()
            }
        } else {
            items(affairs.records, key = { it.id }) { record ->
                LeaveRecordCard(record) {
                    val name = affairs.studentName
                    val account = affairs.storedAccount
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { writeLeaveSlipPdf(context, record, name, account) }
                        }
                        result.onSuccess { file ->
                            runCatching { shareLeaveSlipPdf(context, file) }
                                .onFailure {
                                    Toast.makeText(
                                        context,
                                        "分享失败：" + (it.message ?: "未知错误"),
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                        }.onFailure {
                            Toast.makeText(
                                context,
                                "导出失败：" + (it.message ?: "未知错误"),
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                }
            }
        }
        affairs.diagnosis?.let { text ->
            item { DiagnosisCard(text) }
        }
        item {
            Text(
                text = "记录来自学工一体化服务平台，审批状态以平台为准。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun AffairsLogin(affairs: AffairsUiState, onLogin: (String, String) -> Unit) {
    var account by remember(affairs.storedAccount) { mutableStateOf(affairs.storedAccount) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
            shape = RoundedCornerShape(20.dp),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.School, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "学工一体化服务平台",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "郑州职业技术学院 · 请假申请与审批查询",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }
        }

        OutlinedTextField(
            value = account,
            onValueChange = { account = it },
            label = { Text("学号") },
            singleLine = true,
            enabled = !affairs.loggingIn,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("密码") },
            singleLine = true,
            enabled = !affairs.loggingIn,
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (showPassword) VisualTransformation.None
            else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { showPassword = !showPassword }) {
                    Text(if (showPassword) "隐藏" else "显示")
                }
            },
        )

        affairs.error?.let { error ->
            MessageCard(error, isError = true)
        }

        Button(
            onClick = { onLogin(account, password) },
            enabled = !affairs.loggingIn && account.isNotBlank() && password.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (affairs.loggingIn) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(Modifier.width(10.dp))
                Text("正在登录…")
            } else {
                Text("登录学工平台")
            }
        }

        Text(
            text = "账号会保存在本机；密码只用于本次登录换取平台会话，不会保存。" +
                "登录后可查看请假记录、填写并提交请假申请。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "说明：平台没有公开的请假接口，App 会读取你账号下的请假页面并转成原生界面。" +
                "若学校调整了页面结构，App 会提示具体原因，不会显示假数据。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun AffairsHeader(
    affairs: AffairsUiState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = affairs.studentName.ifBlank { "已登录学工平台" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = affairs.storedAccount.ifBlank { "学号未记录" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRefresh, enabled = !affairs.loading) {
                if (affairs.loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新请假记录")
                }
            }
            IconButton(onClick = onLogout) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "退出学工账号")
            }
        }
    }
}

@Composable
private fun EmptyRecords() {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("暂无请假记录", fontWeight = FontWeight.Medium)
            Text(
                text = "如果平台上确实有记录，可能是页面结构未被识别，可下拉刷新或查看下方提示。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LeaveRecordCard(record: LeaveRecord, onExport: () -> Unit) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = record.type.ifBlank { "请假" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (record.status.isNotBlank()) {
                    StatusChip(record.status)
                }
            }
            if (record.start.isNotBlank() || record.end.isNotBlank()) {
                Text(
                    text = record.start.ifBlank { "—" } + "  至  " + record.end.ifBlank { "—" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (record.reason.isNotBlank()) {
                Text(
                    text = "事由：" + record.reason,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (record.raw.isNotBlank() && record.raw.length > 80) {
                Text(
                    text = record.raw,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onExport) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("导出假条")
                }
            }
        }
    }
}

@Composable
private fun StatusChip(status: String) {
    val approved = listOf("通过", "同意", "已批准").any { status.contains(it) }
    val rejected = listOf("驳回", "拒绝", "不通过", "撤销").any { status.contains(it) }
    val container = when {
        approved -> MaterialTheme.colorScheme.primaryContainer
        rejected -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    Surface(color = container, shape = RoundedCornerShape(50)) {
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun DiagnosisCard(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("平台提示", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MessageCard(text: String, isError: Boolean) {
    val container = if (isError) MaterialTheme.colorScheme.errorContainer
    else MaterialTheme.colorScheme.secondaryContainer
    Surface(color = container, shape = RoundedCornerShape(14.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(14.dp),
        )
    }
}

/**
 * 请假申请表单：由 [MainActivity] 作为 Activity 内的全屏浮层渲染，
 * 这样状态栏/导航栏 inset 由 Activity 窗口正确分发，底部按钮不会被系统栏裁掉。
 */
private val LeaveDraftSaver = Saver<Map<String, String>, ArrayList<String>>(
    save = { fields -> ArrayList(fields.flatMap { (name, value) -> listOf(name, value) }) },
    restore = { entries -> entries.chunked(2).associate { it[0] to it[1] } },
)

@Composable
fun LeaveFormDialog(
    form: LeaveForm,
    submitting: Boolean,
    submitError: String? = null,
    onDismiss: () -> Unit,
    onSubmit: (Map<String, String>) -> Unit,
) {
    val baseline = remember(form) { form.fields.associate { it.name to it.value } }
    var values by rememberSaveable(form, stateSaver = LeaveDraftSaver) { mutableStateOf(baseline) }
    var issue by remember(form) { mutableStateOf<LeaveFormRules.Issue?>(null) }
    var pickerTarget by rememberSaveable(form) { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val pickerStateHolder = rememberSaveableStateHolder()
    var confirmDiscard by remember(form) { mutableStateOf(false) }
    // 只有点过「提交」之后才把必填项标红，避免一打开满屏红框。
    var showErrors by remember(form) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // 依赖开关的字段（离校去向/详细地址/备注/回宿舍）只在开关打开时才出现。
    val visible = LeaveFormRules.visibleFields(form, values)
    val needsAttachment = LeaveFormRules.attachmentNeeded(form, values)
    val dirty = values != baseline

    fun requestClose() {
        if (submitting) return
        when {
            pickerTarget != null -> pickerTarget = null
            dirty -> confirmDiscard = true
            else -> onDismiss()
        }
    }

    fun showIssue(next: LeaveFormRules.Issue?) {
        issue = next
        val index = visible.indexOfFirst { it.name == next?.fieldName }
        if (index >= 0) scope.launch { listState.animateScrollToItem(index + if (submitError.isNullOrBlank()) 0 else 1) }
        else if (next != null && listState.layoutInfo.totalItemsCount > 0) {
            scope.launch { listState.animateScrollToItem(listState.layoutInfo.totalItemsCount - 1) }
        }
    }

    fun setTime(field: FormField, millis: Long) {
        val text = LeaveFormRules.format(millis, field.kind)
        values = values + (field.name to text)
        if (field.name == "kssj" && field.kind == FieldKind.DATETIME &&
            form.fields.any { it.name == "jssj" && it.kind == FieldKind.DATETIME }
        ) {
            val end = LeaveFormRules.parseDateTime(values["jssj"])
            if (end == null || end <= millis) {
                values = values + ("jssj" to LeaveFormRules.formatDateTime(LeaveFormRules.plusLocalDays(millis, 1)))
            }
        }
        issue = null
    }

    androidx.compose.runtime.LaunchedEffect(submitError) {
        if (!submitError.isNullOrBlank()) listState.scrollToItem(0)
    }
    BackHandler { if (!submitting) requestClose() }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            // 作为 Activity 内的全屏浮层（而不是独立的 Dialog 窗口）：
            // 这样 inset 由 Activity 正确分发，底部按钮不会被系统导航栏/手势条裁掉。
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.size(40.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Rounded.School,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "请假申请",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = form.description.ifBlank {
                                            "学工一体化服务平台 · 提交后进入辅导员审批"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { requestClose() }, enabled = !submitting) {
                                    Icon(Icons.Rounded.Close, contentDescription = "关闭")
                                }
                            }
                            HorizontalDivider()
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 16.dp,
                            bottom = 16.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (!submitError.isNullOrBlank()) {
                            item { MessageCard(submitError, isError = true) }
                        }
                        if (visible.isEmpty()) {
                            item {
                                MessageCard(
                                    "平台上这个申请页没有可填写的字段，请在电脑端查看。",
                                    isError = true,
                                )
                            }
                        }
                        items(visible, key = { it.name }) { field ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                when {
                                    field.kind == FieldKind.SWITCH -> SwitchField(
                                        field = field,
                                        checked = values[field.name] == "1",
                                        enabled = !submitting,
                                        onChange = { checked ->
                                            val next = values + (field.name to if (checked) "1" else "0")
                                            val auto = form.autoSwitches[field.name]
                                            values = if (checked && !auto.isNullOrBlank()) {
                                                next + (auto to "1")
                                            } else {
                                                next
                                            }
                                            issue = null
                                        },
                                    )

                                    LeaveFormRules.isTimeKind(field.kind) -> DateTimeField(
                                        field = field,
                                        value = values[field.name].orEmpty(),
                                        enabled = !submitting,
                                        isError = issue?.fieldName == field.name ||
                                            (showErrors && field.required &&
                                                values[field.name].isNullOrBlank()),
                                        presets = LeaveFormRules.fieldPresets(field, values),
                                        onPreset = { setTime(field, it) },
                                        onClick = {
                                            focusManager.clearFocus()
                                            pickerStateHolder.removeState(field.name)
                                            pickerTarget = field.name
                                        },
                                    )

                                    else -> FormFieldView(
                                        field = field,
                                        value = values[field.name].orEmpty(),
                                        enabled = !submitting,
                                        isError = issue?.fieldName == field.name ||
                                            (showErrors && field.required &&
                                                values[field.name].isNullOrBlank()),
                                        onChange = { newValue ->
                                            values = values + (field.name to newValue)
                                            issue = null
                                        },
                                    )
                                }
                                if (field.name == "jssj") {
                                    DurationSummary(
                                        start = values["kssj"],
                                        end = values["jssj"],
                                        enabled = !submitting,
                                        onQuickDays = { days ->
                                            val base = LeaveFormRules.parseDateTime(values["kssj"])
                                                ?: LeaveFormRules.defaultStartMillis()
                                            values = values +
                                                ("kssj" to LeaveFormRules.formatDateTime(base)) +
                                                (
                                                    "jssj" to LeaveFormRules.formatDateTime(
                                                        LeaveFormRules.plusLocalDays(base, days),
                                                    )
                                                    )
                                            issue = null
                                        },
                                    )
                                }
                                val current = issue
                                if (current?.fieldName == field.name) {
                                    Text(
                                        text = current.message,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                        if (needsAttachment) {
                            item {
                                MessageCard(
                                    "这次申请需要上传请假材料，App 内暂不支持附件上传，" +
                                        "请到电脑端上传后再提交。",
                                    isError = true,
                                )
                            }
                        }
                        if (form.note.isNotBlank()) {
                            item { NoteCard(form.note) }
                        }
                        if (form.description.isNotBlank() && visible.size <= 3) {
                            item {
                                Text(
                                    text = form.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        val current = issue
                        if (current != null && current.fieldName == null) {
                            item { MessageCard(current.message, isError = true) }
                        }
                        item { Spacer(Modifier.height(4.dp)) }
                    }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    tonalElevation = 3.dp,
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { requestClose() },
                            enabled = !submitting,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("取消")
                        }
                        Button(
                            onClick = {
                                showErrors = true
                                val error = LeaveFormRules.validate(form, visible, values)
                                if (error != null) {
                                    showIssue(error)
                                } else {
                                    issue = null
                                    onSubmit(LeaveFormRules.buildPayload(form, values))
                                }
                            },
                            enabled = !submitting,
                            modifier = Modifier.weight(2f),
                        ) {
                            if (submitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("提交中…")
                            } else {
                                Text("提交申请")
                            }
                        }
                    }
                }
            }

            val pickerField = visible.firstOrNull { it.name == pickerTarget }
            if (pickerField != null) {
                pickerStateHolder.SaveableStateProvider(pickerField.name) {
                    val range = LeaveFormRules.pickerRange(pickerField, values)
                    DateTimePickerPanel(
                        title = "选择" + pickerField.label,
                        kind = pickerField.kind,
                        initialMillis = LeaveFormRules.pickerInitial(pickerField, values, range),
                        minMillis = range.first,
                        maxMillis = range.last,
                        onBack = { pickerTarget = null },
                        onPicked = { millis ->
                            setTime(pickerField, millis)
                            pickerTarget = null
                        },
                    )
                }
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("放弃填写？") },
            text = { Text("已填写的内容不会保存。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDiscard = false
                        onDismiss()
                    },
                ) { Text("放弃") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("继续填写") }
            },
        )
    }
}

@Composable
private fun FormFieldView(
    field: FormField,
    value: String,
    enabled: Boolean,
    isError: Boolean = false,
    onChange: (String) -> Unit,
) {
    when (field.kind) {
        FieldKind.SELECT, FieldKind.RADIO -> ChoiceField(field, value, enabled, onChange)
        FieldKind.CHECKBOX -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = value.isNotBlank(),
                    onCheckedChange = { onChange(if (it) "on" else "") },
                    enabled = enabled,
                )
                Text(
                    text = field.label + if (field.required) " *" else "",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        FieldKind.SWITCH -> SwitchField(field, value == "1", enabled) { onChange(if (it) "1" else "0") }
        FieldKind.FILE -> {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = field.label + "（附件）",
                    style = MaterialTheme.typography.labelMedium,
                )
                MessageCard(
                    "该申请需要上传证明材料，App 内暂不支持附件上传，请到电脑端补充。",
                    isError = false,
                )
            }
        }
        else -> {
            OutlinedTextField(
                value = value,
                onValueChange = { newValue ->
                    onChange(if (field.maxLength > 0) newValue.take(field.maxLength) else newValue)
                },
                label = { Text(field.label + if (field.required) " *" else "") },
                placeholder = if (field.placeholder.isNotBlank()) {
                    { Text(field.placeholder) }
                } else null,
                enabled = enabled,
                singleLine = !field.multiline && field.kind != FieldKind.TEXTAREA,
                minLines = if (field.multiline || field.kind == FieldKind.TEXTAREA) 3 else 1,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = when {
                        field.kind == FieldKind.NUMBER -> KeyboardType.Number
                        field.name == "lxrdh" -> KeyboardType.Phone
                        else -> KeyboardType.Text
                    },
                ),
                isError = isError,
            )
        }
    }
}

@Composable
private fun ChoiceField(
    field: FormField,
    value: String,
    enabled: Boolean,
    onChange: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    val current: FormOption? = field.options.firstOrNull { it.value == value }
        ?: field.options.firstOrNull { it.label == value }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = field.label + if (field.required) " *" else "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
            OutlinedButton(
                onClick = { if (field.options.size > 30) searching = true else expanded = true },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = current?.label ?: value.ifBlank { "请选择" },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text("▾")
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = 360.dp),
            ) {
                field.options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            expanded = false
                            onChange(option.value)
                        },
                    )
                }
            }
        }
        if (searching) {
            SearchOptionDialog(
                title = field.label,
                options = field.options,
                onDismiss = { searching = false },
                onPick = { option ->
                    searching = false
                    onChange(option.value)
                },
            )
        }
        if (field.options.isEmpty()) {
            OutlinedTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("请输入" + field.label) },
            )
        }
    }
}

/** 省市区这类上千项的列表不能用下拉菜单，改成带搜索的全屏选择框。 */
@Composable
private fun SearchOptionDialog(
    title: String,
    options: List<FormOption>,
    onDismiss: () -> Unit,
    onPick: (FormOption) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val matched = remember(query, options) {
        if (query.isBlank()) options
        else options.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .padding(16.dp),
            ) {
                Text(
                    text = "选择" + title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("搜索，例如 郑州") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                )
                Text(
                    text = if (matched.size > 300) "匹配 " + matched.size + " 项，只显示前 300 项" else "共 " + matched.size + " 项",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (matched.isEmpty()) {
                    Text(
                        text = "没有匹配的选项",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        items(matched.take(300), key = { it.value + "|" + it.label }) { option ->
                            TextButton(
                                onClick = { onPick(option) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = option.label,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("取消")
                }
            }
        }
    }
}

/** Compose 的 DatePicker 用 UTC 零点的毫秒表示"哪一天"，与本地日历互转。 */
private fun localDateToUtcMillis(date: java.time.LocalDate): Long =
    date.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()

private fun utcMillisToLocalDate(millis: Long): java.time.LocalDate =
    java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate()

/** 选择器顶部的已选预览："12月13日 周六 08:00" 这种更好读。 */
private fun pickerPreview(millis: Long, kind: FieldKind): String {
    val pattern = when (kind) {
        FieldKind.DATE -> "M月d日 EEE"
        FieldKind.TIME -> "HH:mm"
        else -> "M月d日 EEE HH:mm"
    }
    return java.text.SimpleDateFormat(pattern, java.util.Locale.CHINA)
        .format(java.util.Date(millis))
}

@Composable
private fun NoteCard(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SwitchField(
    field: FormField,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = field.label + if (field.required) " *" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                if (field.placeholder.isNotBlank() && field.placeholder != field.label) {
                    Text(
                        text = field.placeholder,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
        }
    }
}

@Composable
private fun DateTimeField(
    field: FormField,
    value: String,
    enabled: Boolean,
    isError: Boolean,
    presets: List<LeaveFormRules.TimePreset>,
    onPreset: (Long) -> Unit,
    onClick: () -> Unit,
) {
    val kind = field.kind
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = field.label + if (field.required) " *" else "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                containerColor = if (isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
            ),
        ) {
            Icon(
                imageVector = when (kind) {
                    FieldKind.TIME -> Icons.Rounded.Schedule
                    else -> Icons.Rounded.DateRange
                },
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                val shown = LeaveFormRules.display(value, kind)
                Text(
                    text = shown.ifBlank { "请选择" + field.label },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (shown.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Text(
                    text = when (kind) {
                        FieldKind.DATE -> "年 / 月 / 日"
                        FieldKind.TIME -> "24 小时制"
                        else -> "日期 · 24 小时制"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Text(
                text = "选择",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (presets.isNotEmpty()) TimePresetChips(presets, enabled, onPreset)
    }
}

@Composable
private fun DurationSummary(
    start: String?,
    end: String?,
    enabled: Boolean,
    onQuickDays: (Int) -> Unit,
) {
    val minutes = LeaveFormRules.durationMinutes(start, end)
    val valid = minutes != null && minutes > 0
    val tooLong = valid && minutes / 1440 > LeaveFormRules.END_MAX_DAYS
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = if (valid && !tooLong) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (valid && !tooLong) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = "请假时长",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (valid && !tooLong) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = when {
                            !valid -> "待选择"
                            tooLong -> "超过 " + LeaveFormRules.END_MAX_DAYS + " 天"
                            else -> LeaveFormRules.durationText(minutes)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (valid && !tooLong) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
                Text(
                    text = when {
                        start.isNullOrBlank() || end.isNullOrBlank() ->
                            "按开始/结束时间自动换算天与小时（1 天 = 24 小时）"
                        valid && !tooLong ->
                            "提交 " + (minutes / 1440) + " 天 " + ((minutes % 1440) / 60) + " 小时"
                        tooLong -> "最长可请 " + LeaveFormRules.END_MAX_DAYS + " 天，请调整结束时间"
                        else -> "结束时间需要晚于开始时间，请调整"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (valid && !tooLong) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "快捷时长",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(1, 2, 3, 7).forEach { days ->
                SuggestionChip(
                    onClick = { onQuickDays(days) },
                    enabled = enabled,
                    label = {
                        Text(days.toString() + " 天", style = MaterialTheme.typography.labelMedium)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimePresetChips(
    presets: List<LeaveFormRules.TimePreset>,
    enabled: Boolean = true,
    onPreset: (Long) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { preset ->
            SuggestionChip(
                onClick = { onPreset(preset.millis) },
                enabled = enabled,
                label = { Text(preset.label) },
            )
        }
    }
}

@Composable
private fun StepPill(text: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

/**
 * 平台用 readonly + 日期时间控件，App 里换成原生选择器：
 * - DATE / TIME 单步；DATETIME 先选日期、再选时间；
 * - 内容区可滚动，窄屏/大字体下按钮不会被裁掉；
 * - 每一步都有"今天/明天/现在/整点"等快捷选项；
 * - 结束时间必须晚于开始时间时，确定按钮会自动禁用。
 * 范围与平台一致：开始时间最多 90 天，结束时间最多 365 天。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualTimeFields(state: TimePickerState, onValidityChanged: (Boolean) -> Unit) {
    var hour by rememberSaveable { mutableStateOf(state.hour.toString().padStart(2, '0')) }
    var minute by rememberSaveable { mutableStateOf(state.minute.toString().padStart(2, '0')) }
    val hourValid = (hour.toIntOrNull() ?: -1) in 0..23
    val minuteValid = (minute.toIntOrNull() ?: -1) in 0..59
    androidx.compose.runtime.LaunchedEffect(hourValid, minuteValid) {
        onValidityChanged(hourValid && minuteValid)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = hour,
            onValueChange = { value ->
                hour = value.filter { it in '0'..'9' }.take(2)
                hour.toIntOrNull()?.takeIf { it in 0..23 }?.let { state.hour = it }
            },
            modifier = Modifier.weight(1f), label = { Text("小时") }, singleLine = true,
            isError = !hourValid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        OutlinedTextField(
            value = minute,
            onValueChange = { value ->
                minute = value.filter { it in '0'..'9' }.take(2)
                minute.toIntOrNull()?.takeIf { it in 0..59 }?.let { state.minute = it }
            },
            modifier = Modifier.weight(1f), label = { Text("分钟") }, singleLine = true,
            isError = !minuteValid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimePickerPanel(
    title: String,
    kind: FieldKind,
    initialMillis: Long,
    minMillis: Long,
    maxMillis: Long,
    onBack: () -> Unit,
    onPicked: (Long) -> Unit,
) {
    val zone = java.time.ZoneId.systemDefault()
    val needsDate = kind != FieldKind.TIME
    val needsTime = kind != FieldKind.DATE
    val twoSteps = needsDate && needsTime
    var step by rememberSaveable { mutableStateOf(if (needsDate) 0 else 1) }
    var preferDial by rememberSaveable { mutableStateOf(false) }
    var editingTime by rememberSaveable { mutableStateOf(false) }
    var manualTimeValid by rememberSaveable { mutableStateOf(true) }
    val scroll = rememberScrollState()
    androidx.compose.runtime.LaunchedEffect(step) { scroll.scrollTo(0) }

    val initialLocal = java.time.Instant.ofEpochMilli(initialMillis).atZone(zone)
    val minDate = java.time.Instant.ofEpochMilli(minMillis).atZone(zone).toLocalDate()
    val maxDate = java.time.Instant.ofEpochMilli(maxMillis).atZone(zone).toLocalDate()
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = localDateToUtcMillis(initialLocal.toLocalDate()),
        yearRange = minDate.year..maxDate.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val date = utcMillisToLocalDate(utcTimeMillis)
                return !date.isBefore(minDate) && !date.isAfter(maxDate)
            }

            override fun isSelectableYear(year: Int): Boolean =
                year in minDate.year..maxDate.year
        },
    )
    val timeState = rememberTimePickerState(
        initialHour = initialLocal.hour,
        initialMinute = initialLocal.minute,
        is24Hour = true,
    )

    val dateSelection = dateState.selectedDateMillis?.let(::utcMillisToLocalDate)
    val chosenDate = if (needsDate) dateSelection ?: initialLocal.toLocalDate() else initialLocal.toLocalDate()
    val chosenMillis = java.time.LocalDateTime.of(
        chosenDate,
        java.time.LocalTime.of(timeState.hour, timeState.minute),
    ).atZone(zone).toInstant().toEpochMilli()
    val choosingDate = step == 0 && needsDate
    val dateValid = (!needsDate || dateSelection != null) && chosenDate in minDate..maxDate
    val canConfirm = dateValid && (choosingDate || (manualTimeValid && chosenMillis in minMillis..maxMillis))
    val presetKind = if (choosingDate) FieldKind.DATE else FieldKind.TIME
    val presets = LeaveFormRules.timePresets(presetKind).mapNotNull { preset ->
        val local = java.time.Instant.ofEpochMilli(preset.millis).atZone(zone)
        if (choosingDate) {
            preset.takeIf { local.toLocalDate() in minDate..maxDate }
        } else {
            val millis = java.time.LocalDateTime.of(chosenDate, local.toLocalTime())
                .atZone(zone).toInstant().toEpochMilli()
            preset.copy(millis = millis).takeIf { millis in minMillis..maxMillis }
        }
    }
    val back = { if (twoSteps && step == 1) step = 0 else onBack() }
    BackHandler(onBack = back)
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val fontScale = LocalDensity.current.fontScale
            val canUseClock = maxWidth >= 320.dp && maxHeight >= 540.dp && fontScale <= 1.3f
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (choosingDate) {
                                dateSelection?.let { "已选日期：" + pickerPreview(chosenMillis, FieldKind.DATE) }
                                    ?: "请选择日期"
                            } else {
                                "已选：" + pickerPreview(chosenMillis, kind)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭")
                    }
                }
                if (twoSteps) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StepPill("1 日期", step == 0)
                        StepPill("2 时间", step == 1)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 500.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (presets.isNotEmpty()) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Text("快捷选择", style = MaterialTheme.typography.labelMedium)
                                TimePresetChips(presets) { millis ->
                                    val local = java.time.Instant.ofEpochMilli(millis).atZone(zone)
                                    if (choosingDate) {
                                        val utc = localDateToUtcMillis(local.toLocalDate())
                                        dateState.selectedDateMillis = utc
                                        dateState.displayedMonthMillis = utc
                                    } else {
                                        timeState.hour = local.hour
                                        timeState.minute = local.minute
                                        editingTime = false
                                        manualTimeValid = true
                                    }
                                }
                            }
                        }
                        if (choosingDate) {
                            DatePicker(state = dateState, modifier = Modifier.fillMaxWidth(), title = null, headline = null)
                        } else {
                            if (canUseClock) {
                                TextButton(onClick = { preferDial = !preferDial; editingTime = !preferDial; manualTimeValid = true }) {
                                    Text(if (preferDial) "键盘输入" else "切换到表盘")
                                }
                            }
                            if (canUseClock && preferDial) {
                                TimePicker(state = timeState)
                            } else {
                                if (editingTime) {
                                    ManualTimeFields(timeState) { valid -> manualTimeValid = valid }
                                } else {
                                    OutlinedButton(onClick = { editingTime = true }) { Text("手动输入时间") }
                                }
                            }
                            if (!canConfirm) {
                                Text(
                                    "此时间不在可选范围内",
                                    modifier = Modifier.padding(12.dp),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 3.dp,
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = back,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (step == 1 && twoSteps) "上一步" else "取消")
                    }
                    Button(
                        onClick = {
                            if (choosingDate && twoSteps) {
                                val dayStart = chosenDate.atStartOfDay(zone).toInstant().toEpochMilli()
                                val dayEnd = chosenDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
                                val initial = chosenMillis.coerceIn(maxOf(dayStart, minMillis), minOf(dayEnd, maxMillis))
                                val local = java.time.Instant.ofEpochMilli(initial).atZone(zone)
                                timeState.hour = local.hour
                                timeState.minute = local.minute
                                step = 1
                            } else {
                                onPicked(chosenMillis)
                            }
                        },
                        enabled = canConfirm,
                        modifier = Modifier.weight(2f),
                    ) {
                        Text(if (choosingDate && twoSteps) "下一步" else "确定")
                    }
                }
            }
            }
        }
    }
}

/**
 * 开发期预览入口：用与平台一致的合成字段打开 [LeaveFormDialog]，
 * 方便在没有学工会话的机器上截图核对界面。仅在 BuildConfig.DEBUG 下接出。
 */
@Composable
fun LeaveFormPreviewDialog(onDismiss: () -> Unit) {
    val form = remember {
        LeaveForm(
            action = "content/student/leave/apply_stu",
            title = "请假申请",
            description = "提交后由辅导员审批；请假期间保持手机畅通。",
            note = "请假超过 2 天并离校的，必须征得家长同意，书面写明请假事由及家长意见，在学工系统上传凭证。",
            dictPairs = mapOf("请假类别" to "qjlxM.dm"),
            autoSwitches = mapOf("chushiInd" to "lxInd", "chushengInd" to "lxInd"),
            fields = listOf(
                FormField(
                    name = "qjlx",
                    label = "请假类别",
                    kind = FieldKind.SELECT,
                    value = "01",
                    required = true,
                    options = listOf(
                        FormOption("01", "事假"),
                        FormOption("02", "病假"),
                        FormOption("03", "其他"),
                    ),
                ),
                FormField("kssj", "开始时间", FieldKind.DATETIME, required = true),
                FormField("jssj", "结束时间", FieldKind.DATETIME, required = true),
                FormField(
                    name = "qjsy",
                    label = "请假事由",
                    kind = FieldKind.TEXTAREA,
                    required = true,
                    multiline = true,
                    placeholder = "请填写请假事由",
                    maxLength = 500,
                ),
                FormField(
                    name = "lxr",
                    label = "紧急联系人",
                    kind = FieldKind.TEXT,
                    required = true,
                    placeholder = "姓名",
                    maxLength = 40,
                ),
                FormField(
                    name = "lxrdh",
                    label = "紧急联系人电话",
                    kind = FieldKind.TEXT,
                    required = true,
                    placeholder = "11 位手机号",
                    maxLength = 30,
                ),
                FormField(
                    name = "txry",
                    label = "同行人员",
                    kind = FieldKind.TEXT,
                    placeholder = "选填",
                    maxLength = 30,
                ),
                FormField("lxInd", "离校", FieldKind.SWITCH),
                FormField(
                    name = "lxqx1",
                    label = "离校去向",
                    kind = FieldKind.TEXT,
                    required = true,
                    placeholder = "省 / 市 / 区",
                    dependsOn = "lxInd",
                ),
                FormField(
                    name = "lxMdd",
                    label = "详细地址",
                    kind = FieldKind.TEXT,
                    required = true,
                    placeholder = "街道、门牌号",
                    maxLength = 60,
                    dependsOn = "lxInd",
                ),
                FormField("huisusheInd", "回宿舍", FieldKind.SWITCH, dependsOn = "lxInd"),
                FormField(
                    name = "lxBz",
                    label = "备注",
                    kind = FieldKind.TEXT,
                    placeholder = "请假到期后务必及时销假",
                    maxLength = 100,
                    dependsOn = "lxInd",
                ),
                FormField("chushiInd", "出市", FieldKind.SWITCH),
                FormField("chushengInd", "出省", FieldKind.SWITCH),
            ),
        )
    }
    LeaveFormDialog(
        form = form,
        submitting = false,
        onDismiss = onDismiss,
        onSubmit = { },
    )
}
