package cn.edu.zzy.timetable.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.ui.theme.glassPanel
import kotlin.math.roundToInt

/** A shared glass indicator follows the finger; the destination changes only on release. */
@Composable
internal fun GlassNavigationBar(
    labels: List<String>,
    icons: List<ImageVector>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val select by rememberUpdatedState(onSelect)
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    val selectedPosition by animateFloatAsState(
        targetValue = dragPosition ?: selectedIndex.toFloat(),
        animationSpec = if (dragPosition != null) snap() else spring(),
        label = "glass selection",
    )

    Box(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            Modifier.widthIn(max = 480.dp).fillMaxWidth()
                .shadow(4.dp, shape)
                .glassPanel(shape)
                .pointerInput(labels.size, rtl) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, _ ->
                            val x = change.position.x
                            val logicalX = if (rtl) size.width - x else x
                            dragPosition = glassTabPosition(logicalX, size.width.toFloat(), labels.size)
                        },
                        onDragEnd = {
                            val target = dragPosition?.roundToInt()
                            dragPosition = null
                            if (target != null) select(target)
                        },
                        onDragCancel = { dragPosition = null },
                    )
                },
        ) {
            val slot = maxWidth / labels.size
            val position = selectedPosition.coerceIn(0f, labels.lastIndex.toFloat())
            // Material 3 places the icon indicator above the label; match that centerline.
            Box(
                Modifier.offset(x = slot * position, y = 9.dp)
                    .width(slot).height(34.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.widthIn(max = 76.dp).fillMaxWidth(0.77f).fillMaxHeight()
                        .glassPanel(CircleShape)
                        .background(
                            Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.28f), colors.primary.copy(alpha = 0.08f))),
                            CircleShape,
                        ),
                )
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).selectableGroup()) {
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = { select(index) },
                        icon = { Icon(icons[index], contentDescription = null) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = Color.Transparent,
                            selectedIconColor = colors.onSurface,
                            selectedTextColor = colors.onSurface,
                        ),
                    )
                }
            }
        }
    }
}

internal fun glassTabPosition(x: Float, width: Float, count: Int): Float =
    if (width <= 0f || count <= 1) 0f else (x / width * count - 0.5f).coerceIn(0f, count - 1f)
