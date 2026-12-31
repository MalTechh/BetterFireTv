# BetterFireTV

A fast, ad-free home screen for TCL Fire TVs (and any Fire TV) that sits **on top of** Fire OS instead of replacing it. No root, no firmware changes. Amazon's launcher stays installed as a fallback, and every change can be undone with one command.

![Home](screenshots/2026-12-10/01-home.png)
<sub>Emulator screenshot with SAMPLE demo content. See [screenshots/](screenshots/README.md).</sub>

## What it does
- **Continue watching first.** Gathers what you're watching from apps that report playback (media sessions), from Plex (linked via plex.tv/link), and from Android TV Watch Next where the TV supports it.
- **Your apps, your order.** Streaming apps (Netflix, YouTube, Plex, Peacock, Hulu, Disney+, Prime Video, …) are found automatically. Hold OK to move, hide, add/remove from home, or uninstall.
- **Home button and startup** open BetterFireTV via a narrowly-scoped accessibility service.
- **Beautiful, quiet design:** 7 backgrounds, 6 accent colours, a dimming control, an optional clock, and no ads or sponsored rows.
- **Multiple TVs:** layouts, themes and history sync over your home network (encrypted, no cloud).
- **Light:** 1.2 MB APK, no background polling.
- HDMI inputs and Fire TV settings are one click away; nothing in the TV's own functionality is changed.

## Get started
See **[docs/INSTALL.md](docs/INSTALL.md)**. In short: enable ADB on the TV, then
```bash
tools/bftv connect <tv-ip> && tools/bftv install && tools/bftv setup
```
Undo everything with `tools/bftv restore-stock` or `tools/bftv uninstall`.

Google TV is supported by the same app but not yet tested on a real one: see [docs/GOOGLE_TV.md](docs/GOOGLE_TV.md).

## Docs
[Google TV](docs/GOOGLE_TV.md) · [Feasibility](docs/FEASIBILITY.md) · [Safety](docs/SAFETY.md) · [Architecture](docs/ARCHITECTURE.md) · [Progress](docs/PROGRESS.md) · [Physical testing](docs/PHYSICAL_TESTING.md)

## Status
Early development. Built and tested on emulators; **not yet validated on a physical Fire TV** (see the [validation matrix](docs/PROGRESS.md)).
