package app.betterfiretv.data

/**
 * Pure, deterministic merge of two replicas. Commutative, associative and idempotent,
 * so TVs can sync in any order and converge.
 */
object Merge {
    fun <T> lww(a: Stamped<T>, b: Stamped<T>): Stamped<T> = when {
        a.ts != b.ts -> if (a.ts > b.ts) a else b
        else -> if (a.origin >= b.origin) a else b
    }

    fun entry(a: WatchEntry, b: WatchEntry): WatchEntry = when {
        a.ts != b.ts -> if (a.ts > b.ts) a else b
        else -> if (a.origin >= b.origin) a else b
    }

    fun synced(a: SyncedState, b: SyncedState): SyncedState {
        val history = HashMap<String, WatchEntry>(a.history)
        for ((id, e) in b.history) {
            history[id] = history[id]?.let { entry(it, e) } ?: e
        }
        return SyncedState(
            layout = lww(a.layout, b.layout),
            theme = lww(a.theme, b.theme),
            history = history,
        )
    }

    /** Drops tombstones and stale entries so the synced document stays small. */
    fun compact(s: SyncedState, now: Long, maxEntries: Int = 60, tombstoneTtlMs: Long = 30L * 86_400_000): SyncedState {
        val live = s.history.values.filter { !it.deleted }.sortedByDescending { it.lastWatched }.take(maxEntries)
        val tombs = s.history.values.filter { it.deleted && now - it.ts < tombstoneTtlMs }
        return s.copy(history = (live + tombs).associateBy { it.id })
    }
}
