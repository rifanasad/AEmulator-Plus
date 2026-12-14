## Highlights in 0.0.0.3.20

**Battery and host CPU**

- **Pause when hidden** no longer freezes a guest that is playing sound: PCM silence detection
  (`PcmActivity`) keeps background music, videos and calls running, and freezes the machine once they stop.
- A frozen guest is no longer supervised: host-path alias repair (200 ms → 2 s), watchdog DNS/binder/audio/process
  checks and battery binder calls all stop until it is resumed.
- The library and tab bar read the VM registry every 3 s instead of every second when nothing is running.
- The VM watchdog and alias repair now run at `THREAD_PRIORITY_BACKGROUND`, so housekeeping cannot be scheduled
  ahead of the UI or the guest translator.
- Performance advice is battery- and heat-aware: **Eco** is recommended when the phone is hot
  (`PowerManager.currentThermalStatus`) or at ≤ 25 % battery off charger.

**Boot**

- New **boot timeline**: the log shows `boot stages (slowest first)` per stage, and the breakdown is saved in the
  machine's profile and shown in its settings — so a slow boot can be aimed at, not guessed at.
- **Skip boot animation** (also part of the Eco profile): one less full-screen renderer competing with the zygote
  for CPU while the system starts.

**Host → guest bridges**

- **Time zone**: the guest gets the phone's real zone id, fixing clocks that were 30/45 minutes wrong in fractional
  zones (Asia/Kolkata, Asia/Kathmandu, America/St_Johns) and following DST.
- **Language**: the guest boots in the phone's language and region (`persist.sys.locale` on 5.0+,
  `persist.sys.language`/`country` on 2.x–4.4, script subtags on 7.0+), with a per-machine toggle.

**Library and design**

- **Search**: the top-bar magnifier filters machines by name, Android version, API, build id, skin, brand and model;
  folders without a match disappear and dragging is disabled while filtering.
- **Paused badge**: frozen machines show a blue pause badge (grid) or a Paused chip (list, 3D) instead of looking
  identical to running ones.
- **Profile badge on cards**: tap to cycle Eco → Balanced → Turbo without opening settings.

**CI**

- Documentation-only pushes no longer spend CI minutes on the native build and the JVM tests.
