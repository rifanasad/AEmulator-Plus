# AEmulator Plus — AndVM feature parity and engineering roadmap

This inventory separates source-level implementations, test coverage, and features that still require real-device validation. AndVM references describe public product claims at https://andvm.cn/; they are not independent compatibility results.

## Current implementation inventory

| Area | AEmulator Plus implementation | Status / qualification |
|---|---|---|
| Android virtual machines | Four independent VM process slots (:vm, :vm1, :vm2, :vm3), separate guest images/data and per-slot storage ownership | Implemented; practical concurrency depends on host RAM, thermals and guest workload |
| Guest Android range | Legacy 32-bit engine and native arm64 engine; supported API paths currently span API 1–37 depending on engine/image | Not every firmware/API/ABI combination is guaranteed; the import analyzer and boot path decide compatibility |
| ROM marketplace | Existing ROM catalog and downloadable image/import flows | Catalog metadata is not an independent compatibility guarantee; verify each downloaded image |
| Recovery / flashing | Existing recovery boot path, OTA validation/patching and rollback-related flows; Magisk integration on supported guests | Conditional by guest format, engine and firmware; not universal |
| Network ADB | ADB AUTH token/signature/public-key exchange, per-VM trusted host keys, explicit approval/rejection/revocation, packet magic/checksum/size validation, bounded sync payloads, connection and stream caps | Implemented in source with JVM tests; still needs interoperability testing with platform-tools adb against a running guest and LAN security review |
| Floating window | Android system Picture-in-Picture on all four regular VM activities; floating/split panes are kept out of PiP | Implemented in source; OEM-specific entry/exit, rotation and frame continuity still require physical-device tests |
| Device mapping | Per-VM mapping profile. GPS: Host or Virtual mock provider for API 30–37. Wi-Fi: Virtual identity/scan results. Cellular: Virtual SIM/RIL. Camera, microphone, Bluetooth and sensors: Host bridges only on their supported older guest API ranges. Vibration: Host/Disabled. Battery: Host/Virtual | Capability-gated, not a physical hardware passthrough for every radio/sensor. Guest GPS is explicitly marked mock; Host GPS requires host permission and is forwarded only while the VM window is visible |
| VM process recovery | Sticky foreground Keeper plus per-slot recovery record, ownership check, bounded retry budget (3 attempts / 10-minute window), backoff and low-power recovery boot | Cold boot from the guest disk after host process restart; not RAM/device-state restore and not a guarantee against OS/vendor process killing |
| Live VM snapshots | No QEMU/native save-state implementation identified | Not implemented. The .aessvm archive is an offline backup of stopped guest data, not a live snapshot |
| Automation / compatibility testing | First-class per-VM test plans with validation, named steps, bounded timeouts/repeats, guest shell, APK install/launch, input actions, assertions, permission inspection and log/report collection | Implemented in source with plan-validation tests; real guest execution and screenshot/UI assertions still need end-to-end validation |
| App sandbox / privacy space | Each VM has its own guest system, installed apps, accounts and data; multiple slots can keep work/personal/test guests separate | VM-level isolation, not a separate per-app container inside one guest |
| Security testing | ADB shell, permission inspection, app/system logs and repeatable test plans support manual/automated diagnostics | No full dynamic instrumentation, malware analysis sandbox or tamper-proof security attestation layer |
| Host compatibility | Android host minimum API 26 and arm64 native engine | Actual experience depends on host kernel, memory, GPU/driver, ROM and thermal limits |

## Important behavior contracts

- ADB AUTH requires explicit user approval for each new host key, scoped to that VM. Revoking a key disconnects its transports. ADB still exposes a privileged guest shell to approved hosts; disable network ADB when it is not needed and do not expose its port to untrusted networks.
- GPS Host/Virtual returns mock locations: the guest location framework marks these as mock. This is suitable for compatibility testing, not trusted navigation, fraud checks or location attestation. Host updates pause when the VM window is hidden.
- VM recovery is cold recovery: it reconstructs a VM object and boots from disk. It cannot preserve in-memory app state, open sockets or exact execution progress after the host process dies.
- Archive is not snapshot: a stopped-VM archive is a backup/restore format. Calling it a live snapshot or instant pause/resume would be inaccurate.
- Feature availability is per guest API and engine: the UI should disable unsupported modes rather than show a control that cannot work.

## Remaining engineering priorities

### P0 — End-to-end protocol and runtime verification
Run platform-tools adb against a live guest: first-time key approval, reconnect, rejected key, revoked key, install, shell, sync push/pull, disconnect/reconnect and malformed packet handling. Exercise PiP and Host/Virtual GPS on physical Android 10+ devices and representative OEM ROMs.

### P1 — Genuine live snapshots and pause/resume
Choose an engine-supported checkpoint mechanism for each engine. A valid snapshot must capture RAM and virtual-device state, coordinate guest filesystem consistency, atomically commit all state files, bind the snapshot to engine/firmware compatibility metadata, and reject partial or incompatible restores. A zip of stopped disk files must remain labelled an offline backup.

### P1 — Recovery hardening
Test process death during each boot phase, stale storage leases, partial image imports, slot reuse, user-requested shutdown racing with recovery, device reboot and repeated crashes. Recovery must never allow two processes to write the same guest image. Keep retry limits and expose the last failure reason to the user.

### P2 — Broader device mapping
Add synthetic sensor profiles, virtual camera frames, virtual microphone sources, virtual Bluetooth devices and more complete cellular/network identity only where the guest HAL/RIL contract can be implemented and tested. Do not label these as physical passthrough until they are.

### P2 — Automation expansion
Add screenshot capture, UI hierarchy/assertion hooks where supported, test fixtures, reusable plan templates, per-step artifacts and a stable export format. Unsupported guest operations must fail visibly rather than silently pass.

## Release validation matrix

A feature is not working merely because the APK builds. Each release candidate should run:

- JVM tests for protocol parsing, RSA AUTH, settings migration, capability gates, recovery policy, automation plan validation and archive metadata.
- Debug and release APK assembly plus native-library build.
- Install/launch/boot/shutdown on representative physical Android hosts.
- Guest boot matrix across supported API bands, ARM32/ARM64 and selected vendor firmware.
- Four-slot stress and storage-lock tests with concurrent guest writes.
- Cold recovery after guest daemon crash, activity recreation, host process kill and device reboot.
- PiP entry/exit, rotation, split-window exclusion, navigation and guest-frame continuity.
- ADB key approval/revocation and platform-tools interoperability; network exposure review.
- Host/Virtual GPS permissions, provider lifecycle, mock flag and behavior while PiP/hidden.

## Scope of this branch

This branch adds PiP, ADB AUTH and network protocol hardening, bounded cold recovery, first-class test plans, per-VM device-mapping profiles with a guest mock-location bridge, Android CI, Dependabot and regression-test repairs. Live QEMU snapshots and complete physical-device end-to-end validation remain outstanding.
