package cn.edu.zzy.timetable.data.affairs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class AffairsClientTest {

    private fun md5(text: String): String = MessageDigest.getInstance("MD5")
        .digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

    /** 按平台前端 getPW() 的插入顺序逐字模拟，作为对照实现。 */
    private fun portalGetPw(password: String): String {
        var a = md5(password)
        if (a.length > 5) a = a.substring(0, 5) + "a" + a.substring(5)
        if (a.length > 10) a = a.substring(0, 10) + "b" + a.substring(10)
        return a.substring(0, a.length - 2)
    }

    @Test
    fun maskPassword_matchesPortalScript() {
        listOf("123456", "zzy123456", "a", "", "中文密码123", "Abc@12345").forEach { password ->
            val actual = AffairsClient.maskPassword(password)
            assertEquals(portalGetPw(password), actual)
            assertEquals(32, actual.length)
        }
    }

    /** 真实取值（用平台 JS 的步骤算出），防止以后又把第二次插入的位置写错。 */
    @Test
    fun maskPassword_knownVectors() {
        assertEquals("e10adac394b9ba59abbe56e057f20f88", AffairsClient.maskPassword("123456"))
        assertEquals("8a42ea73fab4d18bf7b35dff71f8294a", AffairsClient.maskPassword("zzy123456"))
        assertEquals("3e0cda7dbfb477f6da9831acd7c1d617", AffairsClient.maskPassword("Abc@12345"))
    }
}

class HtmlParserTest {

    private val base = "https://xg.zzy.edu.cn/student/leave/index"

    @Test
    fun forms_parseFieldsLabelsAndAction() {
        val html = """
            <form id="leaveForm" action="/student/leave/save;jsessionid=ABC123" method="post">
              <label for="lt">请假类型</label>
              <select id="lt" name="leaveType">
                <option value="1">事假</option>
                <option value="2" selected>病假</option>
              </select>
              <input name="startTime" required placeholder="开始时间">
              <textarea name="reason" required></textarea>
              <input type="radio" name="urgent" value="1" checked>是
              <input type="hidden" name="token" value="abc">
              <input type="checkbox" name="agree" value="1">
            </form>
        """.trimIndent()

        val forms = HtmlParser.forms(html, base)
        assertEquals(1, forms.size)
        val form = forms.first()
        assertEquals("https://xg.zzy.edu.cn/student/leave/save", form.action)

        val fields = form.fields.associateBy { it.name }
        assertEquals(
            setOf("leaveType", "startTime", "reason", "urgent", "token", "agree"),
            fields.keys,
        )
        assertEquals(FieldKind.SELECT, fields.getValue("leaveType").kind)
        assertEquals("请假类型", fields.getValue("leaveType").label)
        assertEquals("2", fields.getValue("leaveType").value)
        assertTrue(fields.getValue("startTime").required)
        assertEquals(FieldKind.TEXTAREA, fields.getValue("reason").kind)
        assertEquals(FieldKind.RADIO, fields.getValue("urgent").kind)
        assertEquals(FieldKind.HIDDEN, fields.getValue("token").kind)
        assertEquals("abc", fields.getValue("token").value)
        assertEquals(FieldKind.CHECKBOX, fields.getValue("agree").kind)
    }

    @Test
    fun tables_keepRowsAndCells() {
        val html = """
            <table class="list">
              <tr><th>假别</th><th>开始时间</th><th>结束时间</th><th>事由</th><th>状态</th></tr>
              <tr><td>事假</td><td>2026-01-05 08:00</td><td>2026-01-06 18:00</td><td>回家</td><td>已通过</td></tr>
            </table>
        """.trimIndent()
        val tables = HtmlParser.tables(html)
        assertEquals(1, tables.size)
        assertEquals(2, tables.first().size)
        assertEquals(listOf("事假", "2026-01-05 08:00", "2026-01-06 18:00", "回家", "已通过"), tables.first()[1])
    }

    @Test
    fun links_findLeaveMenuAndResolveRelativeHref() {
        val html = """
            <a href="/student/leave/list">我的请假</a>
            <a href="javascript:void(0)" onclick="openMenu('/student/qingjia/apply')">请假申请</a>
            <a href="https://example.com/x">其他</a>
        """.trimIndent()
        val links = HtmlParser.links(html, base)
        assertTrue(links.any { it.text.contains("请假") })
        assertTrue(links.any { it.href.contains("leave/list") })
        assertTrue(links.any { it.href.contains("qingjia/apply") })
    }

