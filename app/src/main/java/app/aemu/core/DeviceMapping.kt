package app.aemu.core

import org.json.JSONObject

/** Source selected for one guest device capability. */
enum class DeviceMappingMode(val id: String) {
    HOST("host"),
    VIRTUAL("virtual"),
    DISABLED("disabled");

    companion object {
        fun parse(value: String?, fallback: DeviceMappingMode = DISABLED): DeviceMappingMode =
            entries.firstOrNull { it.id == value } ?: fallback
    }
}

/** Per-image device source policy. Unsupported modes are retained only as metadata, never activated silently. */
data class DeviceMappingProfile(
    val camera: DeviceMappingMode = DeviceMappingMode.DISABLED,
    val microphone: DeviceMappingMode = DeviceMappingMode.DISABLED,
    val gps: DeviceMappingMode = DeviceMappingMode.DISABLED,
    val gpsLatitude: Double = 37.4219983,
    val gpsLongitude: Double = -122.084,
    val gpsAccuracyM: Float = 5f,
    /** VIRTUAL means the guest sees WifiEmu's configured SSID while traffic uses host networking. */
    val wifi: DeviceMappingMode = DeviceMappingMode.DISABLED,
    val bluetooth: DeviceMappingMode = DeviceMappingMode.DISABLED,
    /** VIRTUAL means the configured fake SIM / RIL profile, not physical tower passthrough. */
    val cellular: DeviceMappingMode = DeviceMappingMode.VIRTUAL,
    val sensors: DeviceMappingMode = DeviceMappingMode.DISABLED,
    val vibration: DeviceMappingMode = DeviceMappingMode.HOST,
    /** VIRTUAL means a synthetic/static guest battery; HOST follows the phone's battery. */
    val battery: DeviceMappingMode = DeviceMappingMode.HOST
) {
    fun toJson() = JSONObject()
        .put("camera", camera.id)
        .put("microphone", microphone.id)
        .put("gps", gps.id)
        .put("gpsLatitude", gpsLatitude)
        .put("gpsLongitude", gpsLongitude)
        .put("gpsAccuracyM", gpsAccuracyM)
        .put("wifi", wifi.id)
        .put("bluetooth", bluetooth.id)
        .put("cellular", cellular.id)
        .put("sensors", sensors.id)
        .put("vibration", vibration.id)
        .put("battery", battery.id)

    /** Apply only capabilities already wired to a real guest-side implementation. */
    fun applyTo(s: VmSettings): VmSettings = s.copy(
        camera = camera == DeviceMappingMode.HOST,
        microphone = microphone == DeviceMappingMode.HOST,
        bluetooth = bluetooth == DeviceMappingMode.HOST,
        motionSensors = sensors == DeviceMappingMode.HOST,
        vibration = vibration == DeviceMappingMode.HOST,
        hostBattery = battery == DeviceMappingMode.HOST,
        wifi = wifi == DeviceMappingMode.VIRTUAL,
        radio = cellular == DeviceMappingMode.VIRTUAL
    )

    companion object {
        fun fromJson(o: JSONObject?, legacy: VmSettings): DeviceMappingProfile {
            if (o == null) return fromLegacy(legacy)
            val l = fromLegacy(legacy)
            return DeviceMappingProfile(
                camera = DeviceMappingMode.parse(o.optString("camera"), l.camera),
                microphone = DeviceMappingMode.parse(o.optString("microphone"), l.microphone),
                gps = DeviceMappingMode.parse(o.optString("gps"), l.gps),
                gpsLatitude = o.optDouble("gpsLatitude", 37.4219983).takeIf { it.isFinite() && it in -90.0..90.0 } ?: 37.4219983,
                gpsLongitude = o.optDouble("gpsLongitude", -122.084).takeIf { it.isFinite() && it in -180.0..180.0 } ?: -122.084,
                gpsAccuracyM = o.optDouble("gpsAccuracyM", 5.0).toFloat().takeIf { it.isFinite() && it in 1f..10_000f } ?: 5f,
                wifi = DeviceMappingMode.parse(o.optString("wifi"), l.wifi),
                bluetooth = DeviceMappingMode.parse(o.optString("bluetooth"), l.bluetooth),
                cellular = DeviceMappingMode.parse(o.optString("cellular"), l.cellular),
                sensors = DeviceMappingMode.parse(o.optString("sensors"), l.sensors),
                vibration = DeviceMappingMode.parse(o.optString("vibration"), l.vibration),
                battery = DeviceMappingMode.parse(o.optString("battery"), l.battery)
            )
        }

        fun fromLegacy(s: VmSettings) = DeviceMappingProfile(
            camera = if (s.camera) DeviceMappingMode.HOST else DeviceMappingMode.DISABLED,
            microphone = if (s.microphone) DeviceMappingMode.HOST else DeviceMappingMode.DISABLED,
            gps = DeviceMappingMode.DISABLED,
            wifi = if (s.wifi) DeviceMappingMode.VIRTUAL else DeviceMappingMode.DISABLED,
            bluetooth = if (s.bluetooth) DeviceMappingMode.HOST else DeviceMappingMode.DISABLED,
            cellular = if (s.radio) DeviceMappingMode.VIRTUAL else DeviceMappingMode.DISABLED,
            sensors = if (s.motionSensors) DeviceMappingMode.HOST else DeviceMappingMode.DISABLED,
            vibration = if (s.vibration) DeviceMappingMode.HOST else DeviceMappingMode.DISABLED,
            battery = if (s.hostBattery) DeviceMappingMode.HOST else DeviceMappingMode.VIRTUAL
        )
    }
}

/** Capability matrix for the modes that have an actual guest implementation today. */
object DeviceMappingCapabilities {
    fun modes(feature: String, api: Int): Set<DeviceMappingMode> = when (feature) {
        "camera" -> if (api in 14..25) setOf(DeviceMappingMode.HOST, DeviceMappingMode.DISABLED) else setOf(DeviceMappingMode.DISABLED)
        "microphone" -> if (api in 14..25) setOf(DeviceMappingMode.HOST, DeviceMappingMode.DISABLED) else setOf(DeviceMappingMode.DISABLED)
        "gps" -> if (api in 30..37)
            setOf(DeviceMappingMode.HOST, DeviceMappingMode.VIRTUAL, DeviceMappingMode.DISABLED)
        else setOf(DeviceMappingMode.DISABLED)
        "wifi" -> if (WifiEmu.TREBLE_MIN_API <= api && api <= WifiEmu.TREBLE_MAX_API ||
            api in WifiEmu.MIN_API..WifiEmu.MAX_API || api in WifiEmu.GINGERBREAD_MIN_API..WifiEmu.GINGERBREAD_MAX_API)
            setOf(DeviceMappingMode.VIRTUAL, DeviceMappingMode.DISABLED)
        else setOf(DeviceMappingMode.DISABLED)
        "bluetooth" -> if (api in 9..25) setOf(DeviceMappingMode.HOST, DeviceMappingMode.DISABLED) else setOf(DeviceMappingMode.DISABLED)
        "cellular" -> setOf(DeviceMappingMode.VIRTUAL, DeviceMappingMode.DISABLED)
        "sensors" -> if (api in 9..25) setOf(DeviceMappingMode.HOST, DeviceMappingMode.DISABLED) else setOf(DeviceMappingMode.DISABLED)
        "vibration" -> setOf(DeviceMappingMode.HOST, DeviceMappingMode.DISABLED)
        "battery" -> setOf(DeviceMappingMode.HOST, DeviceMappingMode.VIRTUAL)
        else -> setOf(DeviceMappingMode.DISABLED)
    }

    fun canSelect(feature: String, mode: DeviceMappingMode, api: Int): Boolean = mode in modes(feature, api)

    fun unavailableReason(feature: String, mode: DeviceMappingMode): String = when {
        feature == "gps" && mode != DeviceMappingMode.DISABLED -> "GPS mapping requires Android 11+ test-provider support; guest locations are marked mock."
        feature == "camera" && mode == DeviceMappingMode.VIRTUAL -> "Virtual camera frames are not implemented yet."
        feature == "microphone" && mode == DeviceMappingMode.VIRTUAL -> "Virtual microphone input is not implemented yet."
        feature == "wifi" && mode == DeviceMappingMode.HOST -> "Physical Wi-Fi identity passthrough is not implemented; use the virtual guest profile."
        feature == "cellular" && mode == DeviceMappingMode.HOST -> "Physical cell-tower mapping is not implemented; use the virtual SIM/RIL profile."
        feature == "bluetooth" && mode == DeviceMappingMode.VIRTUAL -> "Virtual Bluetooth device data is not implemented yet."
        feature == "sensors" && mode == DeviceMappingMode.VIRTUAL -> "Synthetic sensor streams are not implemented yet."
        feature == "vibration" && mode == DeviceMappingMode.VIRTUAL -> "Virtual vibration events are not implemented yet."
        feature == "battery" && mode == DeviceMappingMode.DISABLED -> "Use HOST or VIRTUAL battery state; a no-battery device profile is not implemented."
        else -> "This mapping mode is not supported by the current guest bridge."
    }
}
