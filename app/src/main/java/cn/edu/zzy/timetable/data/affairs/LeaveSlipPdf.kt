package cn.edu.zzy.timetable.data.affairs

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 把一条学工请假记录渲染成 A4 版式的请假条 PDF，保存在
 * `context.cacheDir/leave_slips/` 下，供 FileProvider 分享。
 *
 * 不引入任何第三方库，只使用系统 [PdfDocument]。
 *
 * @return 生成的 PDF 文件（调用方负责 toast / 分享）。
 */
fun writeLeaveSlipPdf(
    context: Context,
    record: LeaveRecord,
    studentName: String,
    account: String,
    exportTime: Long = System.currentTimeMillis(),
): File {
    val dir = File(context.cacheDir, "leave_slips")
    if (!dir.exists()) dir.mkdirs()
    if (!dir.exists()) throw IOException("无法创建导出目录：" + dir.absolutePath)

    val baseName = studentName.trim().ifBlank { account.trim() }.ifBlank { "未知" }
    val safeName = sanitizeFileName(baseName)
    val stamp = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(Date(exportTime))
    val file = File(dir, "请假条_" + safeName + "_" + stamp + ".pdf")

    val pages = SlipPdfBuilder(record, studentName, account, exportTime).build()

    val document = PdfDocument()
    try {
        pages.forEachIndexed { index, drawPage ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            for (op in drawPage) op(canvas)
            if (pages.size > 1) {
                drawPageNumber(canvas, index + 1, pages.size)
            }
            document.finishPage(page)
        }
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
    } finally {
        document.close()
    }
    return file
}

/**
 * 通过 FileProvider 把已生成的请假条 PDF 交给系统分享面板。
 * authority 使用 `context.packageName + ".fileprovider"`，兼容 debug 包。
 */
fun shareLeaveSlipPdf(context: Context, file: File) {
    val uri: Uri = FileProvider.getUriForFile(
        context,
        context.packageName + ".fileprovider",
        file,
    )
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "请假条")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, "分享请假条")
    if (context !is Activity) {
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}

// ---------------------------------------------------------------------------
// 内部实现
// ---------------------------------------------------------------------------

private const val PAGE_WIDTH = 595
private const val PAGE_HEIGHT = 842
private const val MARGIN = 40f
private val CONTENT_WIDTH: Float = PAGE_WIDTH - 2 * MARGIN
// 正文最低基线，留出页脚（导出时间/免责说明/页码）空间。
private val CONTENT_BOTTOM: Float = PAGE_HEIGHT - 96f

private fun sanitizeFileName(raw: String): String {
    val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]"), "_").trim()
    return cleaned.ifBlank { "未知" }
}

/**
 * 逐页排版构建器：把绘制指令（Canvas -> Unit）压入各页，最后统一渲染，
 * 这样渲染前就知道总页数，便于画「第 X 页 / 共 Y 页」。
 */
