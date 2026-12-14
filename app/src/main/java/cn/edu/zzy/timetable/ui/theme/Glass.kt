package cn.edu.zzy.timetable.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

/** Translucent tint and a specular rim, without a backdrop capture or blur pass. */
@Composable
fun Modifier.glassPanel(shape: RoundedCornerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = LocalTimetableDarkTheme.current
    return clip(shape)
        .background(Brush.linearGradient(listOf(
            colors.primaryContainer.copy(alpha = if (dark) 0.58f else 0.72f),
            colors.surfaceContainer.copy(alpha = 0.94f),
            colors.tertiaryContainer.copy(alpha = 0.46f),
        )))
        .border(1.dp, Brush.linearGradient(listOf(
            colors.onSurface.copy(alpha = if (dark) 0.26f else 0.12f),
            colors.outlineVariant.copy(alpha = 0.28f),
        )), shape)
}
