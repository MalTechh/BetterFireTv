#!/usr/bin/env bash
# End-to-end check of BetterFireTV on a Google TV EMULATOR (never a real TV).
#   tools/dev/google_tv_check.sh emulator-5560 [apk]
# SECTIONS="setup home quick wake profiles restore" picks parts (default: all, in that order).
set -uo pipefail
S="${1:?usage: google_tv_check.sh emulator-NNNN [apk]}"; [[ "$S" == emulator-* ]] || { echo "emulators only"; exit 2; }
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"; APK="${2:-$ROOT/app/build/outputs/apk/release/app-release.apk}"
export BFTV_SERIAL="$S" XDG_DATA_HOME="${XDG_DATA_HOME:-/tmp/bftv-check}"
P=app.betterfiretv; G=com.google.android.apps.tv.launcherx; fails=0
a() { timeout 60 adb -s "$S" shell "$@" 2>&1 | tr -d '\r'; }
top() { a dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity|ResumedActivity:' | grep -oE '[a-zA-Z0-9_.]+/[a-zA-Z0-9_.$]+' | head -1; }
wait_top() { local i t=; for i in $(seq "${2:-12}"); do t=$(top); [[ "$t" == $1 ]] && { echo "$t"; return 0; }; sleep 1; done; echo "$t"; return 1; }
expect() { local got; if got=$(wait_top "$2" "${3:-12}"); then echo "PASS $1"; else echo "FAIL $1 (on screen: $got)"; fails=$((fails+1)); fi; }
check() { if [[ "$2" == $3 ]]; then echo "PASS $1"; else echo "FAIL $1 (got: $2)"; fails=$((fails+1)); fi; }

want() { [[ " ${SECTIONS:-setup home quick wake profiles restore} " == *" $1 "* ]]; }

echo "== $S API $(a getprop ro.build.version.sdk)"
if want setup; then
# Images without Google's launcher get the stand-in (fixtures/fakegooglehome).
if ! a pm list packages $G | grep -x "package:$G" >/dev/null; then
  adb -s "$S" install -r "$ROOT/fixtures/fakegooglehome/build/outputs/apk/debug/fakegooglehome-debug.apk" | tail -1
  a pm disable-user com.google.android.tvlauncher >/dev/null
fi
"$ROOT/tools/bftv" install "$APK" | tail -1
"$ROOT/tools/bftv" setup || fails=$((fails+1))
expect "setup opens BetterFireTV" "$P/*"
check "detected as Google TV" "$("$ROOT/tools/bftv" status | grep 'App state')" "*platform=google_tv*"
a am broadcast -f 0x20 -a $P.ADMIN -p $P --es cmd welcome --ez on false >/dev/null
fi
adb -s "$S" logcat -c
if want home; then for i in 1 2 3; do
  a am start -a android.settings.SETTINGS >/dev/null; wait_top "com.android.tv.settings/*" 8 >/dev/null
  a input keyevent KEYCODE_HOME >/dev/null; expect "Home from Settings #$i" "$P/*"
done; fi
if want quick; then
a "input keyevent KEYCODE_HOME; input keyevent KEYCODE_HOME; input keyevent KEYCODE_HOME" >/dev/null; sleep 2
expect "three quick Home presses" "$P/*"
fi
if want wake; then
a "input keyevent KEYCODE_SLEEP; sleep 2; input keyevent KEYCODE_WAKEUP" >/dev/null; expect "sleep and wake" "$P/*"
fi
if want profiles; then
pc=$(a am start -n $G/.profile.chooser.ProfileChooserActivity)
if [[ "$pc" == *Error* || "$pc" == *Exception* ]]; then echo "SKIP profile chooser (can't be opened over adb on this image)"
else sleep 3; expect "profile chooser is left alone" "$G/*ProfileChooserActivity" 3; fi
a input keyevent KEYCODE_HOME >/dev/null; expect "Home after the profile chooser" "$P/*"
fi
adb -s "$S" logcat -d -v time | grep -E 'BFTV/|FATAL|Background activity (start|launch)' | tail -25 | cut -c1-200
check "no crash" "$(adb -s "$S" logcat -d | grep -A2 'FATAL EXCEPTION' | grep -c "$P")" 0
if want restore; then
"$ROOT/tools/bftv" restore-stock; sleep 3
expect "restore-stock shows Google's home" "$G/*" 5
a am start -a android.settings.SETTINGS >/dev/null; sleep 2; a input keyevent KEYCODE_HOME >/dev/null; sleep 3
expect "Home stays on Google's home after restore" "$G/*" 5
check "accessibility entry removed" "$(a settings get secure enabled_accessibility_services | grep -c betterfiretv)" 0
fi
echo "== $S: $fails failure(s)"; exit $((fails>0))
