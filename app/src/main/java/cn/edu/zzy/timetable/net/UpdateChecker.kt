package cn.edu.zzy.timetable.net

import android.os.Build
import android.os.Process
import cn.edu.zzy.timetable.BuildConfig
import cn.edu.zzy.timetable.data.UpdateInfo
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface UpdateResult {
    data object UpToDate : UpdateResult
    data class Available(val info: UpdateInfo) : UpdateResult
    data class Failed(val message: String) : UpdateResult
}

/**
 * 读取发布清单。支持两种 JSON：
 * 1. 自定义清单：versionCode / versionName / downloadUrl / releaseNotes / force
 * 2. GitHub Release API：tag_name / body / html_url / assets[]
 *
 * 清单地址默认由构建脚本注入（GITHUB_REPO → GitHub Release API），打包时无需手工配置。
 * 仓库是公开的，匿名请求即可读取最新 release；私有仓库会返回 404，此时改用自建清单。
 */
object UpdateChecker {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun check(url: String, deviceAbi: String = deviceAbiOf()): UpdateResult {
        val primaryUrl = url.ifBlank { manifestUrl() }
        if (primaryUrl.isBlank()) {
            return UpdateResult.Failed("未配置更新源")
        }
        val primary = checkOnce(primaryUrl, deviceAbi)
        val mirror = if (primary is UpdateResult.Failed) mirrorFor(primaryUrl) else null
        if (mirror == null) return primary
        val fallback = checkOnce(mirror, deviceAbi)
        return if (fallback is UpdateResult.Failed) primary else fallback
    }

    /** 当前生效的清单地址：优先构建注入值，缺失时按仓库推导 Release API。 */
    fun manifestUrl(): String {
        val configured = BuildConfig.UPDATE_MANIFEST_URL.trim()
        if (configured.isNotBlank()) return configured
        return releasesApi(BuildConfig.GITHUB_REPO)
    }

    /** `owner/repo` → `https://api.github.com/repos/owner/repo/releases/latest`。 */
    internal fun releasesApi(repo: String): String {
        val cleaned = repo.trim().removePrefix("https://github.com/").removeSuffix(".git").trim('/')
        if (cleaned.count { it == '/' } != 1) return ""
        return "https://api.github.com/repos/$cleaned/releases/latest"
    }

    /** 主源与镜像使用同一份清单，网络受限时自动切换。 */
    internal fun mirrorFor(url: String): String? {
        val raw = Regex("""^https://raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/(.+)$""")
        val cdn = Regex("""^https://cdn\.jsdelivr\.net/gh/([^/]+)/([^/@]+)@([^/]+)/(.+)$""")
        raw.find(url)?.let { match ->
            val (owner, repo, branch, path) = match.destructured
            return "https://cdn.jsdelivr.net/gh/$owner/$repo@$branch/$path"
        }
        cdn.find(url)?.let { match ->
            val (owner, repo, branch, path) = match.destructured
            return "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
        }
        return null
    }

