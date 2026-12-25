package cn.edu.zzy.timetable

import org.junit.Assert.assertEquals
import org.junit.Test

class MainNavigationTest {
    @Test fun primaryDestinationsHaveStableOrder() {
        assertEquals(listOf("课程表", "日程", "统计", "我的"), tabs.map { it.label })
    }

    @Test fun secondaryScreensDoNotTakeNavigationSlots() {
        assertEquals(setOf(Page.EXAMS, Page.APPEARANCE, Page.LIFE), Page.entries.toSet() - tabs.toSet())
    }
}
