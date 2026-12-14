package cn.edu.zzy.timetable.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import cn.edu.zzy.timetable.BuildConfig
import cn.edu.zzy.timetable.data.UpdateInfo

@Composable
fun UpdateDialog(
    info: UpdateInfo,
    onDownload: () -> Unit,
    onOpenLink: () -> Unit,
    downloading: Boolean,
    progress: Int?,
    installMessage: String?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!info.force && !downloading) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !info.force && !downloading,
            dismissOnClickOutside = !info.force && !downloading,
        ),
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("发现新版本")
                Text(
                    text = "v${info.latestVersionName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        text = {
            Column {
                Text(
                    text = if (info.force) {
                        "当前版本 v${BuildConfig.VERSION_NAME} · 本次为必要更新"
                    } else {
                        "当前版本 v${BuildConfig.VERSION_NAME}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (downloading) {
                    Spacer(Modifier.height(12.dp))
                    Text(progress?.let { "正在下载：$it%" } ?: "正在连接下载源…")
                    if (progress == null) LinearProgressIndicator()
                    else LinearProgressIndicator(progress = { progress / 100f })
                }
                if (installMessage != null) {
                    Text(installMessage, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onOpenLink, enabled = !downloading) { Text("浏览器下载") }
                }
                if (info.releaseNotes.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = info.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDownload, enabled = !downloading) {
                Text("下载并安装")
            }
        },
        dismissButton = if (info.force) {
            null
        } else {
            {
                TextButton(onClick = onDismiss, enabled = !downloading) { Text("稍后") }
            }
        },
    )
}

@Composable
fun UpdateAvailablePill() {
    Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.SystemUpdate,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.size(4.dp))
        Text(
            text = "有新版本",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}