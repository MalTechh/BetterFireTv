package app.betterfiretv.service

import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.SystemClock
import app.betterfiretv.data.WatchEntry
import java.security.MessageDigest

/** Pure helpers for turning MediaSession data into history entries (unit tested). */
object MediaCapture {
    fun title(md: MediaMetadata): String? =
        listOf(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE)
            .firstNotNullOfOrNull { md.getString(it)?.trim()?.takeIf(String::isNotEmpty) }

    fun subtitle(md: MediaMetadata): String? =
        listOf(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM)
            .firstNotNullOfOrNull { md.getString(it)?.trim()?.takeIf(String::isNotEmpty) }

    fun artwork(md: MediaMetadata): Bitmap? =
        md.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

    fun position(ps: PlaybackState): Long {
        var p = ps.position
        if (ps.state == PlaybackState.STATE_PLAYING && ps.lastPositionUpdateTime > 0) {
            p += ((SystemClock.elapsedRealtime() - ps.lastPositionUpdateTime) * ps.playbackSpeed).toLong()
        }
        return p.coerceAtLeast(0)
    }

    fun id(pkg: String, title: String): String {
        val d = MessageDigest.getInstance("SHA-1").digest("$pkg|${title.lowercase()}".toByteArray())
        return d.take(10).joinToString("") { "%02x".format(it) }
    }

    /** Ads/previews/trailers (< 2 min known duration) are not "continue watching". */
    fun isNoise(e: WatchEntry): Boolean = e.durationMs in 1 until 120_000

    /**
     * Avoids re-stamping an item as "just watched" when a paused/idle session is merely
     * re-observed (e.g. after the listener reconnects). Playing, or a moved position, counts.
     */
    fun isMeaningfulUpdate(existing: WatchEntry?, next: WatchEntry, playing: Boolean): Boolean {
        if (existing == null || existing.deleted) return true
        if (playing) return true
        return kotlin.math.abs(existing.positionMs - next.positionMs) > 5_000 || existing.subtitle != next.subtitle
    }

    /** Watched to (nearly) the end: drop it from continue-watching. */
    fun isFinished(e: WatchEntry): Boolean = e.durationMs > 0 && e.positionMs > e.durationMs * 0.95
}
