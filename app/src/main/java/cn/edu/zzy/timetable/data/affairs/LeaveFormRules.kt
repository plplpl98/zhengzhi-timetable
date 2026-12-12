package cn.edu.zzy.timetable.data.affairs

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 请假表单里与界面无关的纯逻辑：时间解析/格式化、请假时长换算、快捷时间、
 * 提交参数组装与提交前校验。放在这里是为了能直接用 JVM 单元测试覆盖，
 * 不用把校验规则散落在 Compose 代码里。
 */
object LeaveFormRules {

    const val DAY_MILLIS = 24L * 60 * 60 * 1000
    const val START_MAX_DAYS = 90
    const val END_MAX_DAYS = 365

    /** ts/hour 由起止时间自动算，不让用户手填。 */
    val AUTO_FIELDS = setOf("ts", "hour", "jsTs", "jsHour")

    private val DATE_TIME_PATTERNS =
        listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy/MM/dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm")
    private val DATE_PATTERNS = listOf("yyyy-MM-dd", "yyyy/MM/dd")
    private val TIME_PATTERNS = listOf("HH:mm:ss", "HH:mm")
    private val MOBILE = Regex("^1[3-9]\\d{9}$")

    /** 校验不通过时返回的第一个问题；fieldName 用于把界面滚动/高亮到对应输入框。 */
    data class Issue(val fieldName: String?, val message: String)

    /** 快捷填充的时间选项，label 直接显示在界面上。 */
    data class TimePreset(val label: String, val millis: Long)

    // ---------------------------------------------------------------------
    // 解析 / 格式化
    // ---------------------------------------------------------------------

