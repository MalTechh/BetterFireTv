package app.betterfiretv.ui

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.betterfiretv.data.AppAliases
import app.betterfiretv.data.AppsRepository
import app.betterfiretv.data.KnownApps
import app.betterfiretv.data.LauncherState
import app.betterfiretv.data.Platform
import app.betterfiretv.data.StateStore
import app.betterfiretv.data.TvApp
import app.betterfiretv.data.WatchEntry
import app.betterfiretv.data.hasApp
import app.betterfiretv.data.movedApp
import app.betterfiretv.data.withoutApp
import app.betterfiretv.integrations.ArtworkCache
import app.betterfiretv.integrations.PeacockLinks
import app.betterfiretv.integrations.Plex
import app.betterfiretv.data.WatchSource
import app.betterfiretv.integrations.TvInputs
import app.betterfiretv.integrations.WatchNext
import app.betterfiretv.service.HomeRedirect
import app.betterfiretv.service.HomeRedirectService
import app.betterfiretv.service.MediaCapture
import app.betterfiretv.service.MediaListenerService
import app.betterfiretv.service.MediaSessions
import app.betterfiretv.sync.SyncEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Screen { HOME, APPS, SETTINGS }

data class HomeUi(
    val continueWatching: List<WatchEntry> = emptyList(),
    val favorites: List<TvApp> = emptyList(),
    val allApps: List<TvApp> = emptyList(),
    val hiddenApps: List<TvApp> = emptyList(),
    val inputs: List<TvInputs.Input> = emptyList(),
    val state: LauncherState = LauncherState(),
    val loaded: Boolean = false,
)

