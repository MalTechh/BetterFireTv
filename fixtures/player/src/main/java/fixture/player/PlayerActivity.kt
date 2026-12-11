package fixture.player

import android.app.Activity
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.SystemClock
import android.widget.TextView

/**
 * TEST FIXTURE. Publishes a MediaSession the way streaming apps do, so BetterFireTV's
 * capture pipeline can be exercised on an emulator. Extras: title, pos (ms), dur (ms), state.
 *   am start -n fixture.player/.PlayerActivity --es title "Test Clip" --el pos 600000 --el dur 1800000
 */
class PlayerActivity : Activity() {
    private var session: MediaSession? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply { text = "Fixture player (test)"; textSize = 32f })
        publish()
    }

    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); setIntent(intent); publish() }

    private fun publish() {
        val title = intent.getStringExtra("title") ?: "Fixture Test Clip"
        val pos = intent.getLongExtra("pos", 600_000)
        val dur = intent.getLongExtra("dur", 1_800_000)
        val playing = intent.getStringExtra("state") != "paused"
        val s = session ?: MediaSession(this, "fixture").also { session = it }
        s.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, "S1 E1 · Fixture")
            .putLong(MediaMetadata.METADATA_KEY_DURATION, dur)
            .build())
        s.setPlaybackState(PlaybackState.Builder()
            .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, pos, if (playing) 1f else 0f, SystemClock.elapsedRealtime())
            .setActions(PlaybackState.ACTION_PLAY_PAUSE)
            .build())
        s.isActive = true
    }

    override fun onDestroy() { session?.release(); super.onDestroy() }
}
