package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.net.UpdateChecker
import cn.edu.zzy.timetable.net.UpdateInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateInstallerTest {
    private val path = "/plplpl98/zhengzhi-timetable/releases/download/v1.0/zzy-timetable-1.0-arm64-v8a-release.apk"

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
            "https://github.com/plplpl98/zhengzhi-timetable/releases/tag/v1.0",
            "https://github.com${path.removeSuffix(".apk")}.zip",
        ).forEach { assertFalse(it, UpdateInstaller.isOfficialApk(it)) }
    }

    @Test
    fun buildsReleaseApiFromRepositorySlug() {
        assertEquals(
            "https://api.github.com/repos/plplpl98/zhengzhi-timetable/releases/latest",
            UpdateChecker.releasesApi("plplpl98/zhengzhi-timetable"),
        )
        assertEquals(
            "https://api.github.com/repos/plplpl98/zhengzhi-timetable/releases/latest",
            UpdateChecker.releasesApi("https://github.com/plplpl98/zhengzhi-timetable.git"),
        )
        assertEquals("", UpdateChecker.releasesApi("not-a-slug"))
    }

    @Test
    fun manifestUrlIsNeverBlankForShippedBuild() {
        assertTrue(UpdateChecker.manifestUrl().startsWith("https://"))
    }
}