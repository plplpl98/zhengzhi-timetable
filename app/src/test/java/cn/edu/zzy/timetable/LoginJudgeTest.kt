package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.net.extractLoginError
import cn.edu.zzy.timetable.net.loginSucceeded
import cn.edu.zzy.timetable.net.parseTimetableCourses
import cn.edu.zzy.timetable.net.SchoolCookieJar
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginJudgeTest {

    @Test
    fun `generic page does not establish a session`() {
        assertFalse(loginSucceeded("https://school.example/portal", "<html>Unavailable</html>"))
    }

    @Test
    fun `requires an explicitly valid course list`() {
        assertNull(parseTimetableCourses(JSONObject("""{"xsxx":{}}""")))
        assertNull(parseTimetableCourses(JSONObject("""{"kbList":{}}""")))
        assertNull(parseTimetableCourses(JSONObject("""{"kbList":[null]}""")))
        assertEquals(emptyList<Any>(), parseTimetableCourses(JSONObject("""{"kbList":[]}""")))
    }

    @Test
    fun `persisted session keeps its origin and path constraints`() {
        val origin = "https://school.example/".toHttpUrl()
        val scopedUrl = origin.newBuilder().encodedPath("/academic/list").build()
        val cookie = requireNotNull(Cookie.parse(origin, "SID=session; Path=/academic; Secure; HttpOnly"))
        val original = SchoolCookieJar(origin, null)
        original.saveFromResponse(origin, listOf(cookie))
        val restored = SchoolCookieJar(origin, original.header())
        assertEquals(listOf(cookie), restored.loadForRequest(scopedUrl))
        assertTrue(restored.loadForRequest(origin).isEmpty())
        assertTrue(restored.loadForRequest(scopedUrl.newBuilder().scheme("http").build()).isEmpty())
        assertTrue(restored.loadForRequest(scopedUrl.newBuilder().port(8443).build()).isEmpty())
        assertTrue(SchoolCookieJar(origin, "SID=legacy").loadForRequest(scopedUrl).isEmpty())
    }

    @Test
    fun `redirect to init menu is success`() {
        assertTrue(
            loginSucceeded(
                "https://jw.example.edu.cn/jwglxt/xtgl/index_initMenu.html?jsdm=xs",
                "<html></html>",
            ),
        )
    }

    @Test
    fun `staying on login page is failure`() {
        assertFalse(
            loginSucceeded(
                "https://jw.example.edu.cn/jwglxt/xtgl/login_slogin.html",
                """<form><input name="csrftoken" value="x"></form>""",
            ),
        )
    }

    @Test
    fun `body with init menu is success`() {
        assertTrue(loginSucceeded("", "<script>location='index_initMenu.html'</script>"))
    }

    @Test
    fun `extracts error tips`() {
        assertEquals(
            "用户名或密码不正确，请重新输入！",
            extractLoginError("""<div id="tips">用户名或密码不正确，请重新输入！</div>"""),
        )
    }

    @Test
    fun `extracts error from json`() {
        assertEquals(
            "账号已被锁定",
            extractLoginError("""{"status":"0","message":"账号已被锁定"}"""),
        )
    }
}