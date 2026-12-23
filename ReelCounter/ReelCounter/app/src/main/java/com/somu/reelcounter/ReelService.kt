package com.somu.reelcounter

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import android.widget.Toast

private const val IG = "com.instagram.android"
private const val PAGER = "$IG:id/clips_viewer_view_pager"

class ReelService : AccessibilityService() {
    private lateinit var store: Store
    private var badge: TextView? = null
    private var lastIndex = -1
    private var session = 0
    private var lastSeen = 0L
    private var lastBlock = 0L
    private var carryMs = 0L
    private var inReels = false
    private var breakUntil = 0L

    override fun onServiceConnected() { store = Store(this) }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val root = rootInActiveWindow ?: return
        if (root.packageName != IG) { leave(); return }
        if (root.findAccessibilityNodeInfosByViewId(PAGER).none { it.isVisibleToUser }) { leave(); return }

        val now = SystemClock.elapsedRealtime()
        // 10 minutes away from Reels starts a new session
        if (lastSeen > 0 && now - lastSeen > 600_000) session = 0
        if (inReels) {
            carryMs += minOf(now - lastSeen, 90_000L)
            store.addSeconds((carryMs / 1000).toInt())
            carryMs %= 1000
        }
        inReels = true
        lastSeen = now

        if (e.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            e.source?.viewIdResourceName == PAGER &&
            e.fromIndex >= 0 && e.fromIndex == e.toIndex && e.fromIndex != lastIndex) {
            lastIndex = e.fromIndex
            count()
        } else if (lastIndex == -1) {
            lastIndex = 0
            count() // first reel on opening
        }
        showBadge()
        enforce(now)
    }

    private fun count() {
        store.addReel()
        session++
        if (store.count() == store.dailyLimit * 8 / 10) toast("80% of today's limit used")
    }

    private fun enforce(now: Long) {
        if (session >= store.sessionLimit + 1) {
            breakUntil = now + store.cooldown * 60_000L
            session = 0
        }
        val reason = when {
            store.isQuiet() -> "Quiet hours. Reels are off"
            now < breakUntil -> "Break time: ${(breakUntil - now) / 60_000 + 1} min left"
            store.count() > store.dailyLimit + store.extra -> "Daily reel limit reached"
            store.seconds() >= store.minuteLimit * 60 -> "Daily time limit reached"
            else -> return
        }
        if (now - lastBlock < 3000) return
        lastBlock = now
        toast(reason)
        if (store.block) performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private fun showBadge() {
        if (!store.overlay) { hideBadge(); return }
        val view = badge ?: TextView(this).also {
            it.setTextColor(Color.WHITE)
            it.setBackgroundColor(0xCC000000.toInt())
            it.setPadding(24, 12, 24, 12)
            val lp = WindowManager.LayoutParams(-2, -2,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT)
            lp.gravity = Gravity.TOP or Gravity.END
            lp.y = 180
            getSystemService(WindowManager::class.java).addView(it, lp)
            badge = it
        }
        view.text = "${store.count()} / ${store.dailyLimit + store.extra}"
    }

    private fun hideBadge() {
        badge?.let { getSystemService(WindowManager::class.java).removeView(it) }
        badge = null
    }

    private fun leave() { inReels = false; lastIndex = -1; hideBadge() }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    override fun onInterrupt() {}
    override fun onDestroy() { hideBadge(); super.onDestroy() }
}
