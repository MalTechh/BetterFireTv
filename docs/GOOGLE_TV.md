# BetterFireTV on Google TV

One app and one tool for both systems. The launcher looks and works the same; it detects the TV by its stock launcher (`data/Platform.kt`). **Not tested on a real Google TV yet**: see the matrix in [PROGRESS.md](PROGRESS.md).

## How Home works
Same as on Fire TV: the accessibility service sees Google's home screen open (`com.google.android.apps.tv.launcherx.home.HomeActivity`) and brings BetterFireTV forward. Google's profile chooser, quick settings and setup wizard live beside it and are never replaced.

Why not a "real" default Home app: Google's launcher registers for Home with priority 2 and other apps only get 0, so Android always picks Google's ([report](https://github.com/meddouribadis/arclauncher/issues/52)).

**Never disable `launcherx` or `setupwraith`.** Many guides suggest it, but a TCL Google TV [came up with a black screen after a power cycle](https://github.com/bryanroscoe/shield_optimizer/issues/239), and it breaks the remote's app buttons.

## What differs from Fire TV
| | Fire TV | Google TV |
|---|---|---|
| Get apps | Amazon home (Search/Apps) | Play Store |
| Inputs | Connected ports only | Also ports whose device is plugged in but asleep |
| Peacock direct links | Validated | Web-link form; falls back to opening the app |
| Debloat list | 14 packages | 2, until a real TV's list has been reviewed |
| `sleep stay-awake` | Screensaver + sleep | Also Energy saver's inactivity timer |

## Sync with the Fire TVs
Join the same household code. Some services have different package names on each system (YouTube, YouTube TV, Peacock, Hulu, Prime Video, Apple TV, Twitch); `data/AppAliases.kt` matches them, so app order, hidden apps and Continue watching carry over. A new TV's automatic app picks never replace the household's layout. The Fire TVs can stay on 0.1.8, but they need this version too before they recognise apps that were pinned or watched on the Google TV under its names.

## First session with the real TV (~20 min)
Finish the TV's own setup first, and try Plex and your streaming apps before installing anything, so you know how fast it is out of the box.

1. **Settings › System › About** › press OK on **Android TV OS build** 7 times.
2. **Settings › System › Developer options** › turn on **USB debugging** (and **Wireless debugging** if listed).
3. Connect. The first form works on many TVs; otherwise use Wireless debugging:
   ```bash
   tools/bftv connect <tv-ip>
   tools/bftv adb-pair <tv-ip>:<pairing-port> <code>   # "Pair device with pairing code"
   tools/bftv connect <tv-ip>:<port>                   # port from the main Wireless debugging screen
   ```
4. `tools/bftv session start`, then follow what it prints.
5. Check these, which an emulator can't answer:
   - Home from the launcher, from inside Plex, and pressed 2–4 times fast. Does Google's home flash, and for how long?
   - Off/on with the remote, and unplugged/replugged. With several profiles, does "Who's watching" still work?
   - Which apps show up in Continue watching; Plex resume; a Peacock card.
   - Inputs, if something is plugged in.
6. Before any debloating, `tools/bftv diag` and review `packages-system.txt`.
