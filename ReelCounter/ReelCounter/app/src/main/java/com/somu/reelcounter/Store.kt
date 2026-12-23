package com.somu.reelcounter

import android.content.Context
import java.time.LocalDate

class Store(c: Context) {
    private val p = c.getSharedPreferences("reels", Context.MODE_PRIVATE)
    private fun day(ago: Long = 0) = LocalDate.now().minusDays(ago).toString()

    fun get(key: String, def: Int = 0) = p.getInt(key, def)
    fun set(key: String, v: Int) = p.edit().putInt(key, v).apply()

    fun count(ago: Long = 0) = get("count_" + day(ago))
    fun seconds(ago: Long = 0) = get("sec_" + day(ago))
    fun addReel() = set("count_" + day(), count() + 1)
    fun addSeconds(s: Int) = set("sec_" + day(), seconds() + s)

    var dailyLimit get() = get("daily", 100); set(v) = set("daily", v)
    var sessionLimit get() = get("session", 30); set(v) = set("session", v)
    var block get() = get("block", 1) == 1; set(v) = set("block", if (v) 1 else 0)
    var overlay get() = get("overlay", 1) == 1; set(v) = set("overlay", if (v) 1 else 0)
    var minuteLimit get() = get("minutes", 60); set(v) = set("minutes", v)
    var cooldown get() = get("cooldown", 10); set(v) = set("cooldown", v)
    var quietFrom get() = get("qfrom", 0); set(v) = set("qfrom", v)
    var quietTo get() = get("qto", 0); set(v) = set("qto", v)
    var strict get() = get("strict_" + day()) == 1; set(v) = set("strict_" + day(), if (v) 1 else 0)

    fun isQuiet(): Boolean {
        val h = java.time.LocalTime.now().hour
        return if (quietFrom <= quietTo) h >= quietFrom && h < quietTo
        else h >= quietFrom || h < quietTo
    }

    // past days in a row that were used and stayed within the daily limit
    fun streak(): Int {
        var n = 0
        while (n < 365 && count(n + 1L) in 1..dailyLimit) n++
        return n
    }
    var breakUntil get() = p.getLong("break", 0L); set(v) = p.edit().putLong("break", v).apply()
    var focusUntil get() = p.getLong("focus", 0L); set(v) = p.edit().putLong("focus", v).apply()
    var warned get() = get("warn_" + day()); set(v) = set("warn_" + day(), v)

    // 0 = fresh brain, 1 = fully lazy
    fun rot() = (count().toFloat() / (dailyLimit + extra)).coerceIn(0f, 1f)
    fun mood() = when {
        rot() < 0.25f -> "Fresh and sharp"
        rot() < 0.5f -> "Getting distracted"
        rot() < 0.8f -> "Feeling lazy"
        rot() < 1f -> "Brain is melting"
        else -> "Fully fried. Go outside!"
    }
    var pauseEvery get() = get("pause", 20); set(v) = set("pause", v)
    fun total() = (0L..364L).sumOf { count(it) }
    var extra get() = get("extra_" + day()); set(v) = set("extra_" + day(), v)
}
