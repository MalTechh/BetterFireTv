package app.betterfiretv.service

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Some players (the current Plex app) can be told *what* to play by link but not *where* to
 * start. After launching, wait for that app's media session to report it is playing and seek
 * to the saved position using the standard media controls (same as a remote's seek).
 * Gives up quietly after a timeout; only seeks forward from near the start, so it never
 * fights the user or a player that already resumed on its own.
 */
object ResumeSeek {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    /**
     * @param relaunch re-sends the launch link once if the player hasn't started after ~15 s
     * (the Plex app occasionally shows "Can't reach server" on the first try).
     */
    fun after(context: Context, pkg: String, positionMs: Long, relaunch: (() -> Unit)? = null, timeoutMs: Long = 45_000) {
        val app = context.applicationContext
        job?.cancel()
        job = scope.launch {
            val msm = app.getSystemService(MediaSessionManager::class.java) ?: return@launch
            val listener = ComponentName(app, MediaListenerService::class.java)
            val start = System.currentTimeMillis()
            delay(1500)
            var retried = relaunch == null
            while (System.currentTimeMillis() - start < timeoutMs) {
                val c: MediaController? = runCatching { msm.getActiveSessions(listener) }.getOrNull()
                    ?.firstOrNull { it.packageName == pkg }
                val st = c?.playbackState
                if (!retried && System.currentTimeMillis() - start > 15_000) {
                    retried = true
                    Log.i("BFTV/Resume", "$pkg not playing yet; re-sending link once")
                    relaunch?.invoke()
                }
                if (c != null && st?.state == PlaybackState.STATE_PLAYING) {
                    if (positionMs >= 30_000 && st.position < positionMs - 20_000 && st.position < 120_000 &&
                        st.actions and PlaybackState.ACTION_SEEK_TO != 0L) {
                        delay(1000) // let the player settle after its first frames
                        c.transportControls.seekTo(positionMs - 3_000)
                        Log.i("BFTV/Resume", "seeked $pkg to ${positionMs / 1000}s")
                    }
                    return@launch
                }
                delay(700)
            }
            Log.i("BFTV/Resume", "gave up waiting for $pkg to play")
        }
    }
}
