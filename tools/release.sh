#!/usr/bin/env bash
# Builds a signed release APK and publishes it to GitHub Releases.
#   tools/release.sh 0.2.0 "What changed"
# Requires keystore.properties (outside git; see docs/RELEASING.md) and gh auth.
set -euo pipefail
cd "$(dirname "$0")/.."
v="${1:?usage: tools/release.sh <version> [notes]}"; notes="${2:-}"
[ -f keystore.properties ] || { echo "keystore.properties missing (see docs/RELEASING.md)"; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Commit your changes first."; exit 1; }
echo "versionName=$v" > version.properties
./gradlew -q testDebugUnitTest assembleRelease
apk="dist/BetterFireTV-$v.apk"; mkdir -p dist; cp app/build/outputs/apk/release/app-release.apk "$apk"
git add version.properties; git diff --cached --quiet || git commit -qm "Release $v"
git tag "v$v"; git push -q origin HEAD "v$v"
gh release create "v$v" "$apk" --title "BetterFireTV $v" --notes "${notes:-Release $v}"
echo "Published v$v. TVs: Settings › Software update, or tools/bftv all install $apk"
