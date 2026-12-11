# Physical test session (≈20–30 minutes, one TV)

## On the TV (2 minutes, one time per TV)
1. **Settings** (gear) › **My Fire TV** (some versions call it **Device & Software**) › **About**.
2. Highlight the first row (the TV's name) and press **Select/OK 7 times** until it says you're a developer.
3. **Back** › **Developer options** › **ADB debugging** › **On**.
4. **About › Network**: write down the **IP address** (e.g. `192.168.1.57`).

## On the computer
```bash
cd ~/projects/BetterFireTv
tools/bftv connect <TV-IP>      # TV asks "Allow USB debugging?" → tick "Always allow" → OK
tools/bftv session start        # snapshot + measure + install + set up (≈3–5 min), then prints what to do
```
While testing (at least once **while something is playing**):
```bash
tools/bftv session check        # which apps report playback, Home-button timing, crashes
```
Finished, or out of time:
```bash
tools/bftv session end          # removes BetterFireTV and verifies the TV is back to normal
tools/bftv session end --keep   # same, but leaves the app installed (inactive) for next time
```

## What to try on the TV (≈15 min)
1. Welcome screen → **Get started**.
2. Press **Home** 3 times, a few seconds apart. Does Amazon's home flash first? For roughly how long?
3. Open 2–3 apps you use, play something for ~1 minute in each, press **Home**. Does it appear under Continue watching?
4. Hold **OK** on an app and try Move / Hide. Check **Inputs** if you use HDMI devices.
5. Turn the TV **off** with the remote, wait 10 seconds, turn it **on**. Which home appears?

## If anything goes wrong and the computer isn't available
- In BetterFireTV: **Settings › Home button opens BetterFireTV** → select to turn it **Off**.
- Or Fire TV **Settings › Applications › Manage Installed Applications › BetterFireTV › Uninstall**.

Diagnostics are saved to `device-captures/` on the computer only (git-ignored, never uploaded).
