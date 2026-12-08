# AEmulator Plus — AndVM feature parity and engineering roadmap

This document separates features that are present in the repository from features that still require implementation or device-level proof. AndVM references below describe claims on its public product page (https://andvm.cn/); they are not independent compatibility test results.

## Current implementation inventory

| Area | AEmulator Plus implementation | Status / qualification |
|---|---|---|
| Multiple concurrent Android guests | Four VM process slots (:vm, :vm1, :vm2, :vm3), per-slot storage leases and split-window activities | Implemented in source; practical concurrency depends on host RAM, thermals and guest workload |
| Android firmware range | Legacy 32-bit engine plus native 64-bit engine; API 26–37 paths are represented in the 64-bit kernel/runner tree | Firmware compatibility still varies by vendor, ABI, kernel and imported image |
| OTA / recovery | OTA validation and patching, recovery boot path, rollback checks and preserved guest data | Implemented in source; verify per image before claiming universal OTA support |
| Root / Magisk | Magisk daemon integration for supported arm64/native guests | Conditional, not universal |
| ROM catalog | Configurable remote ROM catalog and downloadable firmware links | Catalog metadata is not an independent compatibility guarantee |
| ADB / remote control | Network ADB server, shell, sync/file transfer, APK install support; VNC and screen recording are separate tools | Network ADB is a privileged root shell and is **not yet protected by ADB AUTH public-key approval** |
| Device / host integration | Host camera, microphone, Bluetooth, accelerometer, vibration, battery and thermal passthrough/emulation; configurable Wi-Fi identity and scan networks; SIM/RIL profile settings | Capabilities are firmware/API/permission dependent. Wi-Fi is an emulated guest identity over host networking, not a physical radio passed through |
| Floating VM window | Android system Picture-in-Picture on the four regular VM activities | Added in this branch; compile/unit-test verification pending and real-device interaction testing still required |
| Offline backup / restore | .aessvm archive and restore flows | Offline archive only; it is **not** a live RAM/device-state snapshot |
| Live snapshot / instant resume | No QEMU/native save-state implementation identified in the current code | Not implemented |
| Automatic cold recovery after host process death | Foreground Keeper and per-slot ownership/lease tracking exist; Keeper currently returns START_NOT_STICKY | Not implemented as a complete, idempotent supervisor |
| Host GPS / GNSS forwarding | No end-to-end guest location HAL/provider bridge identified | Not implemented |
| Automated scenario runner | ADB shell and APK installation can be used externally | No first-class test-plan scheduler/recorder identified |

## Engineering priorities

### P0 — Network ADB authentication
Implement the standard ADB AUTH challenge/signature/public-key exchange, persistent per-host-key approval, revoke controls and negative handshake tests. Do not call network ADB authenticated until this is complete. Until then, keep it disabled on untrusted networks.

### P1 — VM process supervision
Persist a small per-slot lifecycle record (image ID, engine, boot generation, intended state, last transition, failure reason). On process start, reconcile that record with the storage lease and live process inventory before offering recovery. Restart only after proving teardown is complete; never let two processes write one VM image. Add bounded retries, backoff, a user-visible crash report and a manual safe-boot path.

### P1 — Genuine live snapshots
Choose an engine-supported checkpoint mechanism for each guest engine. A valid snapshot must capture RAM and virtual-device state, coordinate guest filesystem consistency, atomically commit all snapshot files, bind the snapshot to engine/firmware compatibility metadata, and reject partial or incompatible restores. A zip of stopped disk files must continue to be labelled an offline backup, not a live snapshot.

### P1 — Complete process pause/resume
Before exposing pause/resume, make process-group ownership uniform for legacy and native 64-bit runners, including guest forks and helper daemons. Pause/resume must be reversible, idempotent, crash-safe, and must not affect other VM slots.

### P2 — Host location and cellular profiles
Add a permission-gated location bridge with explicit host/route/mock modes, freshness and accuracy metadata, provider lifecycle, and guest-version compatibility tests. Cellular signal/operator emulation needs its own RIL contract; a fake SIM profile is not the same as mapping physical cell towers.

### P2 — Repeatable automation
Add reusable test plans with named steps, ADB operations, app install/launch, assertions, screenshots/log capture, cancellation, timeouts and per-step artifacts. Make tests deterministic and report unsupported firmware operations rather than silently passing.

## Release validation matrix

A feature is not "working" merely because the APK builds. Each release candidate should run:
- Unit tests for protocol parsers, policy decisions, settings migration and archive/checkpoint metadata.
- Debug and release APK assembly.
- Install/launch/boot/shutdown tests on representative physical Android hosts.
- Guest boot matrix across supported API bands, ARM32/ARM64 and selected vendor firmware.
- Four-slot stress and storage-lock tests with concurrent guest writes.
- Recovery after guest daemon crash, app activity recreation, host process kill and device reboot.
- PiP entry/exit, rotation, split-window exclusion, navigation and guest-frame continuity.
- Network ADB negative tests, key approval/revocation tests and LAN exposure review.

## Scope of this branch

This branch currently hardens ADB packet/resource handling, repairs stale unit-test wiring, adds Android CI, Dependabot and native PiP for regular VM windows. It does not yet implement ADB host authentication, live QEMU snapshots, automatic VM cold recovery, host GPS passthrough or a first-class automation runner.
