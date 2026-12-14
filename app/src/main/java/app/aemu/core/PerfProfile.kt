/* Added for AEmulator Plus, 2026-12-08: one-tap performance profiles. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

/**
 * One-tap performance presets for a VM. A profile only touches settings that are safe to change between boots:
 * the guest's refresh rate, the touch report rate, ART's compilation mode, how eagerly the host reclaims cached guest
 * processes, and whether the screen may sleep while the VM is in front.
 *
 * The profile is not stored: [detect] reads the current settings, so a user who changes any tuned switch afterwards
 * sees "Custom" instead of a stale label, and no migration is needed for existing VMs.
 *
 * [TURBO] trades boot time and memory for app launch/scroll speed (full AOT + the phone's maximum refresh rate), so
 * [recommend] only suggests it on a phone with enough RAM and cores; [ECO] caps the guest at 30 Hz and lets the screen
 * sleep, which is where most of the power saving comes from.
 */
object PerfProfile {
    enum class Mode(val id: String) {
        ECO("eco"),
        BALANCED("balanced"),
        TURBO("turbo");

        companion object {
            /** The mode saved under [id], or null for a blank/unknown value (a custom setup). */
            fun parse(id: String?): Mode? = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
        }
    }

    /** What a profile changes. Kept separate from [VmSettings] so [detect] compares exactly the tuned fields. */
    data class Tune(
        val fbHz: Int,
        val touchHz: Int,
        val fullDexopt: Boolean,
        val memoryMode: String,
        val keepScreenOn: Boolean,
        /** Added 2026-12-14: Eco also boots without the animation, one less renderer during boot. */
        val skipBootAnimation: Boolean = false,
        val jit: Boolean = true,
        val hwui: Boolean = true,
    )

    fun tune(mode: Mode): Tune = when (mode) {
        Mode.ECO -> Tune(
            fbHz = 30,
            touchHz = 45,
            fullDexopt = false,
            memoryMode = MemoryMode.AGGRESSIVE.id,
            keepScreenOn = false,
            skipBootAnimation = true,
        )
        Mode.BALANCED -> Tune(
            fbHz = RefreshRate.DEFAULT_HZ,
            touchHz = 60,
            fullDexopt = false,
            memoryMode = MemoryMode.DEFAULT.id,
            keepScreenOn = true,
        )
        Mode.TURBO -> Tune(
            fbHz = RefreshRate.HOST,
            touchHz = 120,
            fullDexopt = true,
            memoryMode = MemoryMode.LIGHT.id,
            keepScreenOn = true,
        )
    }

    /** [s] with the profile's fields applied; every other setting (Wi-Fi, input, camera, ...) is left untouched. */
    fun apply(s: VmSettings, mode: Mode): VmSettings {
        val t = tune(mode)
        return s.copy(
            fbHz = t.fbHz,
            touchHz = t.touchHz,
            fullDexopt = t.fullDexopt,
            memoryMode = t.memoryMode,
            keepScreenOn = t.keepScreenOn,
            skipBootAnimation = t.skipBootAnimation,
            jit = t.jit,
            hwui = t.hwui,
        )
    }

    /** Whether every tuned field of [s] equals [mode]'s. */
    fun matches(s: VmSettings, mode: Mode): Boolean {
        val t = tune(mode)
        return s.fbHz == t.fbHz && s.touchHz == t.touchHz && s.fullDexopt == t.fullDexopt &&
            s.memoryMode == t.memoryMode && s.keepScreenOn == t.keepScreenOn && s.jit == t.jit && s.hwui == t.hwui &&
            s.skipBootAnimation == t.skipBootAnimation
    }

    /** The profile [s] currently follows, or null when its tuned fields are a custom mix. */
    fun detect(s: VmSettings): Mode? = Mode.entries.firstOrNull { matches(s, it) }

    /**
     * The profile a tap on a machine's profile chip applies: the next of Eco → Balanced → Turbo, and Eco for a custom
     * mix (a custom setup has no place in the cycle, so the first tap starts it at the cool end).
     */
    fun next(s: VmSettings): Mode = when (detect(s)) {
        Mode.ECO -> Mode.BALANCED
        Mode.BALANCED -> Mode.TURBO
        Mode.TURBO -> Mode.ECO
        null -> Mode.ECO
    }

    /**
     * The profile to suggest for a phone with [hostMb] of RAM and [cores] CPUs. Unknown (0) values fall back to
     * [Mode.BALANCED]; a phone with less than 4 GB is offered [Mode.ECO] and one with 8 GB and 8 cores [Mode.TURBO].
     */
    fun recommend(hostMb: Int, cores: Int): Mode = when {
        hostMb in 1..4095 -> Mode.ECO
        hostMb >= 8192 && cores >= 8 -> Mode.TURBO
        else -> Mode.BALANCED
    }
}
