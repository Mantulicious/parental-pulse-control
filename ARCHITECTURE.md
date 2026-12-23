# Parental Pulse Control — Architecture

**Status:** Scope locked; implementation pending  
**Target:** Android educational proof of concept (PoC)  
**Distribution:** Signed APK, direct installation  
**Project budget:** RM300

## 1. Purpose and scope

Demonstrate live heart rate monitoring from a customer-provided Bluetooth heart rate sensor, early threshold warnings, and scheduled medication reminders at an internal innovation exhibition. All functionality operates locally without internet access.

This is an educational demonstration, not a medical device or a clinically validated child monitoring system. Use simulated readings or consenting adult demonstration data; do not rely on the application for medical decisions or emergency monitoring.

### In scope

- Android only; one supported BLE heart rate sensor (customer-provided Magene device).
- Display current BPM and Bluetooth connection status.
- Continue monitoring when the UI is minimised or the phone is locked, using an Android foreground service during an explicitly started monitoring session.
- Configurable demonstration maximum BPM and warning margin of 20 or 30 BPM; local warning notification and audible alert subject to system settings.
- Create, edit, delete, enable and disable medication reminders; daily or one-time schedules, with up to 6 times a day.
- Scheduled medication notifications when the UI is not open or the phone is locked, subject to Android restrictions.
- Offline operation, local persistence, clearly labelled demo mode and signed APK delivery.
- Final physical sensor testing after customer hardware arrives.

### Out of scope

- iOS, web/PWA distribution, Play Store publishing, backend, cloud services, remote monitoring, authentication, user profiles, historical heart rate records, analytics, custom hardware or firmware, clinical validation, guaranteed alarm delivery, and ongoing maintenance.
- Automatic restart of monitoring after force-stop or reboot; uninterrupted operation under all battery-management policies; monitoring without an active BLE connection.

## 2. Technology stack

| Layer | Technology |
| --- | --- |
| UI | Ionic Vue, Vue 3, Ionicons, Ionic CSS variables |
| Language | TypeScript; Kotlin for native monitoring |
| Navigation | Vue Router / Ionic Vue Router |
| State | Vue Composition API; shared composables |
| Native runtime | Capacitor |
| BLE prototyping | `@capacitor-community/bluetooth-le` |
| Background BLE | Native Android foreground service using BluetoothGatt; exposed via a custom Capacitor plugin |
| Medication notifications | `@capacitor/local-notifications` |
| Persistent settings and reminders | `@capacitor/preferences` |
| Build | Vite, pnpm, Android Studio, Gradle, JDK |
| Version control | Git |
| Database / backend / hosting | None |

Select mutually compatible stable dependency versions during setup and commit the lockfile. Use the JDK and Android SDK versions required by the chosen Capacitor release. No paid infrastructure is expected, assuming existing development equipment and customer-provided hardware.

## 3. Architecture overview

```mermaid
flowchart TD
    Sensor[Magene BLE sensor] --> Native[Android foreground monitoring service]
    Demo[Simulated BPM source] --> Native
    Native --> Engine[Threshold evaluation]
    Engine --> Warning[Android warning notification]
    Native <--> Bridge[Custom Capacitor plugin]
    Bridge <--> State[Vue shared state]
    State --> Home[Home dashboard]
    Settings[Settings screen] --> Bridge
    Settings --> Prefs[Capacitor Preferences]
    Reminders[Reminders screen] --> Prefs
    Reminders --> Local[Capacitor Local Notifications]
    Local --> OS[Android scheduled notifications]
```

The native service owns the active BLE connection, measurement parsing and warning evaluation. Vue displays snapshots and events; monitoring must not depend on WebView timers or JavaScript execution while locked. The community BLE plugin may be used for initial compatibility experiments, but must not maintain a competing connection during native monitoring. Remove it from the final build if redundant.

Medication reminders are independent of monitoring. Android schedules them through Local Notifications; no continuous service is needed for reminders.

## 4. UI and navigation

Three bottom tabs:

| Screen | Responsibilities |
| --- | --- |
| Home | Current BPM, connection status, start/stop monitoring, warning state, next enabled reminder, demo indicator |
| Reminders | List reminders; add, edit, delete, enable/disable; choose time and recurrence |
| Settings | Scan/select sensor, configure demo maximum BPM and margin, select demo mode, show monitoring limitations |

Show unavailable/stale readings as unavailable rather than zero or the last reading as if current. Display permission and connection errors clearly. Keep UI basic and presentable; no custom design system. Dark theme (Ionic dark palette with a few colour overrides). Home shows our own SVG heart that beats at the live rate and takes the warning colour, and a trend line of the last 60 readings, kept in memory only, with dashed lines at the warning and maximum limits. It is a heart rate trend, not an ECG; no HRV, stress or other derived scores.

