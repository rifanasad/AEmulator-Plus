/* Added for AEmulator Plus, 2026-12-14. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcmActivityTest {
    @Test fun digitalSilenceIsNotAudible() {
        assertFalse(PcmActivity.isAudible(ByteArray(4096), 4096))
        assertFalse(PcmActivity.isAudible(ByteArray(16), 0))
        assertFalse(PcmActivity.isAudible(ByteArray(16), -5))
    }

    @Test fun oneNonZeroSampleIsAudible() {
        for (at in intArrayOf(0, 1, 100, 4095)) {
            val buf = ByteArray(4096)
            buf[at] = 0x7f
            assertTrue("byte at $at", PcmActivity.isAudible(buf, 4096))
        }
        val negative = ByteArray(64)
        negative[10] = -1 // loud negative samples are audible too, not just positive ones
        assertTrue(PcmActivity.isAudible(negative, 64))
    }

    @Test fun onlyTheBytesThatWereReadAreInspected() {
        val buf = ByteArray(64)
        buf[63] = 1
        assertFalse(PcmActivity.isAudible(buf, 32))
        assertTrue(PcmActivity.isAudible(buf, 64))
        // a length past the array is clamped, never an IndexOutOfBounds and never a false positive
        assertFalse(PcmActivity.isAudible(ByteArray(64), 4096))
        assertTrue(PcmActivity.isAudible(buf, 100))
    }
}

class BackgroundAudioPolicyTest {
    @Test fun aGuestThatNeverMadeASoundCanFreeze() {
        assertFalse(BackgroundAudioPolicy.isAudible(0L, 100_000L))
    }

    @Test fun recentSoundKeepsTheGuestAwake() {
        val now = 100_000L
        assertTrue(BackgroundAudioPolicy.isAudible(now, now))
        assertTrue(BackgroundAudioPolicy.isAudible(now - 1_000, now))
        assertTrue(BackgroundAudioPolicy.isAudible(now - BackgroundAudioPolicy.AUDIBLE_WINDOW_MS + 1, now))
    }

    @Test fun silenceLongerThanTheWindowLetsTheGuestFreeze() {
        val now = 100_000L
        assertFalse(BackgroundAudioPolicy.isAudible(now - BackgroundAudioPolicy.AUDIBLE_WINDOW_MS, now))
        assertFalse(BackgroundAudioPolicy.isAudible(now - BackgroundAudioPolicy.AUDIBLE_WINDOW_MS - 1, now))
    }

    @Test fun aClockFromBeforeTheFrameIsNotEvidenceOfSound() {
        assertFalse(BackgroundAudioPolicy.isAudible(50_000L, 40_000L))
    }

    @Test fun theRecheckHappensBeforeTheWindowExpires() {
        assertTrue(BackgroundAudioPolicy.RECHECK_MS < BackgroundAudioPolicy.AUDIBLE_WINDOW_MS)
    }
}
