package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.net.UpdateInstaller
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateInstallerTest {
    private val path = "/plplpl98/zhengzhi-timetable/releases/download/v1.3/zzy-timetable-1.3-arm64-v8a-release.apk"

    @Test
    fun acceptsOfficialHttpsReleaseAsset() {
        assertTrue(UpdateInstaller.isOfficialApk("https://github.com$path"))
    }

    @Test
    fun onlyOfficialReleaseApksUseTheInAppInstaller() {
        listOf(
            "http://github.com$path",
            "https://github.com.example.org$path",
            "https://someone@github.com$path",
            "https://github.com:444$path",
            "https://github.com${path.replace("plplpl98", "different-owner")}",
            "https://github.com/plplpl98/zhengzhi-timetable/releases/tag/v1.3",
            "https://github.com${path.removeSuffix(".apk")}.zip",
        ).forEach { assertFalse(it, UpdateInstaller.isOfficialApk(it)) }
    }
}