## 5. Heart rate monitoring

### BLE protocol

Expected standard Bluetooth Heart Rate Service UUID `0000180d-0000-1000-8000-00805f9b34fb` and Heart Rate Measurement characteristic UUID `00002a37-0000-1000-8000-00805f9b34fb`. Confirm on the actual Magene device; compatibility is not yet verified.

Scan, select, connect, discover services, enable characteristic notifications (including CCCD subscription where required), parse measurements and emit status changes. Parse bit 0 of the flags byte: 0 = unsigned 8-bit BPM; 1 = unsigned 16-bit little-endian BPM. Reject truncated packets. On disconnect, mark data unavailable, stop threshold evaluation and allow reconnect. Do not silently switch to simulated data.

### Native monitoring lifecycle

Start the service from a visible activity after permission checks and an explicit user action. Declare the `connectedDevice` foreground service type and required permissions for the target SDK. Promote promptly to foreground with an ongoing notification and a stop action. Keep BLE ownership and threshold processing in Kotlin; expose a minimal Capacitor bridge:

- `startMonitoring(config)` / `stopMonitoring()`
- `scanDevices()` / `stopScan()` (or equivalent native selection flow)
- `getStatus()` / `updateConfig(config)`
- Events: `heartRate`, `connectionState`, `warning`, `monitoringError`

On UI resume, query a fresh service snapshot rather than assuming prior reactive state is valid. Stop scanning, close GATT, release resources and remove the ongoing notification when monitoring stops. Do not promise service survival after task removal, process termination or OEM battery restrictions; test and document actual behaviour.

### Warning logic

`warningBpm = maxBpm - warningMargin`

Use explicitly configured demonstration values. Settings may suggest a maximum from a child's age (1 to 17) as `208 - 0.7 * age`; it is an editable estimate, not a safety limit. Settings requires the age (1 to 17) to save thresholds and stores it on the device only. The formula has not been validated for children under 7; the prototype suggests it for them without a separate note. Example: max 180 BPM and margin 30 BPM yields a warning at 150 BPM. Validate positive integer values and ensure margin is 20 or 30 and below max BPM.

States: below warning, warning reached, maximum reached, unavailable. Notify on entry into a warning state, and every time the rate climbs to the maximum again (even after a small dip); suppress repeated notifications for every packet. Re-arm the early warning after returning below the warning threshold (a small configurable/internal hysteresis may be used to avoid chatter). Reset stale state on disconnection. Native Android notification channels control sound and visibility; do not bypass Do Not Disturb or promise full-screen alarms.

## 6. Medication reminders

Store reminder metadata locally and use stable integer notification IDs. Schedule one-time reminders for a future local date/time or daily reminders at a selected local time. On edit, cancel the old schedule and schedule the new one; on disable/delete, cancel the pending notification. Handle failures visibly and reconcile stored enabled reminders against pending notifications on app launch. Test timezone/time changes and reboot behaviour where feasible; do not guarantee exact timing or delivery after force-stop.

Request notification permission and check exact-alarm capability where relevant. If exact scheduling is unavailable, explain that timing may be approximate or guide the user to the applicable Android setting. No backend or push notification provider is needed.

## 7. Local data model

Capacitor Preferences is native key-value storage, not a relational database. Serialize small objects/arrays as JSON. Do not store real patient details or historical readings.

| Key | Example structure |
| --- | --- |
| `reminders` | Array of `{ id, title, times, date?, repeat, enabled }` |
| `alarm_settings` | `{ maxBpm: 180, warningMargin: 30, age? }` |
| `device_settings` | `{ lastDeviceId: null, demoMode: true }` |

`times` holds 1 to 6 local `HH:mm` values, one notification each; `date` is required for one-time reminders; `repeat` is `once` or `daily`. Example BPM values are demonstration-only. Keep current BPM and connection state in memory. Validate parsed preferences and handle missing/corrupt values. The native service receives validated configuration through the bridge; it owns runtime monitoring state. No authentication or secrets are stored.

## 8. Suggested directory structure

```text
parental-pulse-control/
├── android/
│   └── app/src/main/java/<app-package>/
│       ├── MainActivity.kt or MainActivity.java
│       └── monitoring/
│           ├── HeartRatePlugin.kt
│           ├── HeartRateService.kt
│           ├── BleHeartRateSource.kt
│           ├── MockHeartRateSource.kt
│           └── WarningEngine.kt
├── src/
│   ├── views/
│   │   ├── HomePage.vue
│   │   ├── RemindersPage.vue
│   │   └── SettingsPage.vue
│   ├── components/
│   ├── composables/
│   │   ├── useHeartRate.ts
│   │   └── useReminders.ts
│   ├── services/
│   │   ├── monitoring.ts
│   │   ├── notifications.ts
│   │   └── preferences.ts
│   ├── types/
│   ├── router/
│   ├── theme/variables.css
│   ├── App.vue
│   └── main.ts
├── capacitor.config.ts
├── vite.config.ts
├── package.json
└── pnpm-lock.yaml
```

