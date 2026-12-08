/* Added for AEmulator Plus, 2026-12-08. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import android.os.Process
import android.system.Os
import android.system.OsConstants
import java.io.File

/**
 * The processes of one machine, between SIGSTOP and SIGCONT.
 *
 * Why it exists: the Keeper foreground service keeps the machine's process alive when its window goes away (the
 * library, another tab, the screen turned off) and Android therefore never freezes it. Until now the translator, the
 * guest's framework and every guest app went on using the CPU at full speed behind a window nobody could see: several
 * open machines meant several cores translating instructions nobody watched. A real phone suspends when its screen is
 * off; the guest sees the host's CLOCK_MONOTONIC, so timers that were due fire late on resume instead of being lost,
 * exactly as they do after a real suspend.
 *
 * The whole tree is stopped together (parents first, so nothing forks while the rest of the tree is collected), and it
 * is stopped with SIGSTOP rather than SIGKILL: in-memory state, binder connections, sockets and the guest's own caches
 * survive, so coming back costs nothing but the frames drawn afterwards.
 *
 * [pids] is asked twice per freeze: once for the tree as it is, once after the parents have stopped, which catches the
 * children that appeared while the first pass was running. [signal], [self], [stopSignal] and [continueSignal] are
 * injectable so the JVM tests can run the policy without touching a real process (the unit-test stubs do not carry the
 * real signal numbers).
 */
class GuestFreezer(
    private val pids: () -> Collection<Int>,
    private val log: (String) -> Unit,
    private val signal: (Int, Int) -> Boolean = { pid, sig -> runCatching { Os.kill(pid, sig) }.isSuccess },
    private val self: () -> Int = { Process.myPid() },
    private val stopSignal: Int = OsConstants.SIGSTOP,
    private val continueSignal: Int = OsConstants.SIGCONT,
) {
    private val stopped = LinkedHashSet<Int>()

    /** True while the machine is stopped by [freeze]. */
    val active: Boolean get() = stopped.isNotEmpty()

    /** How many processes the last [freeze] stopped (and [thaw] resumes). */
    val count: Int get() = stopped.size

    /**
     * Stops every process of the machine. Returns how many were stopped; 0 means the machine is already stopped or
     * nothing of it is running (between boots).
     */
    @Synchronized
    fun freeze(): Int {
        if (stopped.isNotEmpty()) return 0
        val me = self()
        repeat(2) {
            for (pid in pids()) {
                if (pid <= 1 || pid == me || pid in stopped) continue
                if (signal(pid, stopSignal)) stopped += pid
            }
        }
        if (stopped.isNotEmpty()) log("guest: ${stopped.size} processes paused (window hidden)")
        return stopped.size
    }

    /**
     * Lets every process run again. Safe to call when nothing is stopped. Returns how many were resumed. Called before
     * a shutdown too, so `stop()` never waits on a guest that cannot answer.
     */
    @Synchronized
    fun thaw(): Int {
        if (stopped.isEmpty()) return 0
        val list = stopped.toList().asReversed()
        stopped.clear()
        for (pid in list) signal(pid, continueSignal)
        log("guest: ${list.size} processes resumed")
        return list.size
    }
}

/**
 * /proc read once: pid → parent pid. Pure file parsing (no Android API), so the JVM tests cover it on a fake tree.
 * A process that vanished while it was being read is simply left out.
 */
internal fun procParents(proc: File = File("/proc")): Map<Int, Int> {
    val out = HashMap<Int, Int>()
    for (dir in proc.listFiles().orEmpty()) {
        val pid = dir.name.toIntOrNull() ?: continue
        val stat = runCatching { File(dir, "stat").readText() }.getOrNull() ?: continue
        // the second field (the executable's name) is in parentheses and may itself contain spaces and parentheses
        val close = stat.lastIndexOf(')')
        if (close < 0) continue
        val fields = stat.substring(close + 1).trim().split(' ')
        val ppid = fields.getOrNull(1)?.toIntOrNull() ?: continue
        out[pid] = ppid
    }
    return out
}

/**
 * Every descendant of [roots], breadth first and parents before their children. Roots themselves are not included.
 * A pid that is its own ancestor cannot happen on Linux, but the walk cannot loop anyway because each pid is added
 * once.
 */
internal fun descendantsOf(roots: Collection<Int>, parents: Map<Int, Int>): LinkedHashSet<Int> {
    val children = HashMap<Int, MutableList<Int>>()
    for ((pid, parent) in parents) children.getOrPut(parent) { ArrayList() } += pid
    val out = LinkedHashSet<Int>()
    val queue = ArrayDeque<Int>()
    for (r in roots) queue += r
    while (queue.isNotEmpty()) {
        val next = queue.removeFirst()
        for (c in children[next].orEmpty()) {
            if (out.add(c)) queue += c
        }
    }
    return out
}
