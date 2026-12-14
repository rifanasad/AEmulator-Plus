/* Added for AEmulator Plus, 2026-12-14. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestLocaleTest {
    @Test fun lollipopAndNewerUsePersistSysLocale() {
        assertEquals(mapOf("persist.sys.locale" to "en-US"), GuestLocale.properties("en", "US", "", 21))
        assertEquals(mapOf("persist.sys.locale" to "in-ID"), GuestLocale.properties("in", "ID", "", 28))
        assertEquals(mapOf("persist.sys.locale" to "en"), GuestLocale.properties("en", "", "", 21))
    }

    @Test fun olderGuestsUseLanguageAndCountry() {
        assertEquals(
            mapOf("persist.sys.language" to "in", "persist.sys.country" to "ID"),
            GuestLocale.properties("in", "ID", "", 19),
        )
        assertEquals(mapOf("persist.sys.language" to "en"), GuestLocale.properties("en", "", "", 9))
        // persist.sys.locale would be ignored there, so it must not be written
        assertFalse(GuestLocale.properties("en", "US", "", 14).containsKey("persist.sys.locale"))
    }

    @Test fun scriptSubtagsOnlyWhereTheFrameworkUnderstandsThem() {
        assertEquals(mapOf("persist.sys.locale" to "sr-Latn-RS"), GuestLocale.properties("sr", "RS", "Latn", 24))
        assertEquals(mapOf("persist.sys.locale" to "sr-RS"), GuestLocale.properties("sr", "RS", "Latn", 21))
        // a pre-5.0 guest has no locale tag at all: language + country, and the script is dropped
        assertEquals(
            mapOf("persist.sys.language" to "sr", "persist.sys.country" to "RS"),
            GuestLocale.properties("sr", "RS", "Latn", 19),
        )
    }

    @Test fun caseIsNormalized() {
        assertEquals(mapOf("persist.sys.locale" to "en-US"), GuestLocale.properties("EN", "us", "", 21))
        assertEquals(mapOf("persist.sys.locale" to "pt-BR"), GuestLocale.properties("pt", "br", "", 30))
        assertEquals(mapOf("persist.sys.locale" to "zh-Hans-CN"), GuestLocale.properties("zh", "CN", "hans", 24))
    }

    @Test fun malformedLocalesLeaveTheFirmwareDefault() {
        for (bad in listOf("", " ", "e", "english123", "en US", "en;ro.debuggable=1", "en\npersist.sys.locale")) {
            assertTrue("language '$bad'", GuestLocale.properties(bad, "US", "", 21).isEmpty())
        }
        assertTrue(GuestLocale.properties("en", "U", "", 21).isEmpty())
        assertTrue(GuestLocale.properties("en", "USA1", "", 21).isEmpty())
        assertTrue(GuestLocale.properties("en", "US", "Latin", 24).isEmpty())
        assertTrue(GuestLocale.properties("en", "US", "La tn", 24).isEmpty())
    }

    @Test fun settingRoundTripsAndDefaultsOnForOldImages() {
        assertTrue(VmSettings().hostLocale)
        val off = VmSettings(hostLocale = false)
        assertFalse(VmSettings.fromJson(off.toJson()).hostLocale)
        assertTrue(VmSettings.fromJson(VmSettings().toJson()).hostLocale)
        // an image saved before the setting existed: the default applies
        val old = VmSettings().toJson().apply { remove("hostLocale") }
        assertTrue(VmSettings.fromJson(old).hostLocale)
    }
}
