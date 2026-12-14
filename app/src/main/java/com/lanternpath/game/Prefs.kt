package com.lanternpath.game

import android.content.Context
import java.time.LocalDate

/** Saved progress: unlocked level, hints, purchase state and the daily streak. */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("lantern_path", Context.MODE_PRIVATE)

    var level: Int
        get() = sp.getInt("level", 1)
        set(v) = sp.edit().putInt("level", v).apply()

    var hints: Int
        get() = sp.getInt("hints", STARTING_HINTS)
        set(v) = sp.edit().putInt("hints", v.coerceAtLeast(0)).apply()

    var adsRemoved: Boolean
        get() = sp.getBoolean("ads_removed", false)
        set(v) = sp.edit().putBoolean("ads_removed", v).apply()

    /** Levels finished since the last interstitial ad. */
    var levelsSinceAd: Int
        get() = sp.getInt("levels_since_ad", 0)
        set(v) = sp.edit().putInt("levels_since_ad", v).apply()

    var seenArrowTutorial: Boolean
        get() = sp.getBoolean("seen_arrows", false)
        set(v) = sp.edit().putBoolean("seen_arrows", v).apply()

    private var lastDaily: Int
        get() = sp.getInt("last_daily", 0)
        set(v) = sp.edit().putInt("last_daily", v).apply()

    private var streakRaw: Int
        get() = sp.getInt("streak", 0)
        set(v) = sp.edit().putInt("streak", v).apply()

    fun dailySolvedToday(): Boolean = lastDaily == todayKey()

    /** Streak shown to the player: it resets if they missed a day. */
    val streak: Int
        get() {
            val last = lastDaily
            return if (last == todayKey() || last == keyOf(LocalDate.now().minusDays(1))) streakRaw else 0
        }

    fun markDailySolved() {
        val today = todayKey()
        if (lastDaily == today) return
        val yesterday = keyOf(LocalDate.now().minusDays(1))
        streakRaw = if (lastDaily == yesterday) streakRaw + 1 else 1
        lastDaily = today
    }

    companion object {
        const val STARTING_HINTS = 3
        fun keyOf(d: LocalDate): Int = d.year * 10000 + d.monthValue * 100 + d.dayOfMonth
        fun todayKey(): Int = keyOf(LocalDate.now())
    }
}
