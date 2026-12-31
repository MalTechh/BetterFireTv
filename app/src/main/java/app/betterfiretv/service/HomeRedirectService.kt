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
import app.betterfiretv.data.Platform
import app.betterfiretv.data.StateStore

/**
 * Watches for the stock home screen (Fire TV or Google TV) coming to the foreground (Home button, boot, wake,
 * app exit) and brings BetterFireTV forward instead.
 *
 * Privacy/safety: reads no window content and filters no key events — only the
 * package/class of window-state changes. The stock launcher is never disabled. Turning the
 * service off (or uninstalling BetterFireTV) fully restores stock behaviour.
 */
class HomeRedirectService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private val platform by lazy { Platform.current(this) }
    private fun isStockLauncher(pkg: String?) = pkg != null && platform?.homePackages?.contains(pkg) == true
    private fun isStockHome(pkg: String?, cls: String) = platform?.isHome(pkg, cls) == true
    private var lastForeground: String? = null
    private var lastClass: String = ""
    private val recheck = Runnable {
        // The stock home can resume in place on a quick 2nd/3rd Home press without a new window
        // event; if it's still what's showing, redirect again.
        if (!app.betterfiretv.MainActivity.resumed && isStockHome(lastForeground, lastClass)) redirect("recheck")
    }
    private var lastRedirect = 0L
    private var cover: View? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                // Standby wake: if the stock home is what's showing, swap to ours. On Google TV
                // the same package may be asking who's watching, so require the home screen there.
                Intent.ACTION_SCREEN_ON -> main.postDelayed({
                    if (if (platform == Platform.FIRE_TV) isStockLauncher(lastForeground)
                        else isStockHome(lastForeground, lastClass)) redirect("screen-on")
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
        // Our own cover (below) also reports a window; it doesn't mean the launcher is up.
        if (pkg == packageName && !app.betterfiretv.MainActivity.resumed &&
            cls != app.betterfiretv.MainActivity::class.java.name) return
        val prev = lastForeground
        lastForeground = pkg
        lastClass = cls
        lastSeen[pkg] = SystemClock.elapsedRealtime()
        // Diagnostics: package/class names only (never window content).
        if (pkg != prev || isStockLauncher(pkg)) Log.i(TAG, "window $pkg/$cls")

        if (pkg == packageName) {
            removeCover()
            // Came back from the original home on purpose: Home is ours again. (Not while the
            // crash-loop guard is active: a crashing build also shows a window for a moment.)
            if (isStockLauncher(prev) && !HomeRedirect.isBackedOff(this)) HomeRedirect.clearBypass(this)
            return
        }
        if (!isStockLauncher(pkg)) {
            if (isStockLauncher(prev)) HomeRedirect.clearBypass(this@HomeRedirectService)
            return
        }
        // Only the home screen itself — never the launcher's other surfaces (search, profiles, etc).
        if (!isStockHome(pkg, cls)) return
        redirect(cls)
    }

    private fun redirect(reason: String) {
        if (HomeRedirect.isBypassed(this)) { Log.i(TAG, "skip ($reason): bypassed"); return }
        if (!StateStore.get(this).state.value.local.homeRedirect) { Log.i(TAG, "skip ($reason): redirect off"); return }
        val now = SystemClock.elapsedRealtime()
        if (now - lastRedirect < 400) {
            Log.i(TAG, "skip ($reason): debounce")
            main.removeCallbacks(recheck); main.postDelayed(recheck, 450)
            return
        }
        lastRedirect = now
        main.removeCallbacks(recheck); main.postDelayed(recheck, RECHECK_MS)
        if (!HomeRedirect.shouldRedirect(this)) { Log.w(TAG, "Launcher not coming up; backing off"); return }
        Log.i(TAG, "redirect ($reason)")
        // Android 9 (Fire OS 7) delays background activity starts ~5s after Home. Hide
        // the stock home behind a plain cover until we arrive (hard timeout — never sticks).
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
        /** Android 9 holds our launch for ~5 s after Home; checking sooner would only use up attempts. */
        private val RECHECK_MS = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) 5_500L else 1_200L
        @Volatile var instance: HomeRedirectService? = null
            private set
        /** When each app last had a window on screen (elapsedRealtime). Package names only. */
        val lastSeen = java.util.concurrent.ConcurrentHashMap<String, Long>()
    }
}
