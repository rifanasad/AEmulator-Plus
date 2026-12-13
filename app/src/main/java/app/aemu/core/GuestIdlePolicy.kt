/* Added for AEmulator Plus, 2026-12-13: what the host still has to do while its guest is frozen. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

/**
 * Host-side work for a machine whose guest is between SIGSTOP and SIGCONT ([GuestFreezer]).
 *
 * Freezing the guest stops the translator, the framework and the guest apps, but the VM's own Java threads used to
 * keep polling as if the machine were on screen: the host-path alias repair ran five times a second, the watchdog
 * re-checked DNS, binder and audio every three seconds, and the battery bridge pushed binder calls into a guest that
 * could not answer them. None of that can change anything while the guest is stopped, so it is the purest waste of
 * host CPU (and battery) a hidden machine has left.
 *
 * A stopped guest cannot delete the host-path alias, cannot write the power-request file, cannot crash and cannot
 * change its audio or binder state, so the supervision simply waits for the thaw. The power file itself is still read
 * while frozen: a request written just before the freeze must not be lost. Anything the watchdog would have repaired
 * is noticed on the first pass after [GuestFreezer.thaw], because the loops keep their state.
 *
 * Pure functions, so the JVM tests pin the policy without a device.
 */
object GuestIdlePolicy {
    /** Alias repair interval while the guest runs (7.0+ deletes the alias at start-up; see TreeFixer). */
    const val HOST_PATH_ALIAS_RUNNING_MS = 200L

    /** Alias repair interval while the guest is stopped: only the loop's own liveness is left to check. */
    const val HOST_PATH_ALIAS_FROZEN_MS = 2_000L

    fun hostPathAliasDelayMs(frozen: Boolean): Long = if (frozen) HOST_PATH_ALIAS_FROZEN_MS else HOST_PATH_ALIAS_RUNNING_MS

    /** True when the watchdog's guest-facing checks (DNS, binder guard, audio, dead processes) are worth running. */
    fun guestChecksRun(frozen: Boolean): Boolean = !frozen

    /** True when a binder call into the guest (battery `dumpsys`, property writes) can be answered at all. */
    fun guestBinderReady(frozen: Boolean): Boolean = !frozen
}
