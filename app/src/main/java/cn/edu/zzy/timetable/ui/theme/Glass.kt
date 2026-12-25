package cn.edu.zzy.timetable.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** 兼容旧调用；导航与预览面板使用相同的不透明表面和细描边。 */
@Composable
fun Modifier.glassPanel(shape: RoundedCornerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)): Modifier {
    val colors = MaterialTheme.colorScheme
    return clip(shape)
        .background(colors.surface)
        .border(1.dp, colors.outlineVariant, shape)
}
