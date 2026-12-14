package com.weiqi.start.data

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class WeiQiPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var guardEnabled: Boolean
        get() = prefs.getBoolean(KEY_GUARD_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_GUARD_ENABLED, value).apply()

    var blockedPackages: Set<String>
        get() = prefs.getStringSet(KEY_BLOCKED_PACKAGES, null)?.toSet()
            ?: PromptTemplates.defaultBlockedPackages()
        set(value) = prefs.edit().putStringSet(KEY_BLOCKED_PACKAGES, value.toSet()).apply()

    var aiAppPackage: String?
        get() = prefs.getString(KEY_AI_APP_PACKAGE, null)?.takeIf { it.isNotBlank() }
        set(value) = prefs.edit().putString(KEY_AI_APP_PACKAGE, value ?: "").apply()

    var studyTopic: String
        get() = prefs.getString(KEY_STUDY_TOPIC, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STUDY_TOPIC, value.trim()).apply()

    var selectedPromptId: String
        get() = prefs.getString(KEY_PROMPT_ID, PromptTemplates.builtIn.first().id)
            ?: PromptTemplates.builtIn.first().id
        set(value) = prefs.edit().putString(KEY_PROMPT_ID, value).apply()

    var customPrompt: String
        get() = prefs.getString(KEY_CUSTOM_PROMPT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_PROMPT, value).apply()

    var pauseSeconds: Int
        get() = prefs.getInt(KEY_PAUSE_SECONDS, 5).coerceIn(3, 15)
        set(value) = prefs.edit().putInt(KEY_PAUSE_SECONDS, value.coerceIn(3, 15)).apply()

    /** 0 means strict mode (no "play a bit more" buffer allowed). */
    var bufferMinutes: Int
        get() = prefs.getInt(KEY_BUFFER_MINUTES, 5).coerceIn(0, 15)
        set(value) = prefs.edit().putInt(KEY_BUFFER_MINUTES, value.coerceIn(0, 15)).apply()

    var microStudyMinutes: Int
        get() = prefs.getInt(KEY_MICRO_STUDY_MINUTES, 2).coerceIn(1, 30)
        set(value) = prefs.edit().putInt(KEY_MICRO_STUDY_MINUTES, value.coerceIn(1, 30)).apply()

    fun getRenderedPrompt(): String {
        return PromptTemplates.render(selectedPromptId, studyTopic, customPrompt)
    }

    fun getTodayStats(): DailyStats {
        ensureTodayBucket()
        return DailyStats(
            startsCount = prefs.getInt(KEY_TODAY_STARTS, 0),
            blockedCount = prefs.getInt(KEY_TODAY_BLOCKED, 0),
            extensionsCount = prefs.getInt(KEY_TODAY_EXTENSIONS, 0),
            streakDays = computeVisibleStreak()
        )
    }

    fun recordBlockedEvent() {
        ensureTodayBucket()
        val next = prefs.getInt(KEY_TODAY_BLOCKED, 0) + 1
        prefs.edit().putInt(KEY_TODAY_BLOCKED, next).apply()
    }

    fun recordExtensionEvent() {
        ensureTodayBucket()
        val next = prefs.getInt(KEY_TODAY_EXTENSIONS, 0) + 1
        prefs.edit().putInt(KEY_TODAY_EXTENSIONS, next).apply()
    }

    fun recordStudyStartSuccess() {
        ensureTodayBucket()
        val today = todayStr()
        val nextStarts = prefs.getInt(KEY_TODAY_STARTS, 0) + 1
        val lastStartDate = prefs.getString(KEY_LAST_START_DATE, null)
        val currentStreak = prefs.getInt(KEY_STREAK_DAYS, 0)

        val newStreak = when {
            lastStartDate == today -> currentStreak.coerceAtLeast(1)
            lastStartDate == yesterdayStr() -> currentStreak + 1
            else -> 1
        }

        prefs.edit()
            .putInt(KEY_TODAY_STARTS, nextStarts)
            .putInt(KEY_STREAK_DAYS, newStreak)
            .putString(KEY_LAST_START_DATE, today)
            .apply()
    }

    private fun computeVisibleStreak(): Int {
        val lastStartDate = prefs.getString(KEY_LAST_START_DATE, null) ?: return 0
        return if (lastStartDate == todayStr() || lastStartDate == yesterdayStr()) {
            prefs.getInt(KEY_STREAK_DAYS, 0)
        } else {
            0
        }
    }

    private fun ensureTodayBucket() {
        val today = todayStr()
        val storedDay = prefs.getString(KEY_STATS_DAY, null)
        if (storedDay != today) {
            prefs.edit()
                .putString(KEY_STATS_DAY, today)
                .putInt(KEY_TODAY_STARTS, 0)
                .putInt(KEY_TODAY_BLOCKED, 0)
                .putInt(KEY_TODAY_EXTENSIONS, 0)
                .apply()
        }
    }

    private fun todayStr(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

    private fun yesterdayStr(): String =
        LocalDate.now().minusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE)

    companion object {
        private const val PREFS_NAME = "weiqi_prefs"
        private const val KEY_GUARD_ENABLED = "guard_enabled"
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_AI_APP_PACKAGE = "ai_app_package"
        private const val KEY_STUDY_TOPIC = "study_topic"
        private const val KEY_PROMPT_ID = "prompt_id"
        private const val KEY_CUSTOM_PROMPT = "custom_prompt"
        private const val KEY_PAUSE_SECONDS = "pause_seconds"
        private const val KEY_BUFFER_MINUTES = "buffer_minutes"
        private const val KEY_MICRO_STUDY_MINUTES = "micro_study_minutes"

        private const val KEY_STATS_DAY = "stats_day"
        private const val KEY_TODAY_STARTS = "today_starts"
        private const val KEY_TODAY_BLOCKED = "today_blocked"
        private const val KEY_TODAY_EXTENSIONS = "today_extensions"
        private const val KEY_STREAK_DAYS = "streak_days"
        private const val KEY_LAST_START_DATE = "last_start_date"
    }
}

data class DailyStats(
    val startsCount: Int,
    val blockedCount: Int,
    val extensionsCount: Int,
    val streakDays: Int
)
