package cn.edu.zzy.timetable.data.affairs

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class AffairsException(message: String) : Exception(message)
class AffairsAuthException(message: String) : Exception(message)

internal fun parseLeaveSubmitResponse(raw: String): SubmitResult {
    val json = runCatching {
        val tokener = JSONTokener(raw)
        val value = tokener.nextValue() as? JSONObject
        value?.takeIf { tokener.nextClean() == '\u0000' }
    }.getOrNull()
    // 请假页只使用 msg.result 判断成功；通用 AJAX 回调另有宽松规则。
    return when (json?.opt("result")) {
        true, 1, 1L, 1.0 -> SubmitResult(true, "请假申请已提交，等待审批")
        false, 0, 0L, 0.0 -> {
            val message = sequenceOf("msg", "message", "info")
                .mapNotNull { json?.opt(it) as? String }
                .map { HtmlParser.cleanText(it).take(160) }
                .firstOrNull { it.isNotBlank() }
            SubmitResult(false, message ?: "平台拒绝了这次提交")
        }
        else -> SubmitResult(null, "暂时无法确认提交结果，请先到请假记录核对后再试。")
    }
}

/**
 * 学工一体化服务平台（苏迪 SoFree 门户）的原生客户端。
 *
 * 登录接口已按平台前端脚本还原：
 *   POST /student/website/login  uname=<学号>&pd_mm=<变形 MD5>
 * 登录后平台会返回 goto2 落地页。请假等业务页面没有公开文档，且不同学校、
 * 不同版本的门户页面结构不同，所以这里不写死接口，而是识别落地页菜单、
 * 请假表格和申请表单，再用原生控件渲染、原生表单提交。
 *
 * 全程使用 OkHttp + Cookie，不创建 WebView，也不跳转系统浏览器。
 */
