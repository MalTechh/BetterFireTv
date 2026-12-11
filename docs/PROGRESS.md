# Progress & next steps

_Last updated: 2026-12-10_

## Validation matrix
Legend: ✅ verified · 🧪 emulator/unit-tested only · ⏳ needs physical TV · ❌ not feasible (see FEASIBILITY.md)

| Feature | Status | Notes |
|---|---|---|
| Home UI, rows, focus, hero | 🧪 | Android TV emulator API 28 |
| All apps grid, hide/unhide, add/remove home, reorder (Move) | 🧪 | |
| Themes (7 backgrounds, 6 accents, dimming, clock) | 🧪 | |
| Demo/SAMPLE mode | 🧪 | |
| Home redirect (accessibility) | 🧪 end-to-end on emulator with `fixtures/fakehome` (same package/activity name as Fire OS home) · ⏳ real Fire OS | Home → stub Amazon home → BetterFireTV ✔; "Open original Fire TV home" bypass ✔; resumes after leaving Amazon home ✔ |
| Crash-loop guard / bypass | 🧪 Robolectric tests (HomeRedirectTest) | |
| Boot / wake to BetterFireTV | ⏳ | |
| Media-session capture | 🧪 end-to-end on emulator with `fixtures/player` · ⏳ real streaming apps | Title/subtitle/position/duration captured and shown ✔. Fixed a race where the listener attached before access took effect (now retries). Whether Netflix etc. publish metadata on Fire TV is unknown |
| Plex link + continue watching | ⏳ | Needs a Plex account/server |
| Watch Next probe | 🧪 "Available" on emulator | Fire OS unknown |
| HDMI inputs | ⏳ | The emulator has none |
| LAN sync | 🧪 unit tests + emulator ↔ `tools/dev/sync_peer.py` (independent Python implementation of the protocol) | TV merged the peer's layout/theme/history and replied with merged state ✔; wrong household code rejected ✔. Real two-TV + mDNS discovery test pending |
| tools/bftv install/setup/status/restore-stock/demo/screenshot | 🧪 on emulator | |
| tools/bftv perf, rollback | ⏳ / partly | |
| In-app update from GitHub Releases | 🧪 end-to-end on emulator (0.0.9 → 0.1.0: found, downloaded, verified, system installer, installed) | Android 9 can't read certificates from a downloaded APK archive; the installer's own same-key check applies |
| Survives force-stop / update | 🧪 | Android removes force-stopped apps' accessibility services from the enabled list. BetterFireTV restores its own entry on next start (WRITE_SECURE_SETTINGS from setup). The app must be opened once after a force-stop |
| True default HOME on Fire OS | ❌ | Blocked by Amazon; would require root |

## Tests
20 JVM/Robolectric tests (`./gradlew testDebugUnitTest`): sync merge laws, hybrid clock, household crypto, continue-watching assembly, capture heuristics, redirect guard.

## Measurements
None on real hardware yet. The emulator can't speak to TV performance (it runs under software emulation). Release APK: 1.2 MB.

## Added 2026-12-10 (evening)
- `tools/bftv session start|check|end`: one-command test sessions with a verified full revert (emulator-tested). This fixed a `restore-stock` bug that aborted when BetterFireTV was the only accessibility service.
- `tools/bftv diag`: local diagnostics snapshot (media sessions, packages, settings, logs) in git-ignored `device-captures/`.
- In-app Home latency measurement (`BFTV/Home: visible Nms after Home`).
- Own-photo backgrounds (`tools/bftv background <img>`).
- First-run welcome/checklist screen. **Removable:** set `Onboarding.ENABLED = false`, or delete `ui/onboarding/` and the marked block in `ui/Root.kt`.
- Polish: warning pill when the Home button is paused or not set up, hint when "Your apps" is empty, grey (not red) dots for optional items.

## Next steps
1. **Physical session #1 (~15 min):** enable ADB, `connect`, `install`, `setup`, press Home, play something in 2–3 apps, run `perf measure`, then `dumpsys media_session` to see which apps publish metadata. See `docs/PHYSICAL_TESTING.md`.
3. Real mDNS discovery between two devices (needs two TVs, or KVM for two emulators).
4. CI build (optional; releases are built locally so the signing key never leaves this machine).
5. Baseline profile generation for faster cold start; measure on the TV.
6. Custom background image picker (currently only via file path in state).
