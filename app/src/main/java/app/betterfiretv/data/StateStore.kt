package app.betterfiretv.data

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * Single source of truth for persisted state. One small JSON file, written atomically and
 * debounced so rapid edits (e.g. reordering) cause at most one write per second.
 */
@OptIn(FlowPreview::class)
class StateStore private constructor(private val file: File) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<LauncherState> = _state.asStateFlow()
    val clock = HybridClock(_state.value.local.lastClock)

    /** Bumped on every local change to synced data; the sync engine listens to it. */
    val syncedChanges = MutableStateFlow(0L)

    init {
        _state.drop(1).debounce(1000).onEach { persist(it) }.launchIn(scope)
    }

    val deviceId: String get() = _state.value.local.deviceId

    fun updateLocal(f: (LocalState) -> LocalState) = _state.update { it.copy(local = f(it.local)) }

    fun updateLayout(f: (Layout) -> Layout) = updateSynced { s ->
        s.copy(layout = Stamped(f(s.layout.value), clock.now(), deviceId))
    }

    /**
     * First-run defaults. Stamped as "oldest possible" so that joining a household never
     * replaces the other TVs' real layout with this TV's automatic picks.
     */
    fun initLayout(f: (Layout) -> Layout) = updateSynced { s ->
        s.copy(layout = Stamped(f(s.layout.value), if (s.layout.ts > 0) clock.now() else 1L, deviceId))
    }

    fun updateTheme(f: (ThemePrefs) -> ThemePrefs) = updateSynced { s ->
        s.copy(theme = Stamped(f(s.theme.value), clock.now(), deviceId))
    }

    fun upsertHistory(entry: WatchEntry) = updateSynced { s ->
        val stamped = entry.copy(ts = clock.now(), origin = deviceId)
        Merge.compact(s.copy(history = s.history + (entry.id to stamped)), clock.current())
    }

    fun removeHistory(id: String) = updateSynced { s ->
        val e = s.history[id] ?: return@updateSynced s
        s.copy(history = s.history + (id to e.copy(deleted = true, ts = clock.now(), origin = deviceId)))
    }

    /** Applies a replica received from another TV. */
    fun mergeRemote(remote: SyncedState) {
        remote.layout.ts.let(clock::observe)
        remote.theme.ts.let(clock::observe)
        remote.history.values.forEach { clock.observe(it.ts) }
        _state.update { st ->
            val merged = Merge.compact(Merge.synced(st.synced, remote), clock.current())
            st.copy(synced = merged, local = st.local.copy(lastClock = clock.current()))
        }
    }

    private inline fun updateSynced(crossinline f: (SyncedState) -> SyncedState) {
        _state.update { st -> st.copy(synced = f(st.synced), local = st.local.copy(lastClock = clock.current())) }
        syncedChanges.value = clock.current()
    }

    private fun load(): LauncherState {
        val loaded = runCatching {
            if (file.exists()) json.decodeFromString<LauncherState>(file.readText()) else null
        }.onFailure { Log.w(TAG, "State unreadable, starting fresh", it) }.getOrNull() ?: LauncherState()
        return if (loaded.local.deviceId.isNotEmpty()) loaded else loaded.copy(
            local = loaded.local.copy(
                deviceId = UUID.randomUUID().toString(),
                deviceName = Build.MODEL ?: "TV",
            )
        )
    }

    private fun persist(s: LauncherState) {
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(LauncherState.serializer(), s))
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }.onFailure { Log.e(TAG, "persist failed", it) }
    }

    fun flushNow() = persist(_state.value)

    companion object {
        private const val TAG = "BFTV/State"
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

        @Volatile private var instance: StateStore? = null
        fun get(context: Context): StateStore = instance ?: synchronized(this) {
            instance ?: StateStore(File(context.applicationContext.filesDir, "state.json")).also { instance = it }
        }
    }
}
