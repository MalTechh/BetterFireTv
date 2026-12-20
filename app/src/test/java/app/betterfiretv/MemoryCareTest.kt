package app.betterfiretv

import app.betterfiretv.service.MemoryCare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MemoryCareTest {
    private val plex = "com.plexapp.android"
    private val peacock = "com.peacock.peacockfiretv"
    private val self = "app.betterfiretv"

    @Test fun closesAppsThatWereLeft() =
        assertEquals(listOf(plex), MemoryCare.toClose(setOf(plex, peacock), peacock, emptySet()))

    @Test fun keepsWhatIsPlaying() =
        assertEquals(listOf(peacock), MemoryCare.toClose(setOf(plex, peacock), self, setOf(plex)))

    @Test fun neverTouchesOtherApps() =
        assertEquals(emptyList<String>(), MemoryCare.toClose(setOf("com.amazon.tv.launcher", "com.limelight"), self, emptySet()))

    @Test fun waitsOnHomeAndIgnoresDialogs() {
        assertEquals(MemoryCare.HOME_GRACE_MS, MemoryCare.graceFor(self, self))
        assertEquals(MemoryCare.SWITCH_GRACE_MS, MemoryCare.graceFor(peacock, self))
        assertNull(MemoryCare.graceFor("com.amazon.tv.ime", self))
        assertNull(MemoryCare.graceFor("com.amazon.tv.settings.v2", self))
    }
}
