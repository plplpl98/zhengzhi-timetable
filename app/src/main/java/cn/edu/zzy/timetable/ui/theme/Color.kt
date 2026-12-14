package cn.edu.zzy.timetable.ui.theme

import androidx.compose.ui.graphics.Color
import cn.edu.zzy.timetable.data.ThemePalette

// 深蓝墨色主色 + 青绿辅助，低饱和纸张背景，避免“教务系统风”。
val AppPrimary = Color(0xFF2257C7)
val AppOnPrimary = Color(0xFFFFFFFF)
val AppPrimaryContainer = Color(0xFFDCE4FF)
val AppOnPrimaryContainer = Color(0xFF0A1B4D)
val AppSecondary = Color(0xFF2E6A5E)
val AppOnSecondary = Color(0xFFFFFFFF)
val AppSecondaryContainer = Color(0xFFD5EFE7)
val AppOnSecondaryContainer = Color(0xFF0B2823)
val AppTertiary = Color(0xFFB4542A)
val AppOnTertiary = Color(0xFFFFFFFF)
val AppTertiaryContainer = Color(0xFFFFDBCB)
val AppOnTertiaryContainer = Color(0xFF3A1204)

val LightBackground = Color(0xFFF7F8FC)
val LightOnBackground = Color(0xFF171A21)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF171A21)
val LightSurfaceVariant = Color(0xFFE2E4ED)
val LightOnSurfaceVariant = Color(0xFF44475A)
val LightOutline = Color(0xFF74778A)
val LightOutlineVariant = Color(0xFFC5C8D6)
val LightInverseSurface = Color(0xFF2C303A)
val LightInverseOnSurface = Color(0xFFF1F2F9)
val LightSurfaceDim = Color(0xFFD9DDE9)
val LightSurfaceContainerLow = Color(0xFFF2F4FA)
val LightSurfaceContainer = Color(0xFFECEFF7)
val LightSurfaceContainerHigh = Color(0xFFE6E9F3)
val LightSurfaceContainerHighest = Color(0xFFDFE3EF)

val DarkPrimary = Color(0xFFB7C6FF)
val DarkOnPrimary = Color(0xFF102A7A)
val DarkPrimaryContainer = Color(0xFF24408F)
val DarkOnPrimaryContainer = Color(0xFFDBE3FF)
val DarkSecondary = Color(0xFFA9D6C9)
val DarkOnSecondary = Color(0xFF0B3A31)
val DarkSecondaryContainer = Color(0xFF2A544B)
val DarkOnSecondaryContainer = Color(0xFFC5EBE0)
val DarkTertiary = Color(0xFFFFB59A)
val DarkOnTertiary = Color(0xFF5A1E08)
val DarkTertiaryContainer = Color(0xFF7B2F12)
val DarkOnTertiaryContainer = Color(0xFFFFDBCB)

val DarkBackground = Color(0xFF0E1118)
val DarkOnBackground = Color(0xFFE4E6F0)
val DarkSurface = Color(0xFF12151D)
val DarkOnSurface = Color(0xFFE4E6F0)
val DarkSurfaceVariant = Color(0xFF44475A)
val DarkOnSurfaceVariant = Color(0xFFC4C6D6)
val DarkOutline = Color(0xFF8E90A2)
val DarkOutlineVariant = Color(0xFF3A3D4C)
val DarkInverseSurface = Color(0xFFE4E6F0)
val DarkInverseOnSurface = Color(0xFF2C303A)
val DarkSurfaceBright = Color(0xFF363B48)
val DarkSurfaceContainerLowest = Color(0xFF0B0E14)
val DarkSurfaceContainerLow = Color(0xFF181C25)
val DarkSurfaceContainer = Color(0xFF1D222C)
val DarkSurfaceContainerHigh = Color(0xFF272C38)
val DarkSurfaceContainerHighest = Color(0xFF323744)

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