package app.betterfiretv.service

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory map of each app's most recent media-session activity. When the app still has
 * a live session, sending this re-opens the player where the user left off.
 */
object MediaSessions {
    private val activities = ConcurrentHashMap<String, PendingIntent>()

    fun remember(pkg: String, pi: PendingIntent?) { if (pi != null) activities[pkg] = pi }

    fun resume(context: Context, pkg: String): Boolean = activities[pkg]?.let {
        runCatching { send(context, it); true }.getOrElse { activities.remove(pkg); false }
    } ?: false

    private fun send(context: Context, pi: PendingIntent) {
        if (Build.VERSION.SDK_INT < 34) return pi.send()
        // Android 14+: the sender must explicitly allow the activity to open, else it's dropped.
        val o = ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        pi.send(context, 0, null, null, null, null, o.toBundle())
    }
}
