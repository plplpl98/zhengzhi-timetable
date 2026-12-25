package cn.edu.zzy.timetable.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import cn.edu.zzy.timetable.data.ThemePalette

// 默认靛蓝；状态颜色独立于可选强调色。
val AppPrimary = Color(0xFF3949AB)
val AppOnPrimary = Color(0xFFFFFFFF)
val AppPrimaryContainer = Color(0xFFE8EAF6)
val AppOnPrimaryContainer = Color(0xFF263681)
val AppSecondary = Color(0xFF52647A)
val AppOnSecondary = Color(0xFFFFFFFF)
val AppSecondaryContainer = Color(0xFFE1E9F5)
val AppOnSecondaryContainer = Color(0xFF243649)
val AppTertiary = Color(0xFF547D78)
val AppOnTertiary = Color(0xFFFFFFFF)
val AppTertiaryContainer = Color(0xFFD9EFEB)
val AppOnTertiaryContainer = Color(0xFF133C38)

val LightBackground = Color(0xFFF6F7FB)
val LightOnBackground = Color(0xFF202431)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = LightOnBackground
val LightSurfaceVariant = Color(0xFFEFF1F6)
val LightOnSurfaceVariant = Color(0xFF707887)
val LightOutline = Color(0xFFDDE1E9)
val LightOutlineVariant = LightOutline
val LightInverseSurface = Color(0xFF2C303A)
val LightInverseOnSurface = Color(0xFFF1F2F9)
val LightSurfaceDim = Color(0xFFD9DDE9)
val LightSurfaceContainerLow = Color(0xFFF4F5F9)
val LightSurfaceContainer = LightSurfaceVariant
val LightSurfaceContainerHigh = Color(0xFFE9ECF3)
val LightSurfaceContainerHighest = Color(0xFFE3E6EE)

val DarkPrimary = Color(0xFFB8C4FF)
val DarkOnPrimary = Color(0xFF172563)
val DarkPrimaryContainer = Color(0xFF303C7A)
val DarkOnPrimaryContainer = Color(0xFFE4E8FF)
val DarkSecondary = Color(0xFFB9C5D9)
val DarkOnSecondary = Color(0xFF223144)
val DarkSecondaryContainer = Color(0xFF394659)
val DarkOnSecondaryContainer = Color(0xFFE0E9F6)
val DarkTertiary = Color(0xFFA3D0CA)
val DarkOnTertiary = Color(0xFF0F3632)
val DarkTertiaryContainer = Color(0xFF294D49)
val DarkOnTertiaryContainer = Color(0xFFC3EAE4)

val DarkBackground = Color(0xFF121318)
val DarkOnBackground = Color(0xFFE5E6ED)
val DarkSurface = Color(0xFF1B1C22)
val DarkOnSurface = DarkOnBackground
val DarkSurfaceVariant = Color(0xFF22232B)
val DarkOnSurfaceVariant = Color(0xFFA4A8B4)
val DarkOutline = Color(0xFF41434D)
val DarkOutlineVariant = DarkOutline
val DarkInverseSurface = Color(0xFFE4E6F0)
val DarkInverseOnSurface = Color(0xFF2C303A)
val DarkSurfaceBright = Color(0xFF363B48)
val DarkSurfaceContainerLowest = DarkBackground
val DarkSurfaceContainerLow = DarkSurface
val DarkSurfaceContainer = DarkSurfaceVariant
val DarkSurfaceContainerHigh = Color(0xFF2B2C35)
val DarkSurfaceContainerHighest = Color(0xFF35363F)

val ColorScheme.success: Color
    get() = if (surface.luminance() < 0.5f) Color(0xFF95D8B6) else Color(0xFF35765A)

val ErrorLight = Color(0xFFBA1A1A)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFFDAD6)
val OnErrorContainerLight = Color(0xFF410002)
val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)
val ErrorContainerDark = Color(0xFF93000A)
val OnErrorContainerDark = Color(0xFFFFDAD6)

/** 一套主题色的主 / 辅 / 点缀色，明暗各一份。 */
data class AccentSet(
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val lightSecondary: Color,
    val lightOnSecondary: Color,
    val lightSecondaryContainer: Color,
    val lightOnSecondaryContainer: Color,
    val lightTertiary: Color,
    val lightOnTertiary: Color,
    val lightTertiaryContainer: Color,
    val lightOnTertiaryContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkSecondary: Color,
    val darkOnSecondary: Color,
    val darkSecondaryContainer: Color,
    val darkOnSecondaryContainer: Color,
    val darkTertiary: Color,
    val darkOnTertiary: Color,
    val darkTertiaryContainer: Color,
    val darkOnTertiaryContainer: Color,
)

