# ADB endpoint security

## Current behavior

The built-in ADB server exposes privileged guest shell and file-sync operations. Until
ADB AUTH and trusted-key management are implemented and tested against real platform
ADB clients, the endpoint binds to the device loopback interface only. This prevents
other devices on the LAN from reaching an unauthenticated root-capable service, but it
does not authenticate same-device processes: another app on the phone may still be able
to connect to the loopback port while ADB is enabled. The setting is off by default;
leave it off except during active USB-forwarded development sessions.

For host-side development, a developer can use an already-authorized USB debugging
connection and forward a local TCP port to the app's loopback endpoint:

```sh
adb forward tcp:5555 tcp:5555
adb connect 127.0.0.1:5555
```

The selected local port must match the port reported by AEmulator.

## Resource limits

The wire parser rejects negative and oversized packet lengths and invalid ADB command
magic before allocating packet payloads. It verifies payload checksums, applies socket
an initial-handshake read timeout (established transports are not disconnected merely for being idle), caps concurrent client connections and streams, and uses bounded
per-stream input queues. The nested sync protocol independently validates path/argument
and file-data lengths before allocating buffers.

## Remaining work before LAN exposure

Loopback binding is a containment measure, not a substitute for authentication. LAN
binding must remain disabled until all of the following are complete:

- ADB AUTH public-key challenge/response interoperable with current platform-tools.
- Explicit trusted-key approval, persistence, revocation, and reset UI.
- Handshake and idle deadlines, per-peer rate limits, and bounded connection/stream quotas.
- Negative tests for malformed packets, slow headers, invalid checksums, oversized sync
  records, and authentication failures.
- Device-level tests proving unauthenticated LAN clients cannot execute shell or sync.

Do not change the bind address back to a wildcard address as a workaround.
