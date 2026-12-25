package cn.edu.zzy.timetable.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.widget.RemoteViews
import cn.edu.zzy.timetable.MainActivity
import cn.edu.zzy.timetable.R
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.PreferencesRepository
import cn.edu.zzy.timetable.data.StoredState
import cn.edu.zzy.timetable.data.TermCalendar
import cn.edu.zzy.timetable.data.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter

/** 桌面「今日课程」小组件。数据全部来自本机已缓存的课表。 */
class TodayWidgetProvider : AppWidgetProvider() {

    /** 系统发出跨天/改时间广播时，按普通更新流程刷新一次。 */
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                update(context)

            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val views = buildViews(appContext)
                appWidgetIds.forEach { id ->
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        /** 数据或作息变化后调用，刷新所有已添加的小组件。 */
        fun update(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext) ?: return
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, TodayWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                val views = buildViews(appContext)
                ids.forEach { manager.updateAppWidget(it, views) }
            }
        }

        private data class WidgetCourse(
            val name: String,
            val room: String,
            val startSection: Int,
            val endSection: Int,
        )

        /** 深浅两套配色：跟随应用主题设置，未设置时跟随系统。 */
        private data class WidgetColors(
            val background: Int,
            val title: Int,
            val secondary: Int,
            val accent: Int,
        )

        private fun colorsFor(context: Context, stored: StoredState): WidgetColors {
            val systemDark = (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val dark = when (stored.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                else -> systemDark
            }
            return if (dark) {
                WidgetColors(
                    background = R.drawable.widget_bg_dark,
                    title = Color.parseColor("#F1F3F7"),
                    secondary = Color.parseColor("#A8B0BB"),
                    accent = Color.parseColor("#8AB4F8"),
                )
            } else {
                WidgetColors(
                    background = R.drawable.widget_bg,
                    title = Color.parseColor("#1A1C1E"),
                    secondary = Color.parseColor("#5A6068"),
                    accent = Color.parseColor("#3F6BE0"),
                )
            }
        }

        private suspend fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_today)
            val stored = PreferencesRepository(context).load()
            val palette = colorsFor(context, stored)
            val timetable = stored.timetable
            val today = LocalDate.now()
            val dayName = "周${"一二三四五六日"[today.dayOfWeek.value - 1]}"
            val dateText = today.format(DateTimeFormatter.ofPattern("M月d日"))

            views.setInt(R.id.widget_root, "setBackgroundResource", palette.background)
            views.setTextColor(R.id.widget_title, palette.title)
            views.setTextColor(R.id.widget_subtitle, palette.secondary)
            views.setTextColor(R.id.widget_empty, palette.secondary)

            val openIntent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            if (timetable == null) {
                views.setTextViewText(R.id.widget_title, "今日课程")
                views.setTextViewText(R.id.widget_subtitle, "$dayName · $dateText")
                views.removeAllViews(R.id.widget_rows)
                views.setTextViewText(R.id.widget_empty, "还没有课表，打开 App 添加课程")
                views.setViewVisibility(R.id.widget_empty, android.view.View.VISIBLE)
                views.setViewVisibility(R.id.widget_rows, android.view.View.GONE)
                return views
            }

            val semesterStart = TermCalendar.parseDate(timetable.startDate)
                ?: TermCalendar.estimateStartDate(timetable.year, timetable.term)
            val week = ChronoUnit.WEEKS.between(
                TermCalendar.mondayOf(semesterStart), TermCalendar.mondayOf(today),
            ).toInt() + 1
            val inTerm = week in 1..timetable.maxWeek
            val todays = (if (inTerm) timetable.coursesOfWeek(week) else emptyList())
                .filter { it.day == today.dayOfWeek.value }
            val merged = mergeSections(todays)

            views.setTextViewText(R.id.widget_title, "今日课程")
            views.setTextViewText(
                R.id.widget_subtitle,
                if (inTerm) "$dayName · $dateText · 第 $week 周 · ${merged.size} 门课"
                else "$dayName · $dateText",
            )
            views.removeAllViews(R.id.widget_rows)

            if (merged.isEmpty()) {
                views.setViewVisibility(R.id.widget_rows, android.view.View.GONE)
                views.setTextViewText(R.id.widget_empty, "今天没有课，休息一下")
                views.setViewVisibility(R.id.widget_empty, android.view.View.VISIBLE)
                return views
            }

            views.setViewVisibility(R.id.widget_rows, android.view.View.VISIBLE)
            views.setViewVisibility(R.id.widget_empty, android.view.View.GONE)
            val shown = merged.take(6)
            shown.forEach { course ->
                val row = RemoteViews(context.packageName, R.layout.widget_today_row)
                row.setTextColor(R.id.widget_row_time, palette.accent)
                row.setTextColor(R.id.widget_row_name, palette.title)
                row.setTextColor(R.id.widget_row_room, palette.secondary)
                row.setTextViewText(
                    R.id.widget_row_time,
                    timeText(course, stored.classTimes),
                )
                row.setTextViewText(R.id.widget_row_name, course.name)
                row.setTextViewText(
                    R.id.widget_row_room,
                    course.room.ifBlank {
                        if (merged.size > shown.size) "" else "第 ${course.startSection}-${course.endSection} 节"
                    },
                )
                views.addView(R.id.widget_rows, row)
            }
            if (merged.size > shown.size) {
                val more = RemoteViews(context.packageName, R.layout.widget_today_row)
                more.setTextColor(R.id.widget_row_time, palette.accent)
                more.setTextColor(R.id.widget_row_name, palette.title)
                more.setTextColor(R.id.widget_row_room, palette.secondary)
                more.setTextViewText(R.id.widget_row_time, "…")
                more.setTextViewText(R.id.widget_row_name, "还有 ${merged.size - shown.size} 门课")
                more.setTextViewText(R.id.widget_row_room, "打开 App 查看完整课表")
                views.addView(R.id.widget_rows, more)
            }
            return views
        }

        private fun mergeSections(courses: List<Course>): List<WidgetCourse> {
            val sorted = courses.sortedWith(
                compareBy({ it.startSection }, { it.endSection }, { it.name }),
            )
            val result = mutableListOf<WidgetCourse>()
            sorted.forEach { course ->
                val last = result.lastOrNull()
                if (last != null &&
                    last.name == course.name &&
                    last.room == course.room &&
                    last.endSection + 1 == course.startSection
                ) {
                    result[result.lastIndex] = last.copy(endSection = course.endSection)
                } else {
                    result += WidgetCourse(
                        name = course.name,
                        room = course.room,
                        startSection = course.startSection,
                        endSection = course.endSection,
                    )
                }
            }
            return result
        }

        private fun timeText(
            course: WidgetCourse,
            times: List<cn.edu.zzy.timetable.data.SectionTime>,
        ): String {
            val start = times.getOrNull(course.startSection - 1)?.start
            val end = times.getOrNull(course.endSection - 1)?.end
            return if (start != null && end != null) "$start\n$end" else
                "${course.startSection}-${course.endSection}节"
        }
    }
}
