package com.somu.reelcounter

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.*
import java.time.LocalDate

class MainActivity : Activity() {
    private var tab = 0
    private var scroll: ScrollView? = null
    private lateinit var s: Store
    private lateinit var box: LinearLayout

    override fun onResume() {
        super.onResume()
        s = Store(this)
        window.statusBarColor = 0xFF120F24.toInt()
        window.navigationBarColor = 0xFF120F24.toInt()
        render()
    }

    private fun round(color: Int) = GradientDrawable().apply {
        cornerRadius = 20 * resources.displayMetrics.density
        setColor(color)
    }

    private fun tiles(vararg items: Pair<String, String>) {
        val row = LinearLayout(this)
        items.forEach { (value, label) ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = round(0xFF1E1A38.toInt()); setPadding(0, dp(8), 0, dp(8))
            }
            text(value, 22f, tile)
            text(label, 11f, tile)
            row.addView(tile, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
        box.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(t: String, size: Float = 16f, to: LinearLayout = box) =
        to.addView(TextView(this).apply {
            text = t; textSize = size; setTextColor(-1); gravity = Gravity.CENTER
            setPadding(12, 12, 12, 12)
        })

    private fun card(vararg lines: Pair<String, Float>) {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(0xFF1E1A38.toInt())
            setPadding(32, 28, 32, 28)
        }
        lines.forEach { text(it.first, it.second, c) }
        box.addView(c, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 28 })
    }

