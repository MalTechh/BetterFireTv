package app.betterfiretv.ui

import app.betterfiretv.data.Demo
import app.betterfiretv.data.WatchEntry

object ContinueWatching {
    /**
     * Merges synced history with live sources (Plex, Watch Next). Drops items for apps not
     * installed on this TV, de-duplicates the same title seen from multiple sources
     * (preferring the one with a deep link), and orders by recency.
     */
    fun assemble(
        history: Collection<WatchEntry>,
        live: List<WatchEntry>,
        /** The package that plays this item on this TV, or null to leave it out. */
        resolve: (String) -> String?,
        demo: Boolean,
        limit: Int = 20,
    ): List<WatchEntry> {
        val real = (history.filter { !it.deleted } + live).mapNotNull { e ->
            resolve(e.packageName)?.let { if (it == e.packageName) e else e.copy(packageName = it) }
        }
        val best = LinkedHashMap<String, WatchEntry>()
        for (e in real.sortedByDescending { it.lastWatched }) {
            val k = e.packageName + "|" + e.title.lowercase().trim()
            val cur = best[k]
            if (cur == null) best[k] = e
            else if (cur.deepLink == null && e.deepLink != null) best[k] = e.copy(lastWatched = maxOf(cur.lastWatched, e.lastWatched))
        }
        val merged = best.values.sortedByDescending { it.lastWatched }.take(limit)
        return if (demo) merged + Demo.entries.take((limit - merged.size).coerceAtLeast(0)) else merged
    }
}
