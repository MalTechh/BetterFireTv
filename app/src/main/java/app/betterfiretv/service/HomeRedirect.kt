package app.betterfiretv.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.SystemClock
import app.betterfiretv.MainActivity
import app.betterfiretv.data.KnownApps

/**
 * Shared policy for when Amazon's home should be replaced by BetterFireTV.
 * The stock launcher is never disabled or modified — we simply bring ourselves to the
 * front when it appears, unless the user deliberately asked for it.
 *
 * State is persisted (not just in memory) so the crash-loop guard survives our process
 * dying. Times use elapsedRealtime, so everything resets cleanly on reboot.
 */
object HomeRedirect {
    val amazonHomePackages = setOf(KnownApps.AMAZON_LAUNCHER)

    /** Amazon's home activity is `com.amazon.tv.launcher.ui.HomeActivity_vNext` on Fire OS 7/8. */
    fun isHomeActivity(className: String) = className.startsWith("com.amazon.tv.launcher.ui.HomeActivity")

    // Generous: rapid Home presses legitimately cause several redirects in a row. A real
    // crash loop redirects continuously and still trips this within seconds.
    private const val MAX_ATTEMPTS = 8
    private const val WINDOW_MS = 15_000L
    private const val BACKOFF_MS = 30 * 60_000L

    private fun prefs(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("home_redirect", Context.MODE_PRIVATE)

    private fun now() = SystemClock.elapsedRealtime()

    /** User chose "Open Fire TV Home": leave Amazon's launcher alone for a while. */
    @SuppressLint("ApplySharedPref")
    fun bypass(c: Context, durationMs: Long = 10 * 60_000L) {
        prefs(c).edit().putLong("bypassUntil", now() + durationMs).commit()
    }

    fun clearBypass(c: Context) {
        if (prefs(c).getLong("bypassUntil", 0) != 0L) prefs(c).edit().putLong("bypassUntil", 0).apply()
    }

    fun isBypassed(c: Context): Boolean {
        val until = prefs(c).getLong("bypassUntil", 0)
        return until > now() && until - now() <= BACKOFF_MS // guards against stale values across reboots
    }

    /**
     * Crash-loop guard. If we keep redirecting but BetterFireTV never reaches the screen
     * (e.g. a bad build crashes on start), stop redirecting so Amazon's home stays usable.
     */
    @SuppressLint("ApplySharedPref")
    @Synchronized
    fun shouldRedirect(c: Context): Boolean {
        val p = prefs(c)
        val t = now()
        val attempts = p.getString("pending", "").orEmpty().split(',')
            .mapNotNull { it.toLongOrNull() }.filter { t - it in 0..WINDOW_MS }
        if (attempts.size >= MAX_ATTEMPTS) {
            p.edit().putString("pending", "").putLong("bypassUntil", t + BACKOFF_MS).putBoolean("backedOff", true).commit()
            return false
        }
        p.edit().putString("pending", (attempts + t).joinToString(",")).putLong("lastRedirect", t).commit()
        return true
    }

    /** Most recent measured Amazon-home → BetterFireTV time, or -1. */
    @Volatile var lastSwitchMs = -1L

    /** Called by MainActivity once it is visible. */
    fun onLauncherShown(c: Context) {
        val p = prefs(c)
        val since = now() - p.getLong("lastRedirect", 0)
        // Measured latency from Amazon home appearing to BetterFireTV being visible.
        if (since in 0..15_000) android.util.Log.i("BFTV/Home", "visible ${since}ms after Home")
        lastSwitchMs = if (since in 0..15_000) since else -1
        p.edit().putString("pending", "").putLong("lastRedirect", 0).apply()
    }

    /** Guard currently pausing redirection (shown as a hint on Home). */
    fun isBackedOff(c: Context) = prefs(c).getBoolean("backedOff", false) && isBypassed(c)

    /** True if the guard tripped since the user last looked (surfaced in Settings). */
    fun consumeBackedOff(c: Context): Boolean {
        val p = prefs(c)
        return p.getBoolean("backedOff", false).also { if (it) p.edit().putBoolean("backedOff", false).apply() }
    }

    fun openAmazonHome(context: Context): Boolean {
        bypass(context)
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(KnownApps.AMAZON_LAUNCHER)
        val fallback = context.packageManager.getLaunchIntentForPackage(KnownApps.AMAZON_LAUNCHER)
        for (intent in listOfNotNull(i, fallback)) {
            if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)) return true
        }
        clearBypass(context)
        return false
    }

    fun launchSelf(context: Context) {
        val i = Intent(context, MainActivity::class.java)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
            .putExtra(MainActivity.EXTRA_FROM_HOME, true)
        context.startActivity(i)
    }
}
