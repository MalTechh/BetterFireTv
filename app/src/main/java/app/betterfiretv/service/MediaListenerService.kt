package app.betterfiretv.service

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.util.Log
import app.betterfiretv.data.StateStore
import app.betterfiretv.data.WatchEntry
import app.betterfiretv.data.WatchSource
import app.betterfiretv.integrations.ArtworkCache

/**
 * Notification-listener access is the only non-root way to see other apps' MediaSessions.
 * We ignore notifications entirely and only observe media sessions, turning real playback
 * (title, artwork, position) into continue-watching entries stored on this TV.
 *
 * Event-driven: no polling. Positions are written on pause/stop/track change and at most
 * once a minute during playback.
 */
class MediaListenerService : NotificationListenerService() {

    private var msm: MediaSessionManager? = null
    private val tracked = HashMap<SessionKey, Tracker>()

    private data class SessionKey(val pkg: String, val token: Any)

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        onSessions(list.orEmpty())
    }

    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private var attached = false
    private var attempts = 0

    override fun onListenerConnected() {
        instance = this
        attempts = 0
        attach()
    }

    /**
     * Right after access is granted, MediaSessionService can still reject us for a moment
     * (race with the settings write), so retry a few times with backoff.
     */
    fun attach() {
        if (attached) return
        val m = getSystemService(MediaSessionManager::class.java) ?: return
        msm = m
        val me = ComponentName(this, MediaListenerService::class.java)
        try {
            m.addOnActiveSessionsChangedListener(sessionsListener, me)
            attached = true
            removePromos()
            onSessions(m.getActiveSessions(me))
            Log.i(TAG, "watching media sessions")
        } catch (e: SecurityException) {
            if (attempts++ < 5) main.postDelayed({ attach() }, 2000L shl attempts)
            else Log.w(TAG, "media sessions unavailable: ${e.message}")
        }
    }

    /** Cleans up trailers recorded by versions that didn't filter them. */
    private fun removePromos() {
        val store = StateStore.get(this)
        store.state.value.synced.history.values
            .filter { !it.deleted && it.source == WatchSource.MEDIA_SESSION && MediaCapture.isPromo(it.title) }
            .forEach { store.removeHistory(it.id) }
    }

    override fun onListenerDisconnected() {
        instance = null
        attached = false
        main.removeCallbacksAndMessages(null)
        runCatching { msm?.removeOnActiveSessionsChangedListener(sessionsListener) }
        tracked.values.forEach { it.release() }
        tracked.clear()
    }

    /** Apps that are playing right now. */
    fun playing(): Set<String> = tracked.values
        .filter { it.c.playbackState?.state == PlaybackState.STATE_PLAYING }.map { it.c.packageName }.toSet()

    private fun onSessions(list: List<MediaController>) {
        val keys = list.map { SessionKey(it.packageName, it.sessionToken) }.toSet()
        tracked.keys.filter { it !in keys }.forEach { tracked.remove(it)?.release() }
        list.forEach { c ->
            val k = SessionKey(c.packageName, c.sessionToken)
            if (k !in tracked && c.packageName != packageName) tracked[k] = Tracker(c)
        }
    }

    private inner class Tracker(val c: MediaController) : MediaController.Callback() {
        private var lastWrite = 0L
        private val clock = MediaCapture.PlayClock()
        private val watchedLongEnough = Runnable { capture(force = true) }
        init { c.registerCallback(this); capture(force = true) }
        fun release() {
            capture(force = true)
            main.removeCallbacks(watchedLongEnough)
            c.unregisterCallback(this)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) = capture(force = true)
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            capture(force = state?.state != PlaybackState.STATE_PLAYING)
        }
        override fun onSessionDestroyed() = capture(force = true)

        fun capture(force: Boolean) {
            val md = c.metadata
            val title = md?.let(MediaCapture::title)
            val ps = c.playbackState
            val playing = ps?.state == PlaybackState.STATE_PLAYING
            val played = clock.update(title, playing, android.os.SystemClock.elapsedRealtime())
            main.removeCallbacks(watchedLongEnough)
            if (playing && played < MediaCapture.MIN_WATCH_MS)
                main.postDelayed(watchedLongEnough, MediaCapture.MIN_WATCH_MS - played)
            val store = StateStore.get(this@MediaListenerService)
            if (!store.state.value.local.captureMediaSessions) return
            val now = System.currentTimeMillis()
            if (!force && now - lastWrite < 60_000) return
            if (md == null || title == null) return
            // Only record things that actually played (not idle/connecting sessions).
            if (ps == null || ps.state == PlaybackState.STATE_NONE) return
            val duration = md.getLong(MediaMetadata.METADATA_KEY_DURATION)
            val entry = WatchEntry(
                id = MediaCapture.id(c.packageName, title),
                packageName = c.packageName,
                title = title,
                subtitle = MediaCapture.subtitle(md),
                positionMs = MediaCapture.position(ps),
                durationMs = if (duration > 0) duration else 0,
                lastWatched = now,
                source = WatchSource.MEDIA_SESSION,
            )
            if (MediaCapture.isNoise(entry)) return
            if (MediaCapture.isFinished(entry)) { store.removeHistory(entry.id); return }
            // Autoplaying previews shouldn't add items, or overwrite a real item's position.
            if (played < MediaCapture.MIN_WATCH_MS) return
            val existing = store.state.value.synced.history[entry.id]
            if (!MediaCapture.isMeaningfulUpdate(existing, entry, playing)) return
            lastWrite = now
            MediaSessions.remember(c.packageName, c.sessionActivity)
            store.upsertHistory(entry)
            MediaCapture.artwork(md)?.let { ArtworkCache.get(this@MediaListenerService).save(entry.id, it) }
        }
    }

    companion object {
        private const val TAG = "BFTV/Media"
        @Volatile var instance: MediaListenerService? = null
            private set
    }
}
