# WhatsAvail Architecture

**Status:** Initial architecture decision  
**Target:** Native Android application  
**Product mode:** Local-first, foreground discovery, on-device history  
**Map:** OpenStreetMap data rendered with MapLibre Native

## 1. Product definition

WhatsAvail passively observes nearby Wi-Fi access points and Bluetooth devices, records where and when the phone observed them, and presents those observations in a map and list.

The app does not join Wi-Fi networks, authenticate to access points, pair with Bluetooth devices, establish Bluetooth connections, inspect network traffic, or access device contents.

An observation means a signal was visible to the phone at a particular time and place. It does not prove that a network is public, that a device is physically at the pin, or that a signal remains available.

### Locked decisions

- Sharing: local only. No account, server, telemetry backend, or automatic upload.
- Bluetooth: BLE advertisements and Bluetooth Classic discovery, subject to Android/device support.
- Map: OpenStreetMap ecosystem, rendered with MapLibre Native.
- Scanning: user-initiated, foreground-first sessions. No always-on background scanning in v1.
- Storage: Room database on the device.
- UX: map, nearby list, filters, observation details, and local history.

## 2. Technology choices

| Area | Choice | Reason |
|---|---|---|
| Language | Kotlin | Native Android APIs and type safety |
| UI | Jetpack Compose + Material 3 | Modern native, state-driven UI |
| Structure | Single-activity, feature-oriented MVVM | Simple and testable |
| Async/state | Coroutines + Flow | Scanner events and observable database state |
| Persistence | Room | Structured local observations and indexed queries |
| Preferences | DataStore | Scan duration, map defaults, privacy settings |
| Mapping | MapLibre Native Android | Open-source renderer with configurable OSM-compatible sources |
| Location | Android LocationManager initially | Avoid a Google Play Services dependency |
| Dependency injection | Constructor injection initially | Keep the first implementation small |
| Tests | JUnit, coroutine test utilities, Android instrumented tests | Domain and platform verification |

Choose dependency versions when bootstrapping Gradle, based on current stable tooling compatibility. Do not pin speculative versions in this document.

## 3. High-level architecture

Four layers:

1. **Presentation:** Compose screens, navigation, view models, and UI state.
2. **Domain:** observation models, scan-session rules, filters, deduplication, and repository interfaces.
3. **Data:** Room entities/DAOs, repository implementations, identifier hashing, and settings.
4. **Platform:** Android Wi-Fi, BLE, Bluetooth Classic, and location adapters.

The UI never calls Android scanning APIs directly. Platform adapters translate Android callbacks into typed domain events. A scan coordinator owns scanner lifecycles and sends normalized observations to the repository.

### Proposed package layout

    app/src/main/java/<package>/
      MainActivity.kt
      WhatsAvailApp.kt
      core/
        model/
        permissions/
        location/
        database/
        preferences/
        util/
      data/
        local/entity/
        local/dao/
        repository/
      domain/
        model/
        repository/
        usecase/
      scanning/
        ScanCoordinator.kt
        ScanSessionState.kt
        wifi/
          WifiScanner.kt
          AndroidWifiScanner.kt
          WifiObservationMapper.kt
        bluetooth/
          BleScanner.kt
          AndroidBleScanner.kt
          ClassicBluetoothScanner.kt
          BluetoothObservationMapper.kt
      feature/
        map/
        nearby/
        history/
        details/
        settings/
        permissions/
      navigation/
      ui/theme/

Start with one Android app module. Split Gradle modules only when build time or ownership boundaries justify it. Finalize the package name during project bootstrap.

## 4. Scanning design

### 4.1 Wi-Fi

Use Android Wi-Fi scan-result APIs through a dedicated adapter. Capture fields when available:

- SSID (may be blank for hidden networks)
- BSSID transformed immediately into a local keyed identifier
- RSSI in dBm
- Frequency in MHz
- Capabilities/security indicators
- Observation timestamp
- Phone location and accuracy, if available

Classify security conservatively as **Open / unencrypted**, **Secured**, or **Unknown**. Do not label an open network public. Captive portals, authorization requirements, and acceptable-use rules cannot be inferred from scan results.

Android throttles active Wi-Fi scans. Handle rejected/throttled requests, stale results, and passive scan-result updates. Preserve result timestamps and never imply that a failed request produced fresh results. Explain that Android controls scan frequency.

### 4.2 Bluetooth Low Energy

Use BluetoothLeScanner and ScanCallback for BLE advertisements. Capture:

- Advertised local name, when present
- RSSI
- Advertised service UUIDs, where useful
- Device address transformed immediately into a local keyed identifier
- Timestamp and phone location/accuracy

