# Motorcycle

Android app that raises and lowers **phone media volume** from GPS speed, draws a live **MapLibre** trail, tracks ride statistics, and keeps Honda Dio 125 / Smart 125 Care reminders.

It does not play its own music — it controls whatever is already playing (Spotify, YouTube Music, etc.), including over Bluetooth helmet speakers.

## Tabs

- **Volume** — pinned Start/Stop, glanceable speed + volume HUD, Pause Auto, Sun/Night, settings
- **Map** — live trail (green = braking, red = accelerating), compact speed + distance, follow-me
- **Stats** — distance, times, speeds, weekly/monthly km, ride history
- **Care** — Dio CVT service items, 1-tap Serviced now, odometer, due badge

Swipe between tabs when parked. Tab swipe locks while a ride is running or while Map is open. Use the bottom bar to change tabs.

## Features

- Fixed-size **Start / Stop** in the lower thumb zone, with dark STOP text on red
- Screen stays on while a ride is running
- Manual volume hold (about 25 s) plus a large **Pause Auto** button
- Optional restore of pre-ride volume on Stop
- MEMS boost capped at your max volume, with sit-still calibration
- High-contrast night UI and a **Sun mode** with brighter secondary text and light map tiles
- Background GPS with a persistent notification (+ Stop action)
- Resume an in-progress ride after a sticky service restart
- GPS waiting / weak / OK status
- Care items for a belt-drive scooter (engine oil, gear oil, CVT belt, filters, brakes, tires, battery)
- Quick Settings tile for Start / Stop
- POCO / HyperOS autostart and battery checklist

### Defaults

| Setting | Default |
|---|---|
| Min volume | 35% |
| Max volume | 85% |
| Min speed | 15 km/h |
| Max speed | 60 km/h |
| Stop delay (volume) | 5 s |
| Smoothing | 45% |
| GPS interval | 1 s |
| Stop speed (stats) | 5 km/h |
| Min stop duration | 4 s |

When you tap **Stop**, volume stays where the curve ended unless **Restore volume on Stop** is on. The last trail and finished stats stay on Map / Stats until the next Start.

## Install on your phone

**USB:** enable Developer options → USB debugging (+ Install via USB on Xiaomi/POCO), plug in, run `install.bat`.

**No cable:** copy the APK to the phone and open it.

Then grant **precise location**, **location all the time**, **notifications**, and **unrestricted battery**. On POCO / HyperOS also enable **Autostart** and lock the app in Recents. Start music, tap **START**.

## Open / build

1. Install [Android Studio](https://developer.android.com/studio).
2. Open this repository.
3. Use **JDK 17**.
4. Run the `app` configuration.

```bash
./gradlew :app:assembleRelease
```

Signed release APKs use the committed test keystore `app/release-test.keystore` so reinstalls update the same app id (`com.ridevolume.app`). Release APKs are **arm64-v8a only**, with R8 minify and resource shrinking enabled. Bump `versionCode` each release and copy the APK to `/opt/cursor/artifacts/Motorcycle-<versionName>.apk`.

## Project layout

```
app/src/main/java/com/ridevolume/app/
  audio/          Media volume helper
  data/           Settings, prefs, ride history, Care
  engine/         Volume mapping + ride track / stats
  service/        GPS foreground service + QS tile
  ui/             Volume, Map, Stats, Care, Settings
```

## Notes

- Map tiles need internet (OpenFreeMap dark style at night, liberty/light in Sun mode).
- Speed/trail come from GPS. Indoors they may stay near 0 until a fix arrives.
- Volume changes use `STREAM_MUSIC`.
- Ride GPS traces are excluded from Android backup.
