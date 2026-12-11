package app.betterfiretv.data

/**
 * Hybrid logical clock: monotonic, close to wall time, and always ahead of anything
 * we have observed from peers. Keeps last-writer-wins sane even with skewed TV clocks.
 */
class HybridClock(private var last: Long = 0, private val wall: () -> Long = System::currentTimeMillis) {
    @Synchronized
    fun now(): Long {
        last = maxOf(wall(), last + 1)
        return last
    }

    @Synchronized
    fun observe(remote: Long) {
        if (remote > last) last = remote
    }

    @Synchronized
    fun current(): Long = last
}
