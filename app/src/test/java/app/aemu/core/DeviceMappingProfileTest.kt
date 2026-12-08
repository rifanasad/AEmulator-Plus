package app.aemu.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceMappingProfileTest {
    @Test fun legacyBooleanSettingsMigrateToExplicitModes() {
        val legacy = JSONObject()
            .put("camera", true)
            .put("microphone", false)
            .put("wifi", true)
            .put("bluetooth", true)
            .put("radio", true)
            .put("motionSensors", true)
            .put("vibration", false)
            .put("hostBattery", false)
        val settings = VmSettings.fromJson(legacy)
        assertEquals(DeviceMappingMode.HOST, settings.deviceMapping.camera)
        assertEquals(DeviceMappingMode.DISABLED, settings.deviceMapping.microphone)
        assertEquals(DeviceMappingMode.VIRTUAL, settings.deviceMapping.wifi)
        assertEquals(DeviceMappingMode.HOST, settings.deviceMapping.bluetooth)
        assertEquals(DeviceMappingMode.VIRTUAL, settings.deviceMapping.cellular)
        assertEquals(DeviceMappingMode.HOST, settings.deviceMapping.sensors)
        assertEquals(DeviceMappingMode.DISABLED, settings.deviceMapping.vibration)
        assertEquals(DeviceMappingMode.VIRTUAL, settings.deviceMapping.battery)
        assertFalse(settings.vibration)
        assertFalse(settings.hostBattery)
    }

    @Test fun explicitMappingSurvivesJsonAndDrivesRuntimeLegacyFlags() {
        val profile = DeviceMappingProfile(
            camera = DeviceMappingMode.HOST,
            microphone = DeviceMappingMode.DISABLED,
            gps = DeviceMappingMode.DISABLED,
            wifi = DeviceMappingMode.VIRTUAL,
            bluetooth = DeviceMappingMode.HOST,
            cellular = DeviceMappingMode.DISABLED,
            sensors = DeviceMappingMode.HOST,
            vibration = DeviceMappingMode.DISABLED,
            battery = DeviceMappingMode.VIRTUAL
        )
        val stored = VmSettings().withDeviceMapping(profile)
        val loaded = VmSettings.fromJson(JSONObject(stored.toJson().toString()))
        assertEquals(profile, loaded.deviceMapping)
        assertTrue(loaded.camera)
        assertFalse(loaded.microphone)
        assertTrue(loaded.wifi)
        assertTrue(loaded.bluetooth)
        assertFalse(loaded.radio)
        assertTrue(loaded.motionSensors)
        assertFalse(loaded.vibration)
        assertFalse(loaded.hostBattery)
    }

    @Test fun unavailableHardwareModesCannotBeSelected() {
        assertTrue(DeviceMappingCapabilities.canSelect("gps", DeviceMappingMode.DISABLED, 37))
        assertTrue(DeviceMappingCapabilities.canSelect("gps", DeviceMappingMode.HOST, 37))
        assertTrue(DeviceMappingCapabilities.canSelect("gps", DeviceMappingMode.VIRTUAL, 37))
        assertFalse(DeviceMappingCapabilities.canSelect("gps", DeviceMappingMode.HOST, 29))
        assertFalse(DeviceMappingCapabilities.canSelect("gps", DeviceMappingMode.VIRTUAL, 29))
        assertTrue(DeviceMappingCapabilities.canSelect("wifi", DeviceMappingMode.VIRTUAL, 37))
        assertFalse(DeviceMappingCapabilities.canSelect("wifi", DeviceMappingMode.HOST, 37))
        assertTrue(DeviceMappingCapabilities.canSelect("cellular", DeviceMappingMode.VIRTUAL, 37))
        assertFalse(DeviceMappingCapabilities.canSelect("cellular", DeviceMappingMode.HOST, 37))
        assertTrue(DeviceMappingCapabilities.canSelect("battery", DeviceMappingMode.VIRTUAL, 37))
    }

    @Test fun virtualGpsCoordinatesArePersistedAndOutOfRangeValuesAreRejected() {
        val profile = DeviceMappingProfile(
            gps = DeviceMappingMode.VIRTUAL,
            gpsLatitude = -33.8688,
            gpsLongitude = 151.2093,
            gpsAccuracyM = 12.5f
        )
        val stored = VmSettings().withDeviceMapping(profile)
        val loaded = VmSettings.fromJson(JSONObject(stored.toJson().toString()))
        assertEquals(DeviceMappingMode.VIRTUAL, loaded.deviceMapping.gps)
        assertEquals(-33.8688, loaded.deviceMapping.gpsLatitude, 0.0000001)
        assertEquals(151.2093, loaded.deviceMapping.gpsLongitude, 0.0000001)
        assertEquals(12.5f, loaded.deviceMapping.gpsAccuracyM, 0.001f)

        val malformed = JSONObject(stored.toJson().toString()).getJSONObject("deviceMapping")
            .put("gpsLatitude", 100.0)
            .put("gpsLongitude", -250.0)
            .put("gpsAccuracyM", -1.0)
        val fallback = VmSettings.fromJson(
            JSONObject().put("deviceMapping", malformed)
        )
        assertEquals(37.4219983, fallback.deviceMapping.gpsLatitude, 0.0000001)
        assertEquals(-122.084, fallback.deviceMapping.gpsLongitude, 0.0000001)
        assertEquals(5f, fallback.deviceMapping.gpsAccuracyM, 0.001f)
    }

    @Test fun defaultProfileMatchesExistingDefaultVmSettings() {
        val defaults = VmSettings()
        val applied = defaults.withDeviceMapping(defaults.deviceMapping)
        assertEquals(defaults.camera, applied.camera)
        assertEquals(defaults.microphone, applied.microphone)
        assertEquals(defaults.bluetooth, applied.bluetooth)
        assertEquals(defaults.motionSensors, applied.motionSensors)
        assertEquals(defaults.vibration, applied.vibration)
        assertEquals(defaults.hostBattery, applied.hostBattery)
        assertEquals(defaults.wifi, applied.wifi)
        assertEquals(defaults.radio, applied.radio)
    }
}
