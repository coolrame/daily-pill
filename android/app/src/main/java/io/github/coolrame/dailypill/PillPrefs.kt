package io.github.coolrame.dailypill

import android.content.Context

class PillPrefs(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var token: String
        get() = sp.getString(KEY_TOKEN, "") ?: ""
        set(value) {
            sp.edit().putString(KEY_TOKEN, value.trim()).apply()
        }

    var baseUrl: String
        get() {
            val saved = sp.getString(KEY_BASE_URL, null)
            return if (saved.isNullOrBlank()) DEFAULT_BASE_URL else saved.trim()
        }
        set(value) {
            val next = value.trim().ifBlank { DEFAULT_BASE_URL }
            sp.edit().putString(KEY_BASE_URL, next).apply()
        }

    fun save(status: PillStatus) {
        sp.edit()
            .putString(KEY_DATE, status.date)
            .putBoolean(KEY_TAKEN, status.taken)
            .putString(KEY_TIME, status.time)
            .putString(KEY_PERIOD, status.period)
            .putString(KEY_CLOCK, status.clock)
            .putString(KEY_KO_TIME, status.koTime)
            .putString(KEY_TEXT, status.text)
            .putInt(KEY_STREAK, status.streak)
            .apply()
    }

    fun load(): PillStatus? {
        if (!sp.contains(KEY_DATE)) return null
        return PillStatus(
            ok = true,
            date = sp.getString(KEY_DATE, "") ?: "",
            taken = sp.getBoolean(KEY_TAKEN, false),
            time = sp.getString(KEY_TIME, "") ?: "",
            period = sp.getString(KEY_PERIOD, "") ?: "",
            clock = sp.getString(KEY_CLOCK, "") ?: "",
            koTime = sp.getString(KEY_KO_TIME, "") ?: "",
            text = sp.getString(KEY_TEXT, "") ?: "",
            streak = sp.getInt(KEY_STREAK, 0)
        )
    }

    /** 오늘(Asia/Seoul) 기록만 돌려준다. 날짜가 지났으면 null → 자정에 자동으로 "아직 안 먹음"으로 렌더된다. */
    fun loadToday(): PillStatus? {
        val s = load() ?: return null
        return if (s.date == PillOps.todaySeoul()) s else null
    }

    companion object {
        const val DEFAULT_BASE_URL =
            "https://script.google.com/macros/s/AKfycbytbJXNifUg9ita-8BJqW_bJoMhEcG2Y035-sXS_gEHti4d4ZHJEjX-ZOm36Kt32sghtw/exec"
        private const val PREFS = "pill_prefs"
        private const val KEY_TOKEN = "token"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_DATE = "st_date"
        private const val KEY_TAKEN = "st_taken"
        private const val KEY_TIME = "st_time"
        private const val KEY_PERIOD = "st_period"
        private const val KEY_CLOCK = "st_clock"
        private const val KEY_KO_TIME = "st_ko_time"
        private const val KEY_TEXT = "st_text"
        private const val KEY_STREAK = "st_streak"
    }
}
