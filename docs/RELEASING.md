# Releasing

- **Signing key:** `~/.config/bftv/release.jks` + `~/.config/bftv/keystore.properties` (the repo's `keystore.properties` is a git-ignored symlink to it). **Back these two files up somewhere safe** (password manager or encrypted drive). Without them, future updates can't install over existing installs; you'd have to uninstall and reinstall each TV.
- **Release:** `tools/release.sh 0.2.0 "notes"` runs the tests, builds a signed APK, tags, pushes and creates a GitHub Release with the APK.
- **TVs update** from BetterFireTV Settings › Software update (it checks daily). The APK's signing certificate must match the installed app's, and Android asks for confirmation. On Fire OS, the first time needs *Settings › My Fire TV › Developer options › Install unknown apps › BetterFireTV › On*. Alternatively, `tools/bftv all install dist/BetterFireTV-<v>.apk`.
- **Rollback:** `tools/bftv rollback` (the tool keeps the previously installed APK per TV).
- Note: switching a TV from a debug-key build to the release key requires one uninstall/reinstall (`tools/bftv uninstall && tools/bftv install && tools/bftv setup`).
