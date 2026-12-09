# WhatsAvail

A local-first Android app for passively discovering nearby Wi-Fi and Bluetooth signals and mapping where the phone observed them.

**Current stage:** Milestone 1 — Android project foundation. The app shell currently includes Map, Nearby, History, and Settings tabs; scanning, persistence, and map rendering are introduced in later milestones.

## Product decisions

- Local-only observations; no account, backend, or automatic upload.
- Wi-Fi scan results with conservative open/secured/unknown classification.
- Bluetooth Low Energy advertisements and discoverable Bluetooth Classic devices, where Android permits.
- OpenStreetMap ecosystem for the map.
- Foreground, user-initiated scanning.
- No joining networks, pairing, connecting, packet capture, or device inspection.

An open Wi-Fi network is not necessarily a public hotspot. Map markers represent where this phone observed a signal, not the exact location of the transmitter.

## Build requirements

- JDK 17
- Gradle 8.13
- Android SDK Platform 36
- Android Build Tools 36.0.0

From the repository root:

```bash
gradle :app:assembleDebug
```

The debug APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

Open the project in Android Studio and allow Gradle sync to complete, or build from the command line with the requirements above.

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
