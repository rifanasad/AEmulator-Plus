/* Added for AEmulator Plus, 2026-12-14. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class VmBadgeTest {
    @Test fun aStoppedMachineShowsNothing() {
        assertEquals(VmBadge.NONE, vmBadge(active = false, paused = false))
        // a leftover marker of a dead process must not draw a badge either
        assertEquals(VmBadge.NONE, vmBadge(active = false, paused = true))
    }

    @Test fun aRunningMachineShowsTheGreenDot() {
        assertEquals(VmBadge.RUNNING, vmBadge(active = true, paused = false))
    }

    @Test fun pausedWinsOverRunningBecauseTheProcessIsStillAlive() {
        assertEquals(VmBadge.PAUSED, vmBadge(active = true, paused = true))
    }
}
