/* Added for AEmulator Plus, 2026-12-14. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VmListPollingTest {
    @Test fun nothingRunningPollsSlowly() {
        assertEquals(3_000L, VmListPolling.intervalMs(0))
        assertEquals(VmListPolling.IDLE_MS, VmListPolling.intervalMs(0))
    }

    @Test fun aRunningMachineKeepsTheLiveCadence() {
        assertEquals(1_000L, VmListPolling.intervalMs(1))
        assertEquals(1_000L, VmListPolling.intervalMs(4))
        assertEquals(VmListPolling.ACTIVE_MS, VmListPolling.intervalMs(2))
    }

    @Test fun aBrokenCountCannotSpeedTheLoopUp() {
        assertEquals(VmListPolling.IDLE_MS, VmListPolling.intervalMs(-1))
        assertTrue(VmListPolling.IDLE_MS > VmListPolling.ACTIVE_MS)
    }
}
