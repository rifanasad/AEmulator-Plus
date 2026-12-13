/* Added for AEmulator Plus, 2026-12-13. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestTimeZoneTest {
    private val h = 3_600_000
    private val m = 60_000

    @Test fun regionIdsReachTheGuestUntouched() {
        // including the fractional ones, which used to be truncated to a whole hour
        assertEquals("Asia/Jakarta", GuestTimeZone.zoneFor("Asia/Jakarta", 7 * h))
        assertEquals("Asia/Kolkata", GuestTimeZone.zoneFor("Asia/Kolkata", 5 * h + 30 * m))
        assertEquals("Asia/Kathmandu", GuestTimeZone.zoneFor("Asia/Kathmandu", 5 * h + 45 * m))
        assertEquals("America/St_Johns", GuestTimeZone.zoneFor("America/St_Johns", -(3 * h + 30 * m)))
        assertEquals("Europe/Berlin", GuestTimeZone.zoneFor("Europe/Berlin", 2 * h))
        assertEquals("Australia/Adelaide", GuestTimeZone.zoneFor("Australia/Adelaide", 9 * h + 30 * m))
    }

    @Test fun dstZonesAreNoLongerReplacedByAFixedOffset() {
        // the old code wrote Etc/GMT-2 here, freezing the guest at the boot-time offset
        assertTrue(GuestTimeZone.isRegionId("Europe/Berlin"))
        assertTrue(GuestTimeZone.isRegionId("America/New_York"))
        assertFalse(GuestTimeZone.isRegionId("Etc/GMT-7"))
        assertFalse(GuestTimeZone.isRegionId("SystemV/EST5"))
        assertFalse(GuestTimeZone.isRegionId("GMT+07:00"))
    }

    @Test fun wholeHourFixedOffsetsKeepTheHistoricalPosixForm() {
        assertEquals("Etc/GMT", GuestTimeZone.zoneFor("Etc/GMT", 0))
        assertEquals("Etc/GMT-7", GuestTimeZone.zoneFor("Etc/GMT-7", 7 * h))
        assertEquals("Etc/GMT+8", GuestTimeZone.zoneFor("Etc/GMT+8", -8 * h))
        assertEquals("Etc/GMT-1", GuestTimeZone.zoneFor("", h))
        assertEquals("Etc/GMT+14", GuestTimeZone.fixedOffset(-14 * h))
    }

    @Test fun fractionalFixedOffsetsKeepTheirMinutes() {
        assertEquals("GMT+05:30", GuestTimeZone.fixedOffset(5 * h + 30 * m))
        assertEquals("GMT+05:45", GuestTimeZone.fixedOffset(5 * h + 45 * m))
        assertEquals("GMT-03:30", GuestTimeZone.fixedOffset(-(3 * h + 30 * m)))
        assertEquals("GMT+09:30", GuestTimeZone.fixedOffset(9 * h + 30 * m))
        assertEquals("GMT+00:30", GuestTimeZone.fixedOffset(30 * m))
        assertEquals("GMT-00:30", GuestTimeZone.fixedOffset(-30 * m))
        assertEquals("Etc/GMT", GuestTimeZone.fixedOffset(30_000)) // sub-minute: no useful zone
    }

    @Test fun unusableHostIdsFallBackToTheOffset() {
        for (id in listOf("", "  ", "GMT", "UTC", "UT", "GMT+05:30", "Etc/GMT-5", "SystemV/AST4")) {
            assertEquals("id '$id'", "Etc/GMT-7", GuestTimeZone.zoneFor(id, 7 * h))
        }
        // an id with whitespace or punctuation must never be written into a property
        assertEquals("Etc/GMT-7", GuestTimeZone.zoneFor("Asia/Jakarta extra", 7 * h))
        assertEquals("Etc/GMT-7", GuestTimeZone.zoneFor("NoSlash", 7 * h))
        assertEquals("Etc/GMT-7", GuestTimeZone.zoneFor("/Jakarta", 7 * h))
        assertEquals("Etc/GMT-7", GuestTimeZone.zoneFor("Asia/", 7 * h))
    }
}
