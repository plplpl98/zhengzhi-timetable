package cn.edu.zzy.timetable.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.MainUiState
import cn.edu.zzy.timetable.ui.theme.spacing

/**
 * 账号与安全：从「我的」进入的二级页面。
 * 删除教务密码、退出登录等不可逆操作都收在这里，单击不会直接生效。
 */
@Composable
fun AccountScreen(
    state: MainUiState,
    onBindAccount: () -> Unit,
    onForgetPassword: () -> Unit,
    onLogout: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var confirmForget by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.spacing.screen).padding(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sm),
    ) {
        SectionTitle("教务账号")
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                InfoRow(
                    icon = Icons.Outlined.Person,
                    title = if (state.localMode) "本地模式" else "已绑定教务",
                    subtitle = if (state.localMode) "未登录教务账号，仅在本机手动排课"
                    else state.session?.username.orEmpty().ifBlank { "已认证" },
                )
                ThinDivider()
                ActionRow(
                    icon = Icons.Outlined.School,
                    title = if (state.localMode) "登录教务账号" else "重新认证教务账号",
                    subtitle = "认证后可同步课表与考试安排",
                    actionLabel = if (state.localMode) "去登录" else "认证",
                    enabled = !state.syncing,
                    onClick = onBindAccount,
                )
                if (!state.localMode) {
                    ThinDivider()
                    ActionRow(
                        icon = Icons.Outlined.Lock,
                        title = "教务密码",
                        subtitle = if (state.passwordSaved) "已加密保存在本机，仅用于自动登录"
                        else "未保存密码，重新认证时可选择保存",
                        actionLabel = if (state.passwordSaved) "删除" else "未保存",
                        enabled = state.passwordSaved && !state.syncing,
                        danger = state.passwordSaved,
                        onClick = { confirmForget = true },
                    )
                }
            }
        }
        Text(
            text = "密码仅保存在本机加密存储中，不会上传到任何第三方。删除密码不影响已同步的课表，下次自动登录教务时需要重新输入。",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.75f),
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = { confirmLogout = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
        ) {
            Icon(Icons.AutoMirrored.Outlined.Logout, null, Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Text(if (state.localMode) "清除课表数据" else "退出登录并清除数据")
        }
    }

    if (confirmForget) {
        AlertDialog(
            onDismissRequest = { confirmForget = false },
            title = { Text("删除保存的教务密码？") },
            text = { Text("删除后，下次自动登录教务需要重新输入密码。已同步的课表与考试不受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmForget = false
                    onForgetPassword()
                }) {
                    Text("删除密码", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmForget = false }) { Text("取消") }
            },
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(if (state.localMode) "清除课表数据？" else "退出登录？") },
            text = {
                Text(
                    if (state.localMode) "将删除已保存的全部课表与手动课程，且无法恢复。"
                    else "将删除已保存的账号、密码、会话和课表缓存，且无法恢复。",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    onLogout()
                }) {
                    Text("退出并清除", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = MaterialTheme.spacing.sm, top = MaterialTheme.spacing.section - MaterialTheme.spacing.sm),
    )
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.lg, vertical = MaterialTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = MaterialTheme.spacing.lg, end = MaterialTheme.spacing.sm, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.45f))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.65f))
        }
        TextButton(onClick = onClick, enabled = enabled) {
            Text(
                text = actionLabel,
                color = if (danger) colors.error else colors.primary,
            )
        }
    }
}

@Composable
private fun ThinDivider() {
    androidx.compose.material3.HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}