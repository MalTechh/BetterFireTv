# Feasibility research (Fire OS 7 / 8, no root)

Researched 2026-12-10. Sources at bottom. "Validated" = confirmed on a physical TCL Fire TV; nothing is validated yet.

| Requirement | Approach | Feasible? | Status |
|---|---|---|---|
| Replace everyday home screen | Normal app (Compose for TV) | Yes | Built, emulator-tested |
| Home button → BetterFireTV | AccessibilityService watching for `com.amazon.tv.launcher.ui.HomeActivity*`, then bringing BetterFireTV forward | Yes (used by Home on Fire, Glass, others on Fire OS 7 & 8). Amazon's home may flash briefly. | Built; **needs TV validation** |
| Set as true default HOME | Fire OS ignores third-party HOME apps since 2022 (7.2.7.3+). `pm disable-user com.amazon.tv.launcher` is refused ("protected") on Fire OS 8 and risky on 7. | **No — intentionally skipped** (would need root or risk boot problems) | Documented |
| Launch on startup | Fire OS 8: the accessibility service catches Amazon home at boot. Fire OS 7: BOOT_COMPLETED receiver + accessibility | Yes | Built; needs TV validation |
| Wake from standby → BetterFireTV | SCREEN_ON listener in the accessibility service | Yes | Built; needs TV validation |
| Fire OS 7 five-second delay before a background app can open after Home | Opaque accessibility overlay covers the Amazon home until we arrive (6s hard timeout, never stuck) | Yes | Built; needs TV validation |
| Continue watching across services | 1) **MediaSession capture** via notification-listener access (`cmd notification allow_listener`) records title/artwork/position of what actually plays. 2) **Plex** official API (`/hubs/continueWatching`) with deep links. 3) **Android TV Watch Next** table (READ_TV_LISTINGS via `pm grant`) as a probe. | Partially. Which apps publish MediaSession metadata on Fire TV is **unknown until tested** (check with `dumpsys media_session`). Amazon's own "Recents" row has no public API. Netflix/Disney+/etc. offer no history API. Deep links to resume exactly where you left off exist only for Plex and Watch Next items; others re-open the app (or its last player activity while the session is alive). | Built; needs TV validation |
| Discover streaming apps | PackageManager (Leanback + launcher intents), priority list of known packages | Yes | Built |
| Preserve logins / DRM / 4K / HDR / DV / audio / CEC / voice / settings / sleep | Nothing in the system is modified. Apps are launched normally, so they keep their own sessions and their DRM/HDR/audio paths. | Yes by design | Needs TV smoke test |
| HDMI inputs | `TvInputManager` passthrough inputs → `ACTION_VIEW` on the passthrough channel URI | Likely (Glass uses it) | Built; needs TCL validation |
| Add / remove / install / hide / reorder apps | Hide/reorder: our own layout. Uninstall: system dialog (user confirms). Install: Amazon Appstore deep link | Yes | Built |
| Multiple TVs, synced | Each TV keeps its own full copy and syncs with the others directly over the LAN (mDNS + AES-GCM, household code). No server needed. | Yes | Built, unit-tested; 2-device test pending |
| Performance tweaks | Reversible only: animation scale 0.5x; optional `pm disable-user` of a short telemetry list (journaled, `perf revert`). Never touch launcher, settings, Live TV/inputs, HDMI/CEC, account, Appstore, OTA, IME, Kids. | Yes | Tooling built; measurements need the TV |
| Install / update / rollback | `tools/bftv` over Wi-Fi ADB; previous APK kept for rollback; layout export/import | Yes | Built, emulator-tested |

## Notable risks
- **Amazon could block the accessibility approach in a future Fire OS update** (as it did for launcher swapping in 2022). BetterFireTV degrades gracefully: it's still a normal app in Your Apps, and Amazon home keeps working.
- Fire TVs under **Amazon Parental Controls / Kids profiles** may refuse to bind third-party accessibility services. Kids home (`com.amazon.tahoe`) is never redirected.
- Running **two Home-redirect apps** at once conflicts. Don't install Home on Fire, Button Mapper, etc. alongside it.

## Sources
- Home on Fire (GPL-3.0): https://github.com/toolicious/home-on-fire — details on Fire OS key policy, home activity class, the Fire OS 7 delay
- Glass launcher (MIT): https://github.com/ivantrj/firetv-glass-launcher — debloat list, HDMI input launching
- https://www.aftvnews.com/amazon-blocks-custom-home-launchers-with-latest-fire-tv-software-update/
- https://9to5google.com/2022/02/23/amazon-seemingly-blocks-third-party-android-launchers-with-latest-fire-tv-updates/
- AOSP TvProvider (Watch Next permissions): https://android.googlesource.com/platform/packages/providers/TvProvider/+/refs/heads/android11-release/src/com/android/providers/tv/TvProvider.java
- https://developer.amazon.com/docs/fire-tv/mediasession-api-integration.html
- Plex API: https://developer.plex.tv/pms/ ; Android intents: https://forums.plex.tv/t/android-intents/755047
