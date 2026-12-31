package app.betterfiretv.integrations

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import app.betterfiretv.service.MediaCapture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.Reader
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

/**
 * Direct links into Peacock's TV app (Fire TV and Google TV builds). Peacock's media session only exposes a title, so the
 * content id is looked up in Peacock's public sitemap. The whole index is downloaded and matched
 * on the TV: no viewing data is sent anywhere.
 */
object PeacockLinks {
    const val PACKAGE = "com.peacock.peacockfiretv"
    const val PACKAGE_GOOGLE = "com.peacocktv.peacockandroid"
    private const val ACTIVITY = "com.peacock.peacocktv.AmazonMainActivity"
    private const val TAG = "BFTV/Peacock"
    private const val RETRY_MS = 24 * 3600_000L
    private val UUID = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
    private val EPISODE_NO = Regex("-episode-\\d+$")
    private val SITEMAP = Regex("https://www\\.peacocktv\\.com/sitemap-content_page_(entertainment|movies)_us-\\d+\\.xml")
    private val lock = Mutex()

    class Found {
        var seriesId: String? = null
        val movies = LinkedHashSet<String>()
        /** content id → slug of its series */
        val episodes = LinkedHashMap<String, String>()
    }

    fun slug(title: String): String =
        Normalizer.normalize(title, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
            .replace("&", " and ").replace(Regex("['’‘`.]"), "")
            .replace(Regex("[^a-z0-9]+"), "-").trim('-')

    /** Adds [url] to [out] if it is the page of one of the wanted titles (keys of [out]). */
    fun match(url: String, out: Map<String, Found>) {
        val p = url.substringAfter("/watch-online/", "").split('/')
        when {
            p.size < 3 -> Unit
            p[0] == "movies" && UUID.matches(p.last()) -> out[slug(p[p.size - 2])]?.movies?.add(p.last())
            p[0] != "tv" -> Unit
            p.size == 3 && p[2].all(Char::isDigit) -> out[slug(p[1])]?.seriesId = p[2]
            p.size == 8 && p[5] == "episodes" && UUID.matches(p[7]) ->
                out[slug(p[6].replace(EPISODE_NO, ""))]?.episodes?.put(p[7], slug(p[1]))
        }
    }

    /** Link data for an unambiguous match; [seen] = slugs of Peacock shows played on these TVs. */
    fun choose(f: Found, seen: Set<String>): String? {
        val series = f.seriesId
        if (series != null) return if (f.movies.isEmpty()) """{"providerSeriesId":"$series","type":"SERIES","action":"PDP"}""" else null
        val all = f.movies + f.episodes.keys
        if (all.size == 1) return programme(all.first(), "PLAY")
        // Several shows share this episode title: take the one that was watched here, but only
        // open its page, so that a wrong guess never starts playing.
        return f.episodes.filterValues { it in seen }.keys.singleOrNull()?.let { programme(it, "PDP") }
    }

    private fun programme(id: String, action: String) = """{"pvid":"$id","type":"PROGRAMME","action":"$action"}"""

    /** Calls [each] for every <loc> without holding the (single-line, multi-MB) file in memory. */
    fun locs(r: Reader, each: (String) -> Unit) {
        val buf = CharArray(16 * 1024)
        val tail = StringBuilder()
        while (true) {
            val n = r.read(buf)
            if (n < 0) return
            tail.append(buf, 0, n)
            var from = 0
            while (true) {
                val a = tail.indexOf("<loc>", from)
                val b = if (a < 0) -1 else tail.indexOf("</loc>", a)
                if (b < 0) { from = if (a >= 0) a else maxOf(from, tail.length - 5); break }
                each(tail.substring(a + 5, b))
                from = b + 6
            }
            tail.delete(0, from)
        }
    }

    private fun prefs(c: Context) = c.getSharedPreferences("peacock_links", Context.MODE_PRIVATE)

    /** [pkg] is the Peacock build installed on this TV. */
    fun intent(c: Context, title: String, pkg: String): Intent? {
        val data = prefs(c).getString("link:" + slug(title), null) ?: return null
        // Google TV build: same data behind a web link (community-reported, not validated on a
        // TV). If that build doesn't accept it, the caller falls back to opening the app.
        if (pkg == PACKAGE_GOOGLE)
            return Intent(Intent.ACTION_VIEW, Uri.parse("https://www.peacocktv.com/deeplink?deeplinkData=" + Uri.encode(data))).setPackage(pkg)
        return Intent(Intent.ACTION_VIEW, Uri.parse("deeplinkData=$data")).setComponent(ComponentName(PACKAGE, ACTIVITY))
    }

    /** Looks up titles that have no link yet. Does nothing (no network) when all are known. */
    suspend fun refresh(c: Context, titles: Collection<String>, seenTitles: Collection<String>) = withContext(Dispatchers.IO) {
        if (!lock.tryLock()) return@withContext
        try {
            val p = prefs(c)
            val now = System.currentTimeMillis()
            val want = titles.filterNot(MediaCapture::isPromo).map(::slug).filter { it.isNotEmpty() }.toSet()
                .filter { !p.contains("link:$it") && now - p.getLong("tried:$it", 0) > RETRY_MS }
            if (want.isEmpty()) return@withContext
            val e = p.edit()
            want.forEach { e.putLong("tried:$it", now) }
            e.apply()
            val found = want.associateWith { Found() }
            val maps = ArrayList<String>()
            fetch("https://www.peacocktv.com/sitemap.xml") { if (SITEMAP.matches(it)) maps += it }
            check(maps.isNotEmpty()) { "no sitemaps" }
            // A failed file throws: with partial data a shared title could look unique.
            maps.forEach { m -> fetch(m) { match(it, found) } }
            val seen = seenTitles.map { slug(it.replace(Regex("\\s*[(\\[].*"), "")) }.toSet()
            val links = found.mapNotNull { (s, f) -> choose(f, seen)?.let { s to it } }
            val save = p.edit()
            links.forEach { (s, l) -> save.putString("link:$s", l) }
            save.apply()
            Log.i(TAG, "linked ${links.size} of ${want.size} titles")
        } catch (e: Exception) {
            Log.w(TAG, "lookup failed: ${e.javaClass.simpleName}")
        } finally {
            lock.unlock()
        }
    }

    private fun fetch(url: String, each: (String) -> Unit) {
        val h = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 15_000; readTimeout = 30_000 }
        try {
            check(h.responseCode == 200) { "HTTP ${h.responseCode}" }
            h.inputStream.bufferedReader().use { locs(it, each) }
        } finally {
            h.disconnect()
        }
    }
}
