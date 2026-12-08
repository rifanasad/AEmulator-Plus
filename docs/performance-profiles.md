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
