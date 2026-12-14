package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.net.UpdateChecker
import cn.edu.zzy.timetable.net.UpdateResult
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.runBlocking
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets

class UpdateCheckerTest {

    private fun parse(json: String, code: Long = 17, name: String = "1.2", abi: String = "arm64-v8a") =
        UpdateChecker.parse(JSONObject(json), code, name, abi)

    @Test
    fun customManifestPicksAbiDownload() {
        val json = """
            {
              "versionCode": 18,
              "versionName": "1.2.1",
              "downloadUrlArm64": "https://cdn.example/arm64.apk",
              "downloadUrlArm32": "https://cdn.example/arm32.apk",
              "releaseNotes": "修复检查更新"
            }
        """.trimIndent()
        val result = parse(json)
        assertTrue(result is UpdateResult.Available)
        val info = (result as UpdateResult.Available).info
        assertEquals(18L, info.latestVersionCode)
        assertEquals("1.2.1", info.latestVersionName)
        assertEquals("https://cdn.example/arm64.apk", info.downloadUrl)
        assertEquals("修复检查更新", info.releaseNotes)
    }

    @Test
    fun customManifestUsesArm32For32BitDevice() {
        val json = """
            {
              "versionCode": 18,
              "downloadUrlArm64": "https://cdn.example/arm64.apk",
              "downloadUrlArm32": "https://cdn.example/arm32.apk"
            }
        """.trimIndent()
        val result = parse(json, abi = "armeabi-v7a") as UpdateResult.Available
        assertEquals("https://cdn.example/arm32.apk", result.info.downloadUrl)
    }

    @Test
    fun sameVersionIsUpToDate() {
        val json = """{"versionCode":17,"versionName":"1.2"}"""
        assertTrue(parse(json) is UpdateResult.UpToDate)
    }

    @Test
    fun missingVersionCodeFails() {
        assertTrue(parse("""{"downloadUrl":"https://example/app.apk"}""") is UpdateResult.Failed)
    }

    @Test
    fun githubReleaseComparesSemver() {
        val json = """
            {
              "tag_name": "v1.3",
              "body": "新功能",
              "assets": [
                {"name": "app-armeabi-v7a-release.apk", "browser_download_url": "https://example/32.apk"},
                {"name": "app-arm64-v8a-release.apk", "browser_download_url": "https://example/64.apk"}
              ]
            }
        """.trimIndent()
        val result = parse(json) as UpdateResult.Available
        assertEquals("1.3", result.info.latestVersionName)
        assertEquals("https://example/64.apk", result.info.downloadUrl)
    }

    @Test
    fun githubReleaseForCurrentVersionIsUpToDate() {
        val json = """{"tag_name":"v1.2","assets":[]}"""
        assertTrue(parse(json) is UpdateResult.UpToDate)
    }

    @Test
    fun semverComparisonHandlesMissingParts() {
        assertTrue(UpdateChecker.compareSemver(UpdateChecker.parseSemver("1.2.1")!!, UpdateChecker.parseSemver("1.2")!!) > 0)
        assertEquals(0, UpdateChecker.compareSemver(UpdateChecker.parseSemver("1.2")!!, UpdateChecker.parseSemver("1.2.0")!!))
    }

    @Test
    fun mirrorSwitchesBetweenRawAndCdn() {
        assertEquals(
            "https://cdn.jsdelivr.net/gh/owner/repo@main/update.json",
            UpdateChecker.mirrorFor("https://raw.githubusercontent.com/owner/repo/main/update.json"),
        )
        assertEquals(
            "https://raw.githubusercontent.com/owner/repo/main/update.json",
            UpdateChecker.mirrorFor("https://cdn.jsdelivr.net/gh/owner/repo@main/update.json"),
        )
        assertNull(UpdateChecker.mirrorFor("https://example.com/update.json"))
    }

    @Test
    fun httpErrorIsReportedWithHint() = runBlocking {
        withServer(status = 404, body = "not found") { url ->
            val result = UpdateChecker.check(url, "arm64-v8a")
            assertTrue(result is UpdateResult.Failed)
            assertTrue((result as UpdateResult.Failed).message.contains("404"))
        }
    }

    @Test
    fun httpManifestIsParsedEndToEnd() = runBlocking {
        val body = """
            {"versionCode":999,"versionName":"9.9","downloadUrlArm64":"https://cdn.example/a.apk"}
        """.trimIndent()
        withServer(status = 200, body = body) { url ->
            val result = UpdateChecker.check(url, "arm64-v8a") as UpdateResult.Available
            assertEquals(999L, result.info.latestVersionCode)
            assertEquals("https://cdn.example/a.apk", result.info.downloadUrl)
        }
    }

    private suspend fun withServer(status: Int, body: String, block: suspend (String) -> Unit) {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { socket ->
            val port = socket.localPort
            val worker = Thread {
                runCatching {
                    socket.accept().use { client ->
                        val reader = client.getInputStream().bufferedReader()
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        val bytes = body.toByteArray(StandardCharsets.UTF_8)
                        val head = "HTTP/1.1 $status ${if (status == 200) "OK" else "Error"}\r\n" +
                            "Content-Type: application/json\r\n" +
                            "Content-Length: ${bytes.size}\r\n" +
                            "Connection: close\r\n\r\n"
                        client.getOutputStream().apply {
                            write(head.toByteArray(StandardCharsets.US_ASCII))
                            write(bytes)
                            flush()
                        }
                    }
                }
            }
            worker.isDaemon = true
            worker.start()
            try {
                block("http://127.0.0.1:$port/update.json")
            } finally {
                worker.join(5000)
            }
        }
    }
}