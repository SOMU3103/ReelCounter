package com.somu.reelcounter

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

private const val IG = "com.instagram.android"
private const val PAGER = "$IG:id/clips_viewer_view_pager"

class ReelService : AccessibilityService() {
    private lateinit var store: Store
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private val handler = Handler(Looper.getMainLooper())
    private var badge: LinearLayout? = null
    private var brain: BrainView? = null
    private var label: TextView? = null
    private var card: View? = null
    private var banner: View? = null
    private var lastIndex = -1
    private var session = 0
    private var lastSeen = 0L
    private var carry = 0L
    private var inReels = false
    private var snoozeUntil = 0L
    private var pendingPause = false
    private var badgeX = 0
    private var badgeY = 300
    private var igTick = 0L
    private var igLast = 0L
    private var igCarry = 0L

    // time in the whole Instagram app, and how often it gets opened
    private fun trackInstagram(inside: Boolean) {
        if (!inside) { igTick = 0L; return }
        val now = System.currentTimeMillis()
        if (now - igLast > 30_000) {
            store.addOpen()
            if (store.enabled && store.opens() > 1) banner("Instagram opened ${store.opens()} times today")
        }
        if (igTick > 0 && now - igTick < 60_000) {
            igCarry += now - igTick
            store.addIgSeconds((igCarry / 1000).toInt())
            igCarry %= 1000
        }
        igTick = now
        igLast = now
    }

    override fun onServiceConnected() { store = Store(this) }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val root = rootInActiveWindow ?: return
        trackInstagram(root.packageName == IG)
        if (root.packageName != IG ||
            root.findAccessibilityNodeInfosByViewId(PAGER).none { it.isVisibleToUser }) { leave(); return }

        val now = System.currentTimeMillis()
        val away = now - lastSeen
        // short interruptions (comments, notifications) must not count the same reel twice
        if (away > 60_000) lastIndex = -1
        if (away > 600_000) session = 0
        if (inReels && card == null && away < 90_000) {
            carry += away
            store.addSeconds((carry / 1000).toInt())
            carry %= 1000
        }
        inReels = true
        lastSeen = now

