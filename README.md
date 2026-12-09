# WhatsAvail

A local-first Android app for discovering nearby Wi-Fi and Bluetooth signals and mapping where this phone observed them.

**Current stage:** Foreground Wi-Fi and Bluetooth discovery with on-device history. Nearby can request Wi-Fi scans and a bounded Bluetooth scan for BLE advertisements and discoverable Classic devices. Both radio types are saved locally and grouped in History. A recent last-known phone location can be attached to each sighting, and coordinate-bearing sightings are shown as map pins. BLE results include Android's passive connectability flag; Classic discovery is labeled discoverable with connection requirements unknown.

## Product decisions

- Local-only observations; no account, backend, or automatic upload.
- Wi-Fi scan results with conservative open/secured/unknown classification.
- Bluetooth Low Energy advertisements and discoverable Bluetooth Classic devices, where Android permits.
- OpenStreetMap ecosystem for the map, rendered with MapLibre Native.
- Foreground, user-initiated scanning.
- No joining networks, pairing, connecting, packet capture, or device inspection. A connectable BLE advertisement is not proof that a device is open or accessible without pairing/authentication.

An open Wi-Fi network is not necessarily a public hotspot. Map markers represent where this phone observed a signal, not the exact location of the transmitter. Location capture is optional and never blocks saving an observation.

## Wi-Fi scan and local history

- Android's location permission and Location services must be enabled for Wi-Fi scan results on supported Android versions.
- Android controls scan frequency and may throttle requests. WhatsAvail reports when fresh results were not provided instead of presenting cached results as new.
- Scanning is user-initiated and foreground-only. Leaving the app stops the active result session.
- Wi-Fi BSSIDs are transformed immediately with a per-install Android Keystore HMAC key. Raw addresses are not persisted.
- Room stores local sightings and groups repeated observations into a history summary. The History tab includes a confirmation step before clearing saved Wi-Fi sightings.
- The identifier key is local to this installation; reinstalling the app or clearing its Keystore state can break grouping continuity.
- When a recent Android last-known location is available and its timestamp is close to the radio observation time, its coordinates and reported accuracy are stored with that sighting. Old cached Wi-Fi results are deliberately left unmapped rather than assigned a newer phone location.
- Location is read only as part of a user-initiated foreground scan. WhatsAvail does not request continuous updates or track the phone in the background. Observations without a suitable fix are still saved without coordinates.
- The Map tab renders the OpenStreetMap raster basemap and pins coordinate-bearing Wi-Fi/Bluetooth observations. A pin marks the phone's observation location, not the transmitter's exact location.
- BLE connectability comes from the Android scan result and is only a radio advertisement property. Bluetooth Classic discovery indicates discoverability only; connection and authentication requirements remain unknown. WhatsAvail does not test remote access.
- Real radio discovery must be tested on a physical Android device; emulator results are not representative.

## Map tiles and attribution

- MapLibre Native renders the standard OpenStreetMap raster layer.
- The map displays a visible, clickable OpenStreetMap attribution.
- Tile requests use a stable WhatsAvail User-Agent and an HTTP cache; the app does not prefetch or bulk-download tiles.
- The standard OSM tile service is best-effort and subject to its usage policy. A production release may switch to a dedicated OSM-derived tile provider if usage grows.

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
3. BLE and Bluetooth Classic discovery (foreground, with passive BLE connectability labels; device validation pending)
4. Local history and privacy foundations (Wi-Fi and Bluetooth persistence implemented; migration/device tests pending)
5. OpenStreetMap map (MapLibre basemap, optional observation coordinates, and local observation pins implemented; physical-device validation pending)
6. Polish and release checks

See [the architecture document](docs/ARCHITECTURE.md) for implementation boundaries, data model, permissions, and testing strategy.
