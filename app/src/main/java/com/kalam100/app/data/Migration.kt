package com.kalam100.app.data

/**
 * Pure Kotlin JSON codec + zero-loss migrator for v1 (board_state_v1),
 * v2 (board_state_v2), v3 (board_state_v3), and v4 (goals_state_v4).
 *
 * Keeping this pure Kotlin (zero Android / org.json dependencies) allows full
 * JVM unit testing of real upgrade migrations without stubs.
 */
object AppStateCodec {

    fun encodeAppState(state: AppState): String {
        val sb = StringBuilder(1024)
        sb.append("{\n")
        sb.append("  \"version\": 4,\n")
        sb.append("  \"activeGoalId\": ").append(q(state.activeGoalId)).append(",\n")
        sb.append("  \"lastSavedAt\": ").append(state.lastSavedAt).append(",\n")

        // Settings
        val s = state.settings
        sb.append("  \"settings\": {\n")
        sb.append("    \"currencyCode\": ").append(q(s.currencyCode)).append(",\n")
        sb.append("    \"currencySymbol\": ").append(q(s.currencySymbol)).append(",\n")
        sb.append("    \"themeMode\": ").append(q(s.themeMode)).append(",\n")
        sb.append("    \"accentTheme\": ").append(q(s.accentTheme)).append(",\n")
        sb.append("    \"language\": ").append(q(s.language)).append(",\n")
        sb.append("    \"confirmUntick\": ").append(s.confirmUntick).append(",\n")
        sb.append("    \"reminderEnabled\": ").append(s.reminderEnabled).append(",\n")
        sb.append("    \"reminderHour\": ").append(s.reminderHour).append(",\n")
        sb.append("    \"reminderMinute\": ").append(s.reminderMinute).append(",\n")
        sb.append("    \"savingDayOfWeek\": ").append(s.savingDayOfWeek).append(",\n")
        sb.append("    \"snoozeHour\": ").append(s.snoozeHour).append(",\n")
        sb.append("    \"snoozeMinute\": ").append(s.snoozeMinute).append(",\n")
        sb.append("    \"quietStartHour\": ").append(s.quietStartHour).append(",\n")
        sb.append("    \"quietEndHour\": ").append(s.quietEndHour).append(",\n")
        sb.append("    \"streakNudgeEnabled\": ").append(s.streakNudgeEnabled).append(",\n")
        sb.append("    \"milestoneNotifEnabled\": ").append(s.milestoneNotifEnabled).append(",\n")
        sb.append("    \"welcomeSeen\": ").append(s.welcomeSeen).append(",\n")
        sb.append("    \"appIcon\": ").append(q(s.appIcon)).append(",\n")
        sb.append("    \"soundEnabled\": ").append(s.soundEnabled).append(",\n")
        sb.append("    \"userName\": ").append(q(s.userName)).append(",\n")
        sb.append("    \"introSeen\": ").append(s.introSeen).append(",\n")
        sb.append("    \"namePromptSeen\": ").append(s.namePromptSeen).append("\n")
        sb.append("  },\n")

        // Goals
        sb.append("  \"goals\": [\n")
        state.goals.forEachIndexed { idx, g ->
            sb.append("    {\n")
            sb.append("      \"id\": ").append(q(g.id)).append(",\n")
            sb.append("      \"title\": ").append(q(g.title)).append(",\n")
            sb.append("      \"startAmount\": ").append(g.startAmount).append(",\n")
            sb.append("      \"stepAmount\": ").append(g.stepAmount).append(",\n")
            sb.append("      \"boxCount\": ").append(g.boxCount).append(",\n")
            sb.append("      \"columns\": ").append(g.columns).append(",\n")
            sb.append("      \"targetYear\": ").append(g.targetYear).append(",\n")
            sb.append("      \"targetDateMs\": ").append(g.targetDateMs).append(",\n")
            sb.append("      \"archived\": ").append(g.archived).append(",\n")
            sb.append("      \"createdAt\": ").append(g.createdAt).append(",\n")
            sb.append("      \"lastSavedAt\": ").append(g.lastSavedAt).append(",\n")
            sb.append("      \"savingDayOfWeek\": ").append(g.savingDayOfWeek).append(",\n")
            sb.append("      \"potLocationTag\": ").append(q(g.potLocationTag)).append(",\n")
            sb.append("      \"potLocationNote\": ").append(q(g.potLocationNote)).append(",\n")
            sb.append("      \"lastPotCheckMs\": ").append(g.lastPotCheckMs).append(",\n")
            sb.append("      \"lastPotCheckNote\": ").append(q(g.lastPotCheckNote)).append(",\n")
            sb.append("      \"notificationsEnabled\": ").append(g.notificationsEnabled).append(",\n")
            sb.append("      \"accentTheme\": ").append(q(g.accentTheme)).append(",\n")
            sb.append("      \"lastStreakNudgeWeekIndex\": ").append(g.lastStreakNudgeWeekIndex).append(",\n")
            sb.append("      \"notifiedMilestones\": [")
            g.notifiedMilestones.sorted().forEachIndexed { i, m ->
                if (i > 0) sb.append(",")
                sb.append(m)
            }
            sb.append("],\n")

            if (g.customAmounts.size == g.boxCount && g.customAmounts.isNotEmpty()) {
                sb.append("      \"customAmounts\": [")
                g.customAmounts.forEachIndexed { i, amt ->
                    if (i > 0) sb.append(",")
                    sb.append(amt)
                }
                sb.append("],\n")
            }

            sb.append("      \"ticked\": {")
            val tickedEntries = g.ticked.entries.sortedBy { it.key }
            tickedEntries.forEachIndexed { i, (k, v) ->
                if (i > 0) sb.append(",")
                sb.append(q(k.toString())).append(":").append(v)
            }
            sb.append("},\n")

            sb.append("      \"notes\": {")
            val noteEntries = g.notes.entries.filter { it.value.isNotBlank() }.sortedBy { it.key }
            noteEntries.forEachIndexed { i, (k, v) ->
                if (i > 0) sb.append(",")
                sb.append(q(k.toString())).append(":").append(q(v))
            }
            sb.append("}\n")
            sb.append("    }")
            if (idx < state.goals.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ]\n")
        sb.append("}")
        return sb.toString()
    }

    /**
     * Parses v4 multi-goal JSON OR automatically migrates legacy v1/v2/v3 single-board JSON.
     */
    fun decodeAny(raw: String): AppState {
        val obj = MiniJson.parse(raw) as? Map<*, *> ?: return AppState()
        val version = obj.longVal("version", 1L).toInt()
        return if (version >= 4 || obj.containsKey("goals")) {
            decodeV4(obj)
        } else {
            migrateLegacySingleBoard(obj)
        }
    }

    private fun decodeV4(root: Map<*, *>): AppState {
        val settingsMap = root["settings"] as? Map<*, *>
        val symbol = settingsMap?.strVal("currencySymbol", AppSettings.DEFAULT_CURRENCY_SYMBOL)
            ?.ifBlank { AppSettings.DEFAULT_CURRENCY_SYMBOL }
            ?: AppSettings.DEFAULT_CURRENCY_SYMBOL
        val codeRaw = settingsMap?.strVal("currencyCode", "") ?: ""
        val code = codeRaw.ifBlank {
            CurrencyCatalog.findBySymbol(symbol)?.code ?: AppSettings.DEFAULT_CURRENCY_CODE
        }
        val rawAccent = settingsMap?.strVal("accentTheme", AppSettings.ACCENT_GREEN)
            ?.lowercase()
            ?.takeIf { it in AppSettings.ALL_ACCENTS }
            ?: AppSettings.ACCENT_GREEN

        val settings = AppSettings(
            currencyCode = code,
            currencySymbol = symbol,
            themeMode = settingsMap?.strVal("themeMode", AppSettings.THEME_SYSTEM)
                ?.ifBlank { AppSettings.THEME_SYSTEM } ?: AppSettings.THEME_SYSTEM,
            accentTheme = rawAccent,
            language = settingsMap?.strVal("language", AppSettings.LANG_SYSTEM)
                ?.ifBlank { AppSettings.LANG_SYSTEM } ?: AppSettings.LANG_SYSTEM,
            confirmUntick = settingsMap?.boolVal("confirmUntick", false) ?: false,
            reminderEnabled = settingsMap?.boolVal("reminderEnabled", false) ?: false,
            reminderHour = (settingsMap?.longVal("reminderHour", 20L) ?: 20L).toInt().coerceIn(0, 23),
            reminderMinute = (settingsMap?.longVal("reminderMinute", 0L) ?: 0L).toInt().coerceIn(0, 59),
            savingDayOfWeek = (settingsMap?.longVal("savingDayOfWeek", java.util.Calendar.FRIDAY.toLong())
                ?: java.util.Calendar.FRIDAY.toLong()).toInt().coerceIn(1, 7),
            snoozeHour = (settingsMap?.longVal("snoozeHour", 19L) ?: 19L).toInt().coerceIn(0, 23),
            snoozeMinute = (settingsMap?.longVal("snoozeMinute", 0L) ?: 0L).toInt().coerceIn(0, 59),
            quietStartHour = (settingsMap?.longVal("quietStartHour", 22L) ?: 22L).toInt().coerceIn(0, 23),
            quietEndHour = (settingsMap?.longVal("quietEndHour", 7L) ?: 7L).toInt().coerceIn(0, 23),
            streakNudgeEnabled = settingsMap?.boolVal("streakNudgeEnabled", true) ?: true,
            milestoneNotifEnabled = settingsMap?.boolVal("milestoneNotifEnabled", true) ?: true,
            welcomeSeen = if (settingsMap?.containsKey("welcomeSeen") == true) {
                settingsMap.boolVal("welcomeSeen", true)
            } else {
                true // Existing users upgrading from v2.5.1 or earlier must NOT be forced through welcome
            },
            appIcon = AppIconCatalog.validOrDefault(settingsMap?.strVal("appIcon", AppIconCatalog.DEFAULT_ID)),
            soundEnabled = settingsMap?.boolVal("soundEnabled", true) ?: true,
            userName = settingsMap?.strVal("userName", "")?.trim() ?: "",
            introSeen = if (settingsMap?.containsKey("introSeen") == true) {
                settingsMap.boolVal("introSeen", true)
            } else {
                true // Existing users upgrading from v2.6.3 or earlier go straight to Home
            },
            namePromptSeen = if (settingsMap?.containsKey("namePromptSeen") == true) {
                settingsMap.boolVal("namePromptSeen", true)
            } else {
                true // Existing users upgrading are not blocked by first-time name prompt
            }
        )

        val goalsList = (root["goals"] as? List<*>)?.mapNotNull { item ->
            val gMap = item as? Map<*, *> ?: return@mapNotNull null
            parseGoalMap(gMap, GoalBoard.newGoalId(), settings.accentTheme)
        }.orEmpty()

        val goals = if (goalsList.isEmpty()) listOf(GoalBoard()) else goalsList
        val activeId = root.strVal("activeGoalId", goals.first().id)
            .takeIf { id -> goals.any { it.id == id } } ?: goals.first().id
        val lastSaved = root.longVal("lastSavedAt", 0L)

        return AppState(
            goals = goals,
            activeGoalId = activeId,
            settings = settings,
            lastSavedAt = lastSaved
        )
    }

    /**
     * Migrates v1.0.0 (`board_state_v1`), intermediate v2 (`board_state_v2`),
     * and v1.1.0 (`board_state_v3`) single-board JSON into a v4 AppState with
     * the existing board preserved untouched as the first goal.
     */
    private fun migrateLegacySingleBoard(root: Map<*, *>): AppState {
        val step = root.longVal("stepAmount", GoalBoard.DEFAULT_STEP.toLong()).toInt().coerceIn(1, 100000)
        // v1.0.0 did not store startAmount and always computed amountFor(i) = i * stepAmount.
        val hasStart = root.containsKey("startAmount")
        val presetId = root.strVal("preset", "")
        val start = when {
            hasStart -> root.longVal("startAmount", step.toLong()).toInt().coerceIn(1, 100000)
            presetId == "kalam_100_lakh" -> 10
            else -> step
        }
        val boxCount = root.longVal("boxCount", GoalBoard.DEFAULT_BOX_COUNT.toLong()).toInt().coerceIn(1, 400)
        val columns = root.longVal("columns", GoalBoard.recommendedColumns(boxCount).toLong()).toInt().coerceIn(2, 15)
        val title = root.strVal("title", GoalBoard.DEFAULT_TITLE).ifBlank { GoalBoard.DEFAULT_TITLE }
        val lastSaved = root.longVal("lastSavedAt", 0L)

        val currencySymbol = root.strVal("currency", AppSettings.DEFAULT_CURRENCY_SYMBOL)
            .ifBlank { AppSettings.DEFAULT_CURRENCY_SYMBOL }
        val currencyCode = root.strVal("currencyCode", "").ifBlank {
            CurrencyCatalog.findBySymbol(currencySymbol)?.code ?: currencySymbol.uppercase()
        }
        val themeMode = root.strVal("themeMode", AppSettings.THEME_SYSTEM)
            .ifBlank { AppSettings.THEME_SYSTEM }

        val ticked = parseTickedMap(root["ticked"], boxCount)
        val notes = parseNotesMap(root["notes"], boxCount)

        val migratedGoal = GoalBoard(
            id = GoalBoard.DEFAULT_GOAL_ID,
            title = title,
            startAmount = start,
            stepAmount = step,
            boxCount = boxCount,
            columns = columns,
            targetYear = GoalBoard.DEFAULT_TARGET_YEAR,
            targetDateMs = 0L,
            archived = false,
            ticked = ticked,
            notes = notes,
            createdAt = if (lastSaved > 0L) lastSaved else System.currentTimeMillis(),
            lastSavedAt = lastSaved
        )

        val settings = AppSettings(
            currencyCode = currencyCode,
            currencySymbol = currencySymbol,
            themeMode = themeMode,
            welcomeSeen = true
        )

        return AppState(
            goals = listOf(migratedGoal),
            activeGoalId = migratedGoal.id,
            settings = settings,
            lastSavedAt = lastSaved
        )
    }

    private fun parseGoalMap(map: Map<*, *>, fallbackId: String, fallbackAccent: String = ""): GoalBoard {
        val id = map.strVal("id", fallbackId).ifBlank { fallbackId }
        val title = map.strVal("title", GoalBoard.DEFAULT_TITLE).ifBlank { GoalBoard.DEFAULT_TITLE }
        val step = map.longVal("stepAmount", GoalBoard.DEFAULT_STEP.toLong()).toInt().coerceIn(1, 100000)
        val start = map.longVal("startAmount", step.toLong()).toInt().coerceIn(1, 100000)
        val boxCount = map.longVal("boxCount", GoalBoard.DEFAULT_BOX_COUNT.toLong()).toInt().coerceIn(1, 400)
        val columns = map.longVal("columns", GoalBoard.recommendedColumns(boxCount).toLong()).toInt().coerceIn(2, 15)
        val targetYear = map.longVal("targetYear", GoalBoard.DEFAULT_TARGET_YEAR.toLong()).toInt().coerceIn(2024, 2100)
        val targetDateMs = map.longVal("targetDateMs", 0L).coerceAtLeast(0L)
        val archived = map.boolVal("archived", false)
        val lastSavedAt = map.longVal("lastSavedAt", 0L).coerceAtLeast(0L)
        val createdAt = map.longVal("createdAt", System.currentTimeMillis()).coerceAtLeast(0L)
        val ticked = parseTickedMap(map["ticked"], boxCount)
        val notes = parseNotesMap(map["notes"], boxCount)
        val customAmounts = (map["customAmounts"] as? List<*>)?.mapNotNull { item ->
            when (item) {
                is Number -> item.toLong().takeIf { it >= 0L }
                is String -> item.toLongOrNull()?.takeIf { it >= 0L }
                else -> null
            }
        }?.takeIf { it.size == boxCount }.orEmpty()
        return GoalBoard(
            id = id,
            title = title,
            startAmount = start,
            stepAmount = step,
            boxCount = boxCount,
            columns = columns,
            targetYear = targetYear,
            targetDateMs = targetDateMs,
            archived = archived,
            customAmounts = customAmounts,
            ticked = ticked,
            notes = notes,
            createdAt = createdAt,
            lastSavedAt = lastSavedAt,
            savingDayOfWeek = map.longVal("savingDayOfWeek", 0L).toInt().let { if (it in 1..7) it else 0 },
            potLocationTag = map.strVal("potLocationTag", "").trim(),
            potLocationNote = map.strVal("potLocationNote", "").trim(),
            lastPotCheckMs = map.longVal("lastPotCheckMs", 0L).coerceAtLeast(0L),
            lastPotCheckNote = map.strVal("lastPotCheckNote", "").trim(),
            notificationsEnabled = map.boolVal("notificationsEnabled", true),
            notifiedMilestones = (map["notifiedMilestones"] as? List<*>)?.mapNotNull { item ->
                when (item) {
                    is Number -> item.toInt()
                    is String -> item.toIntOrNull()
                    else -> null
                }
            }?.toSet().orEmpty(),
            lastStreakNudgeWeekIndex = map.longVal("lastStreakNudgeWeekIndex", 0L),
            accentTheme = if (!map.containsKey("accentTheme")) {
                fallbackAccent
            } else {
                map.strVal("accentTheme", "").lowercase().takeIf { it in AppSettings.ALL_ACCENTS } ?: ""
            }
        )
    }

    private fun parseTickedMap(raw: Any?, boxCount: Int): Map<Int, Long> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        val out = LinkedHashMap<Int, Long>()
        for ((k, v) in map) {
            val idx = k?.toString()?.toIntOrNull() ?: continue
            if (idx !in 1..boxCount) continue
            val ts = when (v) {
                is Number -> v.toLong()
                is String -> v.toLongOrNull() ?: System.currentTimeMillis()
                else -> System.currentTimeMillis()
            }
            out[idx] = ts
        }
        return out
    }

