# Physical test session #1 (≈15 minutes, one TV)

On the TV (2 min), see INSTALL.md step 1: enable Developer options → ADB debugging, and note the IP.

On the computer, from the repo:
```bash
tools/bftv connect <TV-IP>        # accept the prompt on the TV ("Always allow")
tools/bftv perf measure before    # baseline, before anything is installed
./gradlew assembleRelease && tools/bftv install && tools/bftv setup
```
Then, holding the remote:
1. Press **Home**: does BetterFireTV appear? Roughly how long does Amazon's home flash?
2. Open 2–3 streaming apps you use, play anything for ~1 minute each, then press Home.
3. While something is playing, run `adb shell dumpsys media_session > device-captures/media.txt` (stays local and is git-ignored).
4. Turn the TV off and on with the remote: which home appears?
5. `tools/bftv perf measure after-install`

Anything goes wrong: `tools/bftv restore-stock` (or BetterFireTV Settings › Home button → Off).
