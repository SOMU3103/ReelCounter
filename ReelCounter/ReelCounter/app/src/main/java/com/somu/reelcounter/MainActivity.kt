package com.somu.reelcounter

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.*

class MainActivity : Activity() {
    override fun onResume() { super.onResume(); render() }

    private fun render() {
        val s = Store(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        fun text(t: String, size: Float = 16f) =
            box.addView(TextView(this).apply { text = t; textSize = size; setPadding(0, 16, 0, 8) })
        fun button(t: String, run: () -> Unit) =
            box.addView(Button(this).apply { text = t; setOnClickListener { run() } })
        fun number(label: String, value: Int): EditText {
            text(label)
            return EditText(this).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setText(value.toString())
                box.addView(this)
            }
        }
        fun toggle(t: String, on: Boolean, change: (Boolean) -> Unit) =
            box.addView(Switch(this).apply {
                text = t; isChecked = on
                setOnCheckedChangeListener { _, v -> change(v) }
            })

        text("${s.count()} reels today", 34f)
        text("${s.seconds() / 60} min watched")
        text("Streak: ${s.streak()} days within limit")
        if (s.strict) text("Strict mode is on until midnight. Limits can only be tightened.")
        button("Enable counter (Accessibility settings)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        val daily = number("Daily reel limit", s.dailyLimit)
        val session = number("Reels per session", s.sessionLimit)
        val minutes = number("Daily minutes limit", s.minuteLimit)
        val rest = number("Break after a session (minutes)", s.cooldown)
        val from = number("Quiet hours start (0-23)", s.quietFrom)
        val to = number("Quiet hours end (0-23, same as start = off)", s.quietTo)
        button("Save") {
            fun read(e: EditText, old: Int, range: IntRange) =
                e.text.toString().toIntOrNull()?.coerceIn(range) ?: old
            fun limit(e: EditText, old: Int) =
                read(e, old, 1..10000).let { if (s.strict) minOf(it, old) else it }
            s.dailyLimit = limit(daily, s.dailyLimit)
            s.sessionLimit = limit(session, s.sessionLimit)
            s.minuteLimit = limit(minutes, s.minuteLimit)
            val r = read(rest, s.cooldown, 0..240)
            s.cooldown = if (s.strict) maxOf(r, s.cooldown) else r
            if (!s.strict) {
                s.quietFrom = read(from, s.quietFrom, 0..23)
                s.quietTo = read(to, s.quietTo, 0..23)
            }
            render()
        }
        toggle("Floating counter", s.overlay) { s.overlay = it }
        if (!s.strict) {
            toggle("Block Reels at limit", s.block) { s.block = it }
            button("Snooze: +5 reels today") { s.extra = s.extra + 5; render() }
            button("Turn on strict mode for today") {
                s.strict = true; s.block = true; s.extra = 0; render()
            }
        }
        button("Share weekly report") {
            val report = (0L..6L).joinToString("\n") {
                "${java.time.LocalDate.now().minusDays(it)}: ${s.count(it)} reels, ${s.seconds(it) / 60} min"
            }
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report)
            startActivity(Intent.createChooser(send, "Share report"))
        }

        text("Last 7 days", 22f)
        val max = (0L..6L).maxOf { s.count(it) }.coerceAtLeast(1)
        for (i in 0L..6L) {
            val name = java.time.LocalDate.now().minusDays(i).dayOfWeek.name.take(3)
            text("$name  ${"█".repeat(s.count(i) * 15 / max)} ${s.count(i)} (${s.seconds(i) / 60}m)")
        }
        setContentView(ScrollView(this).apply { addView(box) })
    }
}
