package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class VmRecoveryPolicyTest {
    private fun state(attempts: Int = 0, start: Long = 1_000L, last: Long = 0L) =
        VmRecoveryState("image01", "Test VM", false, false, attempts, start, last)

    @Test fun permitsOnlyThreeCrashRecoveryAttemptsPerTenMinutes() {
        var s = state()
        s = VmRecoveryPolicy.nextAttempt(s, 2_000L)!!
        assertEquals(1, s.attempts)
        s = VmRecoveryPolicy.nextAttempt(s, 8_000L)!!
        assertEquals(2, s.attempts)
        s = VmRecoveryPolicy.nextAttempt(s, 24_000L)!!
        assertEquals(3, s.attempts)
        assertNull(VmRecoveryPolicy.nextAttempt(s, 50_000L))
    }

    @Test fun exposesBoundedBackoffForTheRecoveryWorker() {
        assertEquals(0L, VmRecoveryPolicy.backoffMillis(1))
        assertEquals(5_000L, VmRecoveryPolicy.backoffMillis(2))
        assertEquals(15_000L, VmRecoveryPolicy.backoffMillis(3))
    }

    @Test fun successfulBootResetsCrashBudget() {
        val failedTwice = state(2, 1_000L, 15_000L)
        val stable = VmRecoveryPolicy.stable(failedTwice, 20_000L)
        assertEquals(0, stable.attempts)
        assertEquals(20_000L, stable.windowStartedAt)
        assertEquals(0L, stable.lastAttemptAt)
        assertEquals(1, VmRecoveryPolicy.nextAttempt(stable, 21_000L)!!.attempts)
    }

    @Test fun expiredWindowAndClockRollbackStartFreshBudget() {
        assertEquals(1, VmRecoveryPolicy.nextAttempt(state(3, 1_000L, 20_000L), 601_001L)!!.attempts)
        assertEquals(1, VmRecoveryPolicy.nextAttempt(state(3, 3_000L, 4_000L), 2_000L)!!.attempts)
    }
}
