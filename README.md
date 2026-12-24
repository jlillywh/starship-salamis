# Starship Salamis

2D space gravity duel: human rockets vs weird alien ships. Android phones and tablets, plus Windows and Linux PCs.

## Download
Latest Android test build (debug APK): **[Releases](https://github.com/jlillywh/starship-salamis/releases)**.
On your phone, open the release, tap the `.apk`, allow installs from your browser if asked, then install.
From 0.11.0 each release also carries the PC builds: `starship-salamis-<version>-windows-x64.zip`,
`starship-salamis-<version>-linux-x64.tar.gz` and `starship-salamis-<version>-desktop.jar` (see "PC" below).

## Build
Needs JDK 17 (`JAVA_HOME=/home/jason/jdk-17`) and the Android SDK (`local.properties`).

```
./gradlew testDebugUnitTest            # all JVM tests (physics, match, AI, controls, render)
GR_PREVIEW=1 ./gradlew testDebugUnitTest --tests '*RendererTest*'   # refresh previews/latest.png
./gradlew assembleDebug                # app/build/outputs/apk/debug/app-debug.apk
```

How to play: docs/HOW_TO_PLAY.md. See ROADMAP.md (status), GAME_DESIGN.md (rules), art/ART_BIBLE.md (look).

## PC (Windows and Linux)

The `desktop` module builds the same game for PCs: it compiles the Android app's game code and renderer
unchanged against a small Java2D stand-in for the drawing calls (`desktop/src/main/kotlin/android/**`).

- **Play:** Windows: unzip `starship-salamis-<version>-windows-x64.zip` and double-click `Starship Salamis.bat`
  (a Java runtime is inside). Linux: unpack `starship-salamis-<version>-linux-x64.tar.gz` and run
  `StarshipSalamis/bin/StarshipSalamis`. Any OS with Java 17+: `java -jar starship-salamis-<version>-desktop.jar`.
- **Keys** (change them with **F1**): A/D or arrows turn, W or Up thrusts, hold Space (or J) to fly the fuse
  shell and let go to blow it up, E (or K) special, Esc or P pause. Menus: Enter flies / launches, left/right
  pick the CPU skill or a ship, R changes the arena, M toggles sound. **F11** or Alt+Enter: full screen.
  The window can be resized to any size.
- **Gamepad** (Xbox layout; XInput on Windows, `/dev/input/js*` on Linux): left stick or D-pad turns, A or the
  right trigger thrusts, hold X or the right bumper for the fuse shell, B or the left bumper is the special,
  Start pauses. A confirms on menus.
- **Mouse / touch screen:** click the menus; F1 can show the phone's on-screen buttons.
- Settings: `%APPDATA%\StarshipSalamis` on Windows, `~/.config/starship-salamis` on Linux.
- **Build:** `./gradlew :desktop:test :desktop:fatJar :desktop:linuxImage :desktop:windowsZip` (outputs in
  `desktop/build/dist/`; the Windows zip downloads the Temurin 17 JRE for Windows once). Launch check without
  a screen: `xvfb-run java -jar desktop/build/dist/starship-salamis-*-desktop.jar --smoke shot.png`.


## XPS memory guard (CEO 8b84ef43, 2026-12-24)
Run every Gradle job or Godot export through `~/.local/bin/xps-heavy <command>` (shared `flock` on `/tmp/xps-heavy-build.lock` with Sled Summit), so only one heavy build runs at a time on the 8 GB XPS. No emulator on the XPS.
