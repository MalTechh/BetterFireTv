package app.betterfiretv

import app.betterfiretv.data.AppAliases
import app.betterfiretv.data.KnownApps
import app.betterfiretv.data.Platform
import app.betterfiretv.data.WatchEntry
import app.betterfiretv.data.WatchSource
import app.betterfiretv.data.hasApp
import app.betterfiretv.data.movedApp
import app.betterfiretv.data.withoutApp
import app.betterfiretv.ui.ContinueWatching
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformTest {
    private val amazon = KnownApps.AMAZON_LAUNCHER
    private val google = KnownApps.GOOGLE_LAUNCHER

    @Test fun detection() {
        assertEquals(Platform.FIRE_TV, Platform.detect { it == amazon })
        assertEquals(Platform.GOOGLE_TV, Platform.detect { it == google })
        assertEquals(Platform.ANDROID_TV, Platform.detect { it == KnownApps.ANDROID_TV_LAUNCHER })
        assertEquals("a Fire TV stays a Fire TV", Platform.FIRE_TV, Platform.detect { true })
        assertNull(Platform.detect { false })
    }

    @Test fun onlyAmazonsHomeScreenIsReplaced() {
        val p = Platform.FIRE_TV
        assertTrue(p.isHome(amazon, "com.amazon.tv.launcher.ui.HomeActivity_vNext"))
        assertFalse(p.isHome(amazon, "com.amazon.tv.launcher.ui.SearchActivity"))
        assertFalse(p.isHome(amazon, "android.widget.FrameLayout"))
        assertFalse(p.isHome(google, "com.google.android.apps.tv.launcherx.home.HomeActivity"))
        assertFalse(p.isHome(null, ""))
    }

    @Test fun onlyGooglesHomeScreenIsReplaced() {
        val p = Platform.GOOGLE_TV
        assertTrue(p.isHome(google, "com.google.android.apps.tv.launcherx.home.HomeActivity"))
        assertFalse(p.isHome(google, "com.google.android.apps.tv.launcherx.profile.chooser.ProfileChooserActivity"))
        assertFalse(p.isHome(google, "android.widget.FrameLayout"))
        assertFalse(p.isHome("com.google.android.tungsten.setupwraith", "com.google.android.tungsten.setupwraith.RecoveryActivity"))
    }

    private val fireYt = "com.amazon.firetv.youtube"
    private val googleYt = "com.google.android.youtube.tv"

    @Test fun aliasesFindTheLocalApp() {
        assertEquals(googleYt, AppAliases.installed(fireYt) { it == googleYt })
        assertEquals(fireYt, AppAliases.installed(googleYt) { it == fireYt })
        assertEquals(fireYt, AppAliases.installed(fireYt) { true })
        assertNull(AppAliases.installed(fireYt) { false })
        assertEquals(fireYt, AppAliases.canonical(googleYt))
        assertEquals("com.plexapp.android", AppAliases.canonical("com.plexapp.android"))
        assertFalse(AppAliases.same(googleYt, "com.google.android.youtube.tvunplugged"))
    }

    @Test fun layoutEditsTreatBothNamesAsOneApp() {
        assertTrue(listOf(fireYt).hasApp(googleYt))
        assertEquals(listOf("a"), listOf("a", fireYt).withoutApp(googleYt))
        assertEquals(emptySet<String>(), setOf(fireYt, googleYt).withoutApp(googleYt))
    }

    @Test fun movingSkipsAppsThatAreNotOnThisTv() {
        val shared = listOf("a", "fire-only", fireYt, "b")
        val here = listOf("a", googleYt, "b")
        assertEquals(listOf(fireYt, "a", "fire-only", "b"), shared.movedApp(googleYt, -1, here))
        assertEquals(listOf("a", "fire-only", "b", fireYt), shared.movedApp(googleYt, +1, here))
        assertEquals(shared, shared.movedApp("a", -1, here))
        assertEquals(shared, shared.movedApp("gone", 1, here))
        // Everything installed: same as a plain one-step move.
        assertEquals(listOf("b", "a", "c"), listOf("a", "b", "c").movedApp("a", 1, listOf("a", "b", "c")))
    }

    @Test fun historyFromAFireTvPlaysInTheGoogleTvApp() {
        val e = WatchEntry(id = "1", packageName = fireYt, title = "T", source = WatchSource.MEDIA_SESSION)
        val out = ContinueWatching.assemble(listOf(e, e.copy(id = "2", packageName = googleYt)), emptyList(),
            resolve = { p -> AppAliases.installed(p) { it == googleYt } }, demo = false)
        assertEquals(listOf(googleYt), out.map { it.packageName })
    }
}
