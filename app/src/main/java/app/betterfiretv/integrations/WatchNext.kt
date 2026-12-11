package app.betterfiretv.integrations

import android.content.Context
import android.net.Uri
import android.util.Log
import app.betterfiretv.data.WatchEntry
import app.betterfiretv.data.WatchSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads the Android TV "Watch Next" table. AOSP's TvProvider returns rows from other apps
 * marked searchable to holders of READ_TV_LISTINGS (grantable with `pm grant`). Whether
 * Fire OS ships this table and whether streaming apps write to it is UNVERIFIED on real
 * hardware — this is a probe that silently yields nothing if unsupported.
 */
object WatchNext {
    private val URI: Uri = Uri.parse("content://android.media.tv/watch_next_program")

    enum class Status { AVAILABLE, NO_PERMISSION, UNSUPPORTED }

    @Volatile var lastStatus: Status = Status.UNSUPPORTED
        private set

    suspend fun read(context: Context): List<WatchEntry> = withContext(Dispatchers.IO) {
        val cols = arrayOf(
            "_id", "package_name", "title", "episode_title", "season_display_number",
            "episode_display_number", "poster_art_uri", "thumbnail_uri",
            "last_playback_position_millis", "duration_millis", "intent_uri",
            "last_engagement_time_utc_millis", "browsable",
        )
        try {
            val out = ArrayList<WatchEntry>()
            context.contentResolver.query(URI, cols, null, null, "last_engagement_time_utc_millis DESC")?.use { c ->
                fun s(n: String) = c.getColumnIndex(n).takeIf { it >= 0 }?.let { c.getString(it) }
                fun l(n: String) = c.getColumnIndex(n).takeIf { it >= 0 }?.let { c.getLong(it) } ?: 0L
                while (c.moveToNext() && out.size < 30) {
                    val pkg = s("package_name") ?: continue
                    if (pkg == context.packageName) continue
                    val title = s("title") ?: continue
                    val se = listOfNotNull(
                        s("season_display_number")?.let { "S$it" }, s("episode_display_number")?.let { "E$it" }
                    ).joinToString(" ").ifEmpty { null }
                    out += WatchEntry(
                        id = "wn-$pkg-${l("_id")}",
                        packageName = pkg,
                        title = title,
                        subtitle = listOfNotNull(se, s("episode_title")).joinToString(" · ").ifEmpty { null },
                        positionMs = l("last_playback_position_millis"),
                        durationMs = l("duration_millis"),
                        lastWatched = l("last_engagement_time_utc_millis"),
                        source = WatchSource.WATCH_NEXT,
                        artworkUrl = s("thumbnail_uri") ?: s("poster_art_uri"),
                        deepLink = s("intent_uri"),
                    )
                }
                lastStatus = Status.AVAILABLE
            } ?: run { lastStatus = Status.UNSUPPORTED }
            out
        } catch (e: SecurityException) {
            lastStatus = Status.NO_PERMISSION; emptyList()
        } catch (e: Exception) {
            Log.d("BFTV/WatchNext", "unavailable: ${e.javaClass.simpleName}")
            lastStatus = Status.UNSUPPORTED; emptyList()
        }
    }
}
