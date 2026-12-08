/* AEmulator Plus, 2026-12-08: Wi-Fi signal level and additional visible networks. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.Properties

class WifiExtrasTest {
    private fun props(s: VmSettings) = Properties().apply { load(ByteArrayInputStream(WifiEmu.encode(WifiEmu.properties(s)))) }

    @Test fun signalBarsMapToRssi() {
        assertEquals("-48", props(VmSettings()).getProperty("rssi"))     // the old fixed value stays the default
        assertEquals("-84", props(VmSettings(wifiSignal = 1)).getProperty("rssi"))
        // Android's calculateSignalLevel(rssi, 5): (rssi + 100) * 4 / 45
        for (bars in 1..4) assertEquals(bars, (WifiEmu.rssiFor(bars) + 100) * 4 / 45)
    }

    @Test fun extraNetworksAreStableLockedAndParseable() {
        val extra = listOf(
            WifiNetworkDef(ssid = "Cafe", password = "cafe-pass", signal = 2, security = WifiSecurity.WPA2, speed = "20 Mbps"),
            WifiNetworkDef(ssid = "Open", security = WifiSecurity.NONE, signal = 1),
            WifiNetworkDef(ssid = "Cafe", password = "duplicate"),
            WifiNetworkDef(ssid = "Short", password = "short"),
        )
        val s = VmSettings(wifiSsid = "Home", wifiExtra = extra)
        val usable = WifiEmu.usableExtras(s)
        assertEquals(listOf("Cafe", "Open"), usable.map { it.ssid })
        assertFalse(WifiEmu.extrasValid(s))

        val lines = props(s).getProperty("extras").lines()
        assertEquals(2, lines.size)
        for (line in lines) {
            val f = line.split('|')
            assertEquals(8, f.size)
            assertTrue(f[2].toInt() < WifiEmu.rssiFor(4))                  // weaker than our own network
        }
        assertEquals("Cafe", String(f(lines[0])[0].chunked(2).map { it.toInt(16).toByte() }.toByteArray()))
        assertEquals(WifiEmu.rssiFor(2).toString(), f(lines[0])[2])
    }

    private fun f(line: String) = line.split('|')

    @Test fun noExtrasMeansNoNeighbourListAtAll() {
        assertFalse(props(VmSettings()).containsKey("extras"))
        assertEquals(0, WifiEmu.usableExtras(VmSettings()).size)
    }
}