Do not persist raw advertisement payloads or manufacturer data in v1. These can contain persistent or identifying information unrelated to the app's purpose.

BLE advertisements may omit names and stable identifiers. Devices may rotate addresses; do not promise that every sighting can be linked to the same physical device.

### 4.3 Bluetooth Classic

Use Android's discovery broadcast flow to find devices discoverable to the phone. This does not enumerate every nearby Bluetooth device: non-discoverable devices may not appear.

Capture device class, RSSI when supplied, available name, and a locally transformed identifier. Do not pair, bond, connect, interrogate services, or transfer files.

If Android requires BLUETOOTH_CONNECT to read a friendly name on a given OS/device, make that permission optional and explain why it is requested. Scanning must still work without it, with reduced metadata. Never request BLUETOOTH_ADVERTISE.

### 4.4 Scan coordinator

A single ScanCoordinator owns session state and scanner lifecycles.

1. User taps **Scan nearby**.
2. App checks adapter availability and required permissions.
3. App obtains a location fix if permission is granted and a fix is available.
4. Wi-Fi scan is requested; results are accepted only when Android reports completion, with timestamps preserved.
5. BLE scan runs for a bounded interval.
6. Bluetooth Classic discovery runs where supported and permitted.
7. Each observation is normalized, assigned a local identifier, and persisted.
8. UI receives updated session state and observation flows.
9. Scanners stop when the session ends, the app leaves the foreground, or cleanup is required.

Coordinate BLE and Classic scanning rather than starting them indiscriminately together. Use conservative session durations and duty cycles to limit battery use.

Expose partial success: Wi-Fi may work while Bluetooth is unavailable, or vice versa. A failure in one scanner must not crash the other or discard its results.

## 5. Location and map semantics

Location belongs to the **phone's observation**, not to the transmitter.

For each observation, store nullable latitude/longitude, horizontal accuracy in meters, location timestamp, and observation timestamp.

If no suitable location fix is available, preserve the observation without coordinates and show it in the list/history. Do not invent a location or silently substitute a stale fix without showing its age.

Map markers must communicate uncertainty. Multiple observations of one local identifier can be grouped for display, but the UI must not imply transmitter-level GPS accuracy.

Use MapLibre Native with a configurable OSM-compatible style/source. Show visible OpenStreetMap attribution. The standard OSM tile service has a usage policy: cache normally, identify the app appropriately, do not bulk-download tiles, and do not implement offline prefetch against the community tile server. Offline maps require a provider that explicitly permits downloads or a self-hosted source.

## 6. Local data model

The initial database can use two main tables.

### Observation

One row per received sighting:

- id: local UUID
- kind: WIFI, BLE, or BLUETOOTH_CLASSIC
- localIdentifier: keyed app-local identifier used for grouping
- displayName: nullable
- rssiDbm: nullable
- frequencyMhz: nullable (Wi-Fi)
- security: nullable classification (Wi-Fi)
- deviceClass: nullable (Classic Bluetooth)
- serviceUuids: optional bounded list for BLE
- latitude, longitude: nullable
- locationAccuracyMeters: nullable
- observedAt: timestamp
- sourceMetadataVersion: integer for future schema evolution

### KnownSignal

A locally grouped signal summary:

- localIdentifier (primary key)
- kind
- firstSeenAt
- lastSeenAt
- lastDisplayName
- lastRssiDbm
- sightingCount

Keep raw Wi-Fi BSSIDs and Bluetooth addresses out of persistent storage. Derive localIdentifier with a random per-install HMAC key held by Android Keystore. This permits local grouping without exposing raw radio identifiers in the database. Reinstalling or resetting the key may break continuity; document that behavior.

Do not store contacts, user accounts, network credentials, packet contents, raw BLE payloads, or remote-device data. Use Room migrations for schema changes and provide a **Clear local data** action.

## 7. Permissions and privacy

Request permissions only when the user starts the feature that needs them, with a plain-language explanation. Verify the final manifest against the selected target SDK.

- Wi-Fi scan results: ACCESS_FINE_LOCATION, ACCESS_WIFI_STATE, and CHANGE_WIFI_STATE for active scan requests; location services must be enabled for applicable Wi-Fi scan APIs.
- Android 13+ Wi-Fi APIs that require it: declare/request NEARBY_WIFI_DEVICES only where the APIs actually used require it. It does not replace fine location for startScan() / getScanResults().
- Android 12+: BLUETOOTH_SCAN for BLE and Classic discovery.
- Older Android versions: legacy Bluetooth permissions with appropriate SDK limits and location permission as required by that platform version.
- Optional BLUETOOTH_CONNECT only if needed to read additional Classic device metadata.
- Do not request BLUETOOTH_ADVERTISE.
- Do not request background location in v1.

