# Progress & next steps

_Last updated: 2026-12-31_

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

## First physical test — 2026-12-11, TCL Fire TV (AFTDEC012E, Fire OS 8.1.8.6, API 30)
Validated on hardware: install/setup, Home redirect (~0.3–0.6 s from Home to BetterFireTV), wake from standby,
MediaSession capture (Plex, Crunchyroll), cold start ~1.6 s, 47 MB PSS. Accessibility service survives `adb install -r`.
Found and fixed on the TV:
- Fast double/triple Home left Amazon home showing (it resumes in place with no new window event; the 400 ms debounce
  dropped the only event; the 3-in-20 s crash guard could trip into a 30-min pause). Fix: re-check after debounce/redirect,
  guard raised to 8 in 15 s. Verified with 2/3/4 rapid presses, from home and from inside Plex.
- Holding OK opened the menu, and releasing OK then activated "Open". The menu now ignores OK until a fresh press.
- Inputs: unplugged HDMI ports were listed; opening one shows Live TV settings. Only connected inputs are listed now
  (switching to a connected input is still **unvalidated**: nothing plugged in on this TV).
- "Get apps": Fire OS 8 Appstore deep links route into Amazon's home and fail ("unable to perform action", also without
  BetterFireTV). It now opens Amazon's home with the redirect paused (Search/Apps work there).
- Hiding an app now also hides its Continue watching; new "Show continue watching from: All apps / Plex only".
- Hero preview art removed (per user).
- `tools/bftv sleep stay-awake`: screensaver 5 min → 4 h, sleep 14 min → 4 h (journaled; `sleep restore`).
Holding Home opens Amazon quick settings (left as-is, user OK with it). Long-press Home isn't intercepted.

### Later on 2026-12-11 (same TV)
- **Plex autoplay + resume (validated on hardware):** `https://watch.plex.tv/watch/video?uri=<server://MACHINEID/com.plexapp.plugins.library/library/metadata/KEY?type=video>`
  opens the current Plex app straight into the player (the old `plex://server://…` link now only opens Plex home; `?type=video`
  inside the uri is required). The link can't carry a start time, so `ResumeSeek` waits for Plex's media session to report
  PLAYING and seeks to the saved offset via standard transport controls (verified: resumed ~3 min before the end). If Plex
  isn't playing after ~15 s (it occasionally shows "Can't reach server" on the first try), the link is re-sent once.
- With Plex linked, Continue watching uses the linked account's server "Continue Watching" (per-account, includes other
  devices); on-TV capture of Plex is ignored so every card has an exact link.
- Debloat run on the TV: 9 packages disabled (journaled); Fire OS refused crashmanager, ftvads.deeplinking, tv.csapp.
- Update prompt on Home when a new release exists (checked every 6 h; "Later" snoozes 24 h); "Update" pill stays visible.
  Fire OS 8 (API 30) still requires the system installer's confirmation tap — silent self-update needs API 31+.
- Animated backgrounds: Snowfall, Fireflies, Bubbles (≈20–30 % of one core while Home is visible; 0 when not).

- **Home slow (3–5 s) after Android restarts the app in the background** (seen after toggling "Install unknown apps",
  which kills the process). Log: `Activity start request from <uid> stopped` = the post-Home app-switch hold. An enabled
  accessibility service normally has an app-switch allowance; when Android re-connects the service by itself Fire OS 8
  drops it, and re-enabling the service restores it (verified). Self-repair: a measured slow switch (>1.5 s) makes the app
  re-register only its own accessibility entry (WRITE_SECURE_SETTINGS; ≤ once per 10 min). Verified: 1 slow press, then
  0.2–0.5 s. Updating BetterFireTV the first time needs "Install unknown apps" allowed for it (Fire OS prompts once).

- Plex cold start: a link that cold-starts Plex fails ("Can't reach server") because Plex hasn't connected to the server
  yet. If Plex hasn't been on screen in the last 20 min, BetterFireTV opens Plex first and sends the link 8 s later
  (5 s measured too short, 8 s OK). Verified cold click → playing at saved position in ~15 s, no error.

- **Second TV + household (validated on hardware):** second TCL (same model/Fire OS) set up over ADB; joined the household
  *before* its UI first opened, so the host's layout (stamp > 0) won over the new TV's defaults (stamp 0). Synced on
  first contact: app order, hidden apps, Plex-only setting, theme/background, continue-watching history. Home redirect
  ~0.6 s. Freshly installed apps are in Android's "stopped" state: admin broadcasts need `-f 0x20`
  (FLAG_INCLUDE_STOPPED_PACKAGES). New admin cmds: `name`, `household code=new` (returns the new code).

