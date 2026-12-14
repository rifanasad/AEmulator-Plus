# Performance profiles

Added 2026-12-08. The VM settings sheet has three one-tap profiles above the
individual emulation switches. They exist because the useful combinations of
refresh rate, touch rate, ART compilation and host memory reclaim were spread
over four sections, and a wrong combination (for example 144 Hz plus the
aggressive memory killer) makes a phone hot and slow.

| Profile | Guest refresh | Touch | ART | Host memory rule | Screen |
|---|---|---|---|---|---|
| **Eco** | 30 Hz | 45 Hz | JIT / no full AOT | aggressive reclaim | may sleep |
| **Balanced** | 60 Hz | 60 Hz | JIT / no full AOT | medium (the historical rule) | stays on |
| **Turbo** | phone maximum (`RefreshRate.HOST`) | 120 Hz | full AOT (`fullDexopt`) | light reclaim | stays on |

Eco also **skips the boot animation** (`VmSettings.skipBootAnimation`): the animation is a full-screen renderer that
competes with the translated zygote for CPU while the system starts, so booting without it is cheaper — and on phones
with few cores, quicker. `GuestVm` does not start `bootanim` and writes `debug.sf.nobootanimation=1` for
SurfaceFlinger. There is a separate toggle under OS behavior for machines that are not on Eco; changing it makes the
profile read **Custom**, like any other tuned switch. Compare two boots with `boot stages (slowest first)` in the log
(see [boot-timeline.md](boot-timeline.md)) to see what it buys on your phone.

## Behaviour

- Applying a profile writes exactly those fields and leaves Wi-Fi, SIM,
  input, camera, storage and every other setting untouched.
- The profile is **derived**, not stored. Changing any tuned switch afterwards
  makes the sheet show **Custom**, so an old label can never lie about the
  current configuration.
- **Recommended for this phone** uses `PerfProfile.recommend(hostMb, cores)`:
  under 4 GB RAM → Eco, 8 GB and 8 cores or more → Turbo, otherwise Balanced.
  Unknown values fall back to Balanced.
- Turbo uses full AOT: the first boot and app installs take longer, later app
  launches do less JIT work. Eco keeps JIT on but caps the frame rate, which is
  where most of the power saving comes from; it does not disable the GPU.
- The profile only changes settings that already applied at the next full VM
  boot, plus `keepScreenOn` and the host memory killer, which take effect
  immediately.

## Code

- `app/src/main/java/app/aemu/core/PerfProfile.kt` — pure Kotlin presets,
  matching, detection and the recommendation rule.
- `app/src/main/java/app/aemu/ui/SettingsSheet.kt` — the chips in the
  **Emulation** section.
- `app/src/test/java/app/aemu/core/PerfProfileTest.kt` — round-trip, battery/
  performance intent, unrelated-settings preservation and recommendation tests,
  run by the `JVM unit tests` CI job.

## On the library card

The profile a machine currently follows is shown on its card: a badge on the bottom-left of the grid card
(`MachineCard`) and a chip in the row of chips of the classic list (`ImageCard`). A **custom** mix shows nothing, so a
card only carries a profile when one really matches.

Tapping the badge cycles **Eco → Balanced → Turbo → Eco** (`PerfProfile.next`) and applies the profile at once, with a
short toast naming it (`vs_perf_applied`). A custom mix starts at Eco, the cool end. The tap goes through the same
`LibraryModel.updateSettings` path as the settings sheet, so the folder-share marker and the emulated Wi-Fi state are
updated exactly as they are when the sheet is saved. Settings that apply at the next full boot keep that rule; the
library badge reflects the stored settings, not the running machine.

## Battery- and heat-aware recommendation

The hardware rule (RAM + cores) is only the starting point. `PowerAdvice.recommend(base, batteryPercent, charging,
thermalStatus)` overrides it to **Eco** when:

- the phone is **hot** (`PowerManager.currentThermalStatus` ≥ `THERMAL_STATUS_SEVERE`, API 29+), because a throttling
  phone gets slower, not faster, from a heavier profile; or
- the battery is **≤ 25 % and the phone is not charging** (the level comes from
  `BatteryManager.BATTERY_PROPERTY_CAPACITY`, the charging state from `BatteryManager.isCharging`).

Heat wins over low battery. A charging phone, an unknown level (−1) and an unknown thermal state leave the hardware
recommendation alone. When the override fired, the sheet says why under the recommendation
(`vs_perf_reason_hot` / `vs_perf_reason_battery`). The values are read once when the settings sheet opens: this is
advice for the next boot, not a live governor — a profile's refresh-rate and compilation fields apply at boot anyway.