private class SlipPdfBuilder(
    private val record: LeaveRecord,
    private val studentName: String,
    private val account: String,
    private val exportTime: Long,
) {
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = 22f
        textAlign = Paint.Align.CENTER
    }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CCCCCC")
        strokeWidth = 1f
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#888888")
        typeface = Typeface.DEFAULT
        textSize = 11f
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = Typeface.DEFAULT
        textSize = 13f
    }
    private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = 15f
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = Typeface.DEFAULT
        textSize = 13f
    }
    private val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#666666")
        typeface = Typeface.DEFAULT
        textSize = 10f
    }
    private val disclaimerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#999999")
        typeface = Typeface.DEFAULT
        textSize = 9f
    }

    private val pages = mutableListOf<MutableList<(Canvas) -> Unit>>()
    private var current: MutableList<(Canvas) -> Unit> = mutableListOf()
    private var y = MARGIN

    init {
        pages.add(current)
    }

    fun build(): List<List<(Canvas) -> Unit>> {
        drawHeader()
        drawReason()
        drawFooter()
        return pages
    }

    // ---- 绘制原语 ----

    private fun addText(text: String, x: Float, baseline: Float, paint: Paint) {
        val snapshot = text
        current.add { canvas -> canvas.drawText(snapshot, x, baseline, paint) }
    }

    private fun addLine(startX: Float, endX: Float, baseline: Float, paint: Paint) {
        current.add { canvas -> canvas.drawLine(startX, baseline, endX, baseline, paint) }
    }

    private fun newPage() {
        current = mutableListOf()
        pages.add(current)
        y = MARGIN
    }

    private fun ensureRoom(needed: Float) {
        if (y + needed > CONTENT_BOTTOM) newPage()
    }

    // ---- 头部 ----

    private fun drawHeader() {
        y = MARGIN + titlePaint.textSize
        addText("请假条", PAGE_WIDTH / 2f, y, titlePaint)
        y += 10f
        addLine(MARGIN, PAGE_WIDTH - MARGIN, y, dividerPaint)
        y += 26f

        val rows = listOf(
            "姓名" to studentName.ifBlank { "—" },
            "学号" to account.ifBlank { "—" },
            "请假类别" to record.type.ifBlank { "—" },
            "请假时间" to formatRange(record.start, record.end),
            "请假时长" to formatDuration(record.start, record.end),
            "当前状态" to record.status.ifBlank { "—" },
        )
        val rowHeight = 24f
        val valueX = MARGIN + 76f
        for ((label, value) in rows) {
            ensureRoom(rowHeight)
            addText(label + "：", MARGIN, y, labelPaint)
            addText(value, valueX, y, valuePaint)
            y += rowHeight
        }
        y += 8f
    }

    // ---- 请假事由 ----

    private fun drawReason() {
        ensureRoom(40f)
        addText("请假事由", MARGIN, y, sectionPaint)
        y += 8f
        addLine(MARGIN, PAGE_WIDTH - MARGIN, y, dividerPaint)
        y += 22f

        val reason = record.reason.trim().take(2000).ifBlank { "（未填写）" }
        val lineHeight = 20f
        val lines = wrapText(reason, bodyPaint, CONTENT_WIDTH)
        for (line in lines) {
            ensureRoom(lineHeight)
            addText(line, MARGIN, y, bodyPaint)
            y += lineHeight
        }
    }

    // ---- 页脚（仅最后一页）----

    private fun drawFooter() {
        // 固定贴在最后一页底部，与正文区保持距离。
        val exportY = PAGE_HEIGHT - 60f
        val disclaimerY = PAGE_HEIGHT - 44f
        val exportText = "导出时间：" +
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(exportTime))
        addText(exportText, MARGIN, exportY, footerPaint)
        addText(
            "本假条由「郑职课表」根据学工平台记录生成，仅作行程说明，最终以学工系统审批结果为准。",
            MARGIN,
            disclaimerY,
            disclaimerPaint,
        )
    }
}

/** 按可用宽度逐字换行（中文无空格，按字符宽度累加），并保留原有换行。 */
private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
    val out = mutableListOf<String>()
    for (paragraph in text.split('\n')) {
        if (paragraph.isEmpty()) {
            out.add("")
            continue
        }
        val sb = StringBuilder()
        var width = 0f
        for (ch in paragraph) {
            val cw = paint.measureText(ch.toString())
            if (width + cw > maxWidth && sb.isNotEmpty()) {
                out.add(sb.toString())
                sb.setLength(0)
                width = 0f
            }
            sb.append(ch)
            width += cw
        }
        out.add(sb.toString())
    }
    return if (out.isEmpty()) listOf("") else out
}

private fun drawPageNumber(canvas: Canvas, index: Int, total: Int) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#888888")
        typeface = Typeface.DEFAULT
        textSize = 9f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("第 " + index + " 页 / 共 " + total + " 页", PAGE_WIDTH / 2f, PAGE_HEIGHT - 24f, paint)
}

// ---- 文本/时间工具 ----

private fun formatRange(start: String, end: String): String {
    val s = start.trim().ifBlank { "—" }
    val e = end.trim().ifBlank { "—" }
    return s + " 至 " + e
}

private fun formatDuration(start: String, end: String): String {
    val s = parseDateTime(start) ?: return "—"
    val e = parseDateTime(end) ?: return "—"
    val diff = e - s
    if (diff < 0) return "—"
    val totalMinutes = diff / 60_000L
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes % (24 * 60)) / 60
    return if (days > 0) "$days 天 $hours 小时" else "$hours 小时"
}

private val DATE_PATTERNS = listOf(
    "yyyy-MM-dd HH:mm",
    "yyyy-MM-dd HH:mm:ss",
    "yyyy/MM/dd HH:mm",
    "yyyy/MM/dd HH:mm:ss",
)

private fun parseDateTime(raw: String): Long? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    for (pattern in DATE_PATTERNS) {
        try {
            val fmt = SimpleDateFormat(pattern, Locale.getDefault())
            fmt.isLenient = false
            val date = fmt.parse(text) ?: continue
            return date.time
        } catch (ignored: Exception) {
            // 格式不匹配，尝试下一个
        }
    }
    return null
}
