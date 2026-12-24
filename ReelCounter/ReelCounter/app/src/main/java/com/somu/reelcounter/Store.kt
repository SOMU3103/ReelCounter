package com.somu.reelcounter

import android.content.Context
import java.time.LocalDate

class Store(c: Context) {
    private val app = c.applicationContext
    private val p = c.getSharedPreferences("reels", Context.MODE_PRIVATE)
    private fun day(ago: Long = 0) = LocalDate.now().minusDays(ago).toString()

    fun get(key: String, def: Int = 0) = p.getInt(key, def)
    fun set(key: String, v: Int) = p.edit().putInt(key, v).apply()

    fun count(ago: Long = 0) = get("count_" + day(ago))
    fun seconds(ago: Long = 0) = get("sec_" + day(ago))
    fun addReel() {
        set("count_" + day(), count() + 1)
        set("lim_" + day(), dailyLimit)
        ReelWidget.refresh(app)
    }
    fun resetToday() {
        listOf("count_", "sec_", "extra_", "warn_").forEach { set(it + day(), 0) }
        breakUntil = 0L
        ReelWidget.refresh(app)
    }
    fun opens(ago: Long = 0) = get("opens_" + day(ago))
    fun igSeconds(ago: Long = 0) = get("ig_" + day(ago))
    fun addOpen() = set("opens_" + day(), opens() + 1)
    fun addIgSeconds(s: Int) = set("ig_" + day(), igSeconds() + s)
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

    // master switch: off = count only, never warn or block
    var enabled get() = get("enabled", 1) == 1; set(v) = set("enabled", if (v) 1 else 0)

    val defaults = linkedMapOf(
        "Chill" to listOf(150, 50, 120, 5, 0, 0, 0, 1),
        "Balanced" to listOf(60, 25, 60, 10, 20, 0, 0, 1),
        "Monk" to listOf(20, 10, 20, 30, 5, 0, 0, 1))
    fun templates() = org.json.JSONObject(p.getString("templates", "{}") ?: "{}").also { t ->
        defaults.forEach { (n, v) -> if (!t.has(n)) t.put(n, org.json.JSONArray(v)) }
    }
    private fun write(t: org.json.JSONObject) = p.edit().putString("templates", t.toString()).apply()
    fun saveTemplate(name: String) = write(templates().put(name, org.json.JSONArray(listOf(
        dailyLimit, sessionLimit, minuteLimit, cooldown, pauseEvery, quietFrom, quietTo, if (block) 1 else 0))))
    fun putTemplate(old: String, name: String, values: List<Int>) =
        write(templates().apply { remove(old); put(name, org.json.JSONArray(values)) })
    fun applyTemplate(name: String) {
        val a = templates().getJSONArray(name)
        dailyLimit = a.getInt(0); sessionLimit = a.getInt(1); minuteLimit = a.getInt(2); cooldown = a.getInt(3)
        pauseEvery = a.getInt(4); quietFrom = a.getInt(5); quietTo = a.getInt(6); block = a.getInt(7) == 1
        warned = 0; breakUntil = 0L; enabled = true
        ReelWidget.refresh(app)
    }
    fun deleteTemplate(name: String) = write(templates().apply { remove(name) })

    fun focusTemplates() = org.json.JSONObject(p.getString("focus_templates", "{}") ?: "{}")
    fun putFocus(old: String, name: String, v: List<Int>) = p.edit().putString("focus_templates",
        focusTemplates().apply { remove(old); put(name, org.json.JSONArray(v)) }.toString()).apply()
    fun deleteFocus(name: String) = p.edit().putString("focus_templates",
        focusTemplates().apply { remove(name) }.toString()).apply()

    var schedFrom get() = get("sched_from", -1); set(v) = set("sched_from", v)
    var schedTo get() = get("sched_to", -1); set(v) = set("sched_to", v)
    fun inSchedule(): Boolean {
        val now = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
        return if (schedFrom < 0) false
        else if (schedFrom <= schedTo) now >= schedFrom && now < schedTo
        else now >= schedFrom || now < schedTo
    }
    fun clock(min: Int): String = "%d:%02d %s".format((min / 60 + 11) % 12 + 1, min % 60, if (min < 720) "AM" else "PM")

    fun isQuiet(): Boolean {
        val h = java.time.LocalTime.now().hour
        return if (quietFrom <= quietTo) h >= quietFrom && h < quietTo
        else h >= quietFrom || h < quietTo
    }

    // past days in a row that were used and stayed within the daily limit
    fun streak(): Int {
        var n = 0
        while (n < 365 && count(n + 1L) in 1..get("lim_" + day(n + 1L), dailyLimit)) n++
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
