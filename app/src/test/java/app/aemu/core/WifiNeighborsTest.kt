/* Regression tests for the current Wi-Fi identity and scan-result emulation. */
package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.Properties

class WifiNeighborsTest {
    private fun props(s: VmSettings): Properties =
        Properties().apply { load(ByteArrayInputStream(WifiEmu.encode(WifiEmu.properties(s)))) }

    @Test fun signalBarsMapToRssi() {
        assertEquals("-48", props(VmSettings()).getProperty("rssi"))
        for (bars in 1..WifiEmu.MAX_BARS) {
            assertEquals(WifiEmu.rssiFor(bars).toString(), props(VmSettings(wifiSignal = bars)).getProperty("rssi"))
        }
        assertEquals(WifiEmu.rssiFor(1), WifiEmu.rssiFor(0))
        assertEquals(WifiEmu.rssiFor(4), WifiEmu.rssiFor(99))
    }

    @Test fun extraNetworksAreStableAndEncodedForGuestScanner() {
        val extras = listOf(
            WifiNetworkDef(ssid = "Home-5G", password = "password123", signal = 3),
            WifiNetworkDef(ssid = "Cafe", security = WifiSecurity.NONE, signal = 2)
        )
        val settings = VmSettings(wifiSsid = "AEmulator", wifiExtra = extras)
        val first = props(settings).getProperty("extras")
        val second = props(settings).getProperty("extras")
        assertEquals(first, second)
        val rows = first.split("\\n")
        assertEquals(2, rows.size)
        assertTrue(rows[0].startsWith("486f6d652d3547|"))
        assertTrue(rows[1].startsWith("43616665||"))
        assertTrue(rows.all { it.split('|').size == 8 })
        assertEquals(2, WifiEmu.usableExtras(settings).size)
        assertTrue(WifiEmu.extrasValid(settings))
    }

    @Test fun invalidAndDuplicateExtrasAreNotAdvertised() {
        val settings = VmSettings(
            wifiSsid = "Home",
            wifiExtra = listOf(
                WifiNetworkDef(ssid = "Home", password = "password123"),
                WifiNetworkDef(ssid = "Broken", password = "short"),
                WifiNetworkDef(ssid = "Office", password = "password123")
            )
        )
        assertEquals(listOf("Office"), WifiEmu.usableExtras(settings).map { it.ssid })
        assertFalse(WifiEmu.extrasValid(settings))
        assertFalse(props(VmSettings()).containsKey("extras"))
    }
}
