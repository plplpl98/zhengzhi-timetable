package cn.edu.zzy.timetable.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
class AppSpacing internal constructor(val screen: Dp) {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val section = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val touchTarget = 48.dp
}

private val compactSpacing = AppSpacing(16.dp)
private val wideSpacing = AppSpacing(24.dp)

val MaterialTheme.spacing: AppSpacing
    @Composable get() = if (LocalConfiguration.current.screenWidthDp >= 600) wideSpacing else compactSpacing
