package app.betterfiretv

import app.betterfiretv.data.WatchEntry
import app.betterfiretv.data.WatchSource
import app.betterfiretv.service.MediaCapture
import app.betterfiretv.ui.ContinueWatching
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContinueWatchingTest {
    private fun e(id: String, pkg: String, title: String, last: Long, deep: String? = null, src: WatchSource = WatchSource.MEDIA_SESSION) =
        WatchEntry(id = id, packageName = pkg, title = title, lastWatched = last, deepLink = deep, source = src)

    @Test fun filtersUninstalledAndDeleted() {
        val out = ContinueWatching.assemble(
            history = listOf(e("1", "a", "A", 1), e("2", "gone", "B", 2), e("3", "a", "C", 3).copy(deleted = true)),
            live = emptyList(), isInstalled = { it == "a" }, demo = false,
        )
        assertEquals(listOf("1"), out.map { it.id })
    }

    @Test fun dedupesPreferringDeepLinkAndKeepsRecency() {
        val out = ContinueWatching.assemble(
            history = listOf(e("ms", "plex", "Show", 100)),
            live = listOf(e("plex-1", "plex", "show ", 50, deep = "plex://x", src = WatchSource.PLEX), e("o", "plex", "Other", 75)),
            isInstalled = { true }, demo = false,
        )
        assertEquals(listOf("plex-1", "o"), out.map { it.id })
        assertEquals(100, out.first().lastWatched)
    }

    @Test fun demoOnlyWhenEnabled() {
        assertTrue(ContinueWatching.assemble(emptyList(), emptyList(), { true }, demo = false).isEmpty())
        val demo = ContinueWatching.assemble(emptyList(), emptyList(), { false }, demo = true)
        assertTrue(demo.isNotEmpty() && demo.all { it.source == WatchSource.DEMO })
    }

    @Test fun noiseAndFinishedDetection() {
        val base = e("x", "p", "T", 0)
        assertTrue(MediaCapture.isNoise(base.copy(durationMs = 30_000)))
        assertFalse(MediaCapture.isNoise(base.copy(durationMs = 0))) // live / unknown duration
        assertTrue(MediaCapture.isFinished(base.copy(durationMs = 1000_000, positionMs = 990_000)))
        assertFalse(MediaCapture.isFinished(base.copy(durationMs = 1000_000, positionMs = 500_000)))
        assertEquals(MediaCapture.id("p", "Title"), MediaCapture.id("p", "title"))
    }

    @Test fun idleSessionsDoNotRestamp() {
        val old = e("x", "p", "T", 100).copy(positionMs = 60_000)
        assertFalse(MediaCapture.isMeaningfulUpdate(old, old.copy(positionMs = 61_000), playing = false))
        assertTrue(MediaCapture.isMeaningfulUpdate(old, old.copy(positionMs = 61_000), playing = true))
        assertTrue(MediaCapture.isMeaningfulUpdate(old, old.copy(positionMs = 300_000), playing = false))
        assertTrue(MediaCapture.isMeaningfulUpdate(null, old, playing = false))
    }
}
