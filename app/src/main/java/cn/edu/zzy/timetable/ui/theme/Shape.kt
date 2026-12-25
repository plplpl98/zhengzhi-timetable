package cn.edu.zzy.timetable.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),  // 标签
    small = RoundedCornerShape(12.dp),     // 输入框和按钮
    medium = RoundedCornerShape(16.dp),    // 卡片
    large = RoundedCornerShape(20.dp),     // 大卡片
    extraLarge = RoundedCornerShape(24.dp), // 弹窗和底部面板
)
