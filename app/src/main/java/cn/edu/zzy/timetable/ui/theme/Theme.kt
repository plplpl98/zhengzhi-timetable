package cn.edu.zzy.timetable.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import cn.edu.zzy.timetable.data.ThemeMode
import cn.edu.zzy.timetable.data.ThemePalette

private fun lightColors(palette: ThemePalette): ColorScheme {
    val a = accentFor(palette)
    return lightColorScheme(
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
}

private fun darkColors(palette: ThemePalette): ColorScheme {
    val a = accentFor(palette)
    return darkColorScheme(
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
    val colorScheme = if (darkTheme) darkColors(palette) else lightColors(palette)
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
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}