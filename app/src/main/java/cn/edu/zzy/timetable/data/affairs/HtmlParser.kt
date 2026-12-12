package cn.edu.zzy.timetable.data.affairs

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class PortalLink(val text: String, val href: String)

/**
 * 轻量 HTML 解析：不依赖 WebView，也不假设平台使用某一套固定接口。
 *
 * 学工平台是 JSP 门户，请假页的真实地址和表单字段随学校配置而变，
 * 因此这里只做结构识别：菜单链接、表格、表单、iframe。
 */
object HtmlParser {

    private val SCRIPT = Regex("(?is)<script\\b[^>]*>.*?</script>")
    private val STYLE = Regex("(?is)<style\\b[^>]*>.*?</style>")
    private val COMMENT = Regex("(?s)<!--.*?-->")
    private val TAG = Regex("<[^>]*>")
    private val WS = Regex("\\s+")

    private val ENTITY = Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);")
    private val NAMED_ENTITIES = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
        "middot" to "·", "hellip" to "…", "mdash" to "—", "ndash" to "–", "ldquo" to "“",
        "rdquo" to "”", "lsquo" to "‘", "rsquo" to "’", "times" to "×", "divide" to "÷",
    )

    private val attrCache = HashMap<String, Regex>()

    fun cleanText(raw: String): String {
        val without = COMMENT.replace(SCRIPT.replace(STYLE.replace(raw, " "), " "), " ")
        val text = TAG.replace(without, " ")
        return decodeEntities(text).replace('\u00a0', ' ').replace(WS, " ").trim()
    }

    fun decodeEntities(raw: String): String = ENTITY.replace(raw) { m ->
        val key = m.groupValues[1]
        if (key.startsWith("#")) {
            val hex = key.startsWith("#x") || key.startsWith("#X")
            val code = if (hex) key.substring(2).toIntOrNull(16) else key.substring(1).toIntOrNull()
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else m.value
        } else {
            NAMED_ENTITIES[key.lowercase()] ?: m.value
        }
    }

    fun attr(tag: String, name: String): String? {
        val re = synchronized(attrCache) {
            attrCache.getOrPut(name.lowercase()) {
                Regex(
                    "(?i)\\b" + Regex.escape(name) +
                        "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))",
                )
            }
        }
        val m = re.find(tag) ?: return null
        return m.groupValues[1].ifEmpty { m.groupValues[2] }.ifEmpty { m.groupValues[3] }
    }

    fun hasAttr(tag: String, name: String): Boolean =
        Regex("(?i)(?:^|\\s)" + Regex.escape(name) + "(?:\\s|=|>|\$)").containsMatchIn(tag)

    /** 相对地址转绝对地址，并去掉 jsessionid 这样的路径参数。 */
    fun resolve(base: String, href: String): String? {
        val cleaned = href.replace(Regex(";jsessionid=[^?/#]*"), "").trim()
        if (cleaned.isEmpty()) return null
        if (cleaned.startsWith("javascript:", ignoreCase = true)) return null
        if (cleaned.startsWith("#")) return null
        val baseUrl: HttpUrl = base.toHttpUrlOrNull() ?: return null
        // 苏迪门户把卡片地址写成 base 目录下的相对路径（wap/...、content/...），
        // 而 <base href=".../student/"> 只在浏览器里生效，这里显式补全。
        val root = Regex("^(https?://[^/]+)").find(base)?.groupValues?.get(1)
        if (root != null && (cleaned.startsWith("wap/") || cleaned.startsWith("content/"))) {
            return "$root/student/$cleaned"
        }
        return try {
            baseUrl.resolve(cleaned)?.toString()?.replace(Regex(";jsessionid=[^?/#]*"), "")
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun links(html: String, base: String): List<PortalLink> {
        val result = LinkedHashMap<String, PortalLink>()
        val re = Regex("(?is)<a\\b([^>]*)>(.*?)</a>")
        for (m in re.findAll(html)) {
            val attrs = m.groupValues[1]
            val text = cleanText(m.groupValues[2]).ifBlank { cleanText(attr(attrs, "title").orEmpty()) }
            var href = attr(attrs, "href").orEmpty()
            if (href.isBlank() || href == "#" || href.startsWith("javascript:", ignoreCase = true)) {
                // 有些门户菜单写在 onclick 里，例如 onclick="openTab('/student/pkg/...')"
                val raw = href + " " + attr(attrs, "onclick").orEmpty()
                val embedded = Regex("['\"]((?:https?://|/|wap/|content/)[^'\"]*)['\"]").find(raw)
                href = embedded?.groupValues?.get(1).orEmpty()
            }
            if (href.isBlank() || text.isBlank()) continue
            val abs = resolve(base, href) ?: continue
            result.putIfAbsent(abs, PortalLink(text, abs))
        }
        return result.values.toList()
    }

    fun frames(html: String, base: String): List<String> {
        val re = Regex("(?is)<(?:iframe|frame)\\b([^>]*)>")
        return re.findAll(html).mapNotNull { m ->
            val src = attr(m.groupValues[1], "src") ?: return@mapNotNull null
            resolve(base, src)
        }.distinct().toList()
    }

    /** 每张表 -> 每行 -> 每个单元格（已去掉标签）。 */
    fun tables(html: String): List<List<List<String>>> {
        val tableRe = Regex("(?is)<table\\b[^>]*>(.*?)</table>")
        val rowRe = Regex("(?is)<tr\\b[^>]*>(.*?)</tr>")
        val cellRe = Regex("(?is)<t[dh]\\b([^>]*)>(.*?)</t[dh]>")
        return tableRe.findAll(html).mapNotNull { t ->
            val rows = rowRe.findAll(t.groupValues[1]).mapNotNull { r ->
                val cells = mutableListOf<String>()
                for (c in cellRe.findAll(r.groupValues[1])) {
                    val text = cleanText(c.groupValues[2])
                    val span = attr(c.groupValues[1], "colspan")?.toIntOrNull()?.coerceIn(1, 20) ?: 1
                    cells.add(text)
                    repeat(span - 1) { cells.add("") }
                }
                cells.ifEmpty { null }
            }.toList()
            rows.ifEmpty { null }
        }.filter { it.size >= 1 }.toList()
    }

    data class UrlHint(val url: String, val context: String)

    private val ASSET = Regex("(?i)\\.(css|js|png|jpe?g|gif|svg|ico|woff2?|ttf|map|mp4)(\\?|$)")

    /**
     * 不依赖 <a> 的地址线索。
     *
     * 移动端首页常把菜单渲染成 JS 卡片，菜单文字和地址一起放在内联 script
     * 或 data-* 属性里。这里把同站路径字符串连同前后文取出来，上层即可按
     * 「请假」等关键词在上下文里匹配，而不必猜测平台的接口命名。
     */
    fun urlHints(html: String, base: String): List<UrlHint> {
        val result = LinkedHashMap<String, UrlHint>()
        val quoted = Regex("['\"]((?:https?://|/|wap/|content/)[^'\"]*)[\"']")
        for (m in quoted.findAll(html)) {
            val raw = m.groupValues[1]
            if (ASSET.containsMatchIn(raw)) continue
            val abs = resolve(base, raw) ?: continue
            if (!abs.contains("/student/")) continue
            val start = (m.range.first - 160).coerceAtLeast(0)
            val end = (m.range.last + 160).coerceAtMost(html.length)
            val context = cleanText(html.substring(start, end))
            result.putIfAbsent(abs, UrlHint(abs, context))
            if (result.size >= 400) break
        }
        val dataAttr = Regex("(?i)data-(?:url|href|link|src)\\s*=\\s*[\"']([^\"']+)[\"']")
        for (m in dataAttr.findAll(html)) {
            val abs = resolve(base, m.groupValues[1]) ?: continue
            if (ASSET.containsMatchIn(abs) || !abs.contains("/student/")) continue
            val start = (m.range.first - 160).coerceAtLeast(0)
            val end = (m.range.last + 160).coerceAtMost(html.length)
            val context = cleanText(html.substring(start, end))
            result.putIfAbsent(abs, UrlHint(abs, context))
        }
        return result.values.toList()
    }

    fun title(html: String): String {
        Regex("(?is)<title\\b[^>]*>(.*?)</title>").find(html)?.let {
            return cleanText(it.groupValues[1])
        }
        Regex("(?is)<h[1-4]\\b[^>]*>(.*?)</h[1-4]>").find(html)?.let {
            val t = cleanText(it.groupValues[1])
            if (t.isNotBlank()) return t
        }
        return ""
    }

    fun forms(html: String, base: String): List<LeaveForm> {
        val labels = labelMap(html)
        val formRe = Regex("(?is)<form\\b([^>]*)>(.*?)</form>")
        val parsed = formRe.findAll(html).mapNotNull { m ->
            val attrs = m.groupValues[1]
            val inner = m.groupValues[2]
            val actionRaw = attr(attrs, "action").orEmpty()
            val action = if (actionRaw.isBlank()) base else resolve(base, actionRaw)
            val fields = fields(inner, labels)
            if (fields.isEmpty()) null
            else LeaveForm(
                action = action ?: base,
                fields = fields,
                sourceUrl = base,
                title = title(html),
                description = cleanText(inner).take(300),
                enctype = attr(attrs, "enctype").orEmpty(),
            )
        }.toList()
        if (parsed.isNotEmpty()) return parsed

        // 苏迪移动端表单没有 <form> 标签：字段放在 div#form_body（旧版是 #form-edit）里，
        // 提交地址写在 sfvalidation 的 url 配置里，配合 <base href> 解析。
        val anchor = FORM_MARKERS.map { html.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: return emptyList()
        val region = html.substring(anchor)
        val rows = rowMeta(region)
        val requiredNames = requiredNames(region)
        val dropped = mutableListOf<FormField>()
        val formFields = fields(region, labels, dropped).map { field ->
            val row = rows[field.name]
            val fromRow = if (row == null) field
            else field.copy(
                label = row.label,
                placeholder = if (row.label.isNotBlank()) row.label else field.placeholder,
            )
            fromRow.copy(required = fromRow.required || row?.required == true || requiredNames.contains(field.name))
        }.let { list ->
            // 开关为开时才显示的分组（离校去向/详细地址/备注/回宿舍），交给界面按开关值过滤。
            val dependencies = containerDependencies(region)
            // SFWapPicker.datetime("kssj", ...) 这类 readonly 时间框在静态 HTML 里只是 text，
            // 按平台脚本的配置补回 DATE/DATETIME/TIME 类型，界面才能给出原生选择器。
            val pickers = pickerKinds(region)
            list.map { field ->
                val withKind = pickers[field.name]?.let { kind ->
                    if (field.kind == FieldKind.HIDDEN || field.kind == FieldKind.FILE) {
                        field
                    } else {
                        field.copy(kind = kind)
                    }
                } ?: field
                val toggle = dependencies[field.name]
                if (toggle.isNullOrBlank()) withKind else withKind.copy(dependsOn = toggle)
            }
        }
        if (formFields.isEmpty()) return emptyList()
        val note = buildString {
            redNote(region)?.let { append(it) }
            val unfillable = dropped.filterNot { hiddenByScript(region, it) }
            if (unfillable.isNotEmpty()) {
                if (isNotEmpty()) append('\n')
                append(unfillable.joinToString("、") { "「" + it.label + "」" })
                append(" 由平台动态加载，App 内无法选择，如必填请到电脑端填写。")
            }
        }
        val autoSwitches = autoSwitches(region)
        val baseTag = Regex("(?is)<base\\b[^>]*href=[\"']([^\"']+)[\"']")
            .find(html)?.groupValues?.get(1)
        val root = baseTag?.let { resolve(base, it) } ?: base
        val saveRaw = Regex("url\\s*:\\s*[\"']([^\"']+)[\"']").find(region)?.groupValues?.get(1)
        val action = saveRaw?.let { resolve(root, it) } ?: root
        return listOf(
            LeaveForm(
                action = action ?: base,
                fields = formFields,
                sourceUrl = base,
                title = title(html),
                description = cleanText(region).take(300),
                enctype = "",
                autoSwitches = autoSwitches,
                note = note,
                requiresAttachment = requiresAttachment(region),
            ),
        )
    }

    /** 无 <form> 页面的容器入口，按从新到旧排列。 */
    private val FORM_MARKERS = listOf(
        "id=\"form_body\"",
        "id='form_body'",
        "id=\"form-edit\"",
        "id='form-edit'",
        "id=\"formBody\"",
    )

    private val ROW_START = Regex("(?is)<div\\s+class=\"[^\"]*mui-input-row[^\"]*\"[^>]*>")

    /** 某段 HTML 位置上方的行标签（开关没有 input，只能按 div 的位置取 label）。 */
    private fun rowLabelAt(region: String, pos: Int): String? {
        if (pos < 0) return null
        val starts = ROW_START.findAll(region).map { it.range.first }.toList()
        val start = starts.lastOrNull { it <= pos } ?: return null
        val end = starts.firstOrNull { it > pos } ?: region.length
        val chunk = region.substring(start, minOf(end, region.length))
        val label = Regex("(?is)<label\\b[^>]*>(.*?)</label>").find(chunk)?.groupValues?.get(1)
            ?: return null
        return cleanText(label).ifBlank { null }
    }

    /**
     * 苏迪的开关是 JS 生成的：SFWapFormUtil.createSwitch("lxInd_box", "lxInd")。
     * 静态 HTML 里只有一排空 div，所以按 div 位置把开关补成 SWITCH 字段。
     */
    private val SWITCH = Regex(
        """SFWapFormUtil\.createSwitch\(\s*["']([^"']+)["']\s*,\s*["']([^"']+)["']""",
    )

    private fun switchFields(region: String): List<PositionedField> {
        val found = mutableListOf<PositionedField>()
        for (m in SWITCH.findAll(region)) {
            val boxId = m.groupValues[1]
            val name = m.groupValues[2]
            if (name.isBlank()) continue
            val pos = Regex("(?i)id\\s*=\\s*[\"']" + Regex.escape(boxId) + "[\"']")
                .find(region)?.range?.first ?: m.range.first
            found.add(
                PositionedField(
                    pos = pos,
                    field = FormField(
                        name = name,
                        label = rowLabelAt(region, pos) ?: friendlyLabel(name, ""),
                        kind = FieldKind.SWITCH,
                        value = "0",
                    ),
                ),
            )
        }
        return found
    }

    /**
     * 平台用 $("#lx_box").show()/hide() 控制一组行，条件是 $("#lxInd").val() == '1'。
     * 把容器里的所有字段标记为依赖 lxInd，界面据此决定显示与提交。
     */
    private val CONTAINER_TOGGLE = Regex(
        "\\$\\s*\\(\\s*[\"']#(\\w+)[\"']\\s*\\)\\.val\\(\\)\\s*==\\s*['\"]1['\"][\\s\\S]{0,240}?" +
            "\\$\\s*\\(\\s*[\"']#(\\w+)[\"']\\s*\\)\\.(?:show|hide)\\(\\)",
    )

    private fun containerDependencies(region: String): Map<String, String> {
        val result = HashMap<String, String>()
        for (m in CONTAINER_TOGGLE.findAll(region)) {
            val toggle = m.groupValues[1]
            val containerId = m.groupValues[2]
            val block = divBlock(region, containerId) ?: continue
            Regex("(?i)\\bname\\s*=\\s*[\"']([^\"']+)[\"']").findAll(block).forEach { n ->
                result.putIfAbsent(n.groupValues[1], toggle)
            }
            Regex("(?i)id\\s*=\\s*[\"'](\\w+)_box[\"']").findAll(block).forEach { n ->
                result.putIfAbsent(n.groupValues[1], toggle)
            }
        }
        return result
    }

    /** 取 div#id 的整段内容（按标签深度配对，避免嵌套 div 截断）。 */
    private fun divBlock(html: String, id: String): String? {
        val idMatch = Regex("(?i)id\\s*=\\s*[\"']" + Regex.escape(id) + "[\"']").find(html)
            ?: return null
        val start = html.lastIndexOf("<div", idMatch.range.first).takeIf { it >= 0 } ?: return null
        val tags = Regex("(?is)<div\\b[^>]*>|</div\\s*>")
        var depth = 0
        for (tag in tags.findAll(html.substring(start))) {
            depth += if (tag.value.startsWith("</")) -1 else 1
            if (depth <= 0) return html.substring(start, start + tag.range.last + 1)
        }
        return null
    }

    /** 勾选出市/出省会自动打开离校：$("#chushiInd").val() == "1" ... setSwitch("lxInd","1")。 */
    private val AUTO_TRIGGER = Regex(
        "\\$\\s*\\(\\s*[\"']#(\\w+)[\"']\\s*\\)\\.val\\(\\)\\s*==\\s*['\"]1['\"]",
    )

    private val SET_SWITCH = Regex(
        "setSwitch\\(\\s*[\"'](\\w+)[\"']\\s*,\\s*[\"']1['\"]",
    )

    private fun autoSwitches(region: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        val triggers = AUTO_TRIGGER.findAll(region).toList()
        for ((index, m) in triggers.withIndex()) {
            val from = m.groupValues[1]
            val stop = minOf(
                triggers.getOrNull(index + 1)?.range?.first ?: region.length,
                m.range.last + 1 + 400,
            )
            if (stop <= m.range.last + 1) continue
            val to = SET_SWITCH.find(region, m.range.last + 1)
                ?.takeIf { it.range.first < stop }
                ?.groupValues?.get(1)
                ?: continue
            if (from.isNotBlank() && to.isNotBlank() && from != to) result.putIfAbsent(from, to)
        }
        return result
    }

    /** 请假材料之类的红字说明。 */
    private fun redNote(region: String): String? =
        Regex("(?is)<div\\b[^>]*class=\"[^\"]*text-red[^\"]*\"[^>]*>(.*?)</div>")
            .find(region)?.groupValues?.get(1)?.let { cleanText(it) }?.ifBlank { null }

    /** var lxClbt = "1"; 时平台要求离校且超过 2 天必须上传家长同意材料。 */
    private fun requiresAttachment(region: String): Boolean =
        Regex("(?i)\\blxClbt\\s*=\\s*[\"']([^\"']*)[\"']").find(region)?.groupValues?.get(1) == "1"

    /** 某个下拉框是不是被页面脚本直接隐藏了（本清单没有实践指导老师，就是这种）。 */
    private fun hiddenByScript(region: String, field: FormField): Boolean =
        Regex(
            "(?i)div_${Regex.escape(field.name)}[^\\n]{0,100}addClass\\(\\s*[\"']hidden[\"']",
        ).containsMatchIn(region)

    private data class RowLabel(val label: String, val required: Boolean)

    /**
     * 苏迪表单把「标签 + 输入框」放在 div.mui-input-row 里，label 没有 for 属性，
     * 只能按行把标签配给行内第一个（非 hidden 的）字段。required 标记写在 label 的 class 上。
     */
    private fun rowMeta(region: String): Map<String, RowLabel> {
        val starts = Regex("(?is)<div\\s+class=\"[^\"]*mui-input-row[^\"]*\"[^>]*>")
            .findAll(region).map { it.range.first }.toList()
        if (starts.isEmpty()) return emptyMap()
        val result = HashMap<String, RowLabel>()
        for ((index, start) in starts.withIndex()) {
            val end = starts.getOrNull(index + 1) ?: region.length
            val chunk = region.substring(start, minOf(end, region.length))
            val labelMatch = Regex("(?is)<label\\b([^>]*)>(.*?)</label>").find(chunk) ?: continue
            val label = cleanText(labelMatch.groupValues[2])
            if (label.isBlank()) continue
            val required = labelMatch.groupValues[1].contains("required")
            val names = Regex("(?is)<(?:input|select|textarea)\\b([^>]*)>").findAll(chunk)
                .mapNotNull { it.groupValues[1] }
                .filter { hasAttr(it, "name") }
                .filterNot { isCssHidden(it) || attr(it, "type").orEmpty().equals("hidden", ignoreCase = true) }
                .mapNotNull { attr(it, "name") }
                .toList()
            for (name in names) if (!result.containsKey(name)) result[name] = RowLabel(label, required)
        }
        return result
    }

    /** class 里带 hidden 的输入框和 type=hidden 一样不可见（苏迪用这种写法藏码值字段）。 */
    fun isCssHidden(attrs: String): Boolean =
        attr(attrs, "class").orEmpty().split(Regex("\\s+")).contains("hidden")

    /** 页面自己的校验配置：fieldsValue["lxr"] = {notEmpty:{}, ...}，服务端与前端都按这份要求。 */
    fun requiredNames(html: String): Set<String> =
        Regex("fieldsValue\\[\"([^\"]+)\"\\]\\s*=\\s*\\{([^}]*)\\}")
            .findAll(html)
            .filter { it.groupValues[2].contains("notEmpty") }
            .map { it.groupValues[1] }
            .toSet()

    data class UrlSelect(val displayId: String, val codeId: String, val url: String)

    /** SFWapSelect.singleByUrl("lxqx1","lxqx","content/json/selects/wap/ssx?...")：接口返回带 children 的树。 */
    fun urlSelects(html: String): List<UrlSelect> =
        Regex("SFWapSelect\\.singleByUrl\\(\\s*\"([^\"]+)\"\\s*,\\s*\"([^\"]+)\"\\s*,\\s*\"([^\"]+)\"")
            .findAll(html)
            .map { UrlSelect(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }
            .distinctBy { it.displayId }
            .toList()

    data class DictSelect(val displayId: String, val codeId: String, val table: String)

    /** 页面里的字典下拉配置：SFWapSelect.dict("qjlx","qjlxM","DM_SF_QJLX")。 */
    fun dictSelects(html: String): List<DictSelect> =
        Regex("SFWapSelect\\.dict\\(\\s*\"([^\"]+)\"\\s*,\\s*\"([^\"]+)\"\\s*,\\s*\"([^\"]+)\"\\s*[,)]")
            .findAll(html)
            .map { DictSelect(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }
            .distinctBy { it.displayId }
            .toList()

    private fun labelMap(html: String): Map<String, String> {
        val re = Regex("(?is)<label\\b([^>]*)>(.*?)</label>")
        val map = HashMap<String, String>()
        for (m in re.findAll(html)) {
            val forId = attr(m.groupValues[1], "for") ?: continue
            val text = cleanText(m.groupValues[2])
            if (forId.isNotBlank() && text.isNotBlank()) map[forId] = text
        }
        return map
    }

    private data class PositionedField(val pos: Int, val field: FormField)

    private fun fields(
        inner: String,
        labels: Map<String, String>,
        dropped: MutableList<FormField> = mutableListOf(),
    ): List<FormField> {
        val found = mutableListOf<PositionedField>()

        val inputRe = Regex("(?is)<input\\b([^>]*)>")
        for (m in inputRe.findAll(inner)) {
            val attrs = m.groupValues[1]
            val type = attr(attrs, "type").orEmpty().lowercase().ifBlank { "text" }
            if (type in setOf("submit", "button", "reset", "image")) continue
            val name = attr(attrs, "name").orEmpty()
            if (name.isBlank()) continue
            val id = attr(attrs, "id").orEmpty()
            val placeholder = attr(attrs, "placeholder").orEmpty()
            val label = labels[id] ?: friendlyLabel(name, placeholder)
            val value = attr(attrs, "value").orEmpty()
            val options = if (type == "radio" || type == "checkbox") {
                listOf(FormOption(value = value, label = cleanText(attr(attrs, "title").orEmpty()).ifBlank { label }))
            } else emptyList()
            found.add(
                PositionedField(
                    pos = m.range.first,
                    field = FormField(
                        name = name,
                        label = label,
                        kind = if (isCssHidden(attrs)) FieldKind.HIDDEN else kindOf(type),
                        value = if (type == "checkbox" && !hasAttr(attrs, "checked")) "" else value,
                        options = options,
                        required = hasAttr(attrs, "required") || label.contains("*"),
                        placeholder = if (placeholder.isNotBlank()) placeholder else label,
                        multiline = false,
                        maxLength = intAttr(attrs, "maxlength"),
                    ),
                ),
            )
        }

        val textareaRe = Regex("(?is)<textarea\\b([^>]*)>(.*?)</textarea>")
        for (m in textareaRe.findAll(inner)) {
            val attrs = m.groupValues[1]
            val name = attr(attrs, "name").orEmpty()
            if (name.isBlank()) continue
            val id = attr(attrs, "id").orEmpty()
            val placeholder = attr(attrs, "placeholder").orEmpty()
            val label = labels[id] ?: friendlyLabel(name, placeholder)
            found.add(
                PositionedField(
                    pos = m.range.first,
                    field = FormField(
                        name = name,
                        label = label,
                        kind = FieldKind.TEXTAREA,
                        value = cleanText(m.groupValues[2]),
                        required = hasAttr(attrs, "required") || label.contains("*"),
                        placeholder = placeholder.ifBlank { label },
                        multiline = true,
                        maxLength = intAttr(attrs, "maxlength"),
                    ),
                ),
            )
        }

        val selectRe = Regex("(?is)<select\\b([^>]*)>(.*?)</select>")
        for (m in selectRe.findAll(inner)) {
            val attrs = m.groupValues[1]
            val name = attr(attrs, "name").orEmpty()
            if (name.isBlank()) continue
            val id = attr(attrs, "id").orEmpty()
            val label = labels[id] ?: friendlyLabel(name, "")
            val optionRe = Regex("(?is)<option\\b([^>]*)>(.*?)</option>")
            val options = optionRe.findAll(m.groupValues[2]).map { o ->
                val value = attr(o.groupValues[1], "value")
                    ?: cleanText(o.groupValues[2])
                FormOption(value = value, label = cleanText(o.groupValues[2]).ifBlank { value })
            }.toList()
            // 没有 option 的下拉框只能靠平台 JS 动态加载（如实践指导老师），
            // 本清单里那一项被脚本隐藏了；App 里既选不了也不该提交，直接丢弃。
            if (options.isEmpty()) {
                dropped.add(
                    FormField(
                        name = name,
                        label = label,
                        kind = FieldKind.SELECT,
                        required = hasAttr(attrs, "required") || label.contains("*"),
                    ),
                )
                continue
            }
            val selected = optionRe.findAll(m.groupValues[2]).firstOrNull { o ->
                hasAttr(o.groupValues[1], "selected")
            }?.let { o -> attr(o.groupValues[1], "value") ?: cleanText(o.groupValues[2]) }
                ?: options.firstOrNull()?.value.orEmpty()
            found.add(
                PositionedField(
                    pos = m.range.first,
                    field = FormField(
                        name = name,
                        label = label,
                        kind = FieldKind.SELECT,
                        value = selected,
                        options = options,
                        required = hasAttr(attrs, "required") || label.contains("*"),
                    ),
                ),
            )
        }

        // 开关由 JS 生成，静态 HTML 里只有空 div，按 div 位置补成 SWITCH 字段。
        found.addAll(switchFields(inner))

        val merged = LinkedHashMap<String, FormField>()
        for (item in found.sortedBy { it.pos }) {
            val field = item.field
            val existing = merged[field.name]
            if (existing != null && (field.kind == FieldKind.RADIO || field.kind == FieldKind.CHECKBOX)) {
                val extra = field.options.firstOrNull()
                val options = if (extra != null && existing.options.none { it.value == extra.value }) {
                    existing.options + extra
                } else existing.options
                merged[field.name] = existing.copy(
                    options = options,
                    value = if (existing.value.isBlank()) field.value else existing.value,
                )
            } else if (existing == null) {
                merged[field.name] = field
            }
        }
        return merged.values.toList()
    }

    /**
     * 苏迪的日期时间控件由 JS 初始化：SFWapPicker.datetime("kssj", ...)、
     * SFWapPicker.date(...)、SFWapPicker.time(...)。静态 HTML 里这些输入框只是
     * readonly text，按脚本配置补成 DATETIME / DATE / TIME，界面据此给出选择器。
     */
    private val PICKER = Regex(
        """SFWapPicker\.(datetime|date|time)\s*\(\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )

    private fun pickerKinds(region: String): Map<String, FieldKind> {
        val result = HashMap<String, FieldKind>()
        for (m in PICKER.findAll(region)) {
            val kind = when (m.groupValues[1].lowercase()) {
                "date" -> FieldKind.DATE
                "time" -> FieldKind.TIME
                else -> FieldKind.DATETIME
            }
            result[m.groupValues[2]] = kind
        }
        return result
    }

    private fun intAttr(tag: String, name: String): Int =
        attr(tag, name)?.trim()?.toIntOrNull()?.takeIf { it > 0 } ?: 0

    private fun kindOf(type: String): FieldKind = when (type.lowercase()) {
        "hidden" -> FieldKind.HIDDEN
        "date" -> FieldKind.DATE
        "datetime", "datetime-local" -> FieldKind.DATETIME
        "time" -> FieldKind.TIME
        "number", "tel" -> FieldKind.NUMBER
        "file" -> FieldKind.FILE
        "radio" -> FieldKind.RADIO
        "checkbox" -> FieldKind.CHECKBOX
        "textarea" -> FieldKind.TEXTAREA
        else -> FieldKind.TEXT
    }

    private val FRIENDLY = listOf(
        "leaveType" to "请假类型",
        "leave_type" to "请假类型",
        "leavetype" to "请假类型",
        "startTime" to "开始时间",
        "start_time" to "开始时间",
        "startDate" to "开始日期",
        "start_date" to "开始日期",
        "beginTime" to "开始时间",
        "begin_time" to "开始时间",
        "endTime" to "结束时间",
        "end_time" to "结束时间",
        "endDate" to "结束日期",
        "end_date" to "结束日期",
        "leaveReason" to "请假事由",
        "leave_reason" to "请假事由",
        "reason" to "请假事由",
        "cause" to "请假事由",
        "phone" to "联系电话",
        "mobile" to "手机号",
        "telephone" to "联系电话",
        "emergencyPhone" to "紧急联系电话",
        "emergencyContact" to "紧急联系人",
        "destination" to "去向",
        "address" to "去向",
        "place" to "地点",
        "remark" to "备注",
        "note" to "备注",
        "memo" to "备注",
        "attachment" to "证明材料",
        "file" to "附件",
        "days" to "请假天数",
        "duration" to "请假时长",
        "contact" to "联系人",
        "agent" to "代理人",
    )

    private fun friendlyLabel(name: String, placeholder: String): String {
        val lower = name.lowercase()
        val hit = FRIENDLY.firstOrNull { lower.contains(it.first.lowercase()) }?.second
        return hit ?: placeholder.ifBlank { name }
    }
}
