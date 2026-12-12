package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.ilife.DeviceIdParser
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceIdParserTest {

    @Test
    fun keepsPlainDeviceId() {
        assertEquals("862312345678901", DeviceIdParser.normalize("862312345678901"))
        assertEquals("862312345678901", DeviceIdParser.normalize("  862312345678901\n"))
    }

    @Test
    fun readsDidQueryParameter() {
        assertEquals(
            "862312345678901",
            DeviceIdParser.normalize("https://i.ilife798.com/h5/device?did=862312345678901&x=1"),
        )
        assertEquals(
            "862312345678901",
            DeviceIdParser.normalize("https://example.com/qr?deviceId=862312345678901"),
        )
    }

    @Test
    fun readsDeviceIdFromUrlPath() {
        assertEquals(
            "862312345678901",
            DeviceIdParser.normalize("https://hnkzy.com/device/862312345678901"),
        )
        assertEquals(
            "862312345678901",
            DeviceIdParser.normalize("ilife://bind/862312345678901"),
        )
    }

    @Test
    fun decodesEscapedContent() {
        assertEquals(
            "862312345678901",
            DeviceIdParser.normalize("https%3A%2F%2Fi.ilife798.com%2Fdevice%3Fdid%3D862312345678901"),
        )
    }

    @Test
    fun ignoresBlankInput() {
        assertEquals("", DeviceIdParser.normalize(""))
        assertEquals("", DeviceIdParser.normalize("   "))
    }
}