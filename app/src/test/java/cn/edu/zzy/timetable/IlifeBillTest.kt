package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.ilife.IlifeClient
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class IlifeBillTest {
    private val client = IlifeClient()

    @Test
    fun `bill category controls the displayed sign instead of payment or direction`() {
        val data = JSONArray(
            """[
                {"id":"recharge", "cata":1, "dir":1, "payment":25},
                {"id":"consume", "cata":6, "dir":2, "payment":2.5},
                {"id":"signed-consume", "cata":6, "payment":-1.25},
                {"id":"legacy-credit", "direction":2, "payment":-0.5}
            ]""",
        )

        val bills = client.parseBills(data)
        assertEquals(listOf(true, false, false, true), bills.map { it.isCredit })
        assertEquals(listOf("+25.00", "-2.50", "-1.25", "+0.50"), bills.map { it.amountText(Locale.US) })
    }

    @Test
    fun `bills sort by displayed time after normalizing seconds and milliseconds`() {
        val data = JSONObject(
            """{"records":[
                {"id":"older", "utime":1700000001000},
                {"id":"missing"},
                {"id":"newest", "utime":"1700000004", "ctime":1700000000000},
                {"id":"fallback", "utime":0, "ctime":1700000003000},
                {"id":"same-time", "time":1700000003}
            ]}""",
        )

        val bills = client.parseBills(data)
        assertEquals(listOf("newest", "fallback", "same-time", "older", "missing"), bills.map { it.id })
        assertEquals(listOf(1700000004000L, 1700000003000L, 1700000003000L, 1700000001000L, 0L), bills.map { it.time })
    }
}