fun accentFor(palette: ThemePalette): AccentSet = when (palette) {
    ThemePalette.INDIGO -> AccentSet(
        lightPrimary = AppPrimary,
        lightOnPrimary = AppOnPrimary,
        lightPrimaryContainer = AppPrimaryContainer,
        lightOnPrimaryContainer = AppOnPrimaryContainer,
        lightSecondary = AppSecondary,
        lightOnSecondary = AppOnSecondary,
        lightSecondaryContainer = AppSecondaryContainer,
        lightOnSecondaryContainer = AppOnSecondaryContainer,
        lightTertiary = AppTertiary,
        lightOnTertiary = AppOnTertiary,
        lightTertiaryContainer = AppTertiaryContainer,
        lightOnTertiaryContainer = AppOnTertiaryContainer,
        darkPrimary = DarkPrimary,
        darkOnPrimary = DarkOnPrimary,
        darkPrimaryContainer = DarkPrimaryContainer,
        darkOnPrimaryContainer = DarkOnPrimaryContainer,
        darkSecondary = DarkSecondary,
        darkOnSecondary = DarkOnSecondary,
        darkSecondaryContainer = DarkSecondaryContainer,
        darkOnSecondaryContainer = DarkOnSecondaryContainer,
        darkTertiary = DarkTertiary,
        darkOnTertiary = DarkOnTertiary,
        darkTertiaryContainer = DarkTertiaryContainer,
        darkOnTertiaryContainer = DarkOnTertiaryContainer,
    )

    ThemePalette.JADE -> AccentSet(
        lightPrimary = Color(0xFF176B5B),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFC6F1E5),
        lightOnPrimaryContainer = Color(0xFF00201A),
        lightSecondary = Color(0xFF4C635C),
        lightOnSecondary = Color(0xFFFFFFFF),
        lightSecondaryContainer = Color(0xFFCFE9E1),
        lightOnSecondaryContainer = Color(0xFF09201B),
        lightTertiary = Color(0xFF3F6374),
        lightOnTertiary = Color(0xFFFFFFFF),
        lightTertiaryContainer = Color(0xFFC2E8F9),
        lightOnTertiaryContainer = Color(0xFF001F2A),
        darkPrimary = Color(0xFF9CD6C6),
        darkOnPrimary = Color(0xFF00382C),
        darkPrimaryContainer = Color(0xFF0B5143),
        darkOnPrimaryContainer = Color(0xFFC6F1E5),
        darkSecondary = Color(0xFFB3CCC4),
        darkOnSecondary = Color(0xFF1F352F),
        darkSecondaryContainer = Color(0xFF354C46),
        darkOnSecondaryContainer = Color(0xFFCFE9E1),
        darkTertiary = Color(0xFFA7CCDE),
        darkOnTertiary = Color(0xFF093542),
        darkTertiaryContainer = Color(0xFF264D5D),
        darkOnTertiaryContainer = Color(0xFFC2E8F9),
    )

    ThemePalette.SUNSET -> AccentSet(
        lightPrimary = Color(0xFFA63B1B),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFFFDBD0),
        lightOnPrimaryContainer = Color(0xFF3A0A00),
        lightSecondary = Color(0xFF77574C),
        lightOnSecondary = Color(0xFFFFFFFF),
        lightSecondaryContainer = Color(0xFFFFDBCC),
        lightOnSecondaryContainer = Color(0xFF2B150D),
        lightTertiary = Color(0xFF6A5E2E),
        lightOnTertiary = Color(0xFFFFFFFF),
        lightTertiaryContainer = Color(0xFFF3E2A6),
        lightOnTertiaryContainer = Color(0xFF211B00),
        darkPrimary = Color(0xFFFFB59C),
        darkOnPrimary = Color(0xFF5A1B00),
        darkPrimaryContainer = Color(0xFF7E2B0F),
        darkOnPrimaryContainer = Color(0xFFFFDBD0),
        darkSecondary = Color(0xFFE6BEAF),
        darkOnSecondary = Color(0xFF432A20),
        darkSecondaryContainer = Color(0xFF5C4035),
        darkOnSecondaryContainer = Color(0xFFFFDBCC),
        darkTertiary = Color(0xFFD7C78C),
        darkOnTertiary = Color(0xFF383000),
        darkTertiaryContainer = Color(0xFF514700),
        darkOnTertiaryContainer = Color(0xFFF3E2A6),
    )

    ThemePalette.INK -> AccentSet(
        lightPrimary = Color(0xFF000000),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE4E4E4),
        lightOnPrimaryContainer = Color(0xFF0A0A0A),
        lightSecondary = Color(0xFF444444),
        lightOnSecondary = Color(0xFFFFFFFF),
        lightSecondaryContainer = Color(0xFFE8E8E8),
        lightOnSecondaryContainer = Color(0xFF1A1A1A),
        lightTertiary = Color(0xFF666666),
        lightOnTertiary = Color(0xFFFFFFFF),
        lightTertiaryContainer = Color(0xFFEFEFEF),
        lightOnTertiaryContainer = Color(0xFF1F1F1F),
        darkPrimary = Color(0xFFFFFFFF),
        darkOnPrimary = Color(0xFF000000),
        darkPrimaryContainer = Color(0xFF2A2A2A),
        darkOnPrimaryContainer = Color(0xFFF2F2F2),
        darkSecondary = Color(0xFFCFCFCF),
        darkOnSecondary = Color(0xFF111111),
        darkSecondaryContainer = Color(0xFF262626),
        darkOnSecondaryContainer = Color(0xFFEDEDED),
        darkTertiary = Color(0xFFB0B0B0),
        darkOnTertiary = Color(0xFF111111),
        darkTertiaryContainer = Color(0xFF1F1F1F),
        darkOnTertiaryContainer = Color(0xFFE0E0E0),
    )

    ThemePalette.DYNAMIC -> accentFor(ThemePalette.INDIGO)
}
