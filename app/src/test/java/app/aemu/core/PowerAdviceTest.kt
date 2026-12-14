/* Added for AEmulator Plus, 2026-12-14. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PowerAdviceTest {
    private val turbo = PerfProfile.Mode.TURBO
    private val balanced = PerfProfile.Mode.BALANCED
    private val eco = PerfProfile.Mode.ECO

    @Test fun aCoolChargedPhoneKeepsTheHardwareRecommendation() {
        assertEquals(PowerAdvice.Result(turbo, PowerAdvice.Reason.NONE), PowerAdvice.recommend(turbo, 80, charging = true, thermalStatus = 0))
        assertEquals(PowerAdvice.Result(balanced, PowerAdvice.Reason.NONE), PowerAdvice.recommend(balanced, 60, charging = false, thermalStatus = 2))
        assertEquals(PowerAdvice.Result(eco, PowerAdvice.Reason.NONE), PowerAdvice.recommend(eco, 60, charging = false, thermalStatus = 0))
    }

    @Test fun lowBatteryOnBatteryMeansEco() {
        assertEquals(PowerAdvice.Result(eco, PowerAdvice.Reason.LOW_BATTERY), PowerAdvice.recommend(turbo, 12, charging = false, thermalStatus = 0))
        assertEquals(PowerAdvice.Result(eco, PowerAdvice.Reason.LOW_BATTERY), PowerAdvice.recommend(balanced, 25, charging = false, thermalStatus = 0))
    }

    @Test fun chargingOrEnoughBatteryChangesNothing() {
        // charging: the phone has power to spend, and a hot battery is a separate check
        assertEquals(PowerAdvice.Result(turbo, PowerAdvice.Reason.NONE), PowerAdvice.recommend(turbo, 12, charging = true, thermalStatus = 0))
        assertEquals(PowerAdvice.Result(turbo, PowerAdvice.Reason.NONE), PowerAdvice.recommend(turbo, 26, charging = false, thermalStatus = 0))
        assertEquals(PowerAdvice.Result(turbo, PowerAdvice.Reason.NONE), PowerAdvice.recommend(turbo, -1, charging = false, thermalStatus = 0))
    }

    @Test fun aHotPhoneIsOfferedEcoEvenWithPlentyOfBattery() {
        assertEquals(PowerAdvice.Result(eco, PowerAdvice.Reason.HOT), PowerAdvice.recommend(turbo, 90, charging = true, thermalStatus = 3))
        assertEquals(PowerAdvice.Result(eco, PowerAdvice.Reason.HOT), PowerAdvice.recommend(balanced, 90, charging = false, thermalStatus = 6))
        // light and moderate warmth are not a reason to give up performance
        assertEquals(PowerAdvice.Result(turbo, PowerAdvice.Reason.NONE), PowerAdvice.recommend(turbo, 90, charging = true, thermalStatus = 2))
    }

    @Test fun heatWinsOverLowBatteryAndUnknownThermalIsIgnored() {
        assertEquals(PowerAdvice.Result(eco, PowerAdvice.Reason.HOT), PowerAdvice.recommend(turbo, 10, charging = false, thermalStatus = 4))
        assertEquals(PowerAdvice.Result(turbo, PowerAdvice.Reason.NONE), PowerAdvice.recommend(turbo, 80, charging = true, thermalStatus = -1))
    }
}