    private fun button(t: String, color: Int = 0xFF7C5CFF.toInt(), run: () -> Unit) =
        box.addView(Button(this).apply {
            text = t; isAllCaps = false; setTextColor(-1); background = round(color)
            textSize = 15f; stateListAnimator = null
            setOnClickListener { run() }
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) })

    private fun number(label: String, value: Int): EditText {
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = round(0xFF1E1A38.toInt()); setPadding(dp(16), dp(8), dp(8), dp(8))
        }
        row.addView(TextView(this).apply { text = label; textSize = 14f; setTextColor(-1) },
            LinearLayout.LayoutParams(0, -2, 1f))
        val field = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(value.toString()); setTextColor(-1); gravity = Gravity.CENTER
            background = round(0xFF2A2550.toInt())
        }
        row.addView(field, LinearLayout.LayoutParams(dp(80), dp(44)))
        box.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        return field
    }

    private fun toggle(t: String, on: Boolean, change: (Boolean) -> Unit) =
        box.addView(Switch(this).apply {
            text = t; isChecked = on; setTextColor(-1); background = round(0xFF1E1A38.toInt())
            setPadding(dp(16), dp(14), dp(12), dp(14))
            setOnCheckedChangeListener { _, v -> change(v) }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

    private fun confirm(title: String, message: String, yes: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton("Yes") { _, _ -> yes(); render() }
            .setNegativeButton("Cancel", null).show()
    }

    private fun render() {
        val y = scroll?.scrollY ?: 0
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 32, 40, 64) }
        when (tab) { 0 -> home(); 1 -> stats(); 2 -> limits(); else -> templates() }
        val view = ScrollView(this).apply { addView(box) }
        scroll = view
        val bar = LinearLayout(this)
        listOf("⌂\nHome", "▥\nStats", "◷\nLimits", "❖\nTemplates").forEachIndexed { i, name ->
            bar.addView(Button(this).apply {
                text = name; isAllCaps = false; setTextColor(-1); textSize = 12f; setPadding(0, 0, 0, 0)
                background = round(if (i == tab) 0xFF7C5CFF.toInt() else 0xFF1E1A38.toInt())
                setOnClickListener { tab = i; editing = null; scroll = null; render() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(8, 8, 8, 8) })
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF120F24.toInt())
            fitsSystemWindows = true
            addView(view, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(bar)
        })
        view.post { view.scrollTo(0, y) }
    }

    private fun home() {
        text("Reel Counter", 28f)
        text("Scroll less. Live more.", 13f)
        val hero = FrameLayout(this)
        hero.addView(RingView(this, s.rot()), FrameLayout.LayoutParams(-1, -1))
        hero.addView(BrainView(this).apply { level = s.rot() }, FrameLayout.LayoutParams(dp(180), dp(180), Gravity.CENTER))
        box.addView(hero, LinearLayout.LayoutParams(-1, dp(280)))
        text(s.mood(), 24f)
        tiles("${s.count()}/${s.dailyLimit + s.extra}" to "Reels today",
            "${s.seconds() / 60} min" to "Watch time",
            "${100 - (s.rot() * 100).toInt()}%" to "Brain health")
        tiles("${s.opens()}" to "Instagram opens", "${s.igSeconds() / 60} min" to "On Instagram",
            "${s.streak()}" to "Day streak")
        val on = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains("$packageName/") == true
        button(if (on) "● Counter is active" else "Turn on counter", if (on) 0xFF15803D.toInt() else 0xFFDC2626.toInt()) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        val now = System.currentTimeMillis()
        val paused = now < s.focusUntil || now < s.breakUntil
        if (!paused) button("Focus for 30 min", 0xFF1E1A38.toInt()) {
            s.enabled = true; s.focusUntil = System.currentTimeMillis() + 1_800_000; render()
        } else if (!s.strict) button("End break / focus", 0xFF1E1A38.toInt()) {
            s.breakUntil = 0L; s.focusUntil = 0L; render()
        }
        master()
        text("Version 2.2", 11f)
        val tips = listOf("Drink some water.", "Stretch for one minute.", "Text a friend instead.",
            "Read one page of a book.", "Look at something far away.")
        card("Instead of scrolling" to 14f, tips[LocalDate.now().dayOfYear % tips.size] to 18f)
    }

    private fun stats() {
        val days = (6L downTo 0L).map { LocalDate.now().minusDays(it).let { d -> "${d.dayOfWeek.name.take(3)} ${d.dayOfMonth}" } to s.count(it) }
        text("Last 7 days", 24f)
        box.addView(ChartView(this, days, s.dailyLimit), LinearLayout.LayoutParams(-1, 600))
        card("Day by day" to 20f, *(0L..6L).map { ago ->
            val d = LocalDate.now().minusDays(ago)
            val name = if (ago == 0L) "Today" else "${d.dayOfWeek.name.take(3)} ${d.dayOfMonth}"
            "$name: ${s.count(ago)} reels, ${s.opens(ago)} opens, ${s.igSeconds(ago) / 60} min on Instagram" to 14f
        }.toTypedArray())
        card("Average ${days.sumOf { it.second } / 7} a day" to 20f,
            "All time: ${s.total()} reels" to 16f, "Streak: ${s.streak()} days within limit" to 16f)
        button("Share weekly report") {
            val report = days.joinToString("\n") { "${it.first}: ${it.second} reels" }
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report)
            startActivity(Intent.createChooser(send, "Share report"))
        }
    }

    private fun master() {
        if (s.enabled) button("Turn OFF all limits and modes", 0xFFDC2626.toInt()) {
            confirm("Turn everything off?", "Reels will be counted but never blocked, including strict mode.") {
                s.enabled = false; s.strict = false; s.breakUntil = 0L; s.focusUntil = 0L
            }
        } else {
            card("All limits are OFF. Reels are only counted." to 16f)
            button("Turn limits ON", 0xFF15803D.toInt()) { s.enabled = true; s.warned = 0; render() }
        }
    }

    private var editing: String? = null // null = list, "" = new template

    private fun open(name: String?) { editing = name; scroll = null; render() }

    private fun use(name: String) {
        if (s.strict) Toast.makeText(this, "Turn off strict mode first", Toast.LENGTH_SHORT).show()
        else { s.applyTemplate(name); Toast.makeText(this, "$name is on", Toast.LENGTH_SHORT).show(); render() }
    }

    // scrollable list, opened from the Limits tab
    private fun pickTemplate() {
        val names = s.templates().keys().asSequence().toList().sorted()
        if (names.isEmpty()) { tab = 3; open(""); return }
        AlertDialog.Builder(this).setTitle("Select a template")
            .setItems(names.toTypedArray()) { _, i -> use(names[i]) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun templates() {
        editing?.let { editor(it); return }
        text("My templates", 24f)
        button("+ Create template", 0xFF15803D.toInt()) { open("") }
        val all = s.templates()
        text("Tap a name to use it", 12f)
        val mine = all.keys().asSequence().filter { it !in s.defaults }.sorted().toList()
        (s.defaults.keys + mine).forEach { n ->
            val row = LinearLayout(this)
            fun action(t: String, color: Int, weight: Float, run: (() -> Unit)?) = row.addView(Button(this).apply {
                text = t; isAllCaps = false; setTextColor(-1); textSize = 13f; stateListAnimator = null
                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(4), 0, dp(4), 0); background = round(color)
                if (run == null) visibility = android.view.View.INVISIBLE
                if (run != null) setOnClickListener { run() }
            }, LinearLayout.LayoutParams(0, dp(48), weight).apply { setMargins(dp(3), 0, dp(3), 0) })
            action(n, 0xFF7C5CFF.toInt(), 2f) { use(n) }
            action("Edit", 0xFF2A2550.toInt(), 1f) { open(n) }
            action("Delete", 0xFFDC2626.toInt(), 1f, if (n in s.defaults) null else ({
                confirm("Delete $n?", "This template will be removed.") { s.deleteTemplate(n) }
            }))
            box.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }
    }

    private fun editor(old: String) {
        val v = if (old.isEmpty()) listOf(60, 25, 60, 10, 20, 0, 0, 1)
            else s.templates().getJSONArray(old).let { a -> List(8) { a.getInt(it) } }
        text(if (old.isEmpty()) "New template" else "Edit template", 24f)
        text("Template name (up to 20 characters)", 14f)
        val name = EditText(this).apply {
            filters = arrayOf(android.text.InputFilter.LengthFilter(20))
            setText(old); isSingleLine = true; isEnabled = old !in s.defaults; setTextColor(-1); gravity = Gravity.CENTER
            background = round(0xFF221E3D.toInt()); setPadding(32, 24, 32, 24)
            box.addView(this)
        }
        val labels = listOf("Daily reel limit", "Reels per session", "Daily minutes limit",
            "Break after a session (minutes)", "Breathing pause every N reels (0 = off)",
            "Quiet hours start (0-23)", "Quiet hours end (same as start = off)")
        val ranges = listOf(1..10000, 1..10000, 1..10000, 0..240, 0..1000, 0..23, 0..23)
        val fields = labels.mapIndexed { i, label -> number(label, v[i]) }
        var block = v[7] == 1
        toggle("Block Reels at limit", block) { block = it }
        button("Save template", 0xFF15803D.toInt()) {
            val n = name.text.toString().trim()
            if (n.isEmpty()) Toast.makeText(this, "Enter a name", Toast.LENGTH_SHORT).show()
            else if (n != old && s.templates().has(n)) Toast.makeText(this, "That name is already used", Toast.LENGTH_SHORT).show()
            else {
                val values = fields.mapIndexed { i, e -> e.text.toString().toIntOrNull()?.coerceIn(ranges[i]) ?: v[i] }
                s.putTemplate(old, n, values + if (block) 1 else 0)
                Toast.makeText(this, "Template saved. Tap Use to apply it", Toast.LENGTH_SHORT).show()
                open(null)
            }
        }
        button("Cancel", 0xFF1E1A38.toInt()) { open(null) }
    }

    private fun limits() {
        text("Your limits", 24f)
        card("${s.dailyLimit} reels a day  •  ${s.sessionLimit} a session" to 16f)
        if (s.strict) {
            card("Strict mode is on until midnight" to 16f)
            button("Turn off strict mode", 0xFFDC2626.toInt()) {
                confirm("Turn off strict mode?", "You will be able to loosen your limits again.") { s.strict = false }
            }
        } else {
            button("Templates ▾") { pickTemplate() }
            button("Turn on strict mode for today", 0xFFDC2626.toInt()) {
                s.enabled = true; s.strict = true; s.block = true; s.extra = 0; render()
            }
        }
        toggle("Floating brain", s.overlay) { s.overlay = it }
        button("Add widget to home screen", 0xFF1E1A38.toInt()) {
            val manager = getSystemService(android.appwidget.AppWidgetManager::class.java)
            if (manager.isRequestPinAppWidgetSupported)
                manager.requestPinAppWidget(android.content.ComponentName(this, ReelWidget::class.java), null, null)
            else Toast.makeText(this, "Long-press your home screen and choose Widgets", Toast.LENGTH_LONG).show()
        }
    }
}