    private suspend fun checkOnce(url: String, deviceAbi: String): UpdateResult {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "ZzyTimetable/${BuildConfig.VERSION_NAME}")
                .header("Accept", "application/vnd.github+json, application/json, */*")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return UpdateResult.Failed(
                        when (response.code) {
                            404 -> "更新源不可访问（HTTP 404），请确认清单地址公开有效"
                            403 -> "更新源拒绝访问（HTTP 403），可能是请求过于频繁"
                            else -> "检查更新失败：HTTP ${response.code}"
                        },
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return UpdateResult.Failed("更新清单为空")
                }
                val json = runCatching { JSONObject(body) }.getOrElse {
                    return UpdateResult.Failed("更新清单格式不正确")
                }
                parse(json, BuildConfig.VERSION_CODE.toLong(), BuildConfig.VERSION_NAME, deviceAbi)
            }
        } catch (e: Exception) {
            UpdateResult.Failed("检查更新失败：${e.message ?: "网络不可用"}")
        }
    }

    internal fun parse(
        json: JSONObject,
        currentCode: Long,
        currentName: String,
        deviceAbi: String,
    ): UpdateResult {
        val customCode = json.optLong("versionCode", 0L)
        val customName = json.optString("versionName").trim()
        val isGitHub = customCode <= 0 && json.has("tag_name")

        val latestCode: Long
        val latestName: String
        val notes: String
        val downloadUrl: String

        if (isGitHub) {
            val tag = json.optString("tag_name").ifBlank { json.optString("name") }
            latestName = tag.removePrefix("v").removePrefix("V")
            val remoteSemver = parseSemver(latestName)
            if (remoteSemver == null) return UpdateResult.Failed("无法识别更新版本号：$latestName")
            if (compareSemver(remoteSemver, parseSemver(currentName) ?: intArrayOf(0, 0, 0)) <= 0) {
                return UpdateResult.UpToDate
            }
            latestCode = currentCode + 1
            notes = json.optString("body").ifBlank { json.optString("name") }
            downloadUrl = pickAssetUrl(json.optJSONArray("assets"), deviceAbi)
                ?: json.optString("html_url")
        } else {
            if (customCode <= 0) return UpdateResult.Failed("更新清单缺少 versionCode")
            latestCode = customCode
            latestName = customName.ifBlank { "版本 $latestCode" }
            notes = json.optString("releaseNotes").ifBlank { json.optString("notes") }
            downloadUrl = abiSpecificUrl(json, deviceAbi).ifBlank {
                json.optString("downloadUrl").ifBlank {
                    json.optString("apkUrl").ifBlank { json.optString("html_url") }
                }
            }
        }

        if (latestCode <= currentCode) {
            return UpdateResult.UpToDate
        }
        if (downloadUrl.isBlank()) {
            return UpdateResult.Failed("发现新版本，但更新清单没有下载地址")
        }
        return UpdateResult.Available(
            UpdateInfo(
                latestVersionCode = latestCode,
                latestVersionName = latestName,
                downloadUrl = downloadUrl,
                releaseNotes = notes.trim(),
                force = json.optBoolean("force", false),
            ),
        )
    }

    private fun pickAssetUrl(assets: JSONArray?, deviceAbi: String): String? {
        if (assets == null) return null
        val apks = (0 until assets.length())
            .mapNotNull { assets.optJSONObject(it) }
            .filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) return null
        val match = apks.firstOrNull { deviceAbi.isNotBlank() && it.optString("name").contains(deviceAbi, ignoreCase = true) }
        return (match ?: apks.firstOrNull())
            ?.optString("browser_download_url")
            ?.takeIf { it.isNotBlank() }
    }

    private fun deviceAbiOf(): String {
        if (Build.SUPPORTED_ABIS.any { it.startsWith("x86") || it.startsWith("mips") }) return ""
        return if (Process.is64Bit()) "arm64-v8a" else "armeabi-v7a"
    }

    private fun abiSpecificUrl(json: JSONObject, deviceAbi: String): String {
        return when (deviceAbi) {
            "arm64-v8a" -> json.optString("downloadUrlArm64").ifBlank {
                json.optString("downloadUrlArm64V8a")
            }

            "armeabi-v7a" -> json.optString("downloadUrlArm32").ifBlank {
                json.optString("downloadUrlArmeabiV7a")
            }

            else -> ""
        }
    }

    internal fun parseSemver(value: String): IntArray? {
        val numbers = Regex("""\d+""").findAll(value).map { it.value.toIntOrNull() ?: 0 }.take(3).toList()
        if (numbers.isEmpty()) return null
        return IntArray(3) { index -> numbers.getOrElse(index) { 0 } }
    }

    internal fun compareSemver(a: IntArray, b: IntArray): Int {
        for (i in 0..2) {
            if (a[i] != b[i]) return a[i].compareTo(b[i])
        }
        return 0
    }
}
