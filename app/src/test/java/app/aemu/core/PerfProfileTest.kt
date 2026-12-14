/* Added for AEmulator Plus, 2026-12-08: performance profile presets. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfProfileTest {
    @Test fun defaultsFollowBalanced() {
        assertEquals(PerfProfile.Mode.BALANCED, PerfProfile.detect(VmSettings()))
    }

    @Test fun everyProfileRoundTripsThroughApplyAndDetect() {
        for (mode in PerfProfile.Mode.entries) {
            val applied = PerfProfile.apply(VmSettings(), mode)
            assertEquals("apply/detect for $mode", mode, PerfProfile.detect(applied))
            assertTrue(PerfProfile.matches(applied, mode))
        }
    }

    @Test fun ecoTradesRefreshAndCompilationForBattery() {
        val s = PerfProfile.apply(VmSettings(), PerfProfile.Mode.ECO)
        assertEquals(30, s.fbHz)
        assertEquals(45, s.touchHz)
        assertFalse(s.fullDexopt)
        assertFalse(s.keepScreenOn)
        assertEquals(MemoryMode.AGGRESSIVE.id, s.memoryMode)
    }

    @Test fun turboUsesHostRefreshFullAotAndRelaxedMemoryRule() {
        val s = PerfProfile.apply(VmSettings(), PerfProfile.Mode.TURBO)
        assertEquals(RefreshRate.HOST, s.fbHz)
        assertEquals(120, s.touchHz)
        assertTrue(s.fullDexopt)
        assertTrue(s.keepScreenOn)
        assertEquals(MemoryMode.LIGHT.id, s.memoryMode)
    }

    @Test fun applyingAProfileLeavesUnrelatedSettingsAlone() {
        val before = VmSettings(wifiSsid = "Cafe", wifiExtra = listOf(WifiNetworkDef(ssid = "Open")), camera = true, ramMb = 2048)
        for (mode in PerfProfile.Mode.entries) {
            val after = PerfProfile.apply(before, mode)
            assertEquals("wifiSsid for $mode", before.wifiSsid, after.wifiSsid)
            assertEquals(before.wifiExtra, after.wifiExtra)
            assertTrue(after.camera)
            assertEquals(2048, after.ramMb)
        }
    }

    @Test fun oneChangedSwitchMeansCustom() {
        val s = PerfProfile.apply(VmSettings(), PerfProfile.Mode.TURBO).copy(touchHz = 90)
        assertNull(PerfProfile.detect(s))

        val eco = PerfProfile.apply(VmSettings(), PerfProfile.Mode.ECO).copy(keepScreenOn = true)
        assertNull(PerfProfile.detect(eco))
    }

    @Test fun recommendationUsesHostMemoryAndCores() {
        assertEquals(PerfProfile.Mode.ECO, PerfProfile.recommend(3_072, 8))
        assertEquals(PerfProfile.Mode.BALANCED, PerfProfile.recommend(6_144, 8))
        assertEquals(PerfProfile.Mode.BALANCED, PerfProfile.recommend(12_288, 6))
        assertEquals(PerfProfile.Mode.TURBO, PerfProfile.recommend(12_288, 8))
        assertEquals(PerfProfile.Mode.BALANCED, PerfProfile.recommend(0, 0))
    }

    @Test fun profileIdsParseCaseInsensitivelyAndUnknownIsCustom() {
        assertEquals(PerfProfile.Mode.ECO, PerfProfile.Mode.parse("ECO"))
        assertEquals(PerfProfile.Mode.TURBO, PerfProfile.Mode.parse("turbo"))
        assertNull(PerfProfile.Mode.parse(""))
        assertNull(PerfProfile.Mode.parse(null))
    }

    @Test fun ecoAlsoBootsWithoutTheAnimation() {
        assertTrue(PerfProfile.tune(PerfProfile.Mode.ECO).skipBootAnimation)
        assertFalse(PerfProfile.tune(PerfProfile.Mode.BALANCED).skipBootAnimation)
        assertFalse(PerfProfile.tune(PerfProfile.Mode.TURBO).skipBootAnimation)
        assertTrue(PerfProfile.apply(VmSettings(), PerfProfile.Mode.ECO).skipBootAnimation)
        // balanced leaves the machine's own choice alone only through Custom; applying Balanced turns it off again
        assertFalse(PerfProfile.apply(VmSettings(skipBootAnimation = true), PerfProfile.Mode.BALANCED).skipBootAnimation)
        // and the switch survives the image JSON, defaulting to off for old images
        assertTrue(VmSettings.fromJson(VmSettings(skipBootAnimation = true).toJson()).skipBootAnimation)
        assertFalse(VmSettings.fromJson(VmSettings().toJson()).skipBootAnimation)
    }

    @Test fun nextCyclesThroughTheProfilesAndStartsAtEcoForACustomMix() {
        assertEquals(PerfProfile.Mode.BALANCED, PerfProfile.next(PerfProfile.apply(VmSettings(), PerfProfile.Mode.ECO)))
        assertEquals(PerfProfile.Mode.TURBO, PerfProfile.next(PerfProfile.apply(VmSettings(), PerfProfile.Mode.BALANCED)))
        assertEquals(PerfProfile.Mode.ECO, PerfProfile.next(PerfProfile.apply(VmSettings(), PerfProfile.Mode.TURBO)))
        // a custom mix has no place in the cycle: the first tap starts it at the cool end
        assertEquals(PerfProfile.Mode.ECO, PerfProfile.next(VmSettings(touchHz = 77)))
    }
}
