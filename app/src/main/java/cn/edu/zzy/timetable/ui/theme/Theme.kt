package cn.edu.zzy.timetable.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import cn.edu.zzy.timetable.data.ThemeMode
import cn.edu.zzy.timetable.data.ThemePalette

val LocalTimetableDarkTheme = staticCompositionLocalOf { false }

private fun lightColors(palette: ThemePalette): ColorScheme {
    val a = accentFor(palette)
    val scheme = lightColorScheme(
        primary = a.lightPrimary,
        onPrimary = a.lightOnPrimary,
        primaryContainer = a.lightPrimaryContainer,
        onPrimaryContainer = a.lightOnPrimaryContainer,
        secondary = a.lightSecondary,
        onSecondary = a.lightOnSecondary,
        secondaryContainer = a.lightSecondaryContainer,
        onSecondaryContainer = a.lightOnSecondaryContainer,
        tertiary = a.lightTertiary,
        onTertiary = a.lightOnTertiary,
        tertiaryContainer = a.lightTertiaryContainer,
        onTertiaryContainer = a.lightOnTertiaryContainer,
        error = ErrorLight,
        onError = OnErrorLight,
        errorContainer = ErrorContainerLight,
        onErrorContainer = OnErrorContainerLight,
        background = LightBackground,
        onBackground = LightOnBackground,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = LightOnSurfaceVariant,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        inverseSurface = LightInverseSurface,
        inverseOnSurface = LightInverseOnSurface,
        inversePrimary = a.darkPrimary,
        surfaceDim = LightSurfaceDim,
        surfaceBright = LightSurface,
        surfaceContainerLowest = LightSurface,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = LightSurfaceContainerHighest,
    )
    // 纯黑主题用中性灰阶，避免深色里混入蓝调。
    return if (palette == ThemePalette.INK) {
        scheme.copy(
            background = Color(0xFFFFFFFF),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE6E6E6),
            onSurfaceVariant = Color(0xFF3B3B3B),
            outline = Color(0xFF6E6E6E),
            outlineVariant = Color(0xFFC4C4C4),
            surfaceDim = Color(0xFFDCDCDC),
            surfaceBright = Color(0xFFFFFFFF),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF7F7F7),
            surfaceContainer = Color(0xFFF0F0F0),
            surfaceContainerHigh = Color(0xFFEAEAEA),
            surfaceContainerHighest = Color(0xFFE3E3E3),
        )
    } else {
        scheme
    }
}

private fun darkColors(palette: ThemePalette): ColorScheme {
    val a = accentFor(palette)
    val scheme = darkColorScheme(
        primary = a.darkPrimary,
        onPrimary = a.darkOnPrimary,
        primaryContainer = a.darkPrimaryContainer,
        onPrimaryContainer = a.darkOnPrimaryContainer,
        secondary = a.darkSecondary,
        onSecondary = a.darkOnSecondary,
        secondaryContainer = a.darkSecondaryContainer,
        onSecondaryContainer = a.darkOnSecondaryContainer,
        tertiary = a.darkTertiary,
        onTertiary = a.darkOnTertiary,
        tertiaryContainer = a.darkTertiaryContainer,
        onTertiaryContainer = a.darkOnTertiaryContainer,
        error = ErrorDark,
        onError = OnErrorDark,
        errorContainer = ErrorContainerDark,
        onErrorContainer = OnErrorContainerDark,
        background = DarkBackground,
        onBackground = DarkOnBackground,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
        inverseSurface = DarkInverseSurface,
        inverseOnSurface = DarkInverseOnSurface,
        inversePrimary = a.lightPrimary,
        surfaceDim = DarkSurface,
        surfaceBright = DarkSurfaceBright,
        surfaceContainerLowest = DarkSurfaceContainerLowest,
        surfaceContainerLow = DarkSurfaceContainerLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceContainerHigh,
        surfaceContainerHighest = DarkSurfaceContainerHighest,
    )
    // 纯黑主题：OLED 友好的纯黑背景与中性灰容器。
    return if (palette == ThemePalette.INK) {
        scheme.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceVariant = Color(0xFF252525),
            onSurfaceVariant = Color(0xFFC8C8C8),
            outline = Color(0xFF6A6A6A),
            outlineVariant = Color(0xFF2E2E2E),
            surfaceDim = Color(0xFF000000),
            surfaceBright = Color(0xFF1C1C1C),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF050505),
            surfaceContainer = Color(0xFF0A0A0A),
            surfaceContainerHigh = Color(0xFF121212),
            surfaceContainerHighest = Color(0xFF1A1A1A),
        )
    } else {
        scheme
    }
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(7.dp),
    small = RoundedCornerShape(11.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun ZzyTimetableTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    palette: ThemePalette = ThemePalette.INDIGO,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = run {
        val context = LocalContext.current
        val dynamic = palette == ThemePalette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        // 壁纸取色不可用时回退墨蓝，避免 Android 11 及以下出现空白配色。
        val fallback = if (palette == ThemePalette.DYNAMIC) ThemePalette.INDIGO else palette
        remember(darkTheme, palette, dynamic, context) {
            when {
                dynamic && darkTheme -> dynamicDarkColorScheme(context)
                dynamic -> dynamicLightColorScheme(context)
                darkTheme -> darkColors(fallback)
                else -> lightColors(fallback)
            }
        }
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    CompositionLocalProvider(LocalTimetableDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}