        val idx = e.fromIndex
        if (card == null && e.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            e.source?.viewIdResourceName == PAGER && idx >= 0 && idx == e.toIndex && idx != lastIndex) {
            lastIndex = idx
            count()
        } else if (lastIndex == -1) {
            lastIndex = -2
            count()
        }
        showBadge()
        check(now)
    }

    private fun count() {
        store.addReel()
        session++
        val limit = store.dailyLimit + store.extra
        val n = store.count()
        if (!store.enabled) { session = 0; return }
        if (store.pauseEvery > 0 && n % store.pauseEvery == 0 && n < limit) pendingPause = true
        if (n >= limit && store.warned < 2) { store.warned = 2; banner("That was your last reel for today") }
        else if (n >= limit * 8 / 10 && store.warned < 1) { store.warned = 1; banner("Only ${limit - n} reels left today") }
        else if (session == store.sessionLimit - 3) banner("3 reels left before your break")
    }

    private fun check(now: Long) {
        if (!store.enabled) { session = 0; pendingPause = false; hideCard(); hideBanner(); return }
        if (session > store.sessionLimit) {
            store.breakUntil = now + store.cooldown * 60_000L
            session = 0
        }
        if (card != null) return
        val reason = when {
            now < store.focusUntil -> "Focus mode: ${(store.focusUntil - now) / 60_000 + 1} min left"
            store.isQuiet() -> "Quiet hours. Time to rest"
            now < store.breakUntil -> "Session limit hit. Break: ${(store.breakUntil - now) / 60_000 + 1} min left"
            store.count() > store.dailyLimit + store.extra -> "Daily reel limit crossed"
            store.seconds() >= store.minuteLimit * 60 -> "Daily time limit reached"
            else -> null
        }
        if (reason == null) {
            if (pendingPause) showCard("Take a breath. Still want to watch?", true)
        } else if (store.block || now >= snoozeUntil) showCard(reason, false)
        pendingPause = false
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun params(w: Int, h: Int, extra: Int = 0) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or extra, PixelFormat.TRANSLUCENT)

    private fun text(t: String, size: Float) = TextView(this).apply {
        text = t; textSize = size; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setPadding(dp(8), dp(4), dp(8), dp(4))
    }

    private fun pill(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(24).toFloat() }

    // full screen warning: nothing is closed until the user taps
    private fun showCard(reason: String, pause: Boolean) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(32), dp(32), dp(32))
            setBackgroundColor(0xF2120F24.toInt())
        }
        box.addView(BrainView(this).apply { level = if (pause) store.rot() else 1f }, dp(220), dp(220))
        box.addView(text(reason, 22f))
        box.addView(text("You watched ${store.count()} reels today", 15f))
        fun button(t: String, run: () -> Unit) = box.addView(Button(this).apply {
            text = t; setTextColor(Color.WHITE); background = pill(0xFF7C5CFF.toInt())
            setOnClickListener { run() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        button("Leave Reels") { hideCard(); performGlobalAction(GLOBAL_ACTION_BACK) }
        if (pause) {
            button("Continue") { hideCard() }
            val go = box.getChildAt(box.childCount - 1) as Button
            go.isEnabled = false
            go.text = "Breathe for 5 seconds..."
            handler.postDelayed({ go.isEnabled = true; go.text = "Continue" }, 5000)
        }
        if (!pause && !store.block) button("Remind me in 5 min") {
            snoozeUntil = System.currentTimeMillis() + 300_000; hideCard()
        }
        if (!store.strict && reason.startsWith("Daily reel")) button("Give me 5 more") {
            store.extra = store.count() - store.dailyLimit + 5; store.warned = 0; hideCard()
        }
        wm.addView(box, params(-1, -1))
        card = box
    }

    private fun banner(msg: String) {
        hideBanner()
        val v = text(msg, 16f).apply { background = pill(0xF2FF6B6B.toInt()); setPadding(dp(20), dp(12), dp(20), dp(12)) }
        wm.addView(v, params(-2, -2, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(90)
        })
        banner = v
        handler.postDelayed({ if (banner === v) hideBanner() }, 3500)
    }

    private fun showBadge() {
        if (!store.overlay) { hideBadge(); return }
        if (badge == null) {
            val b = BrainView(this)
            val t = text("", 12f)
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = pill(0x99000000.toInt())
                addView(b, dp(60), dp(60))
                addView(t)
                addView(text("♥ Saved", 13f).apply {
                    background = pill(0xFF7C5CFF.toInt())
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    setOnClickListener {
                        startActivity(android.content.Intent(this@ReelService, SavedActivity::class.java)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                })
            }
            val lp = params(-2, -2).apply { gravity = Gravity.TOP or Gravity.END; x = badgeX; y = badgeY }
            var downX = 0f
            var downY = 0f
            box.setOnTouchListener { _, m ->
                if (m.action == MotionEvent.ACTION_DOWN) { downX = m.rawX + lp.x; downY = m.rawY - lp.y }
                if (m.action == MotionEvent.ACTION_MOVE) {
                    lp.x = (downX - m.rawX).toInt().coerceAtLeast(0); lp.y = (m.rawY - downY).toInt().coerceAtLeast(0)
                    badgeX = lp.x; badgeY = lp.y
                    wm.updateViewLayout(box, lp)
                }
                true
            }
            wm.addView(box, lp)
            badge = box; brain = b; label = t
        }
        brain?.level = store.rot()
        label?.text = "${store.count()}/${store.dailyLimit + store.extra}"
    }

    private fun hideBadge() { badge?.let { wm.removeView(it) }; badge = null }
    private fun hideCard() { card?.let { wm.removeView(it) }; card = null }
    private fun hideBanner() { banner?.let { wm.removeView(it) }; banner = null }
    private fun leave() { if (inReels) Folder.sync(this); inReels = false; pendingPause = false; hideBadge(); hideCard() }
    override fun onInterrupt() {}
    override fun onDestroy() { leave(); super.onDestroy() }
}
