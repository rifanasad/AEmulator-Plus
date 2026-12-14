/* Added for AEmulator Plus, 2026-12-14: how often the library and the tab bar re-read the VM registry. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

/**
 * Refresh interval for the two host-side VM list pollers (the library's green "running" dots and the tab bar).
 *
 * Both used to re-read the slot registry from disk once a second, forever, including on a library where **nothing is
 * running** — pure battery and I/O spent on a list that cannot change. With no machine up, the only way one appears is
 * the user starting it from this screen, which navigates away and re-runs the poller on resume; a 3 s cadence is
 * therefore enough. While a machine is running the old 1 s cadence stays, so the status is as live as before.
 */
object VmListPolling {
    /** A machine is running: the status dots and tabs stay as responsive as they were. */
    const val ACTIVE_MS = 1_000L

    /** Nothing is running: the list can only change through this screen's own actions. */
    const val IDLE_MS = 3_000L

    fun intervalMs(runningVms: Int): Long = if (runningVms > 0) ACTIVE_MS else IDLE_MS
}
