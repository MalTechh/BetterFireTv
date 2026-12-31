# Screenshots

Captured from an **Android TV emulator** (API 28 ≈ Fire OS 7, 1920×1080) with `tools/bftv screenshot`.
They are **not** from a physical Fire TV. Every continue-watching item and streaming tile marked **SAMPLE** is invented demo content (Settings › About › Demo content). None of it is real viewing history.

## 2026-12-10: first working build
| | |
|---|---|
| ![Home](2026-12-10/01-home.png) **Home**: continue-watching is the centrepiece; the hero shows the focused item | ![Focus](2026-12-10/02-home-focus-moved.png) **Focus moved**: the hero follows focus |
| ![All apps](2026-12-10/03-all-apps.png) **All apps**: hold OK for add/hide/uninstall (the emulator has only 2 apps) | ![Settings](2026-12-10/04-settings.png) **Settings**: live status of Home redirect, capture, Plex, Watch Next |
| ![Ember](2026-12-10/05-home-ember-theme.png) **Ember background, white accent** | ![Captured](2026-12-10/06-captured-from-test-player.png) **Real capture pipeline, demo off**: this card was recorded from a MediaSession published by the repo's *test fixture player* (`fixtures/player`), not from a streaming app |
| ![Synced](2026-12-10/07-after-sync-from-test-peer.png) **After LAN sync**: Lagoon background, favorites and "Synced Test Episode" came from `tools/dev/sync_peer.py` acting as a second TV (test data) | |
| ![Welcome](2026-12-10/08-welcome.png) **Welcome checklist** (removable), shown on an install where `setup` hasn't run yet, so the Home button and capture are red | ![Photo](2026-12-10/09-photo-background.png) **Your own photo as background** (`tools/bftv background`; a generated test image) |

## 2026-12-31: Google TV support (emulator with a stand-in Google launcher)
| | |
|---|---|
| ![Home](2026-12-31/01-google-tv-home-test-player.png) **Home on "Google TV"**: same layout; the card and tiles are the repo's test player | ![Settings](2026-12-31/02-google-tv-settings.png) **Settings**: wording follows the TV's system |
