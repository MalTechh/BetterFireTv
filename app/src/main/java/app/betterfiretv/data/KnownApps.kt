package app.betterfiretv.data

/**
 * Well-known streaming apps, in default priority order. Several services ship different
 * package names on Fire TV vs. Android TV, so each entry lists all known variants.
 * Used only for ordering/branding hints — discovery itself is driven by PackageManager.
 */
object KnownApps {
    data class Service(val name: String, val packages: List<String>, val color: Long)

    val services = listOf(
        Service("Netflix", listOf("com.netflix.ninja", "com.netflix.mediaclient"), 0xFFE50914),
        Service("YouTube", listOf("com.amazon.firetv.youtube", "com.google.android.youtube.tv"), 0xFFFF0033),
        Service("YouTube TV", listOf("com.amazon.firetv.youtube.tv", "com.google.android.youtube.tvunplugged"), 0xFFFF0033),
        Service("Plex", listOf("com.plexapp.android"), 0xFFE5A00D),
        Service("Peacock", listOf("com.peacock.peacockfiretv", "com.peacocktv.peacockandroid"), 0xFF7B61FF),
        Service("Hulu", listOf("com.hulu.plus", "com.hulu.livingroomplus"), 0xFF1CE783),
        Service("Disney+", listOf("com.disney.disneyplus"), 0xFF113CCF),
        Service("Prime Video", listOf("com.amazon.firebat", "com.amazon.amazonvideo.livingroom", "com.amazon.avod.thirdpartyclient", "com.amazon.avod"), 0xFF00A8E1),
        Service("Max", listOf("com.wbd.stream", "com.hbo.hbonow"), 0xFF002BE7),
        Service("Paramount+", listOf("com.cbs.ott", "com.cbs.app"), 0xFF0064FF),
        Service("Apple TV", listOf("com.apple.atve.amazon.appletv", "com.apple.atve.androidtv.appletv"), 0xFF8E8E93),
        Service("Tubi", listOf("com.tubitv", "com.tubitv.ott"), 0xFFFA541C),
        Service("Pluto TV", listOf("tv.pluto.android"), 0xFFFFF200),
        Service("Spotify", listOf("com.spotify.tv.android"), 0xFF1DB954),
        Service("Twitch", listOf("tv.twitch.android.viewer", "tv.twitch.android.app"), 0xFF9146FF),
        Service("Crunchyroll", listOf("com.crunchyroll.crunchyroid"), 0xFFF47521),
        Service("ESPN", listOf("com.espn.gtv", "com.espn.score_center"), 0xFFCC0000),
    )

    private val rank: Map<String, Int> = buildMap {
        services.forEachIndexed { i, s -> s.packages.forEach { put(it, i) } }
    }

    fun priority(pkg: String): Int = rank[pkg] ?: Int.MAX_VALUE
    fun isStreaming(pkg: String) = pkg in rank
    fun service(pkg: String): Service? = rank[pkg]?.let { services[it] }

    /** Amazon's stock home. Kept installed and reachable as the fallback launcher. */
    const val AMAZON_LAUNCHER = "com.amazon.tv.launcher"

    /** Google TV's stock home. Same rule: never disabled (some TVs can't start without it). */
    const val GOOGLE_LAUNCHER = "com.google.android.apps.tv.launcherx"
    const val ANDROID_TV_LAUNCHER = "com.google.android.tvlauncher"

    /** System/plumbing packages that should never appear as "apps". */
    val hiddenByDefault = setOf(
        AMAZON_LAUNCHER,
        "com.amazon.tv.leanbacklauncher",
        GOOGLE_LAUNCHER,
        "com.google.android.tungsten.setupwraith", // Google TV setup wizard
        ANDROID_TV_LAUNCHER,
        "com.google.android.leanbacklauncher",
        "com.android.tv.settings",          // reached via the Settings shortcut instead
        "com.amazon.tv.settings.v2",
    )
}
