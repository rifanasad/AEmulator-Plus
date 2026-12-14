# What the host does while nothing is happening

Two independent savings, both about not spending CPU and I/O on state that cannot change.

## A frozen guest (`GuestIdlePolicy`)

See [pause-when-hidden.md](pause-when-hidden.md). While a machine is between `SIGSTOP` and `SIGCONT`, the VM's own
threads stop supervising it: no host-path alias repair (200 ms → 2 s loop), no DNS/binder/audio/dead-process checks,
no battery binder calls. The power-request file is still read.

## An idle library and tab bar (`VmListPolling`)

Both re-read the slot registry from disk to draw the "running" dots and the open tabs. They now poll

| State | Interval |
| --- | --- |
| At least one machine running | 1 s (unchanged) |
| Nothing running | 3 s |

With nothing running, the list can only change through an action on that same screen (starting a machine navigates
away and the poller restarts on resume, so the first refresh after coming back is immediate either way). The saving is
the disk reads and the wake-ups on a screen people leave open.

## Housekeeping priority (`VmThreads`)

The watchdog and the host-path alias repair now run at `Process.THREAD_PRIORITY_BACKGROUND`
(`VmThreads.housekeeping`). Their wake-ups are seconds apart, so a scheduling delay costs nothing — but on a phone
with few big cores they no longer get scheduled ahead of the UI thread or of the guest's translator. Latency-sensitive
threads (audio, input) are deliberately left at normal priority.

## Code

- `core/GuestIdlePolicy.kt`, `core/GuestVm.kt`, `core/GuestIdlePolicyTest.kt`
- `ui/VmListPolling.kt`, `ui/MainActivity.kt` (running dots), `ui/TabBar.kt` (`rememberVmTabs`),
  `ui/VmListPollingTest.kt`
