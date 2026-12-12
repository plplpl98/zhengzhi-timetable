package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.net.extractLoginError
import cn.edu.zzy.timetable.net.loginSucceeded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginJudgeTest {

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