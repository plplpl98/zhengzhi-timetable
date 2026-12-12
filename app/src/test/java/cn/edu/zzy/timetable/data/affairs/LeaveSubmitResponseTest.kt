package cn.edu.zzy.timetable.data.affairs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaveSubmitResponseTest {
    @Test
    fun confirmsExplicitPortalResult() {
        for (flag in listOf("true", "1")) {
            val result = parseLeaveSubmitResponse("""{"result":$flag}""")
            assertEquals(true, result.ok)
            assertTrue(result.message.contains("已提交"))
        }
    }

    @Test
    fun preservesExplicitRejectionAndItsPlatformMessage() {
        for (flag in listOf("false", "0")) {
            val result = parseLeaveSubmitResponse("""{"result":$flag,"message":"申请时间有冲突"}""")
            assertEquals(false, result.ok)
            assertEquals("申请时间有冲突", result.message)
        }
    }

    @Test
    fun treatsUnrecognizedResponsesAsUnconfirmed() {
        for (raw in listOf(
            "", "1", "true", "<p>操作成功</p>",
            """{"success":true}""", """{"error":"权限不足"}""",
            """{"result":null,"msg":"操作成功"}""", """{"result":"false"}""",
            """{"result":2}""", """{"result":true} trailing""",
            """{"result":true""",
        )) {
            val result = parseLeaveSubmitResponse(raw)
            assertNull(raw, result.ok)
            assertFalse(raw, result.message.contains("已提交"))
            assertTrue(raw, result.message.contains("核对"))
        }
    }
}
