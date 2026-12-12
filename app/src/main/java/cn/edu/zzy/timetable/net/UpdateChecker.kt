package cn.edu.zzy.timetable.net

import android.os.Build
import android.os.Process
import cn.edu.zzy.timetable.BuildConfig
import cn.edu.zzy.timetable.data.UpdateInfo
import okhttp3.OkHttpClient
import okhttp3.Request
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
 * 更新清单地址在构建时通过 UPDATE_MANIFEST_URL 注入。
 */
object UpdateChecker {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun check(url: String): UpdateResult {
        if (url.isBlank()) {
            return UpdateResult.Failed("未配置更新源。请在构建时设置 UPDATE_MANIFEST_URL。")
        }
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "ZzyTimetable/${BuildConfig.VERSION_NAME}")
                .header("Accept", "application/vnd.github+json, application/json, */*")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return UpdateResult.Failed("检查更新失败：HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return UpdateResult.Failed("更新清单为空")
                }
                val json = runCatching { JSONObject(body) }.getOrElse {
                    return UpdateResult.Failed("更新清单格式不正确")
                }
                parse(json)
            }
        } catch (e: Exception) {
            UpdateResult.Failed("检查更新失败：${e.message ?: "网络不可用"}")
        }
    }

    private fun parse(json: JSONObject): UpdateResult {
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
            val localSemver = parseSemver(BuildConfig.VERSION_NAME)
            if (remoteSemver == null) return UpdateResult.Failed("无法识别更新版本号：$latestName")
            if (compareSemver(remoteSemver, localSemver ?: intArrayOf(0, 0, 0)) <= 0) {
                return UpdateResult.UpToDate
            }
            latestCode = BuildConfig.VERSION_CODE.toLong() + 1
            notes = json.optString("body").ifBlank { json.optString("name") }
            downloadUrl = json.optJSONArray("assets")
                ?.let { assets ->
                    val apks = (0 until assets.length())
                        .mapNotNull { assets.optJSONObject(it) }
                        .filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
                    val abi = deviceAbi()
                    apks.firstOrNull { it.optString("name").contains(abi, ignoreCase = true) }
                        ?: apks.firstOrNull()
                }
                ?.optString("browser_download_url")
                ?.takeIf { it.isNotBlank() }
                ?: json.optString("html_url")
        } else {
            if (customCode <= 0) return UpdateResult.Failed("更新清单缺少 versionCode")
            latestCode = customCode
            latestName = customName.ifBlank { "版本 $latestCode" }
            notes = json.optString("releaseNotes").ifBlank { json.optString("notes") }
            downloadUrl = abiSpecificUrl(json).ifBlank {
                json.optString("downloadUrl").ifBlank {
                    json.optString("apkUrl").ifBlank { json.optString("html_url") }
                }
            }
        }

        if (latestCode <= BuildConfig.VERSION_CODE.toLong()) {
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

    private fun deviceAbi(): String {
        if (Build.SUPPORTED_ABIS.any { it.startsWith("x86") || it.startsWith("mips") }) return ""
        return if (Process.is64Bit()) "arm64-v8a" else "armeabi-v7a"
    }

    private fun abiSpecificUrl(json: JSONObject): String {
        return when (deviceAbi()) {
            "arm64-v8a" -> json.optString("downloadUrlArm64").ifBlank {
                json.optString("downloadUrlArm64V8a")
            }

            "armeabi-v7a" -> json.optString("downloadUrlArm32").ifBlank {
                json.optString("downloadUrlArmeabiV7a")
            }

            else -> ""
        }
    }

    private fun parseSemver(value: String): IntArray? {
        val numbers = Regex("""\d+""").findAll(value).map { it.value.toIntOrNull() ?: 0 }.take(3).toList()
        if (numbers.isEmpty()) return null
        return IntArray(3) { index -> numbers.getOrElse(index) { 0 } }
    }

    private fun compareSemver(a: IntArray, b: IntArray): Int {
        for (i in 0..2) {
            if (a[i] != b[i]) return a[i].compareTo(b[i])
        }
        return 0
    }
}