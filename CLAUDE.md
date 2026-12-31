# BetterFireTV — notes for resuming development

Read `docs/PROGRESS.md` first (status + next steps), then `docs/FEASIBILITY.md`, `docs/SAFETY.md` and, for Google TV, `docs/GOOGLE_TV.md`.

## Dev environment (user-space, no sudo)
- `source ~/dev-tools/env.sh`: JDK 17, Android SDK (platform 35, build-tools 35), emulator, AVDs `firetv28` (API 28 ≈ Fire OS 7) and `firetv30` (API 30 ≈ Fire OS 8).
- The user isn't in the `kvm` group, so the emulator runs under software emulation (TCG): `ANDROID_I_WANT_MY_TCG=yes emulator -avd firetv28 -no-window -no-audio -accel off -gpu swiftshader_indirect -no-snapshot -cores 4 -memory 1536`. It boots in about 2 minutes but is slow. Stop the Gradle daemon (`./gradlew --stop`) before running it (only 7 GB RAM). Use the **release** APK for screenshots; debug Compose is far too slow under TCG. If `sudo gpasswd -a $USER kvm` has been run, drop `-accel off`.
- Build: `./gradlew assembleRelease` (signed with the debug key unless `keystore.properties` exists outside git). Tests: `./gradlew testDebugUnitTest`.
- Device tool: `tools/bftv help`. Admin automation: `am broadcast -a app.betterfiretv.ADMIN -p <pkg> --es cmd demo|redirect|household|sync|export|import|status|home-alias`.

## Rules
- Safety first: see docs/SAFETY.md. Never disable or uninstall Amazon system packages beyond the journaled `perf debloat` list, and only with the user's OK.
- Never commit credentials, keystores, Plex tokens, household codes, or real viewing data. Screenshots come only from emulators with SAMPLE content.
- Mark anything not tested on a real TV as unvalidated (PROGRESS.md matrix).
- The user's Proxmox home server (`proxmox` SSH alias) is available. Ask before destructive changes.

## Emulator test fixtures (never install on real TVs)
- `fixtures/player`: publishes a MediaSession (`am start -n fixture.player/.PlayerActivity --es title X --el pos MS --el dur MS [--es state paused]`).
- `fixtures/fakegooglehome`: package `com.google.android.apps.tv.launcherx` with `.home.HomeActivity` and the profile chooser, for the Google TV redirect. Uninstall `fakehome` first (a Fire TV launcher wins detection).
- `tools/dev/google_tv_check.sh emulator-NNNN`: end-to-end Google TV check (`SECTIONS=` runs parts). The real `google-tv` images (AVDs `googletv31`, `googletv34`) never finish booting under TCG here; they need KVM.
- `fixtures/fakehome`: package `com.amazon.tv.launcher` with `.ui.HomeActivity_vNext`, used to test the Home redirect. On the emulator the Google TV launcher was disabled (`pm disable-user com.google.android.tvlauncher`) so the stub becomes the system home.