- **Trailers in Continue watching:** some apps (seen: Peacock) publish autoplaying previews as normal media sessions.
  Labelled trailers are now dropped and cleaned up, and an item counts only after 2 min of real playback. The cleanup is
  validated on hardware; the 2-minute rule is unit-tested only.
- **Peacock direct links (validated on hardware):** the Fire TV app accepts `VIEW` on `AmazonMainActivity` with data
  `deeplinkData={"pvid":…,"type":"PROGRAMME","action":"PLAY|PDP"}` (series: `providerSeriesId`/`SERIES`/`PDP`). Its media
  session has only a title, so ids come from Peacock's public sitemap (~2.5 MB gzip, matched on the TV, at most daily per
  unknown title). Shared episode titles open the details page of a show seen on the TVs, or just Peacock if still
  ambiguous. Validated: movie PDP and episode PDP. NOT yet validated: `PLAY`, series pages, Peacock cold start.

- **Memory (2 GB TCL TVs):** a Plex process that had stayed alive for a long time crashed with
  `OutOfMemoryError` ~2 min after being reopened. Plex hit its own 384 MB heap limit; the TV still had
  ~600 MB free. Plex keeps `tv.plex.video.exoplayer.PlayerService` in the foreground after
  playback ends (seen: 5 h, no media session), so Android keeps it alive at "perceptible" priority.
  Tried in 0.1.7 and removed in 0.1.8: closing streaming apps left in the background with
  `killBackgroundProcesses` (KILL_BACKGROUND_PROCESSES granted). **Fire OS 8.1.8.6 silently ignores it for
  apps**: no `am_kill` was ever logged for the app's requests (adj 700 targets), while `am kill` from adb
  shell worked on the same process. Any fix has to come from outside the app (adb), from Plex, or a restart.
- **Fire OS update (2026-12-20):** both TVs on 8.1.8.6 and "up to date"; the bedroom TV installed a
  pending "System components" update without a restart. Home redirect re-verified on both (6/6 presses).

## Google TV support — 2026-12-31 (branch `google-tv`, NOT released, NOT tested on a real Google TV)
Built ahead of buying a Google TV (expected in a few weeks). Design and first-session steps: [GOOGLE_TV.md](GOOGLE_TV.md).
Tested on the API 28 emulator with a stand-in for Google's launcher (`fixtures/fakegooglehome`), via `tools/dev/google_tv_check.sh`.

| Feature on Google TV | Status |
|---|---|
| Detection, setup, restore-stock | 🧪 |
| Home redirect, quick repeated presses, sleep/wake | 🧪 with stand-in · ⏳ Google's real launcher |
| Profile chooser left alone | 🧪 with stand-in · ⏳ |
| Fire TV app order carried over to Google TV app names | 🧪 (YouTube stand-in) + unit tests |
| Playback capture → card → reopens player | 🧪 test player · ⏳ real apps |
| Play Store ("Get apps") | ⏳ the emulator has no Play Store; its fallback to Google's home works |
| Android 12–14 behaviour (restricted settings, app-launch rules, card resume on 14) | ⏳ code written from the platform rules, never run |
| HDMI inputs, Peacock links, Plex resume, sleep settings, debloat list | ⏳ |

- Google's own Google TV emulator images (API 31, 34) and `firetv30` never got past the boot animation under software emulation. With KVM (`sudo gpasswd -a $USER kvm`, then restart WSL) the first two would allow testing against the real launcher before the TV arrives.
- Fixes that also apply to Fire TV: on Android 9 (Fire OS 7) the temporary cover was mistaken for our launcher, which removed the cover at once and could leave quick Home presses stuck on the stock home; returning to BetterFireTV from the original home now ends the 10-minute pause; a new TV's automatic app picks no longer overwrite the household layout when it joins. Checked on the emulator in Fire TV mode (redirect, triple press); **not run on the Fire TVs**.
- Releasing: a GitHub release is offered to every TV, so test on the Google TV first, then one Fire TV, then release.

## Next steps
0. Google TV: first real session (GOOGLE_TV.md), then merge `google-tv` and release.
1. **Physical session #1 (~15 min):** enable ADB, `connect`, `install`, `setup`, press Home, play something in 2–3 apps, run `perf measure`, then `dumpsys media_session` to see which apps publish metadata. See `docs/PHYSICAL_TESTING.md`.
3. Real mDNS discovery between two devices (needs two TVs, or KVM for two emulators).
4. CI build (optional; releases are built locally so the signing key never leaves this machine).
5. Baseline profile generation for faster cold start; measure on the TV.
6. Custom background image picker (currently only via file path in state).
