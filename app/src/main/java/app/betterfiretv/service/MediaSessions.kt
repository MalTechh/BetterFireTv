package app.betterfiretv.service

import android.app.PendingIntent
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory map of each app's most recent media-session activity. When the app still has
 * a live session, sending this re-opens the player where the user left off.
 */
object MediaSessions {
    private val activities = ConcurrentHashMap<String, PendingIntent>()

    fun remember(pkg: String, pi: PendingIntent?) { if (pi != null) activities[pkg] = pi }

    fun resume(pkg: String): Boolean = activities[pkg]?.let {
        runCatching { it.send(); true }.getOrElse { activities.remove(pkg); false }
    } ?: false
}
