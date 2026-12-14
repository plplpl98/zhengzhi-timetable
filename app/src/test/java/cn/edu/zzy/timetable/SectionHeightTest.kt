package cn.edu.zzy.timetable

import androidx.compose.ui.unit.Density
import cn.edu.zzy.timetable.ui.components.snappedSectionHeight
import org.junit.Assert.assertEquals
import org.junit.Test

class SectionHeightTest {
    @Test
    fun spansMatchStackedRowsAtFractionalDensitiesAndFontScales() {
        for (density in listOf(1f, 1.13f, 1.37f, 2.625f, 3.5f)) {
            for (fontScale in listOf(0.85f, 1f, 1.15f, 1.3f, 2f)) {
                with(Density(density, fontScale)) {
                    val row = snappedSectionHeight()
                    for (span in 1..16) {
                        assertEquals(row.roundToPx() * span, (row * span).roundToPx())
                    }
                }
            }
        }
    }
}