    fun parse(raw: String?, kind: FieldKind): Long? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val patterns = when (kind) {
            FieldKind.DATE -> DATE_PATTERNS
            FieldKind.TIME -> TIME_PATTERNS
            FieldKind.DATETIME -> DATE_TIME_PATTERNS
            else -> DATE_TIME_PATTERNS + DATE_PATTERNS + TIME_PATTERNS
        }
        for (pattern in patterns) {
            val format = SimpleDateFormat(pattern, Locale.CHINA).apply { isLenient = false }
            val pos = ParsePosition(0)
            val parsed = format.parse(text, pos)
            if (parsed != null && pos.index == text.length) return parsed.time
        }
        return null
    }

    fun parseDateTime(raw: String?): Long? = parse(raw, FieldKind.DATETIME)

    fun formatDateTime(millis: Long): String = format(millis, "yyyy-MM-dd HH:mm")

    fun formatDate(millis: Long): String = format(millis, "yyyy-MM-dd")

    fun formatTime(millis: Long): String = format(millis, "HH:mm")

    fun format(millis: Long, kind: FieldKind): String = when (kind) {
        FieldKind.DATE -> formatDate(millis)
        FieldKind.TIME -> formatTime(millis)
        else -> formatDateTime(millis)
    }

    /** 字段里显示给用户看的文本：比平台原始值多一个"周六"，更好读。 */
    fun display(raw: String?, kind: FieldKind): String {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return ""
        val millis = parse(text, kind) ?: return text
        return when (kind) {
            FieldKind.DATE -> formatDate(millis) + " " + weekday(millis)
            FieldKind.TIME -> formatTime(millis)
            FieldKind.DATETIME ->
                formatDate(millis) + " " + weekday(millis) + " " + formatTime(millis)
            else -> text
        }
    }

    fun weekday(millis: Long): String = format(millis, "EEE")

    private fun format(millis: Long, pattern: String): String =
        SimpleDateFormat(pattern, Locale.CHINA).format(Date(millis))

    // ---------------------------------------------------------------------
    // 时间工具
    // ---------------------------------------------------------------------

    fun nowMillis(): Long = System.currentTimeMillis()

    /** 向上取整到 5 分钟，秒/毫秒清零（平台时间控件就是 5 分钟粒度）。 */
    fun roundUpTo5Minutes(millis: Long = nowMillis()): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = millis
        val hasSubminute = calendar.get(Calendar.SECOND) != 0 || calendar.get(Calendar.MILLISECOND) != 0
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val remainder = calendar.get(Calendar.MINUTE) % 5
        val increment = if (remainder != 0) 5 - remainder else if (hasSubminute) 5 else 0
        calendar.add(Calendar.MINUTE, increment)
        return calendar.timeInMillis
    }

    fun defaultStartMillis(): Long = roundUpTo5Minutes()

    fun dayStartMillis(daysFromToday: Int): Long {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, daysFromToday)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    fun dayEndMillis(daysFromToday: Int): Long = dayStartMillis(daysFromToday + 1) - 1

    fun plusLocalDays(millis: Long, days: Int): Long = Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault()).plusDays(days.toLong()).toInstant().toEpochMilli()

    fun pickerRange(field: FormField, values: Map<String, String>): LongRange {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        fun startOf(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val min = when {
            field.kind == FieldKind.TIME -> startOf(today)
            field.name == "jssj" && field.kind == FieldKind.DATETIME -> {
                val start = parseDateTime(values["kssj"])
                // 明确排除与开始时间相同的分钟。
                maxOf(startOf(today), start?.let { Math.floorDiv(it, 60_000L) * 60_000L + 60_000L } ?: startOf(today))
            }
            field.name == "kssj" -> startOf(today)
            else -> startOf(today.minusYears(100))
        }
        val max = when {
            field.kind == FieldKind.TIME -> startOf(today.plusDays(1)) - 1
            field.name == "kssj" -> startOf(today.plusDays(START_MAX_DAYS + 1L)) - 1
            field.name == "jssj" -> startOf(today.plusDays(END_MAX_DAYS + 1L)) - 1
            else -> startOf(today.plusYears(100).plusDays(1)) - 1
        }
        return min.coerceAtMost(max - 59_999L)..max
    }

    fun pickerInitial(field: FormField, values: Map<String, String>, range: LongRange): Long {
        val restored = parse(values[field.name], field.kind)?.let {
            if (field.kind != FieldKind.TIME) it else {
                val time = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime()
                atTimeOfDay(range.first, time.hour, time.minute)
            }
        }
        val fallback = when (field.kind) {
            FieldKind.DATE -> dayStartMillis(0)
            FieldKind.TIME -> atTimeOfDay(range.first, 8, 0)
            else -> if (field.name == "jssj") {
                parseDateTime(values["kssj"])?.let { plusLocalDays(it, 1) } ?: defaultStartMillis()
            } else defaultStartMillis()
        }
        return (restored ?: fallback).coerceIn(range.first, range.last)
    }

    /** 把某个时间点挪到当天指定的时:分。 */
    fun atTimeOfDay(millis: Long, hour: Int, minute: Int): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = millis
        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, minute)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    /** 选择器里的快捷选项：现在 / 今天 08:00 / 明天 08:00 … */
    fun timePresets(kind: FieldKind): List<TimePreset> {
        val now = roundUpTo5Minutes()
        return when (kind) {
            FieldKind.TIME -> listOf(
                TimePreset("现在", Math.floorDiv(nowMillis(), 60_000L) * 60_000L),
                TimePreset("08:00", atTimeOfDay(now, 8, 0)),
                TimePreset("12:00", atTimeOfDay(now, 12, 0)),
                TimePreset("18:00", atTimeOfDay(now, 18, 0)),
                TimePreset("21:00", atTimeOfDay(now, 21, 0)),
            )
            FieldKind.DATE -> listOf(
                TimePreset("今天", dayStartMillis(0)),
                TimePreset("明天", dayStartMillis(1)),
                TimePreset("一周后", dayStartMillis(7)),
            )
            else -> listOf(
                TimePreset("现在", now),
                TimePreset("今天 08:00", atTimeOfDay(dayStartMillis(0), 8, 0)),
                TimePreset("明天 08:00", atTimeOfDay(dayStartMillis(1), 8, 0)),
                TimePreset("后天 08:00", atTimeOfDay(dayStartMillis(2), 8, 0)),
                TimePreset("一周后", atTimeOfDay(dayStartMillis(7), 8, 0)),
            )
        }
    }

    fun fieldPresets(field: FormField, values: Map<String, String>): List<TimePreset> {
        val range = pickerRange(field, values)
        val start = if (field.name == "jssj" && field.kind == FieldKind.DATETIME) parseDateTime(values["kssj"]) else null
        val candidates = if (start != null) {
            listOf(TimePreset("开始后 1 小时", start + 3_600_000L), TimePreset("开始后 1 天", plusLocalDays(start, 1)))
        } else {
            timePresets(field.kind).take(3)
        }
        return candidates.filter { it.millis in range }
    }

    // ---------------------------------------------------------------------
    // 请假时长
    // ---------------------------------------------------------------------

    fun durationMinutes(start: String?, end: String?): Long? {
        val startMillis = parseDateTime(start) ?: return null
        val endMillis = parseDateTime(end) ?: return null
        return (endMillis - startMillis) / 60000L
    }

    fun durationText(minutes: Long): String {
        val days = minutes / 1440
        val hours = (minutes % 1440) / 60
        val restMinutes = minutes % 60
        return buildString {
            if (days > 0) append(days).append(" 天")
            if (hours > 0) {
                if (isNotEmpty()) append(' ')
                append(hours).append(" 小时")
            }
            if (restMinutes > 0) {
                if (isNotEmpty()) append(' ')
                append(restMinutes).append(" 分钟")
            }
            if (isEmpty()) append("不足 1 分钟")
        }
    }

    /** 平台要求提交 ts(天)/hour(小时)/jsTs/jsHour，hour 必须 < 24。 */
    fun fillDuration(payload: MutableMap<String, String>) {
        if (payload["ts"].orEmpty().isNotBlank() || payload["hour"].orEmpty().isNotBlank()) return
        val start = parseDateTime(payload["kssj"]) ?: return
        val end = parseDateTime(payload["jssj"]) ?: return
        if (end <= start) return
        val minutes = ((end - start) / 60000L).toInt()
        val days = minutes / 1440
        val hours = (minutes % 1440) / 60
        payload["ts"] = days.toString()
        payload["hour"] = hours.toString()
        payload["jsTs"] = days.toString()
        payload["jsHour"] = hours.toString()
    }

    // ---------------------------------------------------------------------
    // 表单：可见字段 / 提交参数 / 校验
    // ---------------------------------------------------------------------

    fun visibleFields(form: LeaveForm, values: Map<String, String>): List<FormField> =
        form.fields.filter { field ->
            field.kind != FieldKind.HIDDEN &&
                field.name !in AUTO_FIELDS &&
                (field.dependsOn.isBlank() || values[field.dependsOn] == "1")
        }

    fun isTimeKind(kind: FieldKind): Boolean =
        kind == FieldKind.DATETIME || kind == FieldKind.DATE || kind == FieldKind.TIME

    fun isLeaving(values: Map<String, String>): Boolean =
        values["lxInd"] == "1" || values["chushiInd"] == "1" || values["chushengInd"] == "1"

    fun attachmentNeeded(form: LeaveForm, values: Map<String, String>): Boolean =
        form.requiresAttachment && isLeaving(values) &&
            (durationMinutes(values["kssj"], values["jssj"]) ?: 0L) > 2 * 1440

    /**
     * 组装提交内容：隐藏字段也要带上；下拉框同时提交显示文本与码值；
     * 请假时长按起止时间自动换算。
     */
    fun buildPayload(form: LeaveForm, values: Map<String, String>): Map<String, String> {
        val payload = LinkedHashMap<String, String>()
        for (field in form.fields) {
            val hidden = field.dependsOn.isNotBlank() && values[field.dependsOn] != "1"
            val typed = if (hidden) "" else values[field.name]
            payload[field.name] = when {
                hidden -> ""
                !typed.isNullOrBlank() -> typed
                field.kind == FieldKind.SWITCH -> field.value.ifBlank { "0" }
                else -> field.value
            }
        }
        // 下拉框：可见字段提交显示文本，配对的隐藏字段（qjlxM.dm、lxqx.dm…）提交码值。
        // 平台的 hidden 名不一定与可见名严格成对，这里按“以可见名开头”匹配。
        for (field in form.fields) {
            if (field.options.isEmpty()) continue
            val hidden = isHiddenField(field, values)
            val option = if (hidden) null else field.options.firstOrNull { it.value == payload[field.name] }
            val partner = form.fields.firstOrNull { candidate ->
                candidate.kind == FieldKind.HIDDEN &&
                    candidate.name.length > field.name.length &&
                    candidate.name.startsWith(field.name)
            }
            if (partner != null) payload[partner.name] = option?.value ?: ""
            payload[field.name] = option?.label ?: ""
        }
        // 兼容显式字典映射（键可以是字段名或显示名）。
        for ((display, codeName) in form.dictPairs) {
            val field = form.fields.firstOrNull { it.name == display || it.label == display } ?: continue
            val hidden = isHiddenField(field, values)
            val label = payload[field.name].orEmpty()
            val value = field.options.firstOrNull { it.label == label }?.value ?: label
            payload[codeName] = if (hidden) "" else value
        }
        fillDuration(payload)
        return payload
    }

    private fun isHiddenField(field: FormField, values: Map<String, String>): Boolean =
        field.dependsOn.isNotBlank() && values[field.dependsOn] != "1"

    /** 与平台 sfvalidation 对齐，尽量在本地拦住会被服务端打回的表单。 */
    fun validate(
        form: LeaveForm,
        visible: List<FormField>,
        values: Map<String, String>,
    ): Issue? {
        val missing = visible.firstOrNull {
            it.required && it.kind != FieldKind.SWITCH && it.kind != FieldKind.CHECKBOX &&
                values[it.name].orEmpty().isBlank()
        }
        if (missing != null) return Issue(missing.name, "请填写「" + missing.label + "」")

        for (field in visible) {
            if (!isTimeKind(field.kind)) continue
            val value = values[field.name].orEmpty()
            if (value.isBlank()) continue
            if (parse(value, field.kind) == null) {
                return Issue(field.name, "「" + field.label + "」时间格式不正确，请重新选择")
            }
        }

        if (form.fields.any { it.name == "kssj" } || form.fields.any { it.name == "jssj" }) {
            val startText = values["kssj"].orEmpty()
            val endText = values["jssj"].orEmpty()
            if (startText.isBlank()) return Issue("kssj", "请选择开始时间")
            if (endText.isBlank()) return Issue("jssj", "请选择结束时间")
            val start = parseDateTime(startText) ?: return Issue("kssj", "开始时间格式不正确，请重新选择")
            val end = parseDateTime(endText) ?: return Issue("jssj", "结束时间格式不正确，请重新选择")
            if (end <= start) return Issue("jssj", "结束时间应晚于开始时间")
            val minutes = (end - start) / 60000L
            if (minutes / 1440 > END_MAX_DAYS) {
                return Issue("jssj", "请假时长不能超过 $END_MAX_DAYS 天")
            }
        }

        val phone = values["lxrdh"].orEmpty().trim()
        if (phone.isNotBlank() && !MOBILE.matches(phone)) {
            return Issue("lxrdh", "紧急联系人电话请填写 11 位手机号")
        }

        if (attachmentNeeded(form, values)) {
            return Issue(null, "这次申请需要上传请假材料，请先到电脑端上传后再提交")
        }
        return null
    }
}