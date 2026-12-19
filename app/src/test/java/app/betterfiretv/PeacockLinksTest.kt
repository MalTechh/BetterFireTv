package app.betterfiretv

import app.betterfiretv.integrations.PeacockLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeacockLinksTest {
    private val base = "https://www.peacocktv.com/watch-online"
    private val u1 = "11111111-1111-3111-8111-111111111111"
    private val u2 = "22222222-2222-3222-8222-222222222222"
    private val urls = listOf(
        "$base/tv/show-one/1000000000000000112",
        "$base/tv/show-one/1000000000000000112/seasons/1",
        "$base/tv/show-one/1000000000000000112/seasons/1/episodes/shared-title-episode-3/$u1",
        "$base/tv/show-two/2000000000000000112/seasons/4/episodes/shared-title-episode-5/$u2",
        "$base/tv/show-two/2000000000000000112/seasons/4/episodes/its-a-mr.-test-episode-6/$u1",
    )

    private fun link(title: String, vararg seen: String): String? {
        val f = mapOf(PeacockLinks.slug(title) to PeacockLinks.Found())
        urls.forEach { PeacockLinks.match(it, f) }
        return PeacockLinks.choose(f.values.single(), seen.toSet())
    }

    @Test fun slugs() {
        assertEquals("law-and-order-svu", PeacockLinks.slug("Law & Order: SVU"))
        assertEquals("el-senor-de-los-cielos", PeacockLinks.slug("El Señor de los Cielos"))
        assertEquals("hells-kitchen", PeacockLinks.slug("Hell's Kitchen"))
    }

    @Test fun uniqueEpisodePlays() = assertEquals(
        """{"pvid":"$u1","type":"PROGRAMME","action":"PLAY"}""", link("It's a Mr. Test"))

    @Test fun sharedTitleNeedsAWatchedShowAndNeverAutoplays() {
        assertNull(link("Shared Title"))
        assertEquals("""{"pvid":"$u2","type":"PROGRAMME","action":"PDP"}""", link("Shared Title", "show-two"))
        assertNull(link("Shared Title", "show-one", "show-two"))
    }

    @Test fun seriesOpensItsPage() = assertEquals(
        """{"providerSeriesId":"1000000000000000112","type":"SERIES","action":"PDP"}""", link("Show One"))

    @Test fun unknownTitleHasNoLink() = assertNull(link("Nope"))

    @Test fun scansLocsAcrossBufferBoundaries() {
        val want = (1..3000).map { "$base/tv/s$it/$it" }
        val got = ArrayList<String>()
        PeacockLinks.locs(want.joinToString("") { "<url><loc>$it</loc><x/></url>" }.reader()) { got += it }
        assertTrue(want == got)
    }
}
