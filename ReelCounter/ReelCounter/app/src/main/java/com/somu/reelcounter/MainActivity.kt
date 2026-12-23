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
        fun round(color: Int) = android.graphics.drawable.GradientDrawable().apply {
            setColor(color); cornerRadius = 48f
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 96)
        }
        fun text(t: String, size: Float = 16f) =
            box.addView(TextView(this).apply {
                text = t; textSize = size; setTextColor(-1); setPadding(8, 20, 8, 8)
                if (size > 18f) gravity = android.view.Gravity.CENTER
            })
        fun button(t: String, run: () -> Unit) =
            box.addView(Button(this).apply {
                text = t; setTextColor(-1); background = round(0xFF7C5CFF.toInt())
                setOnClickListener { run() }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24 })
        fun number(label: String, value: Int): EditText {
            text(label)
            return EditText(this).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setText(value.toString())
                setTextColor(-1)
                background = round(0xFF221E3D.toInt())
                setPadding(32, 24, 32, 24)
                box.addView(this)
            }
        }
        fun toggle(t: String, on: Boolean, change: (Boolean) -> Unit) =
            box.addView(Switch(this).apply {
                text = t; isChecked = on; setTextColor(-1); setPadding(8, 24, 8, 24)
                setOnCheckedChangeListener { _, v -> change(v) }
            })

        box.addView(BrainView(this).apply { level = s.rot() }, LinearLayout.LayoutParams(-1, 600))
        text(s.mood(), 24f)
        text("${s.count()} reels today", 34f)
        box.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = (s.rot() * 100).toInt()
        })
        text("Brain health: ${100 - (s.rot() * 100).toInt()}%", 20f)
        text("${s.seconds() / 60} min watched")
        text("Streak: ${s.streak()} days within limit")
        if (s.strict) text("Strict mode is on until midnight. Limits can only be tightened.")
        val on = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains("$packageName/") == true
        text(if (on) "● Counter is active" else "○ Counter is OFF. Turn it on below", 16f)
        button(if (on) "Accessibility settings" else "Enable counter") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        button("Focus mode: block Reels for 30 min") {
            s.focusUntil = System.currentTimeMillis() + 1_800_000; render()
        }
        if (!s.strict) button("End break / focus") { s.breakUntil = 0L; s.focusUntil = 0L; render() }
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
        setContentView(ScrollView(this).apply {
            setBackgroundColor(0xFF120F24.toInt()); addView(box)
        })
    }
}
