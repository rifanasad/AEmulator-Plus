# Pause when hidden

**Setting:** VM settings → **OS behavior** → **Pause when hidden** (on by default).
**Code:** `app/src/main/java/app/aemu/core/GuestFreezer.kt`, wired from `GuestVm.onWindowHidden()` / `onWindowVisible()` and
`VmActivity.onStop()` / `onResume()`.
**Tests:** `app/src/test/java/app/aemu/core/GuestFreezerTest.kt` (the `/proc` walk and the freeze/thaw policy run on the JVM with a fake signal).

## The problem

Each machine runs in a process of its own behind a `Keeper` foreground service. That service is what keeps Android from
reclaiming the process when the window goes away (the library, another tab, the screen turned off) — and, as a side
effect, from freezing it. Before this feature the translator, the guest's `system_server`, every guest app and every
guest daemon kept using the CPU behind a window nobody could see. Three machines open in the tab bar meant three cores
translating instructions nobody watched.

## What happens now

- When a machine's window leaves the screen, `VmActivity.onStop()` calls `GuestVm.onWindowHidden()`. With the setting on
  and the machine fully booted, the guest is frozen 2.5 s later (the delay lets the work that follows the last boot step
  finish).
- The freeze is `SIGSTOP` on the whole process tree of the machine — the translator (`libqemu` / `libaemu64`), the
  daemons started by the VM, and the guest's own forks (apps are children of the guest's init/zygote). Parents are
  stopped first, so nothing forks while the rest of the tree is collected; a second pass catches children that appeared
  during the first one.
- The window coming back (`onResume()` → `GuestVm.onWindowVisible()`) sends `SIGCONT` to the same pids. Memory, sockets,
  binder connections, OpenGL state and the guest's own caches are intact: there is no boot, no `dex2oat`, no app restart.
- A machine that is still booting is **not** frozen: its boot would only stall until the window comes back. If it reaches
  `RUNNING` while hidden, the freeze happens right then.
- `stop()` thaws the guest before it runs `sync` or waits for daemons to exit, so a shutdown started from the
  notification (or a tab) never waits on a frozen guest. `boot()` thaws as well, for a retry after an earlier pause.
- Half of a split (`panePos != null`) is still on screen while the other half is in front, so only a window of its own
  pauses the guest.

## Why `SIGSTOP` is safe for an Android guest

The guest only ever sees the host's `CLOCK_MONOTONIC`, exactly like a real phone that suspends with the screen off.
Timers that came due while frozen fire late on resume instead of being lost; watchdogs, alarms and `SystemClock` follow
the same rule the guest already lives by. Everything of one machine is stopped together, so binder, the property
service and the guest's own channels never observe half a machine.

## But not while it is playing sound

A machine whose guest is **audible** is not frozen: a music player, a video or a call is exactly the work a machine is
kept running for in the background. `AudioOut` sees the guest's PCM frames, and `PcmActivity` tells real sound from
the zero frames the guest's HAL writes while idle — "bytes arrived" alone would mean nothing. If a non-silent frame
arrived within the last 30 s (`BackgroundAudioPolicy.AUDIBLE_WINDOW_MS`), the freeze is deferred and checked again
every 15 s, so the machine still gets its saving once the sound stops, and a gap between tracks does not freeze the
player mid-playlist. The log says `guest: not pausing while audio is playing` when this happens.

## What the host stops doing too

Freezing the guest is only half of the saving: the VM's own Java threads used to keep supervising a machine that
could not change. While a machine is frozen (`GuestIdlePolicy`):

- **Host-path alias repair** (7.0+, `TreeFixer.ensureHostPathAlias`) does not run — a stopped guest cannot delete the
  alias — and its loop drops from 200 ms to 2 s, so it only stays alive.
- **The watchdog's guest checks** (`dns.ensure`, binder guard, audio-track exhaustion, dead-process reaping) are
  skipped. The power-request file is still read every 3 s, so a shutdown requested just before the freeze is not
  lost; a process Android kills meanwhile is restarted on the first pass after the thaw.
- **Battery binder calls** (`dumpsys battery` and friends) are not attempted, because a stopped guest cannot answer
  them. The sysfs battery nodes are still written, and the first apply after the thaw pushes the current level.

## Trade-offs

- A machine paused in the background does not run background work (downloads, installs started from the guest, remote
  `adb` sessions). Audible guests are the exception: they are not paused at all (above). Turn the setting off for a
  machine that must work silently while hidden; the `Keeper` notification and the process stay either way.
- The host's `:gl` and `:binder` helper processes of the slot are separate processes and are left running; they are idle
  while no window is attached.
- `last boot` stays as it was: the freeze does not touch the boot-time statistics.

## Turning it off

VM settings → OS behavior → *Pause when hidden* off. The setting is stored per machine (`pauseWhenHidden` in the image
JSON) and applies immediately, without a reboot. Machines saved before this release default to **on**.

## The library shows it

A frozen machine is alive but costs no CPU, and the library now says so: the grid card's green running dot becomes a
blue **pause badge**, and the classic list and the 3D details row get a **Paused / Dijeda** chip. The state travels
through a marker file per machine (`files/vm-paused/<id>.paused`, `PauseRegistry`), written on freeze and removed on
resume, stop or boot — the badge is only drawn for a machine that is also running, so a marker left behind by a dead
process is never shown. `VmBadge` (`NONE` / `RUNNING` / `PAUSED`) holds the display rule.
