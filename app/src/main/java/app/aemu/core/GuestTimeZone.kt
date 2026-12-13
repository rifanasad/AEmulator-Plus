/* Added for AEmulator Plus, 2026-12-13: the host's time zone, as the guest should see it. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

/**
 * Maps the host's `java.util.TimeZone` to the value written into the guest's `persist.sys.timezone`.
 *
 * Before this, the guest was given `Etc/GMT±h` built from the host's **current** offset in whole hours. Two things
 * were wrong with that:
 *
 * - **Fractional zones were truncated**: `offset / 3_600_000` turns Asia/Kolkata (+5:30) into +5, Asia/Kathmandu
 *   (+5:45) into +5 and America/St_Johns (−3:30) into −3, so the guest's clock was wrong by 30 or 45 minutes.
 * - **Daylight saving was frozen**: an `Etc/GMT` zone is a fixed offset, so a guest in Europe or North America kept
 *   the offset the host had at boot instead of following the host's DST rules.
 *
 * A real region id (`Asia/Jakarta`, `Europe/Berlin`) is therefore passed through untouched — every Android firmware
 * ships zoneinfo, so the guest resolves the same zone, including its DST rules. Only when the host itself reports a
 * fixed-offset or otherwise unusable id does the guest get a fixed offset, and then with **minute** precision:
 * `GMT+05:30` is a valid custom `TimeZone` id, so nothing needs to be rounded away.
 *
 * Pure functions, so the JVM tests pin every case without a device.
 */
object GuestTimeZone {
    /**
     * The zone id to write for a host zone [hostId] whose current offset is [offsetMs]. [offsetMs] is only used when
     * [hostId] is not a usable region id.
     */
    fun zoneFor(hostId: String, offsetMs: Int): String {
        val id = hostId.trim()
        return if (isRegionId(id)) id else fixedOffset(offsetMs)
    }

    /**
     * True for an Olson region id the guest's zoneinfo can resolve. `Etc/...`, `GMT...` and `SystemV/...` are excluded
     * on purpose: they are fixed offsets or legacy aliases, so passing them through would keep the DST problem (and an
     * empty id must never reach the guest at all).
     */
    fun isRegionId(id: String): Boolean {
        if (id.length < 3) return false
        val slash = id.indexOf('/')
        if (slash <= 0 || slash == id.length - 1) return false
        if (id.startsWith("Etc/") || id.startsWith("SystemV/")) return false
        val area = id.substring(0, slash)
        if (area.equals("GMT", ignoreCase = true) || area.equals("UT", ignoreCase = true) || area.equals("UTC", ignoreCase = true)) return false
        // letters, digits, '_' , '-' and '+' only: no whitespace, no "GMT+05:30" (which has no slash anyway)
        return id.all { it.isLetterOrDigit() || it == '/' || it == '_' || it == '-' || it == '+' }
    }

    /**
     * A fixed-offset zone for [offsetMs]. Whole hours keep the historical `Etc/GMT±h` form (note the POSIX sign
     * reversal: `Etc/GMT-7` is UTC+7), so nothing changes for the zones that already worked; fractional offsets use
     * `GMT±HH:MM`, which keeps the minutes instead of truncating them.
     */
    fun fixedOffset(offsetMs: Int): String {
        if (offsetMs == 0) return "Etc/GMT"
        val minutes = offsetMs / 60_000
        if (minutes == 0) return "Etc/GMT" // a sub-minute offset (historic LMT) has no useful zone of its own
        val hours = minutes / 60
        val rest = minutes % 60
        if (rest == 0) {
            // POSIX Etc/GMT zones have their sign inverted relative to the UTC offset
            return "Etc/GMT" + if (hours > 0) "-$hours" else "+${-hours}"
        }
        val sign = if (minutes < 0) '-' else '+'
        val abs = if (minutes < 0) -minutes else minutes
        // fixed locale: a property value must never carry locale-specific digits
        return String.format(java.util.Locale.US, "GMT%s%02d:%02d", sign, abs / 60, abs % 60)
    }
}