    @Test
    fun urlHints_extractBusinessUrlsFromScriptAndDataAttrs() {
        val html = """
            <div class="card" data-url="/student/wap/leave/list">我的请假</div>
            <div class="card" data-href="https://xg.zzy.edu.cn/student/wap/leave/apply">请假申请</div>
            <script>
              var menu = [{"name":"请假","url":"/student/wap/qingjia/index"},
                          {"name":"成绩","url":"/student/wap/score/list"}];
              var script = "/student/wap/js/min/sofree-wap.min.js";
              var style = "/student/wap/css/app.css";
            </script>
        """.trimIndent()
        val hints = HtmlParser.urlHints(html, base)
        val urls = hints.map { it.url }
        assertTrue(urls.any { it.endsWith("/student/wap/leave/list") })
        assertTrue(urls.any { it.endsWith("/student/wap/leave/apply") })
        assertTrue(urls.any { it.endsWith("/student/wap/qingjia/index") })
        assertTrue(urls.none { it.endsWith(".js") || it.endsWith(".css") })
        assertTrue(hints.first { it.url.contains("leave/list") }.context.contains("我的请假"))
    }

    @Test
    fun links_parseOpenWindowMenuEntries() {
        val html = """
            <a class="mui-menu" href="javascript:openWindow('wap/menu/student/leave/apply_stu?_t_s_=1')">
              <div>请假申请</div>
            </a>
        """.trimIndent()
        val links = HtmlParser.links(html, "https://xg.zzy.edu.cn/student/wap/main/welcome")
        assertEquals(1, links.size)
        assertEquals("请假申请", links.first().text)
        assertEquals(
            "https://xg.zzy.edu.cn/student/wap/menu/student/leave/apply_stu?_t_s_=1",
            links.first().href,
        )
    }

    @Test
    fun forms_parseFormlessSoFreeEditPageWithBaseTag() {
        val html = """
            <html><head><base href="https://xg.zzy.edu.cn/student/"></head><body>
            <div id="form-edit" class="leave-form">
              <p>请填写请假事由。</p>
              <input id="qjsy" name="qjsy" placeholder="请假事由">
              <input id="kssj" name="kssj" placeholder="开始时间" readonly>
              <input id="jssj" name="jssj" placeholder="结束时间" readonly>
              <input type="hidden" id="id" name="id">
            </div>
            <script>
              $("#form-edit").sfvalidation({ url : "content/student/leave/apply_stu" });
            </script>
            </body></html>
        """.trimIndent()
        val forms = HtmlParser.forms(html, "https://xg.zzy.edu.cn/student/wap/menu/student/leave/apply_stu/_child_/edit")
        assertEquals(1, forms.size)
        val form = forms.first()
        assertEquals("https://xg.zzy.edu.cn/student/content/student/leave/apply_stu", form.action)
        assertEquals(setOf("qjsy", "kssj", "jssj", "id"), form.fields.map { it.name }.toSet())
        assertEquals("请填写请假事由。", form.description)
    }