The exact native package path depends on the chosen application ID. Keep modules small; avoid Pinia, additional database libraries and unnecessary abstraction.

## 9. Android permissions and constraints

- Android 12+: request `BLUETOOTH_SCAN` and `BLUETOOTH_CONNECT` as applicable; older versions may require location permission for scanning.
- Android 13+: request `POST_NOTIFICATIONS` for visible warnings and reminders.
- Declare `FOREGROUND_SERVICE` and, for applicable Android versions/target SDKs, `FOREGROUND_SERVICE_CONNECTED_DEVICE` and service type `connectedDevice`.
- Check exact-alarm access when required by the chosen scheduling implementation and Android version. Do not assume permission is granted.
- Test notification channels, sound, lock-screen visibility, battery saver and Bluetooth disconnection. Respect user settings.
- No internet dependency; do not add cloud SDKs. No remote notification delivery.

## 10. Implementation order

1. Scaffold Ionic Vue + Capacitor, build and install an initial APK on a physical Android phone.
2. Validate native foreground service and locked-screen warning behaviour with simulated readings early, before UI polish.
3. Build dashboard, settings, demo source and threshold logic.
4. Implement reminder CRUD, persistence and local scheduling; test locked-screen delivery.
5. Test BLE scanning, connection and characteristic notifications using a second BLE-capable device configured as a standard Heart Rate peripheral. Test 8-bit and 16-bit payloads, disconnection and invalid packets.
6. Produce a demo APK; retain clearly labelled demo mode for the exhibition.
7. When customer hardware arrives, verify actual GATT compatibility, test live readings and locked-screen monitoring, resolve agreed-scope issues and build the final signed APK.

Target one week of spare-time development at 1–2 hours/day, excluding hardware waiting time. Native background integration is the largest risk; the target is not a guaranteed estimate. Reassess feasibility before committing extra unpaid work if hardware or Android behaviour requires substantial changes.

## 11. Acceptance criteria

| ID | Test | Expected result |
| --- | --- | --- |
| AC-01 | Install signed APK on agreed Android test phone | App opens without internet or account |
| AC-02 | Connect supported sensor | Current BPM and connected status displayed |
| AC-03 | Lock phone during active monitoring and cross demo threshold | Warning notification appears under agreed permissions/settings |
| AC-04 | Remain above threshold | No notification spam; escalation may trigger a separate alert |
| AC-05 | Disconnect sensor | Reading marked unavailable; no stale threshold evaluation |
| AC-06 | Create enabled reminder, lock phone and wait | Scheduled notification appears subject to Android scheduling restrictions |
| AC-07 | Edit, disable or delete reminder | Old notification cancelled; new schedule reflects saved state |
| AC-08 | Close/reopen app | Reminders and settings persist; UI restores actual monitoring status |
| AC-09 | Enable demo mode | Clearly labelled simulated readings demonstrate warnings without hardware |
| AC-10 | Stop monitoring | BLE connection and foreground service released |
| AC-11 | Disable internet while keeping Bluetooth enabled | Monitoring and reminders continue locally |

Test with a simulator before the sensor arrives; AC-02 and final real-device AC-03 cannot be signed off until actual hardware testing. Record Android version, phone model, permissions and any observed restrictions. Force-stop, reboot and aggressive OEM process termination are limitations, not guaranteed monitoring scenarios.

## 12. Build and handover

Typical build workflow after project setup:

```bash
pnpm install
pnpm build
pnpm exec cap sync android
pnpm exec cap open android
```

Generate a signed APK using Android Studio. Retain the signing key securely outside the repository; use the same application ID and signing key for updates. Deliver the APK and brief installation/demo instructions. Document permissions, sensor connection, start/stop monitoring, reminder scheduling and known limitations. No hosting or app store deployment is required.

## 13. References

- [Ionic Vue](https://ionicframework.com/docs/vue/overview)
- [Capacitor](https://capacitorjs.com/docs)
- [Capacitor Preferences](https://capacitorjs.com/docs/apis/preferences)
- [Capacitor Local Notifications](https://capacitorjs.com/docs/apis/local-notifications)
- [Capacitor Community Bluetooth LE](https://github.com/capacitor-community/bluetooth-le)
- [Android foreground services](https://developer.android.com/develop/background-work/services/fgs)
- [Android BLE overview](https://developer.android.com/develop/connectivity/bluetooth/ble/ble-overview)

Implementation-specific API signatures and permission requirements must be checked against the selected dependency versions and target Android SDK.
