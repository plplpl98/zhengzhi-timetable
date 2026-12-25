package cn.edu.zzy.timetable.net

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import cn.edu.zzy.timetable.BuildConfig
import cn.edu.zzy.timetable.data.UpdateInfo
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal object UpdateInstaller {
    private const val maxBytes = 100L * 1024 * 1024
    private const val mime = "application/vnd.android.package-archive"

    /** 只信任本仓库 Release 的 APK 直链，仓库名由构建注入，换仓库不需要改代码。 */
    private val releasePath: Regex
        get() = Regex("/" + Regex.escape(BuildConfig.GITHUB_REPO.trim('/')) + "/releases/download/[^/]+/[^/]+\\.apk")

    fun isOfficialApk(address: String): Boolean = runCatching {
        val url = URL(address)
        url.protocol == "https" && url.host == "github.com" && url.userInfo == null &&
            (url.port == -1 || url.port == 443) && releasePath.matches(url.path)
    }.getOrDefault(false)

    suspend fun prepare(context: Context, info: UpdateInfo, progress: (Int?) -> Unit): Intent {
        require(isOfficialApk(info.downloadUrl))
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val apk = File(directory, "update.apk")
        apk.delete()
        val temporary = File(directory, "staging.apk")
        try {
            download(URL(info.downloadUrl), temporary, progress)
            verify(context, temporary, info.latestVersionCode)
            check(temporary.renameTo(apk))
        } finally {
            temporary.delete()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private suspend fun download(initial: URL, file: File, progress: (Int?) -> Unit) {
        var url = initial
        repeat(5) {
            currentCoroutineContext().ensureActive()
            val connection = url.openConnection() as HttpsURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 15_000
                connection.readTimeout = 20_000
                when (connection.responseCode) {
                    301, 302, 303, 307, 308 -> {
                        url = URL(url, checkNotNull(connection.getHeaderField("Location")))
                        check(url.protocol == "https" && url.userInfo == null &&
                            (url.port == -1 || url.port == 443) &&
                            url.host in setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com"))
                    }
                    200 -> {
                        val length = connection.contentLengthLong
                        check(length <= maxBytes)
                        connection.inputStream.use { input ->
                            file.outputStream().use { output ->
                                var total = 0L
                                var last = -1
                                val buffer = ByteArray(32 * 1024)
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    total += read
                                    check(total <= maxBytes)
                                    output.write(buffer, 0, read)
                                    if (length > 0) {
                                        val percent = (total * 100 / length).toInt().coerceAtMost(100)
                                        if (last != percent) progress(percent)
                                        last = percent
                                    }
                                }
                                check(total > 0 && (length < 0 || total == length))
                            }
                        }
                        return
                    }
                    else -> error("Unexpected download response")
                }
            } finally {
                connection.disconnect()
            }
        }
        error("Too many redirects")
    }

    @Suppress("DEPRECATION")
    private fun verify(context: Context, file: File, version: Long) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val candidate = checkNotNull(pm.getPackageArchiveInfo(file.absolutePath, flags))
        val installed = pm.getPackageInfo(context.packageName, flags)
        check(candidate.packageName == context.packageName)
        val code = PackageInfoCompat.getLongVersionCode(candidate)
        check(code >= version && code > PackageInfoCompat.getLongVersionCode(installed))
        val incoming = if (Build.VERSION.SDK_INT >= 28) candidate.signingInfo?.apkContentsSigners else candidate.signatures
        val current = if (Build.VERSION.SDK_INT >= 28) installed.signingInfo?.apkContentsSigners else installed.signatures
        check(!incoming.isNullOrEmpty() && !current.isNullOrEmpty() && incoming.toSet() == current.toSet())
    }
}
