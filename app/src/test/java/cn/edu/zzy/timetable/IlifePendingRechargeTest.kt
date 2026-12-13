package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.ilife.IlifePendingRecharge
import cn.edu.zzy.timetable.data.ilife.ilifePendingRechargeKey
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IlifePendingRechargeTest {
    @Test
    fun restoreOnlyOrderIdAndAmount() {
        val pending = IlifePendingRecharge("order-123", 12.5)
        val encoded = pending.toJson()
        assertEquals(setOf("orderId", "amount"), JSONObject(encoded).keySet())
        assertEquals(pending, IlifePendingRecharge.fromJson(encoded))
    }

    @Test
    fun rejectMalformedRecords() {
        assertNull(IlifePendingRecharge.fromJson("{}"))
        assertNull(IlifePendingRecharge.fromJson("""{"orderId":"","amount":12.5}"""))
        assertNull(IlifePendingRecharge.fromJson("""{"orderId":"order-123","amount":0}"""))
    }

    @Test
    fun storageKeyUsesVerifiedPhone() {
        assertEquals(ilifePendingRechargeKey("13800000000"), ilifePendingRechargeKey(" 13800000000 "))
        assertNotEquals(ilifePendingRechargeKey("13800000000"), ilifePendingRechargeKey("13800000001"))
        assertNull(ilifePendingRechargeKey(""))
        assertNull(ilifePendingRechargeKey("invalid"))
    }
}
