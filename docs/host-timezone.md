# Host time zone in the guest

The guest's `persist.sys.timezone` is written at boot (both boot paths in `GuestVm`) from the host's own
`java.util.TimeZone`, through `GuestTimeZone.zoneFor(hostId, offsetMs)`.

## What changed

The old code built `Etc/GMT±h` from `TimeZone.getOffset(now) / 3_600_000`. That had two bugs:

| Host zone | Old guest value | Old error | New guest value |
| --- | --- | --- | --- |
| `Asia/Kolkata` (+5:30) | `Etc/GMT-5` | **30 minutes slow** | `Asia/Kolkata` |
| `Asia/Kathmandu` (+5:45) | `Etc/GMT-5` | **45 minutes slow** | `Asia/Kathmandu` |
| `America/St_Johns` (−3:30) | `Etc/GMT+3` | **30 minutes fast** | `America/St_Johns` |
| `Europe/Berlin` | `Etc/GMT-2` in summer | DST frozen at the boot offset | `Europe/Berlin` |
| `Asia/Jakarta` (+7) | `Etc/GMT-7` | correct | `Asia/Jakarta` |

## Rules

- A **region id** (Olson: `Area/Location`, letters/digits/`_`/`-`/`+`) is passed through untouched. Android firmware
  ships zoneinfo, so the guest resolves the same zone, including its DST rules. `Etc/...`, `SystemV/...`, `GMT...`
  and anything empty, slash-less or containing whitespace/punctuation are *not* passed through.
- Otherwise the guest gets a **fixed offset**, with minute precision:
  - whole hours keep the historical POSIX form (`Etc/GMT-7` = UTC+7, sign inverted), so zones that already worked
    produce exactly the same value as before;
  - fractional offsets become a custom `GMT±HH:MM` id (`GMT+05:30`, `GMT-03:30`), which `TimeZone` accepts and which
    keeps the minutes the old code truncated;
  - zero (and sub-minute historic offsets) become `Etc/GMT`.

The value is formatted with `Locale.US`, so a property can never carry locale-specific digits.

## Code

- `app/src/main/java/app/aemu/core/GuestTimeZone.kt`: `zoneFor`, `isRegionId`, `fixedOffset`.
- `app/src/main/java/app/aemu/core/GuestVm.kt`: `gmtZone()` now delegates to it (both `persist.sys.timezone` writes).
- `app/src/test/java/app/aemu/core/GuestTimeZoneTest.kt`: region pass-through, DST, POSIX whole hours, fractional
  offsets, and the unusable-id fallback.

A running guest keeps its zone until the next boot; the property is a boot-time override, not a live listener.
