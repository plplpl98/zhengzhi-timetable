package cn.edu.zzy.timetable.data

/** 明暗模式。 */
enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色"),
    ;

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/** 主题强调色。 */
enum class ThemePalette(val key: String, val label: String) {
    INDIGO("indigo", "墨蓝"),
    JADE("jade", "青碧"),
    SUNSET("sunset", "暖橙"),
    VIOLET("violet", "紫罗兰"),
    ;

    companion object {
        fun fromKey(key: String?): ThemePalette =
            entries.firstOrNull { it.key == key } ?: INDIGO
    }
}