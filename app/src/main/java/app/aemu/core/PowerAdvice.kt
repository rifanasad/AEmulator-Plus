/* Added for AEmulator Plus, 2026-12-14: performance advice that knows the phone's battery and temperature. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

/**
 * Battery- and thermal-aware performance recommendation, on top of [PerfProfile.recommend]'s hardware rule.
 *
 * A phone with 8 GB and 8 cores is offered Turbo — but not while it is at 12 % battery or already too hot: there the
 * honest advice is Eco, which caps the guest at 30 Hz and is where most of the power saving comes from. Thermal
 * throttling makes a hot phone *slower*, not faster, so pushing Turbo then is wrong twice over.
 *
 * [thermalStatus] uses the `PowerManager` constants (0 none, 1 light, 2 moderate, 3 severe, …); [THERMAL_SEVERE] and
 * above triggers Eco. Unknown inputs (−1 battery, −1 thermal, or a phone that is charging) never change the base
 * recommendation. Pure logic, so the JVM tests pin every threshold.
 */
object PowerAdvice {
    /** Why the recommendation differs from the hardware-only one. */
    enum class Reason { NONE, LOW_BATTERY, HOT }

    /** At or below this percentage, on battery, the cool profile is the useful one. */
    const val LOW_BATTERY_PERCENT = 25

    /** `PowerManager.THERMAL_STATUS_SEVERE`: the phone is already throttling. */
    const val THERMAL_SEVERE = 3

    /** The mode to offer, and why ([Reason.NONE] = the hardware rule already gave the right answer). */
    data class Result(val mode: PerfProfile.Mode, val reason: Reason)

    fun recommend(base: PerfProfile.Mode, batteryPercent: Int, charging: Boolean, thermalStatus: Int): Result {
        // heat first: it is the one that also damages sustained performance (and the battery itself)
        if (thermalStatus >= THERMAL_SEVERE) return Result(PerfProfile.Mode.ECO, Reason.HOT)
        if (!charging && batteryPercent in 0..LOW_BATTERY_PERCENT) return Result(PerfProfile.Mode.ECO, Reason.LOW_BATTERY)
        return Result(base, Reason.NONE)
    }
}
