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
    INDIGO("indigo", "靛蓝"),
    JADE("jade", "青碧"),
    SUNSET("sunset", "暖橙"),
    INK("ink", "纯黑"),
    DYNAMIC("dynamic", "动态取色"),
    ;

    companion object {
        fun fromKey(key: String?): ThemePalette =
            entries.firstOrNull { it.key == key } ?: INDIGO

        /** Android 12 起才支持按壁纸取色。 */
        fun supportsDynamic(): Boolean =
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    }
}