class AffairsClient(
    dumpDir: File? = null,
    savedCookies: String = "",
) {

    companion object {
        const val BASE = "https://xg.zzy.edu.cn/student"

    private val LEAVE_LIST_API = BASE + "/content/tabledata/student/leave/apply_stu"
    val LEAVE_APPLY_URL = BASE + "/wap/menu/student/leave/apply_stu/_child_/edit"
        private const val UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/122.0 Mobile Safari/537.36"

        /**
         * 平台前端 getPW() 的等价实现：
         *   a = md5(明文)
         *   在 a 的下标 5 处插入 "a"（a 变 33 位）
         *   再在此时的字符串下标 10 处插入 "b"（变 34 位）
         *   最后 a.substring(0, a.length - 2) 截成 32 位
         * 注意第二次插入发生在已经插过 "a" 的字符串上，所以 "b" 前面只有
         * md5 的第 5..8 位，而不是第 5..9 位——这里差一位服务端就会判密码错误。
         */
        fun maskPassword(password: String): String {
            val digest = MessageDigest.getInstance("MD5")
                .digest(password.toByteArray(Charsets.UTF_8))
            val md5 = digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
            return md5.substring(0, 5) + "a" + md5.substring(5, 9) + "b" + md5.substring(9, 30)
        }
    }

    private val cookieJar = SessionCookieJar()
    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    init {
        if (savedCookies.isNotBlank()) cookieJar.restore("xg.zzy.edu.cn", savedCookies)
        if (dumpDir != null) {
            runCatching {
                // 兼容升级前写入的快照，只删除旧客户端生成的文件。
                val legacyName = Regex("(?:landing|page[0-9]+|frame[0-9]+|records?|form|dict|select)\\.html|index\\.txt")
                dumpDir.listFiles()?.filter { it.isFile && legacyName.matches(it.name) }
                    ?.forEach { it.delete() }
            }
        }
    }

    var landingUrl: String = "$BASE/index"
        private set

    /** 当前会话 Cookie（name=value; ...），由仓库加密后持久化，App 重启可续用。 */
    fun cookieHeader(): String = cookieJar.header()

    /** 预热会话：以登录页生成 JSESSIONID，避免部分部署拒绝无会话的登录请求。 */
    private fun openLoginPage() {
        val request = Request.Builder()
            .url("$BASE/index")
            .header("User-Agent", UA)
            .build()
        runCatching {
            client.newCall(request).execute().use { it.body?.string() }
        }
    }

    data class LoginResult(val studentName: String)

    fun login(account: String, password: String): LoginResult {
        // 浏览器是先打开登录页拿到 JSESSIONID 再提交的；某些部署会校验会话，先补一次 GET。
        openLoginPage()
        val form = FormBody.Builder()
            .add("uname", account.trim())
            .add("pd_mm", maskPassword(password))
            .build()
        val request = Request.Builder()
            .url("$BASE/website/login")
            .post(form)
            .header("User-Agent", UA)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("Origin", "https://xg.zzy.edu.cn")
            .header("Referer", "$BASE/index")
            .build()
        val raw = client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw AffairsException("登录接口返回 HTTP " + response.code)
            }
            body
        }
        val json = runCatching { JSONObject(raw) }.getOrElse {
            throw AffairsException("登录接口返回了无法识别的内容")
        }
        if (json.optBoolean("error", false)) {
            val message = json.optString("msg").ifBlank { "账号或密码错误" }
            if (json.optString("errorCode") == "421") {
                throw AffairsAuthException(message + "（平台要求输入验证码，请稍后再试）")
            }
            throw AffairsAuthException(message)
        }
        val goto = json.optString("goto2").ifBlank { json.optString("url") }
        landingUrl = if (goto.isBlank()) "$BASE/index" else absolute(goto)
        val page = runCatching { get(landingUrl) }.getOrNull().orEmpty()
        val fromJson = json.optString("name")
            .takeIf { it.isNotBlank() && it.length <= 20 }
        return LoginResult(fromJson ?: extractName(page))
    }

    /**
     * 打开登录后的首页，收集菜单，定位请假记录页与请假申请页。
     *
     * 移动端首页（wap/main/welcome）常是 JS 卡片布局，没有 <a> 链接，单看落地页
     * 会一无所获。这里同时扫描桌面门户首页和导航接口，并把内联脚本 / data-*
     * 里的地址线索一起取出，按「请假」上下文筛选，尽量不依赖某个固定接口名。
     * 找不到时返回带诊断的 LeaveSnapshot，由界面如实展示，不伪造数据。
     */
    fun loadLeaveHome(): LeaveSnapshot {
        if (landingUrl.isBlank()) throw AffairsAuthException("请先登录学工平台")

        // 移动端请假列表是 AJAX 表格，直接读数据接口比猜菜单可靠得多。
        val direct = try {
            loadLeaveRecords()
        } catch (e: AffairsAuthException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (direct != null) {
            return LeaveSnapshot(
                records = direct,
                applyUrl = LEAVE_APPLY_URL,
                diagnosis = if (direct.isEmpty()) "平台上暂无请假记录，可点「请假申请」发起。" else null,
                pageTitle = "学工一体化服务平台",
            )
        }

        val entries = linkedSetOf(landingUrl, "$BASE/index", "$BASE/website/siteNavigation")
        val pages = mutableListOf<Triple<String, String, String>>()
        val notes = StringBuilder()
        var authError: AffairsAuthException? = null
        var lastError: Exception? = null

        for (url in entries) {
            val html = try {
                get(url, referer = landingUrl)
            } catch (e: AffairsAuthException) {
                authError = e
                null
            } catch (e: Exception) {
                lastError = e
                null
            } ?: continue
            val title = HtmlParser.title(html)
            pages += Triple(url, title, html)
            notes.append("· 链接 ").append(HtmlParser.links(html, url).size)
                .append("，地址线索 ").append(HtmlParser.urlHints(html, url).size)
                .append("，内嵌页 ").append(HtmlParser.frames(html, url).size).append('\n')
        }
        if (pages.isEmpty()) {
            throw authError ?: lastError ?: AffairsException("无法打开学工首页")
        }

        val allLinks = mutableListOf<PortalLink>()
        val allHints = mutableListOf<HtmlParser.UrlHint>()
        var records = emptyList<LeaveRecord>()
        var pageForm: LeaveForm? = null
        var formPageUrl: String? = null

        for ((pageUrl, _, html) in pages) {
            allLinks += HtmlParser.links(html, pageUrl)
            allHints += HtmlParser.urlHints(html, pageUrl)
            for (frame in HtmlParser.frames(html, pageUrl).take(3)) {
                val frameHtml = runCatching { get(frame, pageUrl) }
                    .getOrNull() ?: continue
                allLinks += HtmlParser.links(frameHtml, frame)
                allHints += HtmlParser.urlHints(frameHtml, frame)
                if (pageForm == null) {
                    HtmlParser.forms(frameHtml, frame).firstOrNull { isLeaveForm(it) }?.let {
                        pageForm = it
                        formPageUrl = frame
                    }
                }
            }
            if (records.isEmpty()) records = parseRecords(html)
            if (pageForm == null) {
                HtmlParser.forms(html, pageUrl).firstOrNull { isLeaveForm(it) }?.let {
                    pageForm = it
                    formPageUrl = pageUrl
                }
            }
        }

        val links = allLinks.distinctBy { it.href }
        val hints = allHints.distinctBy { it.url }
        val leaveLinks = links.filter { isLeaveLink(it) }
        val leaveHints = hints.filter { isLeaveHint(it) }

        var applyUrl: String? = when {
            pageForm != null -> formPageUrl
            else -> leaveLinks.filter { applyRank(it) < 10 }
                .minByOrNull { applyRank(it) }?.href
                ?: leaveHints.firstOrNull { it.context.contains("申请") || it.context.contains("新增") }?.url
        }

        val recordCandidates = (leaveLinks.filter { recordRank(it) < 10 }
            .sortedBy { recordRank(it) }.map { it.href } +
            leaveHints.filter { !it.context.contains("申请") }.map { it.url })
            .filter { it != landingUrl && it != formPageUrl }
            .distinct()
            .take(3)

        if (records.isEmpty()) {
            for (url in recordCandidates) {
                val html = try {
                    get(url, referer = landingUrl)
                } catch (e: AffairsAuthException) {
                    throw e
                } catch (_: Exception) {
                    notes.append("· 打开请假记录候选页失败\n")
                    continue
                }
                val found = parseRecords(html)
                if (found.isEmpty()) continue
                records = found
                val pageApply = HtmlParser.links(html, url)
                    .filter { isApplyLink(it) }
                    .minByOrNull { applyRank(it) }
                if (pageApply != null) applyUrl = pageApply.href
                val foundForm = HtmlParser.forms(html, url).firstOrNull { isLeaveForm(it) }
                if (foundForm != null && applyUrl == null) applyUrl = url
                break
            }
        }

        var diagnosis: String? = null
        if (records.isEmpty()) {
            diagnosis = buildString {
                append("已登录，但还没识别到请假记录。\n")
                if (notes.isNotBlank()) {
                    append("入口页扫描：\n").append(notes.toString().trimEnd())
                }
                if (leaveLinks.isEmpty() && leaveHints.isEmpty()) {
                    append("\n页面里没有出现「请假」或 leave/qingjia 字样。")
                } else {
                    append("\n请假相关入口：").append(leaveLinks.size)
                    append("，地址线索：").append(leaveHints.size)
                }
                if (authError != null) append("\n部分入口提示：").append(authError.message)
            }
        } else if (applyUrl == null) {
            diagnosis = "已读取到请假记录，但没定位到申请入口；可稍后刷新，或在电脑端提交申请。"
        }

        return LeaveSnapshot(
            records = records,
            applyUrl = applyUrl,
            diagnosis = diagnosis?.takeIf { it.isNotBlank() },
            pageTitle = pages.first().second,
        )
    }

    /**
     * 请假记录接口（苏迪 SFWapList 的 JSON 表格）。
     *
     * 参数照抄页面里的 SFWapList 配置：4 列排序、按提交时间倒序。
     * 返回 aaData，字段：LXMC 类型、KSSJ/JSSJ 起止、QJSY 事由、SHJGMC 审批结果、ID。
     */
    private fun loadLeaveRecords(): List<LeaveRecord> {
        val params = "bSortable_0=false&bSortable_1=true&iSortingCols=1" +
            "&iDisplayStart=0&iDisplayLength=100&iSortCol_0=3&sSortDir_0=desc"
        val raw = get(LEAVE_LIST_API + "?" + params, referer = landingUrl, ajax = true)
        val rows = if (raw.trimStart().startsWith("{")) parseJsonRows(raw) else parseXmlRows(raw)
        return rows.mapIndexedNotNull { index, row ->
            if (row.isEmpty()) return@mapIndexedNotNull null
            val status = row["SHJGMC"].orEmpty().ifBlank { row["SHZTMC"].orEmpty() }
            LeaveRecord(
                id = row["ID"].orEmpty().ifBlank { index.toString() },
                type = row["LXMC"].orEmpty().ifBlank { "请假" },
                start = formatTime(row["KSSJ"]),
                end = formatTime(row["JSSJ"]),
                reason = row["QJSY"].orEmpty(),
                status = status,
                raw = listOf(
                    row["LXMC"].orEmpty(),
                    formatTime(row["KSSJ"]),
                    formatTime(row["JSSJ"]),
                    row["QJSY"].orEmpty(),
                    status,
                ).filter { it.isNotBlank() }.joinToString(" ｜ "),
            )
        }
    }

    private fun parseJsonRows(raw: String): List<Map<String, String>> {
        val json = JSONObject(raw)
        val rows = json.optJSONArray("aaData") ?: return emptyList()
        val result = mutableListOf<Map<String, String>>()
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: continue
            val map = mutableMapOf<String, String>()
            for (key in row.keys()) {
                if (row.isNull(key)) continue
                map[key] = row.optString(key)
            }
            result.add(map)
        }
        return result
    }

    private fun parseXmlRows(raw: String): List<Map<String, String>> {
        val rowRe = Regex("<aaData>(.*?)</aaData>", RegexOption.DOT_MATCHES_ALL)
        val cellRe = Regex("<([A-Za-z0-9_]+)>([^<]*)</\\1>")
        return rowRe.findAll(raw).map { row ->
            val map = mutableMapOf<String, String>()
            for (cell in cellRe.findAll(row.groupValues[1])) {
                map[cell.groupValues[1]] = cell.groupValues[2].trim()
            }
            map
        }.toList()
    }

    /** 接口有时返回毫秒时间戳，有时返回 "2026-12-11 16:00:00"，统一成可读格式。 */
    private fun formatTime(value: String?): String {
        if (value.isNullOrBlank()) return ""
        if (value.length == 13 && value.all { it.isDigit() }) {
            val millis = value.toLongOrNull() ?: return value
            return java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                .format(java.util.Date(millis))
        }
        return value
    }

    fun loadForm(url: String): LeaveForm {
        val html = get(url)
        val forms = HtmlParser.forms(html, url)
        android.util.Log.i("AffairsDebug", "loadForm parsed forms=" + forms.size + " fields=" +
            (forms.maxByOrNull { it.fields.size }?.fields?.size ?: 0))
        val leaveForm = forms.filter { isLeaveForm(it) }.maxByOrNull { it.fields.size }
        if (leaveForm == null) {
            throw AffairsException("已打开申请页，但没有识别到可填写的请假表单。")
        }
        return enrichSelects(leaveForm, html, url)
    }

    /**
     * 平台的下拉框是 JS 渲染的：qjlx 走字典接口，离校去向走省市区树接口，
     * 选中后要把显示文本写进 qjlx/lxqx1，把码值写进隐藏的 qjlxM.dm/lxqx.dm。
     */
    private fun enrichSelects(form: LeaveForm, html: String, pageUrl: String): LeaveForm {
        val idToName = HashMap<String, String>()
        Regex("(?is)<(?:input|select|textarea)\\b([^>]*)>").findAll(html).forEach { m ->
            val attrs = m.groupValues[1]
            val id = HtmlParser.attr(attrs, "id").orEmpty()
            val name = HtmlParser.attr(attrs, "name").orEmpty()
            if (id.isNotBlank() && name.isNotBlank()) idToName[id] = name
        }
        val dicts = HtmlParser.dictSelects(html)
        val urlSelects = HtmlParser.urlSelects(html)
        val pairs = LinkedHashMap<String, String>()
        val enriched = form.fields.map { field ->
            val dict = dicts.firstOrNull { it.displayId == field.name }
            if (dict != null) {
                val codeName = idToName[dict.codeId]
                val options = dictOptions(dict.table, pageUrl)
                if (codeName != null && options.isNotEmpty()) {
                    pairs[field.name] = codeName
                    return@map field.copy(
                        kind = FieldKind.SELECT,
                        options = options,
                        value = "",
                        placeholder = "请选择",
                    )
                }
            }
            val remote = urlSelects.firstOrNull { it.displayId == field.name }
            if (remote != null) {
                val codeName = idToName[remote.codeId]
                val options = remoteOptions(remote.url, pageUrl)
                if (codeName != null && options.isNotEmpty()) {
                    pairs[field.name] = codeName
                    return@map field.copy(
                        kind = FieldKind.SELECT,
                        options = options,
                        value = "",
                        placeholder = "请选择",
                    )
                }
            }
            field
        }
        return form.copy(fields = enriched, dictPairs = pairs)
    }

    private fun dictOptions(table: String, referer: String): List<FormOption> = runCatching {
        val raw = get(BASE + "/content/json/selects?name=MsDict&paramValue=" + table,
            referer = referer, ajax = true)
        optionsFromJson(raw)
    }.getOrDefault(emptyList())

    private fun remoteOptions(path: String, referer: String): List<FormOption> = runCatching {
        val abs = if (path.startsWith("http")) path else BASE + "/" + path.trimStart('/')
        val raw = get(abs, referer = referer, ajax = true)
        optionsFromJson(raw)
    }.getOrDefault(emptyList())

    private fun optionsFromJson(raw: String): List<FormOption> {
        val root = runCatching { JSONArray(raw.trim()) }.getOrNull() ?: return emptyList()
        val out = ArrayList<FormOption>()
        fun walk(array: JSONArray, prefix: String) {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val text = item.optString("text").ifBlank { item.optString("name") }
                if (text.isBlank()) continue
                val label = if (prefix.isBlank()) text else prefix + " " + text
                val children = item.optJSONArray("children")
                if (children != null && children.length() > 0) walk(children, label)
                else out.add(FormOption(item.optString("id").ifBlank { text }, label))
            }
        }
        walk(root, "")
        return out.take(6000)
    }

    fun submit(form: LeaveForm, values: Map<String, String>): SubmitResult {
        val submittedValues = form.fields.associate { it.name to it.value } + values
        if (form.enctype.contains("multipart", ignoreCase = true) ||
            (form.requiresAttachment && LeaveFormRules.isLeaving(submittedValues))
        ) {
            return SubmitResult(false, "该申请需要上传附件，请在电脑端完成。")
        }
        val body = FormBody.Builder()
        for (field in form.fields) {
            val active = field.dependsOn.isBlank() || submittedValues[field.dependsOn] == "1"
            if (field.kind == FieldKind.FILE) {
                if (active && field.required) {
                    return SubmitResult(false, "该申请必须上传「${field.label}」，请在电脑端完成。")
                }
                continue
            }
            val value = if (active) values[field.name] ?: field.value else ""
            if (field.kind == FieldKind.CHECKBOX && value.isBlank()) continue
            if (active && field.required && value.isBlank() && field.kind != FieldKind.SWITCH) {
                return SubmitResult(false, "请填写「${field.label}」")
            }
            body.add(field.name, value)
        }
        val request = Request.Builder()
            .url(form.action)
            .post(body.build())
            .header("User-Agent", UA)
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Origin", "https://xg.zzy.edu.cn")
            .header("Referer", form.sourceUrl.ifBlank { landingUrl })
            .build()
        // 提交可能已经到达服务端。关闭网络失败重试，避免在未知结果下自动重复提交。
        val submitClient = client.newBuilder().retryOnConnectionFailure(false).build()
        return submitClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.code == 401 || isLoginPage(raw)) {
                throw AffairsAuthException("登录状态已失效，请重新登录后再提交。")
            }
            if (!response.isSuccessful) {
                return@use SubmitResult(
                    null,
                    "平台返回 HTTP ${response.code}，暂时无法确认提交结果，请先到请假记录核对后再试。",
                )
            }
            parseLeaveSubmitResponse(raw)
        }
    }

    private fun get(
        url: String,
        referer: String? = null,
        ajax: Boolean = false,
    ): String {
        val builder = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", UA)
        if (ajax) {
            // 平台按 X-Requested-With / Accept 区分 JSON 与 XML 表格输出。
            builder.header("Accept", "application/json, text/javascript, */*; q=0.01")
            builder.header("X-Requested-With", "XMLHttpRequest")
        } else {
            builder.header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        }
        if (referer != null) builder.header("Referer", referer)
        return client.newCall(builder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw AffairsException("学工平台请求失败（HTTP " + response.code + "）")
            }
            if (isLoginPage(body)) throw AffairsAuthException("登录状态已失效，请重新登录")
            body
        }
    }

    private fun isLoginPage(html: String): Boolean =
        html.contains("id=\"sign-in\"") && html.contains("name=\"pd_mm\"")

    private fun absolute(url: String): String = when {
        url.startsWith("http://") || url.startsWith("https://") -> url
        url.startsWith("/") -> "https://xg.zzy.edu.cn" + url
        else -> "$BASE/" + url
    }

    private fun isLeaveLink(link: PortalLink): Boolean {
        val href = link.href.lowercase()
        return link.text.contains("请假") ||
            href.contains("leave") ||
            href.contains("qingjia")
    }

    private fun isLeaveHint(hint: HtmlParser.UrlHint): Boolean {
        val url = hint.url.lowercase()
        return hint.context.contains("请假") || url.contains("leave") || url.contains("qingjia")
    }

    private fun isApplyLink(link: PortalLink): Boolean {
        val href = link.href.lowercase()
        return link.text.contains("申请") || link.text.contains("新建") ||
            link.text.contains("添加") || href.contains("apply") ||
            href.contains("add") || href.contains("new")
    }

    private fun recordRank(link: PortalLink): Int {
        val text = link.text
        val href = link.href.lowercase()
        return when {
            text.contains("记录") || text.contains("我的请假") -> 0
            text.contains("查询") || text.contains("列表") -> 1
            href.contains("list") || href.contains("record") || href.contains("my") -> 2
            else -> 10
        }
    }

    private fun applyRank(link: PortalLink): Int {
        val text = link.text
        val href = link.href.lowercase()
        return when {
            text.contains("申请") || text.contains("新建") -> 0
            text.contains("添加") -> 1
            href.contains("apply") || href.contains("add") || href.contains("new") -> 2
            else -> 10
        }
    }

    private fun isLeaveForm(form: LeaveForm): Boolean {
        val names = form.fields.joinToString(" ") { it.name.lowercase() }
        val labels = form.fields.joinToString(" ") { it.label }
        return names.contains("leave") || names.contains("qingjia") || names.contains("qj") ||
            labels.contains("请假") || form.description.contains("请假") || form.title.contains("请假")
    }

    private fun parseRecords(html: String): List<LeaveRecord> {
        for (table in HtmlParser.tables(html)) {
            if (table.size < 2) continue
            val headerIndex = table.indexOfFirst { headerScore(it) >= 2 }
            if (headerIndex < 0) continue
            val columns = mapColumns(table[headerIndex])
            if (columns.type < 0) continue
            if (columns.start < 0 && columns.end < 0 && columns.status < 0) continue
            val result = mutableListOf<LeaveRecord>()
            for (row in table.drop(headerIndex + 1)) {
                if (row.size < 2) continue
                val type = row.getOrNull(columns.type).orEmpty()
                val start = row.getOrNull(columns.start).orEmpty()
                val end = row.getOrNull(columns.end).orEmpty()
                val reason = row.getOrNull(columns.reason).orEmpty()
                val status = row.getOrNull(columns.status).orEmpty()
                if (type.isBlank() && start.isBlank() && status.isBlank()) continue
                if (row.any { it.contains("操作") } && start.isBlank() && status.isBlank()) continue
                val hasDate = DATE_HINT.containsMatchIn(start) || DATE_HINT.containsMatchIn(end)
                if (!hasDate && status.isBlank()) continue
                result.add(
                    LeaveRecord(
                        id = row.joinToString("|").hashCode().toString(),
                        type = type.ifBlank { "请假" },
                        start = start,
                        end = end,
                        reason = reason,
                        status = status,
                        raw = row.filter { it.isNotBlank() }.joinToString(" ｜ "),
                    ),
                )
            }
            if (result.isNotEmpty()) return result
        }
        return emptyList()
    }

    private data class Columns(
        val type: Int,
        val start: Int,
        val end: Int,
        val reason: Int,
        val status: Int,
    )

    private fun headerScore(row: List<String>): Int {
        var score = 0
        if (row.any { cell -> TYPE_KEYS.any { cell.contains(it) } }) score++
        if (row.any { cell -> START_KEYS.any { cell.contains(it) } }) score++
        if (row.any { cell -> END_KEYS.any { cell.contains(it) } }) score++
        if (row.any { cell -> STATUS_KEYS.any { cell.contains(it) } }) score++
        return score
    }

    private fun mapColumns(header: List<String>): Columns {
        var type = -1
        var start = -1
        var end = -1
        var reason = -1
        var status = -1
        header.forEachIndexed { index, cell ->
            when {
                type < 0 && TYPE_KEYS.any { cell.contains(it) } -> type = index
                start < 0 && START_KEYS.any { cell.contains(it) } -> start = index
                end < 0 && END_KEYS.any { cell.contains(it) } -> end = index
                reason < 0 && REASON_KEYS.any { cell.contains(it) } -> reason = index
                status < 0 && STATUS_KEYS.any { cell.contains(it) } -> status = index
            }
        }
        return Columns(type, start, end, reason, status)
    }

    private fun extractName(html: String): String {
        val text = HtmlParser.cleanText(html)
        Regex("([\\u4e00-\\u9fa5]{2,4})\\s*同学").find(text)?.let { return it.groupValues[1] }
        Regex("(?is)(?:userName|user_name|stuName|studentName|realName)\\s*[:=]\\s*[\"']([^\"']{2,20})[\"']")
            .find(html)?.let { return it.groupValues[1].trim() }
        Regex("(?is)<[^>]+class=\"[^\"]*(?:user-name|userName|stu-name|studentName)[^\"]*\"[^>]*>([^<]{2,20})<")
            .find(html)?.let { return HtmlParser.cleanText(it.groupValues[1]) }
        return ""
    }

    private val DATE_HINT = Regex("\\d{1,4}[-/年.]\\d{1,2}|\\d{1,2}:\\d{2}")

    private val TYPE_KEYS = listOf("假别", "请假类型", "类型", "类别")
    private val START_KEYS = listOf("开始", "起始", "离校")
    private val END_KEYS = listOf("结束", "截止", "返校")
    private val REASON_KEYS = listOf("事由", "原因", "说明")
    private val STATUS_KEYS = listOf("状态", "审批", "审核", "结果")

    private class SessionCookieJar : CookieJar {
        private val store = mutableMapOf<String, MutableList<Cookie>>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val list = store.getOrPut(url.host) { mutableListOf() }
            for (cookie in cookies) {
                list.removeAll { it.name == cookie.name && it.path == cookie.path }
                list.add(cookie)
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            store[url.host].orEmpty().filter { it.matches(url) }

        fun header(): String =
            store.values.flatten().joinToString("; ") { it.name + "=" + it.value }

        fun restore(host: String, header: String) {
            if (header.isBlank()) return
            val list = store.getOrPut(host) { mutableListOf() }
            for (part in header.split(";")) {
                val raw = part.trim()
                val index = raw.indexOf('=')
                if (index <= 0) continue
                val name = raw.substring(0, index).trim()
                val value = raw.substring(index + 1).trim()
                if (name.isBlank()) continue
                runCatching {
                    list.add(
                        Cookie.Builder().domain(host).path("/").name(name).value(value).build(),
                    )
                }
            }
        }
    }
}