    /** 真实申请页的结构：无 <form>，字段按 mui-input-row 分行，标签无 for，required 在 label class 上。 */
    @Test
    fun forms_parseSoFreeApplyPageRowsAndHiddenCodes() {
        val html = """
            <html><head><base href="https://xg.zzy.edu.cn/student/"></head><body>
            <div id="form_body" class="hidden">
              <div class="mui-input-row">
                <label class="required">请假类别</label>
                <input class="hidden" type="text" id="qjlxM" name="qjlxM.dm" />
                <input class="form-control" type="text" id="qjlx" name="qjlx" placeholder="请选择" readonly/>
              </div>
              <div class="mui-input-row">
                <label class="required">开始时间</label>
                <input class="form-control" type="text" id="kssj" name="kssj" readonly/>
              </div>
              <div class="mui-input-row hidden2">
                <label class="">同行人员</label>
                <input type="text" id="txry" name="txry" maxlength="30"/>
              </div>
              <input type="hidden" id="qjLocation" name="qjLocation"/>
            </div>
            <script>
              fieldsValue["qjsy"] = {notEmpty:{}};
              fieldsValue["lxr"] = {notEmpty:{}};
              $("#form-edit").sfvalidation({ url : "content/student/leave/apply_stu" });
              SFWapSelect.dict("qjlx", "qjlxM", "DM_SF_QJLX", null, {onchange:function(){}});
              SFWapSelect.singleByUrl("lxqx1", "lxqx", "content/json/selects/wap/ssx?xian_allow_empty=0", null, {layer:"3"});
            </script>
            </body></html>
        """.trimIndent()
        val forms = HtmlParser.forms(html, "https://xg.zzy.edu.cn/student/wap/menu/student/leave/apply_stu/_child_/edit")
        assertEquals(1, forms.size)
        val form = forms.first()
        assertEquals("https://xg.zzy.edu.cn/student/content/student/leave/apply_stu", form.action)
        val fields = form.fields.associateBy { it.name }
        assertEquals("请假类别", fields.getValue("qjlx").label)
        assertTrue(fields.getValue("qjlx").required)
        assertEquals(FieldKind.HIDDEN, fields.getValue("qjlxM.dm").kind)
        assertEquals("开始时间", fields.getValue("kssj").label)
        assertEquals(FieldKind.HIDDEN, fields.getValue("qjLocation").kind)
        assertEquals("同行人员", fields.getValue("txry").label)
        // 隐藏字段标成 HIDDEN 后标签不会被码值输入框抢占；缺的 lxr 由页面校验配置补成必填。
        assertTrue(HtmlParser.dictSelects(html).any { it.displayId == "qjlx" && it.codeId == "qjlxM" })
        assertEquals("DM_SF_QJLX", HtmlParser.dictSelects(html).first().table)
        assertTrue(HtmlParser.urlSelects(html).any { it.displayId == "lxqx1" && it.codeId == "lxqx" })
        assertEquals(setOf("qjsy", "lxr"), HtmlParser.requiredNames(html))
    }

    @Test
    fun dictSelects_ignoreExtraArguments() {
        val html = "SFWapSelect.dict(\"qjlx\", \"qjlxM.dm\", \"DM_SF_QJLX\", jutil.getDictDm(x));"
        val dicts = HtmlParser.dictSelects(html)
        assertEquals(1, dicts.size)
        assertEquals("qjlxM.dm", dicts.first().codeId)
    }

