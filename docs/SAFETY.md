# Safety model

BetterFireTV is an ordinary sideloaded app. It cannot brick the TV.

**Never done:** root, firmware/bootloader changes, system-partition writes, security bypasses, disabling or uninstalling the stock launcher (Amazon's or Google's; some Google TVs show a black screen without it), Settings, Live TV/inputs, HDMI-CEC, account, Appstore, OTA updates, keyboard or Kids profiles.

## Everything BetterFireTV changes, and how to undo it

| Change | Made by | Undo |
|---|---|---|
| App installed | `bftv install` | `bftv uninstall` or Settings › Applications |
| Accessibility service enabled (Home redirect) | `bftv setup` | `bftv restore-stock`, or toggle off in BetterFireTV Settings, or Fire TV Settings › Accessibility |
| Notification-listener access (media capture) | `bftv setup` | `bftv restore-stock` |
| READ_TV_LISTINGS permission | `bftv setup` | `bftv restore-stock` |
| WRITE_SECURE_SETTINGS permission: used **only** to keep BetterFireTV's own accessibility entry enabled while its Home toggle is on (Android drops it on force-stop) | `bftv setup` | `bftv restore-stock`. To turn the Home redirect off while keeping the app, use BetterFireTV's own toggle (turning it off in Fire TV Accessibility settings would be undone on next start). |
| `ACCESS_RESTRICTED_SETTINGS` allowed for BetterFireTV (Android 13+), so the two services above can be enabled | `bftv setup` | `bftv restore-stock` |
| Animation scales 0.5x | `bftv perf apply` (opt-in) | `bftv perf revert` |
| Telemetry apps disabled (never uninstalled) | `bftv perf debloat` (opt-in, asks first) | `bftv perf revert` |

The `perf` changes are written to a per-TV journal on your computer (`~/.local/share/bftv/devices/<tv>/journal`) holding the previous values, and `perf revert` replays it in reverse. `restore-stock` needs no journal: it removes exactly BetterFireTV's own entries from the TV's settings.

## Built-in safeguards
- **Google TV:** only Google's home screen itself is replaced, never its profile chooser or setup wizard.
- **Crash-loop guard:** if Home has been redirected 8 times in 15s and BetterFireTV never appeared, redirection pauses for 30 minutes, so Amazon home stays usable even with a broken build. This state is persisted, so it survives a crash.
- **Fire OS 7 cover overlay** always removes itself after 6 seconds.
- **"Open original Fire TV home"** in Settings pauses redirection for 10 minutes.
- The accessibility service reads **only the package/class name** of window changes: no screen content, no keystrokes.
- The admin automation receiver requires `android.permission.DUMP`, which only ADB/system hold. Other apps on the TV can't send it.
- Sync traffic is encrypted and authenticated with the household code. Viewing history never leaves your LAN.

## Private data
Viewing history, Plex tokens and household codes stay on the TVs (app-private storage). The repo's `.gitignore` excludes keystores, `keystore.properties`, and `device-captures/`. Screenshots in `screenshots/` come only from emulators with SAMPLE content.
