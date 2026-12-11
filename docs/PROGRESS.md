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
| Home redirect (accessibility) | ⏳ | Service binds on the emulator; detection of Amazon home can only be tested on Fire OS |
| Crash-loop guard / bypass | 🧪 unit-level logic; ⏳ end-to-end | |
| Boot / wake to BetterFireTV | ⏳ | |
| Media-session capture | ⏳ | Notification-listener access granted on the emulator; real streaming apps needed |
| Plex link + continue watching | ⏳ | Needs a Plex account/server |
| Watch Next probe | 🧪 "Available" on emulator | Fire OS unknown |
| HDMI inputs | ⏳ | The emulator has none |
| LAN sync | 🧪 merge/crypto unit tests (14 tests pass) | Two-device test pending |
| tools/bftv install/setup/status/restore-stock/demo/screenshot | 🧪 on emulator | |
| tools/bftv perf, rollback | ⏳ / partly | |
| True default HOME on Fire OS | ❌ | Blocked by Amazon; would require root |

## Measurements
None on real hardware yet. The emulator can't speak to TV performance (it runs under software emulation). Release APK: 1.2 MB.

## Next steps
1. **Physical session #1 (~15 min):** enable ADB, `connect`, `install`, `setup`, press Home, play something in 2–3 apps, run `perf measure`, then `dumpsys media_session` to see which apps publish metadata. See `docs/PHYSICAL_TESTING.md`.
2. Test media capture end-to-end in the emulator with a tiny test player app (clearly labeled test fixture).
3. Two-emulator sync test (needs KVM; see dev notes in CLAUDE.md).
4. Self-update from GitHub Releases inside the app; CI build of a signed release.
5. Baseline profile generation for faster cold start; measure on the TV.
6. Custom background image picker (currently only via file path in state).