    /**
     * 真机申请页的完整结构：苏迪用 SFWapPicker 初始化 readonly 时间框、
     * createSwitch 生成开关、lx_box 按开关显隐，动态下拉在没有配置时被脚本隐藏。
     * 解析器要能把这些还原成 App 可渲染的字段。
     */
    @Test
    fun forms_parseSoFreePickersSwitchesAndConditionalGroup() {
        val html = """
            <html><head><base href="https://xg.zzy.edu.cn/student/"></head><body>
            <div id="form_body">
              <div class="mui-input-row">
                <label class="required">请假类别</label>
                <input class="hidden" type="text" id="qjlxM" name="qjlxM.dm"/>
                <input id="qjlx" name="qjlx" readonly/>
              </div>
              <div class="mui-input-row">
                <label class="required">开始时间</label>
                <input id="kssj" name="kssj" readonly/>
              </div>
              <div class="mui-input-row">
                <label class="required">结束时间</label>
                <input id="jssj" name="jssj" readonly/>
              </div>
              <div class="mui-input-row">
                <label>请假事由</label>
                <textarea id="qjsy" name="qjsy" maxlength="500"></textarea>
              </div>
              <div class="mui-input-row">
                <label>紧急联系人电话</label>
                <input id="lxrdh" name="lxrdh" maxlength="30"/>
              </div>
              <div class="mui-input-row">
                <label>同行人员</label>
                <input id="txry" name="txry" maxlength="30"/>
              </div>
              <div class="mui-input-row" id="lxInd_box"><label>离校</label></div>
              <div id="lx_box" class="mui-input-row hidden2">
                <div class="mui-input-row">
                  <label>离校去向</label>
                  <input id="lxqx1" name="lxqx1" readonly/>
                </div>
                <div class="mui-input-row">
                  <label>详细地址</label>
                  <input id="lxMdd" name="lxMdd" maxlength="60"/>
                </div>
                <div class="mui-input-row">
                  <label>备注</label>
                  <input id="lxBz" name="lxBz" maxlength="100"/>
                </div>
              </div>
              <div class="mui-input-row" id="chushiInd_box"><label>出市</label></div>
              <div class="mui-input-row">
                <label>实践指导老师</label>
                <select id="sjhdlsM" name="sjhdlsM"></select>
              </div>
              <div class="text-red">请假超过2天并离校的必须征得家长同意，并在学工系统上传凭证。</div>
            </div>
            <script>
              var lxClbt = "1";
              var sjhdlsQjlx = "";
              SFWapPicker.datetime("kssj", function(){});
              SFWapPicker.datetime("jssj", function(){});
              SFWapFormUtil.createSwitch("lxInd_box", "lxInd");
              SFWapFormUtil.createSwitch("chushiInd_box", "chushiInd");
              fieldsValue["qjsy"] = {notEmpty:{}};
              function handleLx(){
                if ($("#lxInd").val() == '1' && lxHide != "1") { $("#lx_box").show(); }
                else { $("#lx_box").hide(); }
              }
              function handleChushi(){
                if ($("#chushiInd").val() == "1") {
                  SFICheck.check("lxInd_1");
                  SFWapFormUtil.setSwitch("lxInd", "1", true);
                }
              }
              if (sjhdlsQjlx == "") { $("#div_sjhdlsM").addClass("hidden"); }
              $("#form-edit").sfvalidation({ url : "content/student/leave/apply_stu" });
            </script>
            </body></html>
        """.trimIndent()
        val form = HtmlParser
            .forms(html, "https://xg.zzy.edu.cn/student/wap/menu/student/leave/apply_stu/_child_/edit")
            .single()
        val fields = form.fields.associateBy { it.name }

        assertEquals(FieldKind.DATETIME, fields.getValue("kssj").kind)
        assertEquals(FieldKind.DATETIME, fields.getValue("jssj").kind)
        assertEquals(FieldKind.SWITCH, fields.getValue("lxInd").kind)
        assertEquals("离校", fields.getValue("lxInd").label)
        assertEquals(FieldKind.SWITCH, fields.getValue("chushiInd").kind)
        // 离校才填写的字段
        assertEquals("lxInd", fields.getValue("lxqx1").dependsOn)
        assertEquals("lxInd", fields.getValue("lxMdd").dependsOn)
        assertEquals("lxInd", fields.getValue("lxBz").dependsOn)
        // 勾选出市联动打开离校
        assertEquals("lxInd", form.autoSwitches["chushiInd"])
        // 没有 option 的动态下拉（实践指导老师）不该出现在表单里，也不该出现在提示里
        assertTrue(!fields.containsKey("sjhdlsM"))
        assertTrue(!form.note.contains("实践指导老师"))
        assertTrue(form.note.contains("家长同意"))
        assertEquals(30, fields.getValue("txry").maxLength)
        assertEquals(500, fields.getValue("qjsy").maxLength)
        assertTrue(form.requiresAttachment)
        assertEquals("https://xg.zzy.edu.cn/student/content/student/leave/apply_stu", form.action)
    }
}

class LeaveFormRulesTest {

    private fun field(
        name: String,
        label: String = name,
        kind: FieldKind = FieldKind.TEXT,
        value: String = "",
        options: List<FormOption> = emptyList(),
        required: Boolean = false,
        dependsOn: String = "",
    ) = FormField(
        name = name,
        label = label,
        kind = kind,
        value = value,
        options = options,
        required = required,
        dependsOn = dependsOn,
    )

    private fun form(vararg fields: FormField) = LeaveForm(
        action = "https://xg.zzy.edu.cn/student/content/student/leave/apply_stu",
        fields = fields.toList(),
        sourceUrl = "",
        title = "请假申请",
        description = "",
        enctype = "",
    )

    @Test
    fun parseAndFormat_roundTrip() {
        assertEquals(
            LeaveFormRules.formatDateTime(LeaveFormRules.parseDateTime("2026-12-13 08:00")!!),
            "2026-12-13 08:00",
        )
        assertEquals(
            "2026-12-13",
            LeaveFormRules.formatDate(LeaveFormRules.parse("2026-12-13", FieldKind.DATE)!!),
        )
        assertEquals(
            "08:00",
            LeaveFormRules.formatTime(LeaveFormRules.parse("08:00:00", FieldKind.TIME)!!),
        )
        assertEquals(null, LeaveFormRules.parseDateTime("2026-13-40 08:00"))
        assertEquals(null, LeaveFormRules.parse("2026/12/13", FieldKind.DATETIME))
    }

