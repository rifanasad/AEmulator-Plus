/* Added for AEmulator Plus, 2026-12-14: which machines are frozen right now, for the library. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import java.io.File

/**
 * A tiny marker file per frozen machine (`<id>.paused`), written by the VM process when its guest is stopped by
 * [GuestFreezer] and removed when it is resumed or booted again.
 *
 * Why a file: the library reads the running machines from `VmSlots.snapshot` (processes + owner files), and a frozen
 * machine is still very much alive — there is no other way for the UI to tell "running" from "paused, costs nothing".
 * The badge is only ever drawn for a machine that is also running, so a marker left behind by a dead process is
 * harmless, and every boot clears it.
 *
 * The name parsing is pure ([parsePausedIds]) so the JVM tests cover it; the file side is two lines of I/O.
 */
class PauseRegistry(private val directory: File) {
    private fun marker(id: String) = File(directory, "$id$SUFFIX")

    /** Marks [id] as frozen. A failed write only means no badge, never a failed freeze. */
    fun mark(id: String) {
        runCatching {
            directory.mkdirs()
            marker(id).writeText("1")
        }
    }

    /** Removes the mark: the machine runs again (or is gone). */
    fun clear(id: String) {
        runCatching { marker(id).delete() }
    }

    companion object {
        const val SUFFIX = ".paused"

        /** The image ids among [names] (file names in the marker directory). Anything else is ignored. */
        fun parsePausedIds(names: Collection<String>): Set<String> =
            names.mapNotNullTo(HashSet()) { name ->
                if (name.length > SUFFIX.length && name.endsWith(SUFFIX)) name.dropLast(SUFFIX.length) else null
            }

        /** The currently frozen machines, as far as the marker directory knows. */
        fun pausedIds(directory: File): Set<String> =
            runCatching { parsePausedIds(directory.list().orEmpty().asList()) }.getOrDefault(emptySet())
    }
}
