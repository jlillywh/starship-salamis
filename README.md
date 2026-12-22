# Starship Salamis

2D space gravity duel: human rockets vs weird alien ships. Android phone target.

## Download
Latest Android test build (debug APK): **[Releases](https://github.com/jlillywh/starship-salamis/releases/latest)**.
On your phone, open the release, tap the `.apk`, allow installs from your browser if asked, then install.

## Build
Needs JDK 17 (`JAVA_HOME=/home/jason/jdk-17`) and the Android SDK (`local.properties`).

```
./gradlew testDebugUnitTest            # all JVM tests (physics, match, AI, controls, render)
GR_PREVIEW=1 ./gradlew testDebugUnitTest --tests '*RendererTest*'   # refresh previews/latest.png
./gradlew assembleDebug                # app/build/outputs/apk/debug/app-debug.apk
```

See ROADMAP.md (status), GAME_DESIGN.md (rules), art/ART_BIBLE.md (look).
