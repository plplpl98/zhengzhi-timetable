package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.ilife.IlifeActiveDevice
import cn.edu.zzy.timetable.data.ilife.ilifeActiveDeviceKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IlifeActiveDeviceTest {
    private val active = IlifeActiveDevice("device-a", "Shower")

    @Test
    fun onlyAcknowledgedStopForMatchingDeviceClearsRecord() {
        assertEquals(active, active.afterCommand("device-a", start = false, acknowledged = false))
        assertEquals(active, active.afterCommand("device-b", start = false, acknowledged = true))
        assertEquals(active, active.afterCommand("device-a", start = true, acknowledged = true))
        assertNull(active.afterCommand("device-a", start = false, acknowledged = true))
    }

    @Test
    fun storageIsAccountScopedWithNoAnonymousFallback() {
        val account = "13800000000"
        assertEquals(ilifeActiveDeviceKey(account), ilifeActiveDeviceKey(" $account "))
        assertNotEquals(ilifeActiveDeviceKey(account), ilifeActiveDeviceKey("13800000001"))
        assertNull(ilifeActiveDeviceKey(""))
        assertNull(ilifeActiveDeviceKey("invalid"))
    }
}
