package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.ui.components.glassTabPosition
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassNavigationBarTest {
    @Test
    fun glassIndicatorTracksBetweenCentersAndClampsAtEdges() {
        assertEquals(0f, glassTabPosition(-40f, 300f, 3), 0f)
        assertEquals(0.5f, glassTabPosition(100f, 300f, 3), 0.0001f)
        assertEquals(1f, glassTabPosition(150f, 300f, 3), 0f)
        assertEquals(2f, glassTabPosition(330f, 300f, 3), 0f)
    }

    @Test
    fun releasingWithinEachSlotSelectsThatTab() {
        for (index in 0..2) {
            for (offset in listOf(1f, 49f, 99f)) {
                assertEquals(index, glassTabPosition(index * 100f + offset, 300f, 3).roundToInt())
            }
        }
    }
}
