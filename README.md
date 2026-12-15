# Ride Volume

Android app that raises and lowers **phone media volume** from your motorcycle **GPS speed**, draws a live **MapLibre** trail colored by acceleration, and tracks ride statistics.

It does not play its own music — it controls whatever is already playing (Spotify, YouTube Music, etc.), including over Bluetooth helmet speakers.

## Tabs

- **Volume** — big Start/Stop, live speed & volume, settings gear
- **Map** — live trail (green = braking, red = accelerating), follow-me camera
- **Stats** — distance, times, speeds, stop count, peak accel/brake

Swipe between tabs or use the bottom bar.

## Features

- Huge **Start / Stop** button for gloves
- Live **speed (km/h)** and **volume %**
- High-contrast sunlight UI
- Runs in the **background** with a persistent notification (+ Stop action)
- Linear volume curve between your min/max speed
- Live MapLibre map with acceleration-colored trail
- Stop detection (traffic lights / crossroads style pauses)
- Adjustable settings for volume, speed triggers, stops, and trail sensitivity

### Defaults

| Setting | Default |
|---|---|
| Min volume | 40% |
| Max volume | 100% |
| Min speed | 20 km/h |
| Max speed | 100 km/h |
| Stop delay (volume) | 5 s |
| Smoothing | 45% |
| GPS interval | 1 s |
| Stop speed (stats) | 5 km/h |
| Min stop duration | 4 s |

When you tap **Stop**, volume is left where it is. The last trail and finished stats stay on Map / Stats until the next Start.

## Install on your phone

Copies:

- Desktop: `RideVolume.apk`
- Project: `RideVolume.apk`

**USB:** enable Developer options → USB debugging (+ Install via USB on Xiaomi/POCO), plug in, run `install.bat`.

**No cable:** copy the APK to the phone and open it.

Then grant **precise location**, **location all the time**, **notifications**, and **unrestricted battery**. Start music, tap **START**. Swipe to **Map** for the live trail.

## Open / build

1. Install [Android Studio](https://developer.android.com/studio).
2. **File → Open** the `ride-volume` folder.
3. Use **JDK 17** (not Studio’s Java 25) for Gradle — see commented `org.gradle.java.home` in `gradle.properties` on Windows if needed.
4. Run the `app` configuration.

```powershell
.\gradlew.bat :app:assembleRelease
```

```bash
./gradlew :app:assembleRelease
```

Signed release APK (off OneDrive):

- Windows: `%USERPROFILE%\.ridevolume-build\app\outputs\apk\release\app-release.apk`
- Linux/macOS: `~/.ridevolume-build/app/outputs/apk/release/app-release.apk`

Release builds use the committed test keystore `app/release-test.keystore` so reinstalls update the same app id (`com.ridevolume.app`). Release APKs are **arm64-v8a only** (e.g. POCO / modern phones), with R8 minify and resource shrinking enabled — bump `versionCode` each release and copy the APK to `/opt/cursor/artifacts/Motorcycle-<versionName>.apk`.

## Project layout

```
app/src/main/java/com/ridevolume/app/
  audio/          Media volume helper
  data/           Settings + DataStore
  engine/         Volume mapping + ride track / stats
  service/        GPS foreground service
  ui/             Volume, Map, Stats, Settings
```

## Notes

- Map tiles need internet (OpenFreeMap dark style).
- Speed/trail come from GPS. Indoors they may stay near 0.
- Volume changes use `STREAM_MUSIC`.
- Multiplayer / racing is not included yet.
