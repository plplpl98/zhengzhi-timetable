package cn.edu.zzy.timetable.data

import org.json.JSONObject

object CourseParser {

    private val dayNames = mapOf(
        "一" to 1, "二" to 2, "三" to 3, "四" to 4,
        "五" to 5, "六" to 6, "日" to 7, "天" to 7,
    )

    fun fromJson(o: JSONObject): Course? {
        val name = o.optString("kcmc").ifBlank { o.optString("kcbm") }.trim()
        if (name.isBlank() || name == "null") return null

        val day = parseDay(o.optString("xqj").ifBlank { o.optString("xqjmc") }) ?: return null
        val sections = parseSections(o.optString("jcs"))
        val zcd = o.optString("zcd")
        return Course(
            name = name,
            teacher = clean(o.optString("xm")),
            room = clean(o.optString("cdmc")),
            campus = clean(o.optString("xqmc")),
            day = day,
            startSection = sections.first,
            endSection = sections.second,
            weeks = parseWeeks(zcd),
            rawWeeks = zcd,
            courseCode = clean(o.optString("kcbm")),
        )
    }

    fun parseDay(raw: String): Int? {
        val text = raw.trim()
        text.toIntOrNull()?.let { if (it in 1..7) return it }
        val char = text.firstOrNull { dayNames.containsKey(it.toString()) } ?: return null
        return dayNames[char.toString()]
    }

    /**
     * 解析正方 zcd，例如：
     * 1-16周 / 1-8,10-16周 / 3周 / 1-15周(单) / 2-16周(双) / 1-16周(1-2节)
     */
    fun parseWeeks(raw: String): Set<Int> {
        if (raw.isBlank()) return emptySet()
        val normalized = raw
            .replace('（', '(')
            .replace('）', ')')
            .replace('，', ',')
            .replace('；', ',')
            .replace(';', ',')
            .replace("－", "-")
            .replace("—", "-")
            .replace("~", "-")

        val result = sortedSetOf<Int>()
        normalized.split(',').forEach { segment ->
            val piece = segment.trim()
            if (piece.isEmpty()) return@forEach

            val odd = piece.contains("单")
            val even = piece.contains("双")
            val core = piece.substringBefore('(').replace("周", "").trim()
            val numbers = Regex("""\d+""").findAll(core)
                .mapNotNull { it.value.toIntOrNull() }
                .toList()
            if (numbers.isEmpty()) return@forEach

            val start = numbers.first()
            val end = if (numbers.size >= 2) numbers[1] else start
            for (week in start..maxOf(start, end)) {
                if (week !in 1..30) continue
                if (odd && week % 2 == 0) continue
                if (even && week % 2 == 1) continue
                result.add(week)
            }
        }
        return result
    }

    /** 解析 jcs："1-2" / "5" / "3-4节" / "0506"。 */
    fun parseSections(raw: String): Pair<Int, Int> {
        val cleaned = raw.trim()
            .replace("节", "")
            .replace("第", "")
            .replace(" ", "")
        if (cleaned.isBlank()) return 1 to 1

        Regex("""^(\d{2})(\d{2})$""").find(cleaned)?.let { match ->
            val start = match.groupValues[1].toIntOrNull() ?: 0
            val end = match.groupValues[2].toIntOrNull() ?: 0
            if (start in 1..20 && end in 1..20) return start to maxOf(start, end)
        }

        val parts = cleaned.split('-', '~')
        val start = parts.firstOrNull()?.toIntOrNull()?.coerceIn(1, 20) ?: 1
        val end = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(start, 20) ?: start
        return start to end
    }

    private fun clean(value: String): String =
        value.trim().takeUnless { it == "null" || it == "undefined" }.orEmpty()
}