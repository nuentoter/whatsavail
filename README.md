# WhatsAvail

A local-first Android app for discovering nearby Wi-Fi and Bluetooth signals and mapping where this phone observed them.

**Current stage:** Milestone 2 — Wi-Fi discovery. The app includes Map, Nearby, History, and Settings tabs. Nearby can request a foreground Wi-Fi scan and display SSID (when Android provides it), security classification, signal strength, frequency, and observation time.

## Product decisions

- Local-only observations; no account, backend, or automatic upload.
- Wi-Fi scan results with conservative open/secured/unknown classification.
- Bluetooth Low Energy advertisements and discoverable Bluetooth Classic devices, where Android permits.
- OpenStreetMap ecosystem for the map.
- Foreground, user-initiated scanning.
- No joining networks, pairing, connecting, packet capture, or device inspection.

An open Wi-Fi network is not necessarily a public hotspot. Map markers will represent where this phone observed a signal, not the exact location of the transmitter.

## Wi-Fi scan behavior

- Android's location permission and Location services must be enabled for Wi-Fi scan results on supported Android versions.
- Android controls scan frequency and may throttle requests. WhatsAvail reports when fresh results were not provided instead of presenting cached results as new.
- Scanning is user-initiated and foreground-only. Leaving the app stops the active result session.
- Raw access-point addresses are not displayed or persisted.
- Real radio discovery must be tested on a physical Android device; emulator results are not representative.

## Build requirements

- JDK 17
- Gradle 8.13
- Android SDK Platform 36
- Android Build Tools 36.0.0

From the repository root:

```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Project structure

- `:app` — Android application
- `docs/ARCHITECTURE.md` — product and technical architecture

## Milestones

1. Android project foundation
2. Wi-Fi discovery
3. BLE and Bluetooth Classic discovery
4. Local history and privacy
5. OpenStreetMap map
6. Polish and release checks

See [the architecture document](docs/ARCHITECTURE.md) for implementation boundaries, data model, permissions, and testing strategy.