data class Permissions(
    val homeRedirect: Boolean = false,
    val mediaSessions: Boolean = false,
    val watchNext: WatchNext.Status = WatchNext.Status.UNSUPPORTED,
)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    val store = StateStore.get(app)
    val apps = AppsRepository.get(app)
    val artwork = ArtworkCache.get(app)
    val sync = SyncEngine.get(app)

    /** Fire TV, Google TV, … (null on a bare emulator). */
    val platform = Platform.current(app)

    val screen = MutableStateFlow(Screen.HOME)
    /** Null = not checked; otherwise a short status line for Settings. */
    val updateStatus = MutableStateFlow<String?>(null)
    val availableUpdate = MutableStateFlow<app.betterfiretv.integrations.Updater.Release?>(null)
    private var lastUpdateCheck = 0L
    val permissions = MutableStateFlow(Permissions())
    private val plexItems = MutableStateFlow<List<WatchEntry>>(emptyList())
    private val watchNextItems = MutableStateFlow<List<WatchEntry>>(emptyList())
    private val inputs = MutableStateFlow<List<TvInputs.Input>>(emptyList())
    private var lastRemoteRefresh = 0L

    val ui: StateFlow<HomeUi> = combine(
        store.state, apps.apps, plexItems, watchNextItems, inputs,
    ) { st, installed, plex, wn, ins ->
        val layout = st.synced.layout.value
        val byPkg = installed.associateBy { it.packageName }
        // The layout may name an app as another TV knows it (Fire TV vs. Google TV).
        val hidden = layout.hidden.mapNotNull { AppAliases.installed(it, byPkg::containsKey) }.toSet()
        val visible = installed.filter { it.packageName !in hidden && it.packageName !in KnownApps.hiddenByDefault }
        val favorites = layout.favorites.mapNotNull { AppAliases.installed(it, byPkg::containsKey) }.distinct()
            .mapNotNull { byPkg[it] }.filter { it.packageName !in hidden }
        HomeUi(
            continueWatching = ContinueWatching.assemble(
                // With Plex linked, Plex items come from the account (with exact links), not
                // from on-TV playback capture.
                history = st.synced.history.values.filter {
                    !MediaCapture.isPromo(it.title) && !(st.local.plex?.serverId != null && it.packageName == Plex.PLEX_PACKAGE && it.source != WatchSource.PLEX)
                },
                live = plex + wn,
                // Hidden apps' content is hidden too (e.g. an app whose server is gone).
                resolve = { pkg -> AppAliases.installed(pkg, byPkg::containsKey)?.takeIf {
                    it !in hidden && (layout.continueFrom.isEmpty() || layout.continueFrom.hasApp(it)) } },
                demo = st.local.demoMode,
            ),
            favorites = favorites,
            allApps = visible,
            hiddenApps = installed.filter { it.packageName in hidden },
            inputs = ins,
            state = st,
            loaded = installed.isNotEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeUi())

    init {
        apps.start()
        // First run: pin installed streaming apps (in priority order) to the home row.
        viewModelScope.launch {
            apps.apps.collect { list ->
                if (list.isNotEmpty() && !store.state.value.synced.layout.value.initialized) {
                    val picks = list.filter { it.isStreaming }.map { it.packageName }.ifEmpty {
                        list.filter { it.packageName !in KnownApps.hiddenByDefault && !it.isSystem }.take(8).map { it.packageName }
                    }
                    store.initLayout { it.copy(favorites = picks, initialized = true) }
                }
            }
        }
    }

    /** Called whenever the launcher becomes visible. Cheap; remote work is rate-limited. */
    fun onResume() {
        HomeRedirect.onLauncherShown(ctx)
        MediaListenerService.instance?.attach()
        refreshPermissions()
        inputs.value = TvInputs.list(ctx)
        val now = System.currentTimeMillis()
        if (now - lastRemoteRefresh > 90_000) {
            lastRemoteRefresh = now
            viewModelScope.launch { watchNextItems.value = WatchNext.read(ctx); refreshPermissions() }
            refreshPlex()
            refreshPeacock()
        }
        sync.syncAll()
        if (now - lastUpdateCheck > 6 * 3_600_000L) checkForUpdate(silent = true)
    }

    fun checkForUpdate(silent: Boolean = false) {
        lastUpdateCheck = System.currentTimeMillis()
        if (!silent) updateStatus.value = "Checking…"
        viewModelScope.launch {
            val r = runCatching { app.betterfiretv.integrations.Updater.latest() }.getOrNull()
            when {
                r == null -> if (!silent) updateStatus.value = "Couldn't check for updates"
                app.betterfiretv.integrations.Updater.isNewer(r) -> { availableUpdate.value = r; updateStatus.value = "Version ${r.versionName} available — select to install" }
                else -> if (!silent) updateStatus.value = "You're up to date"
            }
        }
    }

    /** Home shows an "update ready" prompt unless the user chose Later in the last 24 h. */
    val updatePromptSnoozedUntil = MutableStateFlow(
        ctx.getSharedPreferences("updates", android.content.Context.MODE_PRIVATE).getLong("snoozeUntil", 0))

    fun snoozeUpdatePrompt() {
        val until = System.currentTimeMillis() + 24 * 3_600_000L
        ctx.getSharedPreferences("updates", android.content.Context.MODE_PRIVATE).edit().putLong("snoozeUntil", until).apply()
        updatePromptSnoozedUntil.value = until
    }

    fun installUpdate() {
        val r = availableUpdate.value ?: return checkForUpdate()
        updateStatus.value = "Downloading ${r.versionName}…"
        viewModelScope.launch {
            runCatching { app.betterfiretv.integrations.Updater.download(ctx, r) }
                .onSuccess { updateStatus.value = "Installing…"; app.betterfiretv.integrations.Updater.install(ctx, it) }
                .onFailure { updateStatus.value = it.message ?: "Update failed" }
        }
    }

    fun refreshPlex() {
        val cfg = store.state.value.local.plex ?: run { plexItems.value = emptyList(); return }
        viewModelScope.launch { plexItems.value = runCatching { Plex(cfg).continueWatching() }.getOrDefault(plexItems.value) }
    }

    private fun refreshPeacock() {
        val entries = store.state.value.synced.history.values.filter { AppAliases.same(it.packageName, PeacockLinks.PACKAGE) }
        if (entries.isEmpty()) return
        viewModelScope.launch {
            PeacockLinks.refresh(ctx, entries.filter { !it.deleted }.map { it.title }, entries.map { it.title })
        }
    }

    fun refreshPermissions() {
        val flat = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val listeners = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners").orEmpty()
        permissions.value = Permissions(
            homeRedirect = HomeRedirectService.instance != null ||
                flat.contains(ComponentName(ctx, HomeRedirectService::class.java).flattenToString()),
            mediaSessions = listeners.contains(ComponentName(ctx, MediaListenerService::class.java).flattenToString()),
            watchNext = WatchNext.lastStatus,
        )
    }

    // --- actions -------------------------------------------------------------------------

    fun launch(app: TvApp) = start(apps.launchIntent(app))

    fun resume(e: WatchEntry) {
        if (e.packageName.startsWith("demo.")) return
        val deep = e.deepLink?.let {
            runCatching {
                if (it.startsWith("intent:")) Intent.parseUri(it, Intent.URI_INTENT_SCHEME)
                else Intent(Intent.ACTION_VIEW, Uri.parse(it)).setPackage(e.packageName)
            }.getOrNull()
        }
        if (deep != null && e.source == WatchSource.PLEX) {
            // Plex fails a link ("Can't reach server") if it is cold-started by it, before it has
            // connected to the server. If Plex hasn't been on screen recently, open it first and
            // send the link once it has had time to connect (8 s measured on a TCL Fire TV).
            val seen = app.betterfiretv.service.HomeRedirectService.lastSeen[e.packageName]
            val warm = seen != null && android.os.SystemClock.elapsedRealtime() - seen < 20 * 60_000L
            val playLink = {
                if (start(deep)) app.betterfiretv.service.ResumeSeek.after(ctx, e.packageName, e.positionMs, relaunch = { start(deep) })
            }
            val open = ctx.packageManager.getLaunchIntentForPackage(e.packageName)
            if (warm || open == null || !start(open)) playLink()
            else android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ playLink() }, 8_000)
            return
        }
        if (deep != null && start(deep)) return
        if (AppAliases.same(e.packageName, PeacockLinks.PACKAGE) && PeacockLinks.intent(ctx, e.title, e.packageName)?.let(::start) == true) return
        if (MediaSessions.resume(ctx, e.packageName)) return
        apps.apps.value.firstOrNull { it.packageName == e.packageName }?.let { launch(it) }
            ?: ctx.packageManager.getLaunchIntentForPackage(e.packageName)?.let { start(it) }
    }

    fun removeFromHistory(e: WatchEntry) {
        store.removeHistory(e.id)
        artwork.delete(e.id)
    }

    fun clearHistory() {
        store.state.value.synced.history.keys.forEach { store.removeHistory(it); artwork.delete(it) }
    }

    fun toggleFavorite(app: TvApp) = store.updateLayout { l ->
        if (l.favorites.hasApp(app.packageName)) l.copy(favorites = l.favorites.withoutApp(app.packageName))
        else l.copy(favorites = l.favorites + app.packageName)
    }

    fun moveFavorite(app: TvApp, delta: Int) = store.updateLayout { l ->
        l.copy(favorites = l.favorites.movedApp(app.packageName, delta, ui.value.favorites.map { it.packageName }))
    }

    fun setHidden(app: TvApp, hidden: Boolean) = store.updateLayout { l ->
        if (hidden) l.copy(hidden = l.hidden + app.packageName, favorites = l.favorites.withoutApp(app.packageName))
        else l.copy(hidden = l.hidden.withoutApp(app.packageName))
    }

    fun uninstall(app: TvApp) = start(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")))

    fun appInfo(app: TvApp) =
        start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}")))

    /**
     * Getting new apps. On Fire OS 8 the Appstore lives inside Amazon's home (its own deep links
     * fail with "unable to perform action"), so open Amazon's home, redirect paused, where
     * Search / Apps work. Older Fire OS: the Appstore directly. Google TV: the Play Store.
     */
    fun openStore(pkg: String? = null) {
        if (platform != Platform.FIRE_TV) {
            if (pkg != null && start(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))) return
            // Some TVs don't list the Play Store as a launchable app, so try its links as well.
            val pm = ctx.packageManager
            val ways = listOfNotNull(
                pm.getLeanbackLaunchIntentForPackage(PLAY_STORE), pm.getLaunchIntentForPackage(PLAY_STORE),
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MARKET).setPackage(PLAY_STORE),
                Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=")).setPackage(PLAY_STORE),
            )
            if (ways.none(::start)) HomeRedirect.openStockHome(ctx)
            return
        }
        if (pkg != null && start(Intent(Intent.ACTION_VIEW, Uri.parse("amzn://apps/android?p=$pkg")))) return
        if (android.os.Build.VERSION.SDK_INT >= 30 && HomeRedirect.openStockHome(ctx)) return
        start(Intent(Intent.ACTION_VIEW, Uri.parse("amzn://apps/android")))
    }

    fun setContinueFrom(pkgs: Set<String>) = store.updateLayout { it.copy(continueFrom = pkgs) }

    fun openSystemSettings() {
        start(Intent(Settings.ACTION_SETTINGS)) || start(Intent("android.intent.action.MAIN").addCategory("android.intent.category.LEANBACK_SETTINGS"))
    }

    fun openInput(i: TvInputs.Input) = start(TvInputs.intent(i))

    fun openStockHome() = HomeRedirect.openStockHome(ctx)

    fun start(i: Intent): Boolean = runCatching {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    }.getOrDefault(false)

    private companion object {
        const val PLAY_STORE = "com.android.vending"
    }
}