Because WhatsAvail records phone location alongside radio observations, do not use neverForLocation as a blanket Bluetooth permission shortcut. Request location transparently for geotagging and explain the effect of denying it.

All data remains on-device. No analytics SDK, advertising SDK, account system, network upload, or cloud sync in v1. Map tile requests are the only expected routine network activity.

## 8. Main screens

### Map
- OSM map with observation markers
- Wi-Fi / BLE / Classic Bluetooth toggles
- Filters for open Wi-Fi, secured Wi-Fi, signal strength, and recency
- Marker clustering at low zoom levels
- Clear notice that markers are observation locations

### Nearby
- Current scan status and last successful scan time
- List sorted by strongest signal or most recently seen
- Signal strength, type, security, and last-seen labels
- Manual **Scan nearby** action

### Signal details
- Available name and classification
- First seen / last seen / number of sightings
- Signal history summary
- Observation locations and accuracy, where available
- No connect, join, pair, or inspect actions

### History
- Previously observed signals
- Date and type filters
- Clear local history

### Settings
- Scan duration and scan-type toggles
- Map attribution/provider information
- Privacy and permission explanations
- Clear local data

## 9. Reliability and testing

Keep Android framework objects out of domain models. Convert ScanResult, BluetoothDevice, and callback data into plain Kotlin models at the platform boundary.

1. **Unit tests:** security classification, identifier normalization, deduplication, filters, timestamp handling, and map grouping.
2. **Repository/database tests:** inserts, updates, query ordering, migrations, and clear-history behavior.
3. **Device tests:** permission denial/revocation, Wi-Fi disabled, Bluetooth disabled, location disabled, scan throttling, no GPS fix, Classic discovery unsupported, and partial scanner failure.

Use fake scanner implementations for repeatable UI and domain tests. Real radio behavior must be tested on physical Android hardware; emulators cannot reliably represent nearby radio environments.

## 10. Delivery plan

### Milestone 1 — Android project foundation
- Create Kotlin/Compose project and Gradle configuration.
- Establish package structure, theme, navigation, and build task.
- Add README with build/run instructions.
- Verify a debug APK builds.

### Milestone 2 — Wi-Fi discovery
- Add permission rationale and runtime permission flow.
- Implement Wi-Fi scanner adapter and result normalization.
- Show nearby Wi-Fi list with open/secured/unknown classification.
- Surface scan throttling and stale-result states.

### Milestone 3 — Bluetooth discovery
- Implement BLE scanning.
- Implement Classic discovery as a separate adapter.
- Add permission-aware partial availability and device-type filters.

### Milestone 4 — Local history and privacy
- [x] Add Room, keyed local identifiers, and Wi-Fi observation persistence.
- [x] Add last-seen grouping, sighting counts, and a confirmed clear-history action.
- [x] Hash Wi-Fi BSSIDs with a per-install Android Keystore HMAC key before persistence.
- [x] Extend persistence to BLE and Bluetooth Classic observations in a separate Room table.
- [x] Add a non-destructive 1-to-2 Room migration and transactional clear-all behavior.
- [ ] Add instrumented database migration tests and verify on-device that no raw radio addresses or payloads are persisted.
- [ ] Add database instrumentation tests and schema migration coverage.
- [ ] Verify on-device that no raw radio addresses or payloads are persisted.

### Milestone 5 — OSM map
- [x] Integrate MapLibre Native Android with the OpenGL renderer.
- [x] Add the standard OSM raster style, visible clickable attribution, stable app User-Agent, and HTTP tile cache.
- [ ] Capture a fresh phone location when available and store nullable coordinates/accuracy with Wi-Fi and Bluetooth observations.
- [ ] Render observation-location markers, clustering, radio-type filters, and location uncertainty.
- [ ] Verify behavior with missing location and offline connectivity.

The standard OSM tile endpoint is a best-effort community service. Follow its tile policy: identify requests, honor caching, keep attribution visible, and do not bulk-download or prefetch tiles.

### Milestone 6 — Polish and release checks
- Tune battery use and scan duration.
- Verify accessibility, permission-denial UX, and device compatibility.
- Build, test, document, and prepare signed release configuration.

## 11. Explicitly out of scope for v1

- Crowdsourced/shared sightings or any backend
- Continuous background scanning or location tracking
- Wi-Fi connection, password collection, or captive-portal automation
- Bluetooth pairing, connection, service interrogation, or data transfer
- Packet capture, network probing, port scanning, or vulnerability testing
- Device-owner identification or attempts to identify people
- Offline tile downloading from the standard OpenStreetMap tile server

These boundaries keep v1 useful, understandable, privacy-conscious, and achievable.
