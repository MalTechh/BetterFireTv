package app.betterfiretv.data

import android.content.Context

/**
 * Which TV system we are running on. The launcher behaves the same everywhere; this holds the
 * few facts that differ: the stock home screen, its name, and where apps come from.
 *
 * Detected from the installed stock launcher (not the brand: TCL sells both Fire TV and Google TV).
 */
enum class Platform(
    /** Used in "Open original … home" and "… settings". */
    val label: String,
    val vendor: String,
    /** Stock launcher package → class-name prefix of its home screen. */
    private val homes: Map<String, String>,
) {
    /** Amazon's home activity is `com.amazon.tv.launcher.ui.HomeActivity_vNext` on Fire OS 7/8. */
    FIRE_TV("Fire TV", "Amazon", mapOf(KnownApps.AMAZON_LAUNCHER to "com.amazon.tv.launcher.ui.HomeActivity")),

    /**
     * Google's launcher package also hosts the profile chooser and the quick-settings panel, so
     * only the home activity itself may ever be replaced.
     */
    GOOGLE_TV("Google TV", "Google", mapOf(KnownApps.GOOGLE_LAUNCHER to "com.google.android.apps.tv.launcherx.home.HomeActivity")),

    /** Older Android TV home screens. */
    ANDROID_TV("Android TV", "The TV", mapOf(
        KnownApps.ANDROID_TV_LAUNCHER to "com.google.android.tvlauncher.MainActivity",
        "com.google.android.leanbacklauncher" to "com.google.android.leanbacklauncher.MainActivity",
    ));

    val homePackages: Set<String> get() = homes.keys

    /** True only for the stock home screen itself, never the launcher's other screens. */
    fun isHome(pkg: String?, className: String): Boolean = homes[pkg]?.let(className::startsWith) == true

    companion object {
        /** First match wins, so a Fire TV is always treated as a Fire TV. */
        fun detect(isInstalled: (String) -> Boolean): Platform? =
            entries.firstOrNull { p -> p.homes.keys.any(isInstalled) }

        @Volatile private var cached: Platform? = null

        /** Null when there is no known stock home (e.g. a bare emulator). */
        fun current(c: Context): Platform? = cached ?: detect { pkg ->
            runCatching { c.packageManager.getApplicationInfo(pkg, 0).enabled }.getOrDefault(false)
        }.also { cached = it }
    }
}
