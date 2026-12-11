package app.betterfiretv.data

/**
 * SAMPLE content for design previews on emulators (Settings > About > Demo content).
 * These are invented titles, always rendered with a visible "SAMPLE" badge, never synced,
 * and never presented as real viewing history.
 */
object Demo {
    data class Art(val from: Long, val to: Long)

    private const val HOUR = 3_600_000L
    private const val BASE = 1_765_400_000_000L

    private val samples = listOf(
        Sample("Northern Lights", "S2 E4 · The Long Night", 0.62f, 52, Art(0xFF0F2A4A, 0xFF3FD1C1)),
        Sample("The Quiet Coast", "Feature film", 0.31f, 118, Art(0xFF3A1C32, 0xFFF0A35E)),
        Sample("Kitchen Science", "S1 E7 · Sugar & Heat", 0.84f, 24, Art(0xFF1E3B1E, 0xFFE6D36B)),
        Sample("Orbit", "S3 E1 · Perigee", 0.12f, 44, Art(0xFF120F33, 0xFF8C6CFF)),
        Sample("Field Notes", "Documentary", 0.47f, 96, Art(0xFF2B2B2B, 0xFF9FB8AD)),
        Sample("Night Market", "S1 E2 · Lanterns", 0.73f, 38, Art(0xFF33100F, 0xFFFF6F61)),
    )

    private data class Sample(val title: String, val sub: String, val progress: Float, val minutes: Int, val art: Art)

    val entries: List<WatchEntry> = samples.mapIndexed { i, s ->
        WatchEntry(
            id = "demo-" + s.title.lowercase().replace(' ', '-'),
            packageName = "demo.sample",
            title = s.title,
            subtitle = s.sub,
            durationMs = s.minutes * 60_000L,
            positionMs = (s.minutes * 60_000L * s.progress).toLong(),
            lastWatched = BASE - i * 5 * HOUR,
            source = WatchSource.DEMO,
        )
    }

    val art: Map<String, Art> = entries.zip(samples).associate { (e, s) -> e.id to s.art }

    fun isDemo(e: WatchEntry) = e.source == WatchSource.DEMO

    /** Placeholder app tiles so a bare emulator shows a realistic home layout. */
    val sampleApps: List<KnownApps.Service> = KnownApps.services.take(8)
}
