/* Added for AEmulator Plus, 2026-12-13. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestIdlePolicyTest {
    @Test fun runningGuestKeepsTheFastAliasRepair() {
        assertEquals(200L, GuestIdlePolicy.hostPathAliasDelayMs(false))
        assertEquals(GuestIdlePolicy.HOST_PATH_ALIAS_RUNNING_MS, GuestIdlePolicy.hostPathAliasDelayMs(false))
    }

    @Test fun frozenGuestSlowsTheLoopAndSkipsTheWork() {
        assertEquals(2_000L, GuestIdlePolicy.hostPathAliasDelayMs(true))
        assertTrue(GuestIdlePolicy.hostPathAliasDelayMs(true) > GuestIdlePolicy.hostPathAliasDelayMs(false))
        assertFalse(GuestIdlePolicy.guestChecksRun(true))
        assertFalse(GuestIdlePolicy.guestBinderReady(true))
    }

    @Test fun thawedGuestIsSupervisedAgain() {
        assertTrue(GuestIdlePolicy.guestChecksRun(false))
        assertTrue(GuestIdlePolicy.guestBinderReady(false))
    }
}
