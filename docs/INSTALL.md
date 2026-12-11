# Installing BetterFireTV on a TCL Fire TV

About 5 minutes per TV. You need a computer on the same network with `adb` (Android platform-tools) and this repo.

## 1. Enable ADB on the TV (one time per TV)
1. On the TV: **Settings › My Fire TV › About**. Highlight the TV's name (first row) and press **Select 7 times** until it says "You are now a developer".
2. Press Back. Open **Developer options** (now under My Fire TV) and turn on **ADB debugging**. Leave "Apps from Unknown Sources" off; it isn't needed.
3. Note the IP address: **Settings › My Fire TV › About › Network**.

## 2. Connect, install, set up
```bash
tools/bftv connect 192.168.x.y   # accept "Allow USB debugging?" on the TV, tick "Always allow"
./gradlew assembleRelease        # or use an APK from GitHub Releases
tools/bftv install
tools/bftv setup                 # Home-button redirect + continue-watching capture
```
Press Home on the remote. BetterFireTV appears.

## Your own photo as the background
`tools/bftv background ~/Pictures/photo.jpg` (or `tools/bftv all background ...` for every TV). Switch between photo and presets in Settings › Background.

## Updating
`tools/bftv install` again. The previous version is kept on your computer for rollback, and the layout is backed up first.

## Rolling back
`tools/bftv rollback`

## Back to stock
- `tools/bftv restore-stock`: Amazon home is back; BetterFireTV stays installed.
- `tools/bftv uninstall`: removes everything.
- Without a computer: BetterFireTV Settings › "Home button opens BetterFireTV" → Off, or Fire TV Settings › Accessibility.

## Adding another TV
Repeat steps 1–2 on the new TV, then on any TV open **Settings › Sync across TVs**. "Create a household" on the first TV, then "Join a household" with that code on the others. Or from the computer: `tools/bftv -s <ip>:5555 pair K7QM-2XPA`. To update every connected TV at once: `tools/bftv all install`.

## Optional: performance
```bash
tools/bftv perf measure before
tools/bftv perf apply            # 0.5x animations
tools/bftv perf debloat          # asks first; disables a short list of Amazon telemetry apps
tools/bftv perf measure after
tools/bftv perf revert           # undo all of the above
```
