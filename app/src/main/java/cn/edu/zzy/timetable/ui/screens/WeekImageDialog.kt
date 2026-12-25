package cn.edu.zzy.timetable.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.Timetable
import cn.edu.zzy.timetable.ui.components.WeekImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun WeekImageDialog(
    table: Timetable,
    week: Int,
    times: List<SectionTime>,
    showWeekend: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val poster = remember { WeekImage(table, week, times, showWeekend) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) {
            saving = true
            error = null
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        // The activity may have been recreated while the file picker was open.
                        val image = bitmap ?: poster.render()
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use {
                            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                    }
                    Toast.makeText(context, "第 $week 周课表已保存", Toast.LENGTH_SHORT).show()
                    onDismiss()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = "保存失败，请检查剩余空间或换一个保存位置。"
                } finally {
                    saving = false
                }
            }
        }
    }
    LaunchedEffect(poster) {
        try {
            bitmap = withContext(Dispatchers.Default) { poster.render() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "无法生成图片，请检查课表节次和重叠课程。"
        }
    }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("导出第 $week 周课表") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().weight(1f, fill = false), contentAlignment = Alignment.Center) {
                    val image = bitmap
                    if (image != null) {
                        Image(image.asImageBitmap(), "第 $week 周课表预览", Modifier.fillMaxWidth())
                    } else if (error == null) CircularProgressIndicator()
                }
                Spacer(Modifier.height(10.dp))
                bitmap?.let { Text("PNG   ·   ${it.width} × ${it.height}   ·   整周课表", style = MaterialTheme.typography.bodySmall) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = bitmap != null && !saving, onClick = {
                try {
                    picker.launch(poster.fileName)
                } catch (_: android.content.ActivityNotFoundException) {
                    error = "无法打开系统文件选择器。"
                }
            }) { Text(if (saving) "保存中…" else "保存图片") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("取消") } },
    )
}
