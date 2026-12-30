package com.kalam100.app.data

import android.content.Context

class AppRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppState {
        // 1. Prefer v4 multi-goal state if already migrated
        val v4Raw = prefs.getString(KEY_GOALS_V4, null)
        if (v4Raw != null) {
            return runCatching { AppStateCodec.decodeAny(v4Raw) }.getOrElse {
                loadLegacyFallback()
            }
        }
        // 2. One-time zero-loss migration from v3 -> v2 -> v1 (NEVER deletes old keys!)
        val migrated = loadLegacyFallback()
        if (hasAnyLegacyKey()) {
            save(migrated, synchronous = true)
        }
        return migrated
    }

    private fun hasAnyLegacyKey(): Boolean =
        prefs.contains(KEY_LEGACY_V3) || prefs.contains(KEY_LEGACY_V2) || prefs.contains(KEY_LEGACY_V1)

    private fun loadLegacyFallback(): AppState {
        val candidates = listOf(KEY_LEGACY_V3, KEY_LEGACY_V2, KEY_LEGACY_V1)
        for (key in candidates) {
            val raw = prefs.getString(key, null) ?: continue
            val parsed = runCatching { AppStateCodec.decodeAny(raw) }.getOrNull()
            if (parsed != null) return parsed
        }
        return AppState()
    }

    fun save(state: AppState, synchronous: Boolean = false): Pair<Boolean, Long> {
        val now = System.currentTimeMillis()
        val stamped = state.copy(lastSavedAt = now)
        val json = AppStateCodec.encodeAppState(stamped)
        val editor = prefs.edit().putString(KEY_GOALS_V4, json)
        val ok = if (synchronous) {
            editor.commit()
        } else {
            editor.apply()
            true
        }
        return ok to now
    }

    fun exportJson(state: AppState): String = AppStateCodec.encodeAppState(state)

    fun importJson(raw: String): AppState = AppStateCodec.decodeAny(raw)

    companion object {
        const val PREFS_NAME = "kalam100_prefs"
        private const val KEY_GOALS_V4 = "goals_state_v4"
        private const val KEY_LEGACY_V3 = "board_state_v3"
        private const val KEY_LEGACY_V2 = "board_state_v2"
        private const val KEY_LEGACY_V1 = "board_state_v1"
    }
}
