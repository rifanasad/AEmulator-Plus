/* Added for AEmulator Plus, 2026-12-13: where a boot actually spends its time. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import java.util.Locale

/**
 * A boot's stages, with a monotonic timestamp each. The VM already knows when it starts every guest process and when
 * the boot flag arrives; this turns those moments into a breakdown, so "make boot faster" can be aimed at the stage
 * that is actually slow instead of at guesses.
 *
 * Only the **first** occurrence of a stage counts: a zygote that is restarted during boot must not move the numbers,
 * and a service the watchdog restarts afterwards is not boot work at all. [clear] is called when a new boot begins.
 *
 * The clock is injectable ([now]) and nothing here touches Android, so the JVM tests cover the arithmetic. The VM uses
 * `SystemClock.elapsedRealtime()`, which keeps running while the device is asleep — the same clock as `bootAt`.
 */
class BootTimeline(private val now: () -> Long) {
    /** One stage: [name] first happened [atMs] on the clock. */
    data class Mark(val name: String, val atMs: Long)

    /** A stage and how long it took after the previous one (or after the boot started). */
    data class Stage(val name: String, val ms: Long)

    private val marks = ArrayList<Mark>()

    /** Forgets the previous boot. Called when `bootAt` changes. */
    @Synchronized fun clear() = marks.clear()

    /** Records [name] the first time it happens in this boot; later occurrences are ignored. */
    @Synchronized fun mark(name: String) {
        if (marks.any { it.name == name }) return
        marks += Mark(name, now())
    }

    @Synchronized fun marks(): List<Mark> = marks.toList()

    /**
     * Every stage with the time since the previous one, in the order they happened. The first stage is measured from
     * [startMs] (the VM's `bootAt`), so image preparation shows up as the gap before the first process.
     */
    @Synchronized fun gaps(startMs: Long): List<Stage> {
        val out = ArrayList<Stage>(marks.size)
        var previous = startMs
        for (m in marks) {
            out += Stage(m.name, (m.atMs - previous).coerceAtLeast(0L))
            previous = m.atMs
        }
        return out
    }

    /**
     * The [maxStages] slowest stages, longest first: `zygote 12.4 s, system_server 8.1 s`. Empty when nothing was
     * recorded, so the caller can skip the log line entirely.
     */
    @Synchronized fun summary(startMs: Long, maxStages: Int = 5): String =
        gaps(startMs).sortedByDescending { it.ms }.take(maxStages)
            .joinToString(", ") { String.format(Locale.US, "%s %.1f s", it.name, it.ms / 1000.0) }
}
