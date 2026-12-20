package app.betterfiretv.service

import android.app.ActivityManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import app.betterfiretv.data.KnownApps

/**
 * Closes streaming apps that were left in the background, so they don't hold hundreds of MB on a
 * 2 GB TV, and start fresh next time (a long-lived Plex process was seen running out of its own
 * heap right after being reopened).
 *
 * Uses killBackgroundProcesses only: Android itself ignores it for anything on screen or running
 * a foreground service (e.g. music). Only apps in [KnownApps] that were opened here are touched.
 * Plex keeps its player service in the foreground long after playback ends, so it is usually
 * out of reach (seen: 5 h on a TCL Fire TV).
 * Main thread only.
 */
object MemoryCare {
    private const val TAG = "BFTV/Memory"
    /** Time on our Home screen before the app that was left is closed. */
    const val HOME_GRACE_MS = 5 * 60_000L
    /** After opening another streaming app. Android protects the app just left for ~7 s (measured
     *  on a TCL Fire TV) and ignores the request until then. */
    const val SWITCH_GRACE_MS = 15_000L

    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val opened = LinkedHashSet<String>()
    private var foreground: String? = null
    private var pending: Runnable? = null

    /** Delay before closing the other apps once [pkg] is in front, or null to leave them alone. */
    fun graceFor(pkg: String, self: String): Long? = when {
        pkg == self -> HOME_GRACE_MS
        KnownApps.isStreaming(pkg) -> SWITCH_GRACE_MS
        else -> null
    }

    fun toClose(opened: Set<String>, foreground: String?, playing: Set<String>): List<String> =
        opened.filter { KnownApps.isStreaming(it) && it != foreground && it !in playing }

    fun onForeground(c: Context, pkg: String) {
        // Anything else (keyboard, dialogs, settings, screensaver) neither starts nor stops the timer.
        val delay = graceFor(pkg, c.packageName) ?: return
        if (pkg == foreground) return
        foreground = pkg
        pending?.let { main.removeCallbacks(it) }
        pending = null
        if (KnownApps.isStreaming(pkg)) opened += pkg
        val app = c.applicationContext
        pending = Runnable { closeLeftovers(app) }.also { main.postDelayed(it, delay) }
    }

    private fun closeLeftovers(c: Context) {
        val am = c.getSystemService(ActivityManager::class.java) ?: return
        val close = toClose(opened, foreground, MediaListenerService.instance?.playing().orEmpty())
        if (close.isEmpty()) return
        val before = availMb(am)
        close.forEach {
            runCatching { am.killBackgroundProcesses(it) }
            opened -= it
            // The next Plex link must treat it as a cold start (see LauncherViewModel.resume).
            HomeRedirectService.lastSeen.remove(it)
        }
        main.postDelayed({ Log.i(TAG, "closed $close, free memory $before -> ${availMb(am)} MB") }, 2_000)
    }

    private fun availMb(am: ActivityManager): Long =
        ActivityManager.MemoryInfo().also(am::getMemoryInfo).availMem / (1024 * 1024)
}
