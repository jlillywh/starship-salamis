# Releasing Starship Salamis

One page for the per-milestone pre-release. Publishing and pushing `main` need the CEO's OK (relayed by the
Chief). On the XPS every Gradle command goes through `~/.local/bin/xps-heavy` with `--no-daemon`
(README, "XPS memory guard"); one build at a time.

1. **Version:** bump `versionName` and `versionCode` in `app/build.gradle.kts` (the desktop packages read
   the same version). Android only installs a higher `versionCode` over an older one.
2. **Build and test, one Gradle run:**
   ```
   GR_PREVIEW=1 scripts/full-check.sh :desktop:linuxImage :desktop:windowsZip
   ```
   (the script always runs with `--continue`, so an app failure can't hide a desktop one, takes the shared build
   lock through xps-heavy when present, and prints one line: app tests, desktop tests, lint, Gradle exit; without the extra
   tasks it is the everyday full check before each commit.)
   All app and desktop tests green and lint clean. `windowsZip` needs the local JDK to be exactly
   `WIN_JDK_VERSION` (desktop/build.gradle.kts): bump that and its SHA-256 together when the JDK changes. Copy the APK to
   `review/apk/starship-salamis-<version>-debug.apk`; the PC packages are in `desktop/build/dist/`.
3. **PC launch check without a screen:**
   `xvfb-run -a java -jar desktop/build/dist/starship-salamis-<version>-desktop.jar --smoke /tmp/shot.png`.
4. **Commit** with the noreply identity set in this repo's git config (never a personal address).
5. **Leak scan:** `~/.local/bin/ss-leak-scan <version>` checks the unpushed commits (author, committer and
   text), the APK, the jar, the Linux tar.gz and the Windows zip; it must print `LEAK SCAN CLEAN`. The script
   lives outside the repo on purpose: its patterns name the private items it looks for.
6. **Push and release:**
   ```
   git push origin HEAD:main
   gh release create v<version> -R jlillywh/starship-salamis --target main --prerelease \
     --title "v<version>: <one line>" --notes-file <notes.md> \
     review/apk/starship-salamis-<version>-debug.apk \
     desktop/build/dist/starship-salamis-<version>-{windows-x64.zip,linux-x64.tar.gz,desktop.jar}
   ```
   The README links to the Releases page (GitHub's "latest" link skips pre-releases).
7. **ROADMAP.md:** record the release (version, versionCode, SHA) under Release, and move the shipped items
   to Done with their test proof.

No Play Store until Jason says so.
