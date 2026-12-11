package app.betterfiretv.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import app.betterfiretv.data.StateStore

/**
 * Watches for Amazon's home screen coming to the foreground (Home button, boot, wake,
 * app exit) and brings BetterFireTV forward instead.
 *
 * Privacy/safety: reads no window content and filters no key events — only the
 * package/class of window-state changes. Amazon's launcher is never disabled. Turning the
 * service off (or uninstalling BetterFireTV) fully restores stock behaviour.
 */
class HomeRedirectService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private var lastForeground: String? = null
    private var lastRedirect = 0L
    private var cover: View? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                // Standby wake: if Amazon home is what's showing, swap to ours.
                Intent.ACTION_SCREEN_ON -> main.postDelayed({
                    if (lastForeground in HomeRedirect.amazonHomePackages) redirect("screen-on")
                }, 500)
                Intent.ACTION_SCREEN_OFF -> HomeRedirect.clearBypass(c)
            }
        }
    }

    override fun onServiceConnected() {
        instance = this
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF)
        })
    }

    override fun onDestroy() {
        instance = null
        runCatching { unregisterReceiver(screenReceiver) }
        removeCover()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString().orEmpty()
        val prev = lastForeground
        lastForeground = pkg

        if (pkg == packageName) { removeCover(); return }
        if (pkg !in HomeRedirect.amazonHomePackages) {
            if (prev in HomeRedirect.amazonHomePackages) HomeRedirect.clearBypass(this@HomeRedirectService)
            return
        }
        // Only the home screen itself — never Amazon's other surfaces (search, app library, etc).
        if (!HomeRedirect.isHomeActivity(cls)) return
        redirect(cls)
    }

    private fun redirect(reason: String) {
        if (HomeRedirect.isBypassed(this)) return
        if (!StateStore.get(this).state.value.local.homeRedirect) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastRedirect < 400) return
        lastRedirect = now
        if (!HomeRedirect.shouldRedirect(this)) { Log.w(TAG, "Launcher not coming up; backing off"); return }
        Log.d(TAG, "Amazon home shown ($reason); redirecting")
        // Android 9 (Fire OS 7) delays background activity starts ~5s after Home. Hide
        // Amazon's home behind a plain cover until we arrive (hard timeout — never sticks).
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) showCover()
        runCatching { HomeRedirect.launchSelf(this) }.onFailure { Log.w(TAG, "redirect failed", it); removeCover() }
    }

    private fun showCover() {
        if (cover != null) return
        val wm = getSystemService(WindowManager::class.java) ?: return
        val v = View(this).apply { setBackgroundColor(Color.rgb(8, 10, 18)) }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.OPAQUE,
        )
        runCatching { wm.addView(v, lp); cover = v }
        main.postDelayed({ removeCover() }, COVER_TIMEOUT_MS)
    }

    fun removeCover() {
        val v = cover ?: return
        cover = null
        runCatching { getSystemService(WindowManager::class.java)?.removeView(v) }
    }

    override fun onInterrupt() = Unit

    companion object {
        private const val TAG = "BFTV/Home"
        private const val COVER_TIMEOUT_MS = 6_000L
        @Volatile var instance: HomeRedirectService? = null
            private set
    }
}
