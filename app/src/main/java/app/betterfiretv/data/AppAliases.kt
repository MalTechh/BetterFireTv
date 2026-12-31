package app.betterfiretv.data

/**
 * The same service can have a different package name on Fire TV and on Google TV. Layout and
 * history sync between TVs by package name, so this translates between the two. Stored data
 * keeps whatever name it was written with: older versions on other TVs still understand it.
 */
object AppAliases {
    /** Fire TV package → Google TV / Android TV package. */
    private val pairs = listOf(
        "com.amazon.firetv.youtube" to "com.google.android.youtube.tv",
        "com.amazon.firetv.youtube.tv" to "com.google.android.youtube.tvunplugged",
        "com.peacock.peacockfiretv" to "com.peacocktv.peacockandroid",
        "com.hulu.plus" to "com.hulu.livingroomplus",
        "com.amazon.firebat" to "com.amazon.amazonvideo.livingroom",
        "com.apple.atve.amazon.appletv" to "com.apple.atve.androidtv.appletv",
        "tv.twitch.android.viewer" to "tv.twitch.android.app",
    )
    private val toFire = pairs.associate { (fire, google) -> google to fire }
    private val toGoogle = pairs.toMap()

    /** One stable name per service (the Fire TV one, so existing history ids don't change). */
    fun canonical(pkg: String): String = toFire[pkg] ?: pkg

    fun same(a: String, b: String): Boolean = canonical(a) == canonical(b)

    /** The package for this service on this TV, or null if it isn't installed here. */
    fun installed(pkg: String, isInstalled: (String) -> Boolean): String? =
        listOfNotNull(pkg, toFire[pkg], toGoogle[pkg]).firstOrNull(isInstalled)
}

/** Edits to the shared layout that treat both names of a service as the same app. */
fun Collection<String>.hasApp(pkg: String) = any { AppAliases.same(it, pkg) }
fun List<String>.withoutApp(pkg: String) = filterNot { AppAliases.same(it, pkg) }
fun Set<String>.withoutApp(pkg: String) = filterNot { AppAliases.same(it, pkg) }.toSet()

/**
 * Moves [pkg] by [delta] places among the apps in [visible] (this TV's row). Entries this TV
 * can't show (installed only on another TV) stay in the list and don't swallow key presses.
 */
fun List<String>.movedApp(pkg: String, delta: Int, visible: List<String>): List<String> {
    val v = visible.indexOfFirst { AppAliases.same(it, pkg) }
    if (v < 0 || delta == 0) return this
    val target = visible[(v + delta).coerceIn(0, visible.lastIndex)]
    val from = indexOfFirst { AppAliases.same(it, pkg) }
    val to = indexOfFirst { AppAliases.same(it, target) }
    if (from < 0 || to < 0 || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
