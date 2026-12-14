/* Added for AEmulator Plus, 2026-12-14: housekeeping threads must not outrank the UI or the guest. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import android.os.Process

/**
 * A daemon thread for host housekeeping (watchdogs, file repairs, registry upkeep).
 *
 * These loops wake up every few hundred milliseconds whether or not the user is doing anything. On a phone with few
 * big cores, letting them run at the default priority means a watchdog can be scheduled ahead of the UI thread or of
 * the guest's own translator — the machine feels less responsive for no benefit. `THREAD_PRIORITY_BACKGROUND` tells
 * the Android scheduler they are background work; the guest and the UI keep the CPU they need, and the housekeeping
 * still runs (its intervals are seconds, so a little scheduling delay changes nothing).
 *
 * Audio and input threads are deliberately **not** created through this: they are latency-sensitive.
 */
object VmThreads {
    /** A daemon thread named [name] that runs [body] at background priority from its first instruction. */
    fun housekeeping(name: String, body: () -> Unit): Thread = Thread({
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        body()
    }, name).apply { isDaemon = true }
}