    @Test
    fun display_addsWeekdayAndKeepsRawForStorage() {
        val shown = LeaveFormRules.display("2026-12-13 08:00", FieldKind.DATETIME)
        assertTrue(shown.startsWith("2026-12-13"))
        assertTrue(shown.endsWith("08:00"))
        assertEquals("", LeaveFormRules.display("", FieldKind.DATETIME))
        assertEquals("随便填", LeaveFormRules.display("随便填", FieldKind.DATETIME))
    }

    @Test
    fun roundUpTo5Minutes_isAlignedAndNotBefore() {
        val now = LeaveFormRules.nowMillis()
        val rounded = LeaveFormRules.roundUpTo5Minutes(now)
        assertTrue(rounded >= now)
        assertTrue(rounded % 60000L == 0L)
        val calendar = java.util.Calendar.getInstance()
        calendar.timeInMillis = rounded
        assertEquals(0, calendar.get(java.util.Calendar.MINUTE) % 5)
        assertEquals(0, calendar.get(java.util.Calendar.SECOND))
    }

    @Test
    fun duration_matchesPortalCalculate() {
        val minutes = LeaveFormRules.durationMinutes(
            "2026-12-12 08:00",
            "2026-12-14 12:00",
        )
        assertEquals(3120L, minutes)
        assertEquals("2 天 4 小时", LeaveFormRules.durationText(3120L))
        assertEquals("1 天", LeaveFormRules.durationText(1440L))
        assertEquals("45 分钟", LeaveFormRules.durationText(45L))
    }

    @Test
    fun fillDuration_writesPortalFields() {
        val payload = mutableMapOf("kssj" to "2026-12-12 08:00", "jssj" to "2026-12-14 12:00")
        LeaveFormRules.fillDuration(payload)
        assertEquals("2", payload["ts"])
        assertEquals("4", payload["hour"])
        assertEquals("2", payload["jsTs"])
        assertEquals("4", payload["jsHour"])
        // 结束早于开始时不写，交给校验去拦
        val invalid = mutableMapOf("kssj" to "2026-12-14 12:00", "jssj" to "2026-12-12 08:00")
        LeaveFormRules.fillDuration(invalid)
        assertTrue(!invalid.containsKey("ts"))
    }

    @Test
    fun buildPayload_hidesDependentGroupAndCarriesDictCodes() {
        val leaveForm = form(
            field("qjlx", kind = FieldKind.SELECT, value = "01", options = listOf(FormOption("01", "事假"))),
            field("qjlxM.dm", kind = FieldKind.HIDDEN, value = ""),
            field("kssj", kind = FieldKind.DATETIME),
            field("jssj", kind = FieldKind.DATETIME),
            field("lxInd", kind = FieldKind.SWITCH, value = "0"),
            field("lxqx1", kind = FieldKind.TEXT, dependsOn = "lxInd"),
            field("lxBz", kind = FieldKind.TEXT, dependsOn = "lxInd"),
            field("ts", kind = FieldKind.HIDDEN),
        )
        val values = mapOf(
            "qjlx" to "01",
            "kssj" to "2026-12-12 08:00",
            "jssj" to "2026-12-14 12:00",
            "lxInd" to "0",
            "lxqx1" to "北京市",
            "lxBz" to "回家",
        )
        val payload = LeaveFormRules.buildPayload(leaveForm, values)
        assertEquals("01", payload["qjlxM.dm"])
        assertEquals("事假", payload["qjlx"])
        assertEquals("", payload["lxqx1"])
        assertEquals("", payload["lxBz"])
        assertEquals("0", payload["lxInd"])
        assertEquals("2", payload["ts"])

        val leaving = LeaveFormRules.buildPayload(leaveForm, values + ("lxInd" to "1"))
        assertEquals("北京市", leaving["lxqx1"])
        assertEquals("1", leaving["lxInd"])
    }

