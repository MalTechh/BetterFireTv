package app.betterfiretv.data

import kotlinx.serialization.Serializable

/**
 * Everything BetterFireTV persists. [synced] is shared between TVs in the household;
 * [local] never leaves this device.
 */
@Serializable
data class LauncherState(
    val synced: SyncedState = SyncedState(),
    val local: LocalState = LocalState(),
)

/** A value plus last-writer-wins metadata. [ts] is a hybrid logical clock value. */
@Serializable
data class Stamped<T>(val value: T, val ts: Long = 0L, val origin: String = "")

@Serializable
data class SyncedState(
    val layout: Stamped<Layout> = Stamped(Layout()),
    val theme: Stamped<ThemePrefs> = Stamped(ThemePrefs()),
    /** Continue-watching entries keyed by [WatchEntry.id]. Deletions are tombstones. */
    val history: Map<String, WatchEntry> = emptyMap(),
)

@Serializable
data class Layout(
    /** Packages pinned to the home "Your apps" row, in display order. */
    val favorites: List<String> = emptyList(),
    /** Packages hidden from home and the app grid. */
    val hidden: Set<String> = emptySet(),
    /** False until the user (or first-run discovery) has populated favorites. */
    val initialized: Boolean = false,
    /** If non-empty, Continue watching only shows these apps (e.g. just Plex). */
    val continueFrom: Set<String> = emptySet(),
)

@Serializable
data class ThemePrefs(
    val background: String = "aurora",
    val accent: Long = 0xFF7C9CFF,
    val dim: Float = 0.35f,
    val showClock: Boolean = true,
    val use24h: Boolean = false,
    /** Absolute file path of a user-supplied background image (local to each TV). */
    val customImage: String? = null,
)

@Serializable
enum class WatchSource { MEDIA_SESSION, PLEX, WATCH_NEXT, DEMO }

@Serializable
data class WatchEntry(
    val id: String,
    val packageName: String,
    val title: String,
    val subtitle: String? = null,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val lastWatched: Long = 0,
    val source: WatchSource,
    /** Remote artwork URL (Plex) — local artwork is cached by id in files/art. */
    val artworkUrl: String? = null,
    /** Intent URI that resumes this item where supported (Plex, Watch Next). */
    val deepLink: String? = null,
    val ts: Long = 0,
    val origin: String = "",
    val deleted: Boolean = false,
) {
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

@Serializable
data class LocalState(
    val deviceId: String = "",
    val deviceName: String = "",
    /** Household pairing code (see sync/Household). Null = sync disabled. Never logged. */
    val householdCode: String? = null,
    val plex: PlexConfig? = null,
    /** Shows clearly-labelled SAMPLE content. Off by default; used for emulator demos. */
    val demoMode: Boolean = false,
    /** Redirect the Home button to BetterFireTV (requires the accessibility service). */
    val homeRedirect: Boolean = true,
    /** Record playback from media sessions into continue-watching. */
    val captureMediaSessions: Boolean = true,
    val lastClock: Long = 0,
    /** First-run welcome screen dismissed (feature is removable: ui/onboarding). */
    val welcomeSeen: Boolean = false,
)

@Serializable
data class PlexConfig(
    val clientId: String,
    val userToken: String? = null,
    val serverUrl: String? = null,
    val serverToken: String? = null,
    val serverName: String? = null,
    /** Server machineIdentifier, needed for plex:// deep links. */
    val serverId: String? = null,
)
