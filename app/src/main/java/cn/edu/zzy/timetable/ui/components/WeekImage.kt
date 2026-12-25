package cn.edu.zzy.timetable.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.TermCalendar
import cn.edu.zzy.timetable.data.TermOption
import cn.edu.zzy.timetable.data.Timetable

internal class WeekImage(
    table: Timetable,
    val week: Int,
    private val times: List<SectionTime>,
    showWeekend: Boolean,
) {
    private val courses = table.coursesOfWeek(week)
    private val dates = TermCalendar.weekDates(table.startDate, week)
    private val term = TermOption(table.year, table.term).label
    val columns = timetableDays(courses, showWeekend).map { day -> layoutDay(courses.filter { it.day == day }) }
    private val sections = maxOf(times.size, courses.maxOfOrNull { it.endSection } ?: 0, 1)
    // Expand only the last row of a collision group so every course gets a separate card.
    val edges = buildList<Int> {
        add(252)
        for (section in 1..sections) {
            var bottom = last() + 174
            for (column in columns) {
                val block = column.firstOrNull { it.endSection == section } ?: continue
                if (block.courses.size > 1) {
                    bottom = maxOf(bottom, get(block.startSection - 1) + block.courses.size * 202)
                }
            }
            add(bottom)
        }
    }
    val fileName = "课表_${dates.first()}_第${week}周.png"

    fun render(): Bitmap {
        val width = 1600
        val height = edges.last() + 40
        require(height in 1..5000) { "课表过长" }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        val ink = 0xff142d47.toInt()
        val muted = 0xff52677e.toInt()
        fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, radius: Float = 0f) {
            paint.color = color
            canvas.drawRoundRect(x, y, x + w, y + h, radius, radius, paint)
        }
        fun label(text: String, x: Float, y: Float, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.CENTER) {
            paint.textAlign = align
            paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            paint.color = if (bold) ink else muted
            paint.textSize = size
            canvas.drawText(text, x, y, paint)
        }
        canvas.drawColor(0xfff3f7fc.toInt())
        label("第 $week 周课表", 42f, 80f, 52f, true, Paint.Align.LEFT)
        label(term, 44f, 129f, 29f, align = Paint.Align.LEFT)
        label("${dates.first()}   —   ${dates.last()}", 1556f, 80f, 36f, true, Paint.Align.RIGHT)
        label("共 ${courses.size} 堂课", 1556f, 129f, 29f, align = Paint.Align.RIGHT)
        rect(24f, 160f, 1552f, height - 194f, 0xffffffff.toInt(), 28f)
        label("节次", 90f, 218f, 28f, true)
        for (i in 0 until sections) {
            val top = edges[i].toFloat()
            val mid = (top + edges[i + 1]) / 2
            if (i / 2 % 2 == 1) rect(24f, top, 1552f, edges[i + 1] - top, 0xfff7f9fc.toInt())
            rect(24f, top, 1552f, 2f, 0xffe6edf6.toInt())
            label("${i + 1}", 90f, mid - 19, 34f, true)
            times.getOrNull(i)?.let {
                label(it.start, 90f, mid + 18, 25f)
                label(it.end, 90f, mid + 50, 25f)
            }
        }
        val cell = 1414f / columns.size
        columns.forEachIndexed { index, blocks ->
            val x = 156f + index * cell
            label("周${"一二三四五六日"[index]}", x + cell / 2, 200f, 31f, true)
            label(TermCalendar.monthDay(dates[index]), x + cell / 2, 234f, 24f)
            rect(x, 174f, 2f, edges.last() - 174f, 0xffe6edf6.toInt())
            for (block in blocks) {
                val top = edges[block.startSection - 1].toFloat()
                val slot = (edges[block.endSection] - top) / block.courses.size
                block.courses.forEachIndexed { n, course ->
                    val palette = courseColors(course, dark = false)
                    val y = top + n * slot
                    rect(x + 6, y + 6, cell - 12, slot - 12, palette.container.toArgb(), 18f)
                    rect(x + 16, y + 21, 40f, 7f, palette.bar.toArgb(), 4f)
                    paint.color = palette.content.toArgb()
                    paint.textAlign = Paint.Align.LEFT
                    var cursor = y + 33
                    fun lines(value: String, size: Float, max: Int, bold: Boolean = false) {
                        if (value.isBlank()) return
                        paint.textSize = size
                        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, cell.toInt() - 32)
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                            .setMaxLines(max).setEllipsize(TextUtils.TruncateAt.END).build()
                        canvas.save()
                        canvas.translate(x + 16, cursor)
                        layout.draw(canvas)
                        canvas.restore()
                        cursor += layout.height + 3
                    }
                    canvas.save()
                    canvas.clipRect(x + 6, y + 6, x + cell - 6, y + slot - 7)
                    if (block.courses.size > 1) lines("${course.startSection}–${course.endSection} 节", 21f, 1)
                    val tall = slot >= 310
                    lines(course.name, if (tall) 30f else 24f, if (tall) 4 else 2, true)
                    lines(course.room, if (tall) 25f else 21f, if (tall) 2 else 1)
                    lines(course.teacher, 20f, 1)
                    canvas.restore()
                }
            }
        }
        return bitmap
    }
}
