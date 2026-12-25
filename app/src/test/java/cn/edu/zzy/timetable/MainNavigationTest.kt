package cn.edu.zzy.timetable

import org.junit.Assert.assertEquals
import org.junit.Test

class MainNavigationTest {
    @Test fun primaryDestinationsHaveStableOrder() {
        assertEquals(listOf("今日课表", "课程表", "统计", "我的"), tabs.map { it.label })
    }

    @Test fun appOpensOnTodayAgenda() {
        assertEquals(Page.DAY, tabs.first())
    }

    @Test fun secondaryScreensDoNotTakeNavigationSlots() {
        assertEquals(
            setOf(Page.EXAMS, Page.APPEARANCE, Page.ACCOUNT),
            Page.entries.toSet() - tabs.toSet(),
        )
    }
}