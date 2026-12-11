package app.betterfiretv

import app.betterfiretv.data.HybridClock
import app.betterfiretv.data.Layout
import app.betterfiretv.data.Merge
import app.betterfiretv.data.Stamped
import app.betterfiretv.data.SyncedState
import app.betterfiretv.data.ThemePrefs
import app.betterfiretv.data.WatchEntry
import app.betterfiretv.data.WatchSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeTest {
    private fun entry(id: String, ts: Long, origin: String = "a", deleted: Boolean = false, last: Long = ts) =
        WatchEntry(id = id, packageName = "p", title = id, source = WatchSource.MEDIA_SESSION, ts = ts, origin = origin, deleted = deleted, lastWatched = last)

    private fun state(layoutTs: Long, fav: List<String>, vararg e: WatchEntry) = SyncedState(
        layout = Stamped(Layout(favorites = fav), layoutTs, "dev$layoutTs"),
        theme = Stamped(ThemePrefs(background = "t$layoutTs"), layoutTs, "dev$layoutTs"),
        history = e.associateBy { it.id },
    )

    @Test fun newerLayoutWins() {
        val a = state(10, listOf("x"))
        val b = state(20, listOf("y"))
        assertEquals(listOf("y"), Merge.synced(a, b).layout.value.favorites)
        assertEquals(listOf("y"), Merge.synced(b, a).layout.value.favorites)
    }

    @Test fun tieBreaksOnOriginDeterministically() {
        val a = Stamped(1, 5, "aaa")
        val b = Stamped(2, 5, "bbb")
        assertEquals(Merge.lww(a, b), Merge.lww(b, a))
    }

    @Test fun mergeIsCommutativeAssociativeIdempotent() {
        val a = state(1, listOf("a"), entry("m1", 5), entry("m2", 9, "a"))
        val b = state(2, listOf("b"), entry("m2", 7, "b"), entry("m3", 3))
        val c = state(3, listOf("c"), entry("m1", 6, deleted = true))
        assertEquals(Merge.synced(a, b), Merge.synced(b, a))
        assertEquals(Merge.synced(Merge.synced(a, b), c), Merge.synced(a, Merge.synced(b, c)))
        val ab = Merge.synced(a, b)
        assertEquals(ab, Merge.synced(ab, ab))
    }

    @Test fun tombstoneBeatsOlderLiveEntry() {
        val live = state(1, emptyList(), entry("m1", 5))
        val dead = state(1, emptyList(), entry("m1", 6, deleted = true))
        assertTrue(Merge.synced(live, dead).history.getValue("m1").deleted)
    }

    @Test fun compactKeepsNewestAndExpiresTombstones() {
        val entries = (1..100).map { entry("e$it", it.toLong(), last = it.toLong()) } +
            entry("old-tomb", 1, deleted = true) + entry("new-tomb", 1_000_000, deleted = true)
        val s = SyncedState(history = entries.associateBy { it.id })
        val c = Merge.compact(s, now = 1_000_000 + 1, maxEntries = 10, tombstoneTtlMs = 1000)
        val live = c.history.values.filter { !it.deleted }
        assertEquals(10, live.size)
        assertTrue(live.all { it.lastWatched > 90 })
        assertTrue("new-tomb" in c.history)
        assertTrue("old-tomb" !in c.history)
    }

    @Test fun hybridClockIsMonotonicAndFollowsRemote() {
        var wall = 100L
        val clock = HybridClock(0) { wall }
        val t1 = clock.now(); val t2 = clock.now()
        assertTrue(t2 > t1)
        clock.observe(10_000)
        assertTrue(clock.now() > 10_000)
        wall = 50 // wall clock going backwards must not break ordering
        assertTrue(clock.now() > 10_001)
    }
}