    @Test
    fun visibleFields_followSwitchesAndHideAutoFields() {
        val leaveForm = form(
            field("qjsy", required = true),
            field("lxInd", kind = FieldKind.SWITCH, value = "0"),
            field("lxqx1", dependsOn = "lxInd"),
            field("ts", kind = FieldKind.HIDDEN),
            field("lxr", kind = FieldKind.HIDDEN),
        )
        assertEquals(listOf("qjsy", "lxInd"), LeaveFormRules.visibleFields(leaveForm, emptyMap()).map { it.name })
        assertEquals(
            listOf("qjsy", "lxInd", "lxqx1"),
            LeaveFormRules.visibleFields(leaveForm, mapOf("lxInd" to "1")).map { it.name },
        )
        assertTrue(LeaveFormRules.isLeaving(mapOf("chushiInd" to "1")))
        assertTrue(!LeaveFormRules.isLeaving(mapOf("lxInd" to "0")))
    }

    @Test
    fun validate_matchesPortalRules() {
        val leaveForm = form(
            field("qjsy", label = "请假事由", required = true),
            field("kssj", label = "开始时间", kind = FieldKind.DATETIME, required = true),
            field("jssj", label = "结束时间", kind = FieldKind.DATETIME, required = true),
            field("lxrdh", label = "紧急联系人电话"),
        )
        val visible = LeaveFormRules.visibleFields(leaveForm, emptyMap())

        assertEquals("qjsy", LeaveFormRules.validate(leaveForm, visible, emptyMap())?.fieldName)

        val base = mapOf(
            "qjsy" to "回家",
            "kssj" to "2026-12-12 08:00",
            "jssj" to "2026-12-14 12:00",
        )
        assertEquals(null, LeaveFormRules.validate(leaveForm, visible, base))

        assertEquals(
            "结束时间应晚于开始时间",
            LeaveFormRules.validate(
                leaveForm,
                visible,
                base + ("jssj" to "2026-12-12 08:00"),
            )?.message,
        )
        assertEquals(
            "jssj",
            LeaveFormRules.validate(
                leaveForm,
                visible,
                base + ("jssj" to "2026-12-12 07:00"),
            )?.fieldName,
        )
        assertEquals(
            "lxrdh",
            LeaveFormRules.validate(leaveForm, visible, base + ("lxrdh" to "12345"))?.fieldName,
        )
        assertEquals(null, LeaveFormRules.validate(leaveForm, visible, base + ("lxrdh" to "13800138000")))
    }

    @Test
    fun validate_blocksSubmitWhenAttachmentRequired() {
        val leaveForm = LeaveForm(
            action = "",
            fields = listOf(
                field("qjsy", required = true),
                field("lxInd", kind = FieldKind.SWITCH, value = "0"),
            ),
            sourceUrl = "",
            title = "",
            description = "",
            enctype = "",
            requiresAttachment = true,
        )
        val visible = LeaveFormRules.visibleFields(leaveForm, emptyMap())
        val values = mapOf("qjsy" to "回家", "lxInd" to "0")
        assertEquals(null, LeaveFormRules.validate(leaveForm, visible, values))
        val start = LeaveFormRules.dayStartMillis(0)
        val short = values + mapOf("lxInd" to "1", "kssj" to LeaveFormRules.format(start, FieldKind.DATETIME),
            "jssj" to LeaveFormRules.format(start + 2 * 3_600_000L, FieldKind.DATETIME))
        assertEquals(null, LeaveFormRules.validate(leaveForm, visible, short))
        val long = short + ("jssj" to LeaveFormRules.format(start + 49 * 3_600_000L, FieldKind.DATETIME))
        assertTrue(LeaveFormRules.validate(leaveForm, visible, long) != null)
    }

    @Test
    fun timePresets_coverQuickFill() {
        assertEquals(
            listOf("今天", "明天", "一周后"),
            LeaveFormRules.timePresets(FieldKind.DATE).map { it.label },
        )
        assertEquals(
            listOf("现在", "08:00", "12:00", "18:00", "21:00"),
            LeaveFormRules.timePresets(FieldKind.TIME).map { it.label },
        )
        val presets = LeaveFormRules.timePresets(FieldKind.DATETIME)
        assertEquals("现在", presets.first().label)
        assertTrue(presets.all { it.millis > 0 })
    }
}
