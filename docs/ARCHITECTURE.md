# Architecture

Single Android app (`app/`), Kotlin + Jetpack Compose for TV, minSdk 25 (Fire OS 6+), release APK ≈1.2 MB.

```
data/          Model (LauncherState), StateStore (one JSON file, debounced atomic writes),
               HybridClock + Merge (sync conflict resolution: last writer wins), AppsRepository (PackageManager), KnownApps,
               Platform (Fire TV / Google TV differences), AppAliases (same service, different package per platform)
service/       HomeRedirectService (accessibility), HomeRedirect (policy, bypass, crash-loop guard),
               MediaListenerService + MediaCapture (MediaSession → history), BootReceiver
integrations/  Plex (PIN link, continue watching, deep links), WatchNext probe, TvInputs (HDMI), ArtworkCache, Http
sync/          Household (code → AES-GCM key), SyncEngine (mDNS discovery + TCP full-state exchange)
ui/            Root, LauncherViewModel, ContinueWatching.assemble, home/apps/settings screens, theme, components
AdminReceiver  ADB-only automation (DUMP-protected) used by tools/bftv and tests
tools/bftv     Install/setup/rollback/restore/perf/pair/screenshot tool
```

## Key decisions
- **Compose for TV**, with R8 and a baseline profile from profileinstaller: modern focus handling and a premium look, at the cost of a slightly heavier first start than Views. Measured on the TV in Phase 2. Fallback if too slow: precompiled baseline profile + Views for the home row.
- **No image library, no Room, no DI framework**: keeps the APK and heap small. Banners are downscaled to 320×180 and art to 480×270 RGB_565, with LRU caches capped at 6 MB and 8 MB.
- **Idle cost ≈ zero:** no polling. The clock ticks once a minute; media capture is driven by callbacks; Plex/Watch Next refresh only when home is shown (at most every 90s); the sync server is one blocked thread.
- **Local-first sync:** layout, theme and history are a document with a last-writer-wins value per field/entry plus tombstones for deletions, merged identically on every TV. Plex items aren't synced (each TV fetches them live). Artwork isn't synced (peers show a styled title card).
- **One APK for Fire TV and Google TV:** detected at runtime from the stock launcher, so TVs share releases, updates and sync. See GOOGLE_TV.md.
- **No HOME takeover on Fire OS or Google TV:** see FEASIBILITY.md and GOOGLE_TV.md. The HOME activity-alias ships disabled and is only enabled on stock Android TV emulators.
