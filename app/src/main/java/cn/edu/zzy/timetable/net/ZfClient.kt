package cn.edu.zzy.timetable.net

import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.CourseParser
import cn.edu.zzy.timetable.data.Timetable
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.math.BigInteger
import java.security.KeyFactory
import java.security.interfaces.RSAPublicKey
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher

class ZfException(message: String) : Exception(message)
class ZfAuthException(message: String) : Exception(message)

/**
 * 正方教务（ZFSOFT）客户端。
 *
 * 支持 /jwglxt 前缀与根路径两种部署。登录走 N4 的 RSA 加密流程：
 * 登录页 csrftoken -> 公钥接口 -> RSA/PKCS1 -> Base64 -> 提交。
 * 课表走 kbcx/xskbcx_cxXsKb.html?gnmkdm=N2151。
 */
class ZfClient(rawBaseUrl: String, initialCookie: String? = null) {

    val baseUrl: String = normalizeBaseUrl(rawBaseUrl)
    private val origin = baseUrl.toHttpUrlOrNull()!!
    private val cookieJar = SchoolCookieJar(origin, initialCookie)
    private var prefix: String? = null

    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .followRedirects(true)
        .followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            if (!sameOrigin(origin, chain.request().url)) {
                throw IOException("教务请求离开了配置的 HTTPS 来源")
            }
            chain.proceed(chain.request())
        }
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    data class LoginPage(
        val csrfToken: String,
        val needCaptcha: Boolean,
        val captchaUrl: String,
    )

    val sessionCookie: String
        get() = cookieJar.header()

    /** 打开登录页，探测前缀并读取 csrftoken / 验证码开关。 */
    fun openLoginPage(): LoginPage {
        var lastError = ""
        for (candidate in PREFIX_CANDIDATES) {
            val url = "$baseUrl$candidate/xtgl/login_slogin.html"
            val response = try {
                execute(Request.Builder().url(url).get().build(), referer = null)
            } catch (e: Exception) {
                lastError = e.message.orEmpty()
                continue
            }
            val body = response.body
            if (response.code == 403) {
                lastError = "学校系统拒绝了访问（403）"
                continue
            }
            if (response.code !in 200..399) {
                lastError = "HTTP ${response.code}"
                continue
            }
            if (!body.contains("csrftoken")) continue

            prefix = candidate
            val token = Regex(
                """name=["']csrftoken["'][^>]*value=["']([^"']*)["']""",
                RegexOption.IGNORE_CASE,
            ).find(body)?.groupValues?.get(1)
                ?: Regex(
                    """id=["']csrftoken["'][^>]*value=["']([^"']*)["']""",
                    RegexOption.IGNORE_CASE,
                ).find(body)?.groupValues?.get(1)
                ?: ""

            if (token.isBlank()) {
                throw ZfException("登录页缺少 csrftoken，教务系统版本可能不兼容")
            }

            val hasCaptchaInput = Regex(
                """<input[^>]*(?:name|id)=["']yzm["']""",
                RegexOption.IGNORE_CASE,
            ).containsMatchIn(body)

            return LoginPage(
                csrfToken = token,
                needCaptcha = hasCaptchaInput,
                captchaUrl = "$baseUrl$candidate/kaptcha?time=${System.currentTimeMillis()}",
            )
        }
        throw ZfException(
            if (lastError.isBlank()) "无法打开教务登录页，请检查学校地址或网络"
            else "无法打开教务登录页：$lastError",
        )
    }

    /** 拉取一次验证码图片。 */
    fun loadCaptcha(): ByteArray {
        val p = prefix ?: ""
        val response = execute(
            Request.Builder().url("$baseUrl$p/kaptcha?time=${System.currentTimeMillis()}").get().build(),
            referer = "$baseUrl$p/xtgl/login_slogin.html",
        )
        if (response.code !in 200..299) throw ZfException("验证码加载失败（HTTP ${response.code}）")
        return response.raw
    }

    /**
     * 登录。失败抛 [ZfAuthException]，message 可直接展示给用户。
     */
    fun login(user: String, password: String, captcha: String?, page: LoginPage) {
        if (page.needCaptcha && captcha.isNullOrBlank()) {
            throw ZfAuthException("需要输入验证码")
        }
        val p = prefix ?: ""

        val keyResponse = execute(
            Request.Builder()
                .url("$baseUrl$p/xtgl/login_getPublicKey.html?time=${System.currentTimeMillis()}")
                .get()
                .build(),
            referer = "$baseUrl$p/xtgl/login_slogin.html",
        )
        if (keyResponse.code !in 200..299) {
            throw ZfException("无法获取登录公钥（HTTP ${keyResponse.code}）")
        }
        val keyJson = runCatching { JSONObject(keyResponse.body) }.getOrNull()
            ?: throw ZfException("登录公钥返回格式异常")
        val modulus = keyJson.optString("modulus")
        val exponent = keyJson.optString("exponent")
        if (modulus.isBlank() || exponent.isBlank()) {
            throw ZfException("登录公钥为空，教务系统可能已改版")
        }

        val encryptedPassword = runCatching { rsaEncrypt(password, modulus, exponent) }
            .getOrElse { throw ZfException("密码加密失败：${it.message.orEmpty()}") }

        // 网页中隐藏的 mm 输入框与可见 mm 同名，会提交两次；这里保持同样行为。
        val form = FormBody.Builder()
            .add("csrftoken", page.csrfToken)
            .add("language", "zh_CN")
            .add("yhm", user)
            .add("mm", encryptedPassword)
            .add("mm", encryptedPassword)
            .add("mm2", encryptedPassword)
        if (!captcha.isNullOrBlank()) form.add("yzm", captcha.trim())

        val response = execute(
            Request.Builder()
                .url("$baseUrl$p/xtgl/login_slogin.html")
                .post(form.build())
                .build(),
            referer = "$baseUrl$p/xtgl/login_slogin.html",
        )

        if (response.code !in 200..399) {
            throw ZfException("登录请求失败（HTTP ${response.code}）")
        }
        if (!loginSucceeded(response.finalUrl, response.body)) {
            throw ZfAuthException(extractLoginError(response.body))
        }
    }

    /**
     * 拉取指定学年学期课表。year 是起始年，term 为 3 / 12 / 16。
     * Cookie 失效时抛 [ZfAuthException]。
     */
    fun fetchTimetable(year: Int, term: Int): Timetable {
        val form = FormBody.Builder()
            .add("xnm", year.toString())
            .add("xqm", term.toString())
            .build()

        val candidates = buildList {
            prefix?.let(::add)
            add("")
            add("/jwglxt")
        }.distinct()

        var lastBody = ""
        var lastCode = 0
        for (p in candidates) {
            val response = try {
                execute(
                    Request.Builder()
                        .url("$baseUrl$p/kbcx/xskbcx_cxXsKb.html?gnmkdm=N2151")
                        .post(form)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("Accept", "application/json, text/javascript, */*; q=0.01")
                        .build(),
                    referer = "$baseUrl$p/xtgl/index_initMenu.html?jsdm=xs",
                )
            } catch (_: Exception) {
                continue
            }
            lastBody = response.body
            lastCode = response.code
            if (response.code == 401) throw ZfAuthException("登录状态已过期，请重新认证")
            if (response.code !in 200..299) continue
            if (looksLikeLoginPage(response.body)) {
                throw ZfAuthException("登录状态已过期，请重新登录")
            }
            if (!response.body.trimStart().startsWith("{")) continue

            val root = runCatching { JSONObject(response.body) }.getOrNull() ?: continue
            val courses = parseTimetableCourses(root) ?: continue
            val xsxx = root.optJSONObject("xsxx")
            val studentName = xsxx?.optString("XM")
                ?.takeUnless { it.isBlank() || it == "null" }
                ?: xsxx?.optString("xm").orEmpty()
            prefix = p
            return Timetable(
                courses = courses,
                year = year,
                term = term,
                studentName = studentName,
                updatedAt = System.currentTimeMillis(),
            )
        }

        if (lastBody.trimStart().startsWith("{") || lastBody.isBlank()) {
            throw ZfException("课表接口没有返回数据（HTTP $lastCode），请确认学期或稍后重试")
        }
        throw ZfException("课表接口返回了无法识别的内容，可能学校部署了不同版本")
    }

    private fun looksLikeLoginPage(body: String): Boolean =
        body.contains("login_slogin") || body.contains("csrftoken") || body.contains("用户登录")

    private fun execute(request: Request, referer: String?): HttpResult {
        val builder = request.newBuilder()
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Accept", "text/html,application/json,application/xhtml+xml,*/*;q=0.8")
        if (referer != null) builder.header("Referer", referer)
        val response = client.newCall(builder.build()).execute()
        response.use {
            val raw = it.body?.bytes() ?: ByteArray(0)
            return HttpResult(
                code = it.code,
                body = decodeText(raw),
                raw = raw,
                finalUrl = it.request.url.toString(),
            )
        }
    }

    private fun decodeText(bytes: ByteArray): String {
        val utf8 = String(bytes, Charsets.UTF_8)
        if (!utf8.contains('�')) return utf8
        return runCatching { String(bytes, charset("GB18030")) }.getOrDefault(utf8)
    }

    private fun rsaEncrypt(plain: String, modulusB64: String, exponentB64: String): String {
        val modulus = BigInteger(1, decodeKeyBase64(modulusB64))
        val exponent = BigInteger(1, decodeKeyBase64(exponentB64))
        val publicKey = KeyFactory.getInstance("RSA")
            .generatePublic(RSAPublicKeySpec(modulus, exponent)) as RSAPublicKey
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, publicKey)
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(encrypted)
    }

    private fun decodeKeyBase64(value: String): ByteArray {
        val cleaned = value.replace(Regex("""\s+"""), "")
        val decoded = Base64.getDecoder().decode(cleaned)
        val asText = runCatching { String(decoded, Charsets.UTF_8) }.getOrNull()
        if (asText != null && asText.length >= 2 &&
            asText.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
        ) {
            return asText.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        }
        return decoded
    }

    private data class HttpResult(
        val code: Int,
        val body: String,
        val raw: ByteArray,
        val finalUrl: String,
    )

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

        private val PREFIX_CANDIDATES = listOf("/jwglxt", "")

        fun normalizeBaseUrl(raw: String): String {
            var text = raw.trim()
            if (text.isBlank()) throw ZfException("教务系统地址不能为空")
            if (!text.startsWith("http://", ignoreCase = true) &&
                !text.startsWith("https://", ignoreCase = true)
            ) {
                text = "https://$text"
            }
            val url = text.toHttpUrlOrNull() ?: throw ZfException("教务系统地址格式不正确")
            if (!url.isHttps || url.username.isNotEmpty() || url.password.isNotEmpty()) {
                throw ZfException("教务系统地址必须使用 HTTPS，且不能包含登录信息")
            }
            return url.newBuilder()
                .encodedPath("/")
                .query(null)
                .fragment(null)
                .build()
                .toString()
                .trimEnd('/')
        }
    }
}

internal fun parseTimetableCourses(root: JSONObject): List<Course>? {
    val courses = root.optJSONArray("kbList") ?: return null
    return (0 until courses.length()).map { index ->
        val record = courses.optJSONObject(index) ?: return null
        CourseParser.fromJson(record) ?: return null
    }
}

internal fun loginSucceeded(finalUrl: String, body: String): Boolean {
    if (body.contains("login_slogin") || body.contains("csrftoken")) return false
    if (finalUrl.contains("index_initMenu") || finalUrl.contains("xtgl/index")) return true
    if (body.contains("index_initMenu") || body.contains("initMenu")) return true
    return false
}

internal fun extractLoginError(body: String): String {
    val patterns = listOf(
        """id=["']tips["'][^>]*>(.*?)</div>""",
        """class=["'][^"']*(?:bg_danger|sl_danger|tips)[^"']*["'][^>]*>(.*?)</div>""",
        """"message"\s*:\s*"([^"]+)"""",
        """"msg"\s*:\s*"([^"]+)"""",
    )
    for (pattern in patterns) {
        val text = Regex(pattern, setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(body)?.groupValues?.get(1)
            ?.replace(Regex("<[^>]+>"), "")
            ?.trim()
        if (!text.isNullOrBlank() && text.length < 160) return text
    }
    return "登录未通过，请检查学号和密码。若密码正确仍失败，可能学校启用了统一认证或额外验证。"
}

private fun sameOrigin(expected: HttpUrl, actual: HttpUrl): Boolean =
    expected.scheme == actual.scheme && expected.host == actual.host && expected.port == actual.port

internal class SchoolCookieJar(private val origin: HttpUrl, initialCookie: String?) : CookieJar {
    private val store = mutableListOf<Cookie>()

    init {
        // Legacy name=value snapshots lack security attributes and require reauthentication.
        val snapshot = runCatching { JSONArray(initialCookie.orEmpty()) }.getOrNull()
        if (snapshot != null) {
            saveFromResponse(origin, (0 until snapshot.length()).mapNotNull { index ->
                Cookie.parse(origin, snapshot.optString(index))
            })
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (!sameOrigin(origin, url)) return
        synchronized(store) {
            val now = System.currentTimeMillis()
            store.removeAll { it.expiresAt <= now }
            cookies.forEach { cookie ->
                store.removeAll {
                    it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path
                }
                if (cookie.expiresAt > now && cookie.value != "deleted") store.add(cookie)
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (!sameOrigin(origin, url)) return emptyList()
        return synchronized(store) {
            val now = System.currentTimeMillis()
            store.filter { it.expiresAt > now && it.matches(url) }.sortedByDescending { it.path.length }
        }
    }

    fun header(): String = synchronized(store) {
        JSONArray(store.filter { it.expiresAt > System.currentTimeMillis() }.map(Cookie::toString))
            .takeIf { it.length() > 0 }?.toString().orEmpty()
    }
}