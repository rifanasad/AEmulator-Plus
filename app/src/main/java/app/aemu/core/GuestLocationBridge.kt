package app.aemu.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.HandlerThread
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Location forwarding for Android 11–17 guests using Android's test-provider shell API.
 * The guest framework marks these locations as mock; this is for compatibility testing,
 * not navigation or trusted location attestation.
 */
internal class GuestLocationBridge(
    private val ctx: Context,
    private val api: Int,
    private val profile: DeviceMappingProfile,
    private val runGuest: (String, Long) -> String,
    private val log: (String) -> Unit
) {
    companion object {
        private const val MARKER_GPS = "__AEMU_GPS_PROVIDER_OK__"
        private const val MARKER_NETWORK = "__AEMU_NETWORK_PROVIDER_OK__"
        private const val MARKER_LOCATION = "__AEMU_LOCATION_UPDATED__"
    }

    private val manager = ctx.getSystemService(LocationManager::class.java)
    private val running = AtomicBoolean(false)
    private val visible = AtomicBoolean(false)
    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "guest-location-forward").apply { isDaemon = true }
    }
    private val looperThread = HandlerThread("host-location-listener").apply { start() }

    @Volatile private var providersReady = false
    @Volatile private var gpsReady = false
    @Volatile private var networkReady = false
    @Volatile private var updatesRegistered = false

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!running.get() || !visible.get() || profile.gps != DeviceMappingMode.HOST) return
            worker.execute { publish(location) }
        }
        @Deprecated("Deprecated by Android")
        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    fun start() {
        if (profile.gps == DeviceMappingMode.DISABLED) return
        if (api !in 30..37) {
            log("location: guest API " + api + " does not support the test-provider shell interface")
            return
        }
        if (!running.compareAndSet(false, true)) return
        worker.execute {
            if (!ensureGuestProviders()) {
                running.set(false)
                return@execute
            }
            when (profile.gps) {
                DeviceMappingMode.VIRTUAL -> publishVirtual()
                DeviceMappingMode.HOST -> if (visible.get()) registerHostUpdates()
                DeviceMappingMode.DISABLED -> Unit
            }
        }
    }

    /** Host updates are read only while the guest window is visible, including Android PiP. */
    fun visible(on: Boolean) {
        visible.set(on)
        if (profile.gps != DeviceMappingMode.HOST || !running.get()) return
        worker.execute {
            if (on) registerHostUpdates() else unregisterHostUpdates()
        }
    }

    /**
     * Stops forwarding but keeps the worker/looper reusable: a GuestVm instance can be stopped and booted again
     * without reconstructing its host bridges.
     */
    fun stop() {
        running.set(false)
        // Keep the host-window visibility bit: a user can stop and reboot this same VM
        // while its activity remains resumed, without another onResume callback.
        runCatching { manager?.removeUpdates(listener) }
        updatesRegistered = false
        val removeProviders = providersReady
        providersReady = false
        gpsReady = false
        networkReady = false
        if (removeProviders) {
            runCatching {
                worker.execute {
                    runCatching {
                        runGuest(
                            "cmd location providers remove-test-provider gps >/dev/null 2>&1 || true; " +
                                "cmd location providers remove-test-provider network >/dev/null 2>&1 || true",
                            15_000L
                        )
                    }
                }
            }
        }
    }

    private fun ensureGuestProviders(): Boolean {
        if (providersReady) return true
        val command = """
            appops set com.android.shell android:mock_location allow >/dev/null 2>&1 || true
            cmd location providers add-test-provider gps --requiresSatellite --supportsAltitude --supportsSpeed --supportsBearing --powerRequirement 1 >/dev/null 2>&1 || true
            if cmd location providers set-test-provider-enabled gps true >/dev/null 2>&1; then echo $MARKER_GPS; fi
            cmd location providers add-test-provider network --requiresNetwork --supportsAltitude --supportsSpeed --supportsBearing --powerRequirement 1 >/dev/null 2>&1 || true
            if cmd location providers set-test-provider-enabled network true >/dev/null 2>&1; then echo $MARKER_NETWORK; fi
        """.trimIndent()
        val output = runCatching { runGuest(command, 30_000L) }.getOrElse {
            log("location: cannot create guest test providers: " + it.message)
            return false
        }
        gpsReady = MARKER_GPS in output
        networkReady = MARKER_NETWORK in output
        providersReady = gpsReady || networkReady
        if (!providersReady) {
            log("location: guest did not accept a GPS/network test provider; mock location is unavailable")
            return false
        }
        if (!running.get()) {
            runCatching {
                runGuest(
                    "cmd location providers remove-test-provider gps >/dev/null 2>&1 || true; " +
                        "cmd location providers remove-test-provider network >/dev/null 2>&1 || true",
                    15_000L
                )
            }
            gpsReady = false
            networkReady = false
            providersReady = false
            return false
        }
        log("location: guest mock providers ready (" + (if (gpsReady) "gps " else "") + (if (networkReady) "network" else "") + ")")
        return true
    }

    private fun registerHostUpdates() {
        if (!running.get() || !visible.get() || updatesRegistered) return
        val fine = ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            log("location: host location permission is not granted; enable it in Android app permissions")
            return
        }
        val provider = when {
            fine && runCatching { manager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true }.getOrDefault(false) ->
                LocationManager.GPS_PROVIDER
            runCatching { manager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
            fine -> LocationManager.GPS_PROVIDER
            else -> LocationManager.NETWORK_PROVIDER
        }
        try {
            manager?.requestLocationUpdates(provider, 2_000L, 0f, listener, looperThread.looper)
                ?: throw IllegalStateException("host location service is unavailable")
            updatesRegistered = true
            val last = runCatching { manager?.getLastKnownLocation(provider) }.getOrNull()
            if (last != null) worker.execute { publish(last) }
            log("location: host " + provider + " forwarding enabled (guest receives mock locations)")
        } catch (t: SecurityException) {
            log("location: host permission missing: " + t.message)
        } catch (t: Throwable) {
            log("location: cannot subscribe to host location: " + t.message)
        }
    }

    private fun unregisterHostUpdates() {
        if (!updatesRegistered) return
        runCatching { manager?.removeUpdates(listener) }
        updatesRegistered = false
        log("location: host updates paused while VM is hidden")
    }

    private fun publishVirtual() {
        publish(profile.gpsLatitude, profile.gpsLongitude, profile.gpsAccuracyM.toDouble(), System.currentTimeMillis())
        log("location: virtual mock coordinates applied")
    }

    private fun publish(location: Location) {
        val now = System.currentTimeMillis()
        // Do not seed the guest with a stale cached host fix or a timestamp from a broken host clock.
        if (location.time <= 0L || location.time > now + 60_000L || now - location.time > 120_000L) return
        val accuracy = if (location.hasAccuracy()) location.accuracy.toDouble() else profile.gpsAccuracyM.toDouble()
        publish(location.latitude, location.longitude, accuracy, location.time)
    }

    private fun publish(latitude: Double, longitude: Double, accuracy: Double, timestamp: Long) {
        if (!running.get() || !providersReady) return
        if (!latitude.isFinite() || latitude !in -90.0..90.0 ||
            !longitude.isFinite() || longitude !in -180.0..180.0) return

        val lat = format(latitude)
        val lon = format(longitude)
        val acc = format(accuracy.coerceIn(1.0, 10_000.0))
        val time = timestamp.coerceAtLeast(1L)
        val commands = ArrayList<String>(2)
        if (gpsReady) commands += "cmd location providers set-test-provider-location gps --location $lat,$lon --accuracy $acc --time $time >/dev/null 2>&1 && echo $MARKER_LOCATION"
        if (networkReady) commands += "cmd location providers set-test-provider-location network --location $lat,$lon --accuracy $acc --time $time >/dev/null 2>&1 && echo $MARKER_LOCATION"
        if (commands.isEmpty()) return
        val result = runCatching { runGuest(commands.joinToString("; "), 15_000L) }.getOrElse {
            log("location: guest rejected location update: " + it.message)
            return
        }
        if (MARKER_LOCATION !in result) log("location: guest rejected a location update")
    }

    private fun format(value: Double): String = String.format(Locale.US, "%.7f", value)
}
