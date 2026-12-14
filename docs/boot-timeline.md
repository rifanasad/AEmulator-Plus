# Boot timeline

Every boot now ends with one extra line in the machine's log (`aemu.log`, and the log view in the VM window):

```
★ boot completed by sys.boot_completed in 41 s (UI not verified)
boot stages (slowest first): boot_completed 18.2 s, zygote 9.4 s, surfaceflinger 3.0 s, mediaserver 1.1 s
```

Each stage is a guest process the VM started (`surfaceflinger`, `zygote`, `mediaserver`, …), plus `boot_completed`
for the last stretch until the boot flag. A stage's number is the time **since the previous stage**, and the first
stage is measured from `bootAt`, so the gap before the first process is image preparation. Only the slowest five are
printed, longest first.

## How to use it

- A large gap **before the first process** is host-side preparation (image work, dex2oat, tree fixing) — that is where
  a cache or a skipped step pays off, not in the guest.
- A large `zygote` gap is translation/framework start-up; a large `boot_completed` gap is framework services and app
  start-up after the zygote is up.
- Compare two boots of the same machine before and after a change. The total alone cannot say which change helped;
  the stages can.

## Rules

- Only the **first** start of a process counts. A zygote restarted by the watchdog during boot does not move the
  numbers, and nothing is recorded after the boot flag (`noteBootStage` returns once `bootDoneAt` is set).
- A reboot (`bootAt` changes) starts a fresh timeline.
- The clock is `SystemClock.elapsedRealtime()`, the same monotonic clock as `bootAt`, and gaps are clamped at zero.

## Where it is kept

The summary is also saved in the machine's profile (`bootStages` in the image JSON, next to `lastBootMs` and
`bootCount`), so the settings sheet can show **"Last boot, slowest stages: …"** in the performance section, right under
the profile recommendation. That makes the effect of a profile change visible without opening the log: switch Eco on
(which also skips the boot animation), reboot, and compare the line.

## Code

- `app/src/main/java/app/aemu/core/BootTimeline.kt`: `mark`, `clear`, `gaps`, `summary`; the clock is injected.
- `app/src/main/java/app/aemu/core/GuestVm.kt`: `noteBootStage` (called where a process is spawned and in
  `completeBoot`), and the summary log line.
- `app/src/test/java/app/aemu/core/BootTimelineTest.kt`: gap arithmetic, de-duplication, ordering, cap, reset.