    private fun parseNotesMap(raw: Any?, boxCount: Int): Map<Int, String> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        val out = LinkedHashMap<Int, String>()
        for ((k, v) in map) {
            val idx = k?.toString()?.toIntOrNull() ?: continue
            if (idx !in 1..boxCount) continue
            val text = v?.toString()?.trim().orEmpty()
            if (text.isNotEmpty()) out[idx] = text
        }
        return out
    }

    private fun q(s: String): String {
        val sb = StringBuilder(s.length + 2)
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch < ' ') {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun Map<*, *>.strVal(key: String, default: String): String =
        (this[key] as? String) ?: default

    private fun Map<*, *>.longVal(key: String, default: Long): Long = when (val v = this[key]) {
        is Number -> v.toLong()
        is String -> v.toLongOrNull() ?: default
        else -> default
    }

    private fun Map<*, *>.boolVal(key: String, default: Boolean): Boolean = when (val v = this[key]) {
        is Boolean -> v
        is String -> v.equals("true", ignoreCase = true)
        else -> default
    }
}

/**
 * Minimal strict JSON recursive-descent parser (objects, arrays, strings, numbers, booleans, null).
 */
internal object MiniJson {
    fun parse(input: String): Any? {
        val parser = Parser(input)
        val result = parser.readValue()
        parser.skipWs()
        return result
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun readValue(): Any? {
            skipWs()
            if (pos >= s.length) error("Unexpected end of JSON")
            return when (s[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> { expectLiteral("true"); true }
                'f' -> { expectLiteral("false"); false }
                'n' -> { expectLiteral("null"); null }
                else -> readNumber()
            }
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < s.length && s[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWs()
                if (pos >= s.length || s[pos] != '"') error("Expected string key at $pos")
                val key = readString()
                skipWs()
                if (pos >= s.length || s[pos] != ':') error("Expected ':' at $pos")
                pos++
                map[key] = readValue()
                skipWs()
                if (pos >= s.length) error("Unterminated object")
                when (s[pos]) {
                    ',' -> pos++
                    '}' -> { pos++; return map }
                    else -> error("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun readArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWs()
            if (pos < s.length && s[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(readValue())
                skipWs()
                if (pos >= s.length) error("Unterminated array")
                when (s[pos]) {
                    ',' -> pos++
                    ']' -> { pos++; return list }
                    else -> error("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun readString(): String {
            pos++ // opening '"'
            val sb = StringBuilder()
            while (pos < s.length) {
                val ch = s[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    if (pos >= s.length) error("Unterminated escape")
                    when (val esc = s[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = s.substring(pos, (pos + 4).coerceAtMost(s.length))
                            pos += 4
                            sb.append(hex.toInt(16).toChar())
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun readNumber(): Number {
            val start = pos
            if (s[pos] == '-') pos++
            while (pos < s.length && s[pos].isDigit()) pos++
            var isFloat = false
            if (pos < s.length && s[pos] == '.') {
                isFloat = true
                pos++
                while (pos < s.length && s[pos].isDigit()) pos++
            }
            if (pos < s.length && (s[pos] == 'e' || s[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) pos++
                while (pos < s.length && s[pos].isDigit()) pos++
            }
            val token = s.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun expectLiteral(lit: String) {
            if (!s.startsWith(lit, pos)) error("Expected $lit at $pos")
            pos += lit.length
        }
    }
}
