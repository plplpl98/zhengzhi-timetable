package cn.edu.zzy.timetable.data.affairs

/** 学工平台在本机保存的账号资料。 */
data class AffairsStored(
    val account: String = "",
    val studentName: String = "",
    val lastSyncAt: Long = 0L,
)

data class AffairsUiState(
    /** 上次登录过的学号，用于预填。 */
    val storedAccount: String = "",
    val storedPassword: String = "",
    val studentName: String = "",
    val loggedIn: Boolean = false,
    val loggingIn: Boolean = false,
    val loading: Boolean = false,
    val records: List<LeaveRecord> = emptyList(),
    /** 当前账号在平台上找到的请假申请页地址。 */
    val applyUrl: String? = null,
    val error: String? = null,
    /** 平台页面结构未识别时的可展开诊断信息。 */
    val diagnosis: String? = null,
    val lastSyncAt: Long = 0L,
    /** 正在填写或已打开的请假申请表单。 */
    val form: LeaveForm? = null,
    val formLoading: Boolean = false,
    val submitting: Boolean = false,
)

data class LeaveRecord(
    val id: String,
    val type: String,
    val start: String,
    val end: String,
    val reason: String,
    val status: String,
    /** 表格整行原文，供详情展示。 */
    val raw: String = "",
)

data class LeaveForm(
    val action: String,
    val fields: List<FormField>,
    val sourceUrl: String = "",
    val title: String = "",
    val description: String = "",
    val enctype: String = "",
    /** 显示字段名 → 隐藏码值字段名，例如 qjlx → qjlxM.dm。 */
    val dictPairs: Map<String, String> = emptyMap(),
    /** 开关字段 → 打开它时顺带打开的另一个开关，例如出市/出省自动打开离校。 */
    val autoSwitches: Map<String, String> = emptyMap(),
    /** 页面红字提示（如请假材料的家长同意说明）。 */
    val note: String = "",
    /** 平台要求满足条件时上传附件（页面变量 lxClbt=1），App 内只能提示去电脑端。 */
    val requiresAttachment: Boolean = false,
)

data class FormField(
    val name: String,
    val label: String,
    val kind: FieldKind = FieldKind.TEXT,
    val value: String = "",
    val options: List<FormOption> = emptyList(),
    val required: Boolean = false,
    val placeholder: String = "",
    val multiline: Boolean = false,
    /** 平台 maxlength，输入时直接截断，避免提交才被服务端拒绝。 */
    val maxLength: Int = 0,
    /** 依赖的开关字段名：该开关为 "1" 时才显示、才校验、才提交。 */
    val dependsOn: String = "",
)

enum class FieldKind {
    TEXT, TEXTAREA, SELECT, RADIO, CHECKBOX, SWITCH, DATE, DATETIME, TIME, NUMBER, HIDDEN, FILE, UNKNOWN
}

data class FormOption(
    val value: String,
    val label: String,
)

data class LeaveSnapshot(
    val records: List<LeaveRecord>,
    val applyUrl: String?,
    val diagnosis: String?,
    val pageTitle: String,
)

data class SubmitResult(
    /** true=明确成功，false=明确失败，null=已提交但无法确认。 */
    val ok: Boolean?,
    val message: String,
)
