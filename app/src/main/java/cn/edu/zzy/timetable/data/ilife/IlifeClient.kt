package cn.edu.zzy.timetable.data.ilife

import android.util.Log
import cn.edu.zzy.timetable.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

/** 服务端返回 -99：token 已失效，需要重新用短信验证码登录。 */
class IlifeAuthException(message: String) : Exception(message)

/**
 * 惠生活798 官方接口的轻量客户端。
 *
 * 所有请求只发往 https://i.ilife798.com；token 仅保存在本机 Keystore 加密存储。
 * 充值走官方的 bill / trans 接口，订单是否真的成交以服务端返回为准，应用不伪造结果。
 */
class IlifeClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    // ---------------------------------------------------------------- 登录

    suspend fun captcha(key: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$BASE/captcha/?s=$key&r=${System.currentTimeMillis()}"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", LOGIN_UA)
                .header("VersionCode", LOGIN_VERSION)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body?.bytes()
            }
        }.getOrNull()
    }

    suspend fun sendSms(
        phone: String,
        graphicCode: String,
        captchaKey: String,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject()
                .put("un", phone)
                .put("authCode", graphicCode)
                .put("s", captchaKey)
            val request = Request.Builder()
                .url("$BASE/acc/login/code")
                .header("User-Agent", LOGIN_UA)
                .header("VersionCode", LOGIN_VERSION)
                .post(body.toString().toRequestBody(jsonType))
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val obj = runCatching { JSONObject(text) }.getOrNull()
                val code = obj?.optInt("code", -1) ?: -1
                if (code == 0) null else obj?.optString("msg")?.ifBlank { null } ?: "短信发送失败"
            }
        }.getOrElse { "网络不可用：${it.message ?: "请重试"}" }
    }

    suspend fun login(phone: String, smsCode: String): Result<IlifeStored> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sign = md5("authCode=$smsCode&un=$phone$LOGIN_SALT")
                val body = JSONObject()
                    .put("authCode", smsCode)
                    .put("un", phone)
                val request = Request.Builder()
                    .url("$BASE/acc/login?sign=$sign")
                    .header("User-Agent", LOGIN_UA)
                    .header("VersionCode", LOGIN_VERSION)
                    .post(body.toString().toRequestBody(jsonType))
                    .build()
                client.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    val obj = JSONObject(text)
                    val code = obj.optInt("code", -1)
                    if (code != 0) {
                        error(obj.optString("msg").ifBlank { "登录失败" })
                    }
                    val al = obj.optJSONObject("data")?.optJSONObject("al")
                    val token = al?.optString("token")
                        ?: obj.optJSONObject("data")?.optString("token").orEmpty()
                    if (token.isNullOrBlank()) error("登录成功但未返回 token")
                    IlifeStored(
                        token = token,
                        phone = phone,
                        uid = al?.optString("uid").orEmpty(),
                    )
                }
            }
        }

    // ---------------------------------------------------------------- 账号与设备

    suspend fun master(token: String): Pair<IlifeAccount?, List<IlifeDevice>> =
        withContext(Dispatchers.IO) {
            val obj = get("$BASE/ui/app/master", token, APP_DEVICE)
            val data = obj.optJSONObject("data") ?: return@withContext Pair(null, emptyList())
            if (BuildConfig.DEBUG) logStructure("master", data)
            val acc = data.optJSONObject("account")
            val account = acc?.let {
                IlifeAccount(
                    id = it.optString("id"),
                    name = it.optString("name"),
                    phone = it.optString("pn"),
                    ep = primitiveString(it, "ep", "eid", "entId", "enterpriseId"),
                )
            }
            val devices = mutableListOf<IlifeDevice>()
            val favos = data.optJSONArray("favos")
                ?: data.optJSONArray("dev")
                ?: data.optJSONArray("devices")
                ?: JSONArray()
            for (i in 0 until favos.length()) {
                val item = favos.optJSONObject(i) ?: continue
                val gene = item.optJSONObject("gene")
                val geneStatus = numInt(gene, "status")
                val directStatus = numInt(item, "status")
                devices += IlifeDevice(
                    id = firstString(item, "id", "did", "devId"),
                    name = firstString(item, "name", "title", "devName")
                        .ifBlank { "设备 ${i + 1}" },
                    running = geneStatus == 1 || directStatus == 1,
                )
            }
            Pair(account, devices)
        }

    /**
     * master / wallet 没有下发学校编号时，用 `/ep/lst-simple` 补一个 ep。
     *
     * 充值接口 `POST /bill/save` 的 RechargeBillParm 第一个字段就是 ep；
     * 缺这个字段时服务端会直接返回 -100「系统错误」。
     */
    suspend fun enterpriseList(token: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val obj = get("$BASE/ep/lst-simple", token, APP_DEVICE)
            if (BuildConfig.DEBUG) logStructure("ep/lst-simple", obj.opt("data"))
            findEp(obj.opt("data"))
        }.getOrElse {
            Log.d(TAG, "ep/lst-simple 失败：${it.message}")
            null
        }
    }

    /** 从 ep 列表里取第一个企业编号。 */
    private fun findEp(value: Any?, depth: Int = 0): String? {
        if (depth > 4) return null
        return when (value) {
            is JSONArray -> (0 until value.length()).firstNotNullOfOrNull {
                findEp(value.opt(it), depth + 1)
            }
            is JSONObject -> {
                val direct = primitiveString(
                    value, "ep", "eid", "entId", "enterpriseId", "epId",
                )
                direct.ifBlank {
                    listOf("eps", "lst", "list", "rows", "data", "itself")
                        .firstNotNullOfOrNull { key -> findEp(value.opt(key), depth + 1) }
                        .orEmpty()
                }
            }
            else -> null
        }
    }

    /**
     * 调试用：只打印 JSON 结构（键名），不打印手机号、姓名、余额等敏感值；
     * 仅 ep / eid 这类学校编号会显示数值，便于定位充值字段。
     */
    private fun logStructure(
        label: String,
        value: Any?,
        depth: Int = 0,
        prefix: String = "",
    ) {
        if (depth > 3) return
        when (value) {
            is JSONObject -> {
                val keys = value.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val path = prefix + key
                    val v = value.opt(key)
                    if (v is JSONObject || v is JSONArray) {
                        Log.d(
                            TAG,
                            "$label key $path=${
                                if (v is JSONArray) "array(${v.length()})" else "object"
                            }",
                        )
                        logStructure(label, v, depth + 1, "$path.")
                    } else {
                        val lower = key.lowercase()
                        val sensitive = lower == "name" || lower == "pn" || lower == "phone" ||
                            lower == "paypwd" || lower == "token" || lower.contains("sign") ||
                            lower == "pkpn"
                        val show = !sensitive && (
                            lower == "ep" || lower == "eid" || lower == "epid" ||
                                lower.contains("entid") || lower == "type" ||
                                lower == "status" || lower == "oid" || lower == "id" ||
                                lower == "cata" || lower == "sum" || lower == "payment" ||
                                lower == "dir" || lower == "ptype" || lower == "paytype" ||
                                lower == "charge" || lower == "olcharge" || lower == "thirdpay"
                            )
                        Log.d(
                            TAG,
                            "$label key $path=${if (show) v?.toString()?.take(40) else "<value>"}",
                        )
                    }
                }
            }
            is JSONArray -> {
                Log.d(TAG, "$label array(${value.length()})")
                for (i in 0 until minOf(value.length(), 2)) {
                    logStructure(label, value.opt(i), depth + 1, prefix + "[$i].")
                }
            }
        }
    }

    suspend fun deviceStatus(token: String, did: String): Boolean? =
        withContext(Dispatchers.IO) {
            runCatching {
                val obj = get(
                    "$BASE/ui/app/dev/status",
                    token,
                    APP_DEVICE,
                    mapOf("did" to did, "more" to "false"),
                )
                if (obj.optInt("code", -1) != 0) return@runCatching null
                val device = obj.optJSONObject("data")?.optJSONObject("device") ?: return@runCatching null
                val gene = device.optJSONObject("gene")?.optInt("status", 0) ?: 0
                device.optInt("status", 0) == 1 || gene == 1
            }.getOrNull()
        }

    suspend fun startDevice(token: String, did: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val obj = get(
                    "$BASE/dev/start",
                    token,
                    APP_DEVICE,
                    mapOf(
                        "did" to did,
                        "upgrade" to "true",
                        "ptype" to "91",
                        "args" to "",
                        "rcp" to "false",
                        "cnt" to "1",
                    ),
                )
                val code = obj.optInt("code", -1)
                if (code == 0) null else obj.optString("msg").ifBlank { "启动失败" }
            }.getOrElse { "网络不可用：${it.message ?: "请重试"}" }
        }

    suspend fun stopDevice(token: String, did: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val obj = get(
                    "$BASE/dev/end",
                    token,
                    APP_DEVICE,
                    mapOf("did" to did),
                )
                val code = obj.optInt("code", -1)
                if (code == 0) null else obj.optString("msg").ifBlank { "结束失败" }
            }.getOrElse { "网络不可用：${it.message ?: "请重试"}" }
        }

    /**
     * 用 NFC 卡号（或标签里的 `q` 参数）解析出对应的校园设备。
     *
     * 官方 App 扫到标签后会用卡号/设备编号查询设备详情。服务端各部署的接口
     * 字段不完全一致，这里按“卡号绑定列表 → 设备状态 → 附近设备”依次尝试，
     * 任何一个接口返回可识别的设备就停下；全部失败时返回 null，由界面提示。
     */
    suspend fun tagDevice(token: String, code: String): IlifeTagDevice? =
        withContext(Dispatchers.IO) {
            val target = code.trim()
            if (target.isBlank()) return@withContext null

            // 1) /ic/lst-owner：卡号绑定关系里通常直接带设备 id。
            runCatching {
                val obj = get(
                    "$BASE/ic/lst-owner",
                    token,
                    APP_DEVICE,
                    mapOf("all" to "true", "q" to target),
                )
                if (obj.optInt("code", -1) != 0) return@runCatching
                for (arr in deviceArrays(obj.opt("data"))) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        if (!cardMatches(item, target)) continue
                        findTagDevice(item)?.let { return@withContext it }
                    }
                }
            }

            // 2) 设备接口：把卡号同时当作 did / q 查询。
            val attempts = listOf(
                "$BASE/ui/app/dev/status" to mapOf("did" to target, "q" to target, "more" to "true"),
                "$BASE/ui/app/dev/home/1" to mapOf("q" to target, "did" to target),
                "$BASE/dev/near" to mapOf("q" to target, "code" to target),
            )
            for ((url, params) in attempts) {
                val obj = runCatching { get(url, token, APP_DEVICE, params) }.getOrNull() ?: continue
                if (obj.optInt("code", -1) != 0) continue
                findTagDevice(obj.optJSONObject("data") ?: obj)?.let { return@withContext it }
            }
            null
        }

    // ---------------------------------------------------------------- 钱包与账单

    suspend fun wallet(token: String): IlifeWallet? = withContext(Dispatchers.IO) {
        runCatching {
            val obj = get("$BASE/acc/wallet/owner", token, APP_DEVICE, mapOf("all" to "true"))
            if (obj.optInt("code", -1) != 0) return@runCatching null
            val data = obj.optJSONObject("data") ?: return@runCatching null
            if (BuildConfig.DEBUG) logStructure("wallet", data)
            val firstEp = data.optJSONArray("eps")?.optJSONObject(0)
            val wallet = data.optJSONObject("aw")
                ?: data.optJSONObject("wallet")
                ?: firstEp?.optJSONObject("aw")
                ?: firstEp?.optJSONObject("wallet")
                ?: firstEp
                ?: return@runCatching null
            val cash = numDouble(wallet, "olCash", "cash", "balance", "olBalance")
            val gift = numDouble(wallet, "olGift", "gift", "olBalanceGift")
            val total = numDouble(wallet, "total", "olTotal", "balanceTotal").takeIf { it > 0 }
                ?: (cash + gift)
            val auth = wallet.optBoolean("auth", false) ||
                (wallet.opt("auth")?.toString()?.trim() == "1")
            // 服务端把学校/企业编号放在 aw.ep 或 eps[0].ep 对象里，取其 id。
            val walletEp = wallet.optJSONObject("ep") ?: firstEp?.optJSONObject("ep")
            val ep = primitiveString(walletEp, "id", "eid", "ep", "code")
                .ifBlank { primitiveString(wallet, "ep", "eid", "entId") }
                .ifBlank { primitiveString(firstEp, "ep", "eid", "entId") }
                .ifBlank { primitiveString(data, "ep", "eid", "entId") }
            val epName = firstString(walletEp ?: JSONObject(), "name", "title")
                .ifBlank { firstString(firstEp?.optJSONObject("ep") ?: JSONObject(), "name") }
            // 充值下单需要 owner.id（用户编号），与 ep.id 一起组成钱包身份。
            val ownerId = primitiveString(wallet.optJSONObject("owner"), "id")
                .ifBlank { primitiveString(firstEp?.optJSONObject("owner"), "id") }
                .ifBlank { primitiveString(data.optJSONObject("owner"), "id") }
            IlifeWallet(
                cash = cash,
                gift = gift,
                total = total,
                auth = auth,
                ep = ep,
                ownerId = ownerId,
                name = epName,
            )
        }.getOrNull()
    }

    suspend fun bills(token: String, page: Int = 0, size: Int = 20): List<IlifeBill> =
        withContext(Dispatchers.IO) {
            runCatching {
                val obj = get(
                    "$BASE/bill/lst-owner",
                    token,
                    APP_DEVICE,
                    mapOf(
                        "page" to page.toString(),
                        "size" to size.toString(),
                        "hasCount" to (page == 0).toString(),
                    ),
                )
                val data = obj.opt("data")
                if (BuildConfig.DEBUG) logStructure("bills", data)
                parseBills(data)
            }.getOrElse { emptyList() }
        }

    internal fun parseBills(data: Any?): List<IlifeBill> {
        val arr = when (data) {
            is JSONArray -> data
            is JSONObject -> data.optJSONArray("lst")
                ?: data.optJSONArray("list")
                ?: data.optJSONArray("rows")
                ?: data.optJSONArray("data")
                ?: data.optJSONArray("records")
                ?: data.optJSONArray("items")
                ?: data.optJSONArray("content")
            else -> null
        } ?: return emptyList()

        return (0 until arr.length()).mapNotNull { i ->
            val item = arr.optJSONObject(i) ?: return@mapNotNull null
            val rawTime = sequenceOf("utime", "ctime", "time")
                .map { numLong(item, it) }
                .firstOrNull { it > 0 } ?: 0L
            // Bill category describes the transaction; payment can be positive for either kind.
            val isCredit = when (numInt(item, "cata")) {
                1 -> true // wallet recharge, also used by POST /bill/save
                6 -> false // device consumption
                else -> numInt(item, "dir", "direction") == 2
            }
            IlifeBill(
                id = firstString(item, "id", "bid", "billId", "no"),
                title = firstString(item, "msg", "title", "desc")
                    .ifBlank { if (isCredit) "入账记录" else "消费记录" },
                amount = numDouble(item, "payment", "payAmount", "amount", "money"),
                time = if (rawTime in 1..9_999_999_999L) rawTime * 1000 else rawTime,
                isCredit = isCredit,
            )
        }.sortedByDescending { it.time }
    }

    // ---------------------------------------------------------------- 充值

    /**
     * 拉取该钱包可用的充值产品（固定面额）。
     *
     * 官方 App 走 `GET /prd/lst?eid=<ep.id>&type=1&status=1...`：
     * 返回数组里每项包含 id / name / curPrice（现价）/ ogiPrice（原价）。
     */
    suspend fun products(token: String, ep: String): List<IlifeProduct> =
        withContext(Dispatchers.IO) {
            if (ep.isBlank()) return@withContext emptyList()
            runCatching {
                val obj = get(
                    "$BASE/prd/lst",
                    token,
                    APP_DEVICE,
                    mapOf(
                        "eid" to ep,
                        "type" to "1",
                        "status" to "1",
                        "all" to "false",
                        "did" to "",
                        "page" to "0",
                        "size" to "100",
                        "hasCount" to "false",
                    ),
                )
                if (obj.optInt("code", -1) != 0) return@runCatching emptyList()
                val arr = obj.opt("data") as? JSONArray ?: return@runCatching emptyList()
                val list = mutableListOf<IlifeProduct>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val id = firstString(item, "id", "prdId", "pid")
                    if (id.isBlank()) continue
                    list += IlifeProduct(
                        id = id,
                        name = firstString(item, "name", "title", "prdName")
                            .ifBlank { "充值 ${i + 1}" },
                        price = numDouble(item, "curPrice", "price", "amount"),
                        originalPrice = numDouble(item, "ogiPrice", "originPrice", "oldPrice")
                            .takeIf { it > 0 },
                        desc = firstString(item, "desc", "remark", "note"),
                    )
                }
                list.distinctBy { it.id }
            }.getOrElse { emptyList() }
        }

    /**
     * 第一步：创建充值账单，返回服务端订单号。
     *
     * 官方 `POST /bill/save`（`RechargeBillParm`）是固定结构：
     * `cata=1`，`contact` / `owner` 是用户对象，`ep` 是钱包端点对象，`prds` 是产品数组。
     * 只传字符串 `ep` 或自由金额都会被服务端判为 -100「系统错误」。
     */
    suspend fun createRechargeOrder(
        token: String,
        ep: String,
        ownerId: String,
        productId: String,
    ): IlifeRechargeResult = withContext(Dispatchers.IO) {
        runCatching {
            if (ep.isBlank() || ownerId.isBlank() || productId.isBlank()) {
                return@runCatching IlifeRechargeResult(false, "钱包或充值产品信息不完整")
            }
            val body = JSONObject()
                .put("cata", 1)
                .put("contact", JSONObject().put("id", ownerId))
                .put("ep", JSONObject().put("id", ep))
                .put("note", "钱包充值")
                .put("owner", JSONObject().put("id", ownerId))
                .put(
                    "prds",
                    JSONArray().put(JSONObject().put("id", productId).put("count", 1)),
                )
            Log.d(TAG, "bill/save ep=$ep product=$productId")
            val save = post("$BASE/bill/save", token, APP_DEVICE, body)
            if (save.optInt("code", -1) != 0) {
                return@runCatching IlifeRechargeResult(
                    ok = false,
                    message = "创建订单失败：${save.optString("msg").ifBlank { "服务端未说明原因" }}",
                )
            }
            val orderId = parseBillId(save.opt("data"))
            if (orderId.isBlank()) {
                return@runCatching IlifeRechargeResult(
                    ok = false,
                    message = save.optString("msg")
                        .ifBlank { "订单已创建，但服务端未返回订单号" },
                )
            }
            IlifeRechargeResult(
                ok = true,
                message = "订单已创建：$orderId",
                orderId = orderId,
            )
        }.getOrElse {
            if (it is IlifeAuthException) {
                IlifeRechargeResult(false, it.message ?: "登录状态已过期，请重新登录")
            } else {
                IlifeRechargeResult(false, "网络不可用：${it.message ?: "请重试"}")
            }
        }
    }

    
    /**
     * 第二步：申请支付宝预支付，返回支付宝 SDK 的 orderInfo。
     *
     * 官方 App 对支付宝固定用 `GET /trans/prepay/21?id=<订单号>`，`data` 是字符串。
     */
    suspend fun prepayAlipay(token: String, orderId: String): IlifeRechargeResult =
        withContext(Dispatchers.IO) {
            runCatching {
                if (orderId.isBlank()) {
                    return@runCatching IlifeRechargeResult(false, "请先创建充值订单")
                }
                val prepay = get(
                    "$BASE/trans/prepay/21",
                    token,
                    APP_DEVICE,
                    mapOf("id" to orderId),
                )
                if (prepay.optInt("code", -1) != 0) {
                    return@runCatching IlifeRechargeResult(
                        ok = false,
                        message = "预支付失败：${prepay.optString("msg").ifBlank { "服务端未说明原因" }}",
                        orderId = orderId,
                    )
                }
                val paymentString = when (val data = prepay.opt("data")) {
                    is String -> data.trim()
                    is JSONObject -> firstString(
                        data, "orderInfo", "orderStr", "payInfo", "signedData",
                    )
                    else -> ""
                }
                if (paymentString.isBlank()) {
                    return@runCatching IlifeRechargeResult(
                        ok = false,
                        message = prepay.optString("msg").ifBlank { "服务端未返回支付宝支付参数" },
                        orderId = orderId,
                    )
                }
                IlifeRechargeResult(
                    ok = true,
                    message = "正在打开支付宝…",
                    orderId = orderId,
                    paymentString = paymentString,
                )
            }.getOrElse {
                if (it is IlifeAuthException) {
                    IlifeRechargeResult(
                        false,
                        it.message ?: "登录状态已过期，请重新登录",
                        orderId = orderId,
                    )
                } else {
                    IlifeRechargeResult(
                        false,
                        "网络不可用：${it.message ?: "请重试"}",
                        orderId = orderId,
                    )
                }
            }
        }

    /** 查询充值订单状态（`bill/view-full`），3 表示已完成。 */
    suspend fun billStatus(token: String, orderId: String): Int? =
        withContext(Dispatchers.IO) {
            if (orderId.isBlank()) return@withContext null
            runCatching {
                val obj = get("$BASE/bill/view-full", token, APP_DEVICE, mapOf("id" to orderId))
                if (obj.optInt("code", -1) != 0) return@runCatching null
                obj.optJSONObject("data")?.optJSONObject("bill")?.optInt("status", -1)
                    ?.takeIf { it >= 0 }
            }.getOrNull()
        }

    /** 服务端确认关闭后，才允许清除本机订单。 */
    suspend fun closeOrder(token: String, billId: String): Boolean = withContext(Dispatchers.IO) {
        if (billId.isBlank()) return@withContext false
        runCatching {
            post(
                "$BASE/trans/close",
                token,
                APP_DEVICE,
                JSONObject().put("bid", billId).put("billId", billId).put("bill_id", billId).put("id", billId),
            ).optInt("code", -1) == 0
        }.getOrDefault(false)
    }

    // ---------------------------------------------------------------- 工具

    private fun get(
        url: String,
        token: String,
        appType: String,
        params: Map<String, String> = emptyMap(),
    ): JSONObject {
        val builder = url.toHttpUrl().newBuilder()
        params.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        val request = Request.Builder()
            .url(builder.build())
            .header("Authorization", token)
            .header("ApplicationType", appType)
            .header("User-Agent", UA)
            .header("VersionCode", VERSION)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            return parseJson(response.body?.string().orEmpty(), "GET ${request.url.encodedPath}")
        }
    }

    private fun post(
        url: String,
        token: String,
        appType: String,
        body: JSONObject,
    ): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", token)
            .header("ApplicationType", appType)
            .header("User-Agent", UA)
            .header("VersionCode", VERSION)
            .post(body.toString().toRequestBody(jsonType))
            .build()
        client.newCall(request).execute().use { response ->
            return parseJson(response.body?.string().orEmpty(), "POST ${request.url.encodedPath}")
        }
    }

    /**
     * 解析服务端 JSON，并记录接口路径、状态码与提示，方便用
     * `adb logcat -s IlifeApi` 定位下单/支付失败的步骤。
     * 只记录路径与 msg，不记录 token、手机号或支付参数。
     */
    private fun parseJson(text: String, label: String): JSONObject {
        val obj = runCatching { JSONObject(text) }.getOrNull()
        if (obj == null) {
            Log.d(TAG, "$label -> 响应无法解析（长度 ${text.length}）")
            error("服务器返回了无法解析的内容")
        }
        val code = obj.optInt("code", 0)
        val msg = obj.optString("msg")
        Log.d(TAG, "$label -> code=$code msg=$msg")
        if (code == -99) {
            throw IlifeAuthException(msg.ifBlank { "登录状态已过期" })
        }
        return obj
    }

    /** 只接受字符串 / 数字，避免把嵌套对象拼成无意义的 ep。 */
    private fun primitiveString(obj: JSONObject?, vararg keys: String): String {
        if (obj == null) return ""
        for (key in keys) {
            val value = obj.opt(key)
            if (value is String) {
                val text = value.trim()
                if (text.isNotEmpty() && text != "null") return text
            } else if (value is Number) {
                return value.toString()
            }
        }
        return ""
    }

    private fun numDouble(obj: JSONObject?, vararg keys: String): Double {
        if (obj == null) return 0.0
        for (key in keys) {
            val value = obj.opt(key)
            val number = when (value) {
                is Number -> value.toDouble()
                is String -> value.trim().toDoubleOrNull()
                else -> null
            }
            if (number != null && !number.isNaN()) return number
        }
        return 0.0
    }

    private fun numInt(obj: JSONObject?, vararg keys: String): Int {
        if (obj == null) return 0
        for (key in keys) {
            val value = obj.opt(key)
            val number = when (value) {
                is Number -> value.toInt()
                is String -> value.trim().toDoubleOrNull()?.toInt()
                else -> null
            }
            if (number != null) return number
        }
        return 0
    }

    private fun numLong(obj: JSONObject?, vararg keys: String): Long {
        if (obj == null) return 0L
        for (key in keys) {
            val value = obj.opt(key)
            val number = when (value) {
                is Number -> value.toLong()
                is String -> value.trim().toDoubleOrNull()?.toLong()
                else -> null
            }
            if (number != null) return number
        }
        return 0L
    }

    /** bill/save 的 data 可能是对象、字符串或数字。 */
    private fun parseBillId(data: Any?): String = when (data) {
        is JSONObject -> {
            val direct = firstString(data, "id", "bid", "billId", "orderNo", "no")
            direct.ifBlank {
                data.optJSONObject("bill")
                    ?.let { firstString(it, "id", "bid", "billId", "orderNo", "no") }
                    .orEmpty()
            }
        }
        is String -> data.trim().takeIf { it.isNotEmpty() && it.length <= 64 && it != "null" }.orEmpty()
        is Number -> data.toString()
        else -> ""
    }

    private fun money(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun firstString(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val value = obj.opt(key)
            if (value != null && value != JSONObject.NULL) {
                val text = value.toString().trim()
                if (text.isNotEmpty() && text != "null") return text
            }
        }
        return ""
    }

    /** 把接口 data 里常见的数组字段统一收集成 JSONArray 列表。 */
    private fun deviceArrays(value: Any?): List<JSONArray> {
        val result = mutableListOf<JSONArray>()
        when (value) {
            is JSONArray -> result += value
            is JSONObject -> {
                for (key in listOf("ics", "cards", "lst", "list", "rows")) {
                    value.optJSONArray(key)?.let { result += it }
                }
                val nested = value.optJSONObject("data")
                if (nested != null && nested !== value) result += deviceArrays(nested)
            }
        }
        return result
    }

    /** 卡号比较：忽略空格、冒号和大小写，只比较十六进制字符。 */
    private fun cardMatches(item: JSONObject, target: String): Boolean {
        val want = normalizeHex(target)
        if (want.isBlank()) return false
        for (key in listOf(
            "sn", "no", "code", "uid", "q", "rfid", "icNo", "cardNo", "icCode", "cardCode", "id",
        )) {
            val value = item.opt(key)
            val text = when (value) {
                is String -> value
                is Number -> value.toString()
                else -> null
            } ?: continue
            if (normalizeHex(text) == want) return true
        }
        for (key in listOf("ic", "card", "info")) {
            val nested = item.optJSONObject(key) ?: continue
            if (cardMatches(nested, target)) return true
        }
        return false
    }

    private fun normalizeHex(text: String): String =
        text.trim().uppercase().filter { it in '0'..'9' || it in 'A'..'F' }

    /** 在设备对象/嵌套对象/数组里找第一台可识别的设备。 */
    private fun findTagDevice(node: JSONObject?): IlifeTagDevice? {
        if (node == null) return null
        val id = firstString(node, "did", "devId", "deviceId", "id", "devNo")
        val name = firstString(node, "devName", "name", "title")
        val type = firstString(
            node,
            "deviceType", "devType", "type", "useWay", "ptype", "kind", "dtype",
        )
        if (id.isNotBlank() && id.length <= 64 && (name.isNotBlank() || type.isNotBlank())) {
            val gene = node.optJSONObject("gene")
            val running = numInt(node, "status") == 1 || numInt(gene, "status") == 1
            val kind = deviceKind("$name $type")
            return IlifeTagDevice(
                id = id,
                name = name.ifBlank { "${kind}设备" },
                kind = kind,
                running = running,
                deviceType = type,
            )
        }
        for (key in listOf("device", "dev", "gene", "ic", "card", "info")) {
            findTagDevice(node.optJSONObject(key))?.let { return it }
        }
        for (key in listOf("devices", "favos", "lst", "list", "rows")) {
            val arr = node.optJSONArray(key) ?: continue
            for (i in 0 until arr.length()) {
                findTagDevice(arr.optJSONObject(i))?.let { return it }
            }
        }
        return null
    }

    /** 根据设备名称/类型粗略归类，用于界面展示。 */
    private fun deviceKind(text: String): String = when {
        listOf("浴", "澡", "淋浴", "shower", "bath").any { text.contains(it, ignoreCase = true) } -> "沐浴"
        listOf("洗衣", "洗烘", "烘干", "laundry", "wash", "dryer").any {
            text.contains(it, ignoreCase = true)
        } -> "洗衣"
        listOf("饮水", "开水", "直饮水", "水机", "drink", "water").any {
            text.contains(it, ignoreCase = true)
        } -> "饮水"
        listOf("门", "锁", "door", "lock").any { text.contains(it, ignoreCase = true) } -> "门禁"
        else -> "设备"
    }

    /** 从预支付返回里挑出可以交给系统打开的支付地址。 */
    private fun findPayUrl(obj: JSONObject?): String? {
        if (obj == null) return null
        val direct = firstString(
            obj,
            "payUrl", "payURL", "url", "h5Url", "mwebUrl", "mweb_url",
            "codeUrl", "code_url", "redirectUrl", "payInfo",
        )
        if (direct.startsWith("http://") || direct.startsWith("https://")) return direct
        val nested = obj.optJSONObject("pay") ?: obj.optJSONObject("wx")
            ?: obj.optJSONObject("ali") ?: obj.optJSONObject("result")
            ?: obj.optJSONObject("payment") ?: obj.optJSONObject("thirdPay")
            ?: obj.optJSONObject("orderProgress")
        if (nested != null) {
            val inner = findPayUrl(nested)
            if (inner != null) return inner
        }
        val arr = obj.optJSONArray("payChannels") ?: obj.optJSONArray("channels")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                findPayUrl(arr.optJSONObject(i))?.let { return it }
            }
        }
        return null
    }

    companion object {
        private const val TAG = "IlifeApi"
        const val BASE = "https://i.ilife798.com/api/v1"
        const val UA = "Android_ilife798_3.1.9"
        const val VERSION = "3.1.9"
        const val LOGIN_UA = "iLife798/3.1.9 (iPhone; iOS 17.0; Scale/3.00) iOS_ilife798_3.1.9"
        const val LOGIN_VERSION = "3.1.9"
        const val LOGIN_SALT = "aB3dF6hJ9kL2nP5rT8wY1eG4iM7oQ0v"
        const val APP_DEVICE = "1,1"

        fun md5(text: String): String {
            val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}