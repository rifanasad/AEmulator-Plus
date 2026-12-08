package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FloatingWindowPolicyTest {
    @Test fun preservesNormalGuestAspectRatios() {
        assertEquals(10_000 to 10_000, FloatingWindowPolicy.aspectRatio(1, 1))
        assertEquals(10_000 to 10_000, FloatingWindowPolicy.aspectRatio(1080, 1080))
        assertEquals(17_778 to 10_000, FloatingWindowPolicy.aspectRatio(1920, 1080))
    }

    @Test fun clampsExtremeAspectRatiosToAndroidPipLimits() {
        assertEquals(4_185 to 10_000, FloatingWindowPolicy.aspectRatio(1, 10_000))
        assertEquals(23_900 to 10_000, FloatingWindowPolicy.aspectRatio(10_000, 1))
    }

    @Test fun rejectsUnmeasuredViews() {
        assertNull(FloatingWindowPolicy.aspectRatio(0, 100))
        assertNull(FloatingWindowPolicy.aspectRatio(100, 0))
        assertNull(FloatingWindowPolicy.aspectRatio(-1, 100))
    }
}
