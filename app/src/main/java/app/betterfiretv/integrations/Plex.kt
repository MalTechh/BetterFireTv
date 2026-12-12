package app.betterfiretv.integrations

import android.net.Uri
import app.betterfiretv.data.PlexConfig
import app.betterfiretv.data.WatchEntry
import app.betterfiretv.data.WatchSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Plex integration via the official plex.tv PIN flow ("go to plex.tv/link and enter CODE"),
 * so nothing has to be typed with the remote. Tokens are stored only on this TV.
 */
class Plex(private val cfg: PlexConfig) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun headers(token: String? = null) = buildMap {
        put("Accept", "application/json")
        put("X-Plex-Product", "BetterFireTV")
        put("X-Plex-Client-Identifier", cfg.clientId)
        put("X-Plex-Device-Name", android.os.Build.MODEL ?: "Fire TV")
        put("X-Plex-Platform", "Android")
        if (token != null) put("X-Plex-Token", token)
    }

    data class Pin(val id: Long, val code: String)

    suspend fun createPin(): Pin = withContext(Dispatchers.IO) {
        val r = Http.request("https://plex.tv/api/v2/pins?strong=false", "POST", headers(), ByteArray(0))
        require(r.code in 200..299) { "plex.tv returned ${r.code}" }
        val o = json.parseToJsonElement(r.body).jsonObject
        Pin(o.long("id")!!, o.str("code")!!)
    }

    /** Returns the user token once the PIN has been linked, else null. */
    suspend fun pollPin(pin: Pin): String? = withContext(Dispatchers.IO) {
        val r = Http.request("https://plex.tv/api/v2/pins/${pin.id}", headers = headers())
        if (r.code !in 200..299) null else json.parseToJsonElement(r.body).jsonObject.str("authToken")
    }

    data class Server(val name: String, val id: String, val url: String, val token: String)

    /** Finds the user's servers and the first reachable connection (LAN preferred). */
    suspend fun discoverServer(userToken: String): Server? = withContext(Dispatchers.IO) {
        val r = Http.request("https://plex.tv/api/v2/resources?includeHttps=1&includeRelay=1", headers = headers(userToken))
        if (r.code !in 200..299) return@withContext null
        val servers = json.parseToJsonElement(r.body).jsonArray.map { it.jsonObject }
            .filter { it.str("provides")?.contains("server") == true }
            .sortedByDescending { it["owned"]?.jsonPrimitive?.booleanOrNull == true }
        for (s in servers) {
            val token = s.str("accessToken") ?: userToken
            val conns = (s["connections"] as? JsonArray).orEmpty().map { it.jsonObject }
                .sortedWith(compareBy({ it.bool("relay") }, { !it.bool("local") }))
            for (c in conns) {
                val uri = c.str("uri") ?: continue
                val ok = runCatching {
                    Http.request("$uri/identity", headers = headers(token), connectTimeout = 2000, readTimeout = 3000).code == 200
                }.getOrDefault(false)
                if (ok) return@withContext Server(s.str("name") ?: "Plex", s.str("clientIdentifier") ?: "", uri, token)
            }
        }
        null
    }

    /** Continue Watching / On Deck from the configured server. */
    suspend fun continueWatching(): List<WatchEntry> = withContext(Dispatchers.IO) {
        val base = cfg.serverUrl ?: return@withContext emptyList()
        val token = cfg.serverToken ?: return@withContext emptyList()
        val items = fetchItems("$base/hubs/continueWatching?count=20", token)
            ?: fetchItems("$base/library/onDeck", token)
            ?: emptyList()
        items.mapNotNull { toEntry(it, base, token) }
    }

    private fun fetchItems(url: String, token: String): List<JsonObject>? {
        val r = runCatching { Http.request(url, headers = headers(token)) }.getOrNull() ?: return null
        if (r.code !in 200..299) return null
        val mc = json.parseToJsonElement(r.body).jsonObject["MediaContainer"]?.jsonObject ?: return null
        val direct = (mc["Metadata"] as? JsonArray)?.map { it.jsonObject }
        val hubs = (mc["Hub"] as? JsonArray)?.flatMap { h -> (h.jsonObject["Metadata"] as? JsonArray).orEmpty().map { it.jsonObject } }
        return direct ?: hubs
    }

    internal fun toEntry(m: JsonObject, base: String, token: String): WatchEntry? {
        val ratingKey = m.str("ratingKey") ?: return null
        val type = m.str("type")
        val isEpisode = type == "episode"
        val title = (if (isEpisode) m.str("grandparentTitle") else m.str("title")) ?: return null
        val subtitle = if (isEpisode) {
            listOfNotNull(
                m.long("parentIndex")?.let { s -> m.long("index")?.let { e -> "S$s E$e" } },
                m.str("title"),
            ).joinToString(" · ")
        } else m.long("year")?.toString()
        val imgPath = (if (isEpisode) m.str("thumb") else m.str("art")) ?: m.str("thumb")
        val art = imgPath?.let {
            "$base/photo/:/transcode?width=480&height=270&minSize=1&upscale=1&url=${Uri.encode(it)}&X-Plex-Token=$token"
        }
        // Current Plex app (2024+): this link opens the player and starts the item directly.
        // (The older plex://server://… form now only opens Plex's home.) Validated on Fire OS 8.
        val deepLink = cfg.serverId?.let {
            "https://watch.plex.tv/watch/video?uri=" +
                Uri.encode("server://$it/com.plexapp.plugins.library/library/metadata/$ratingKey?type=video")
        }
        return WatchEntry(
            id = "plex-$ratingKey",
            packageName = PLEX_PACKAGE,
            title = title,
            subtitle = subtitle,
            positionMs = m.long("viewOffset") ?: 0,
            durationMs = m.long("duration") ?: 0,
            lastWatched = (m.long("lastViewedAt") ?: 0) * 1000,
            source = WatchSource.PLEX,
            artworkUrl = art,
            deepLink = deepLink,
        )
    }

    companion object {
        const val PLEX_PACKAGE = "com.plexapp.android"
        private fun JsonObject.str(k: String) = (this[k] as? JsonElement)?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
            ?.takeIf { it != "null" }
        private fun JsonObject.long(k: String) = (this[k])?.let { runCatching { it.jsonPrimitive.longOrNull }.getOrNull() }
        private fun JsonObject.bool(k: String) = this[k]?.jsonPrimitive?.booleanOrNull == true
    }
}
