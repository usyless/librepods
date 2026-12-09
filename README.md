<picture>
  <source media="(prefers-color-scheme: dark)" srcset="./imgs/banner-dark.png" />
  <source media="(prefers-color-scheme: light)" srcset="./imgs/banner.png" />
  <img alt="LibrePods" src="./imgs/banner.png" />
</picture>

# LibrePods (Simplified Android 17+ Fork)

This is a stripped-down, **Android 17+ (`minSdk = 37`, `arm64-v8a`) only** fork of [LibrePods](https://github.com/kavishdevar/librepods) (based on `android/rewrite`) focused strictly on **in-app battery status** and **AirPods settings toggles**.

> **Requirements:** Android 17 (API 37) or newer on an `arm64-v8a` device. Pre-Android 17 compatibility checks, workarounds, and 32-bit/x86 ABIs have been removed.

## What is Included

- **In-app Battery Indicator** — View left, right, and charging case battery levels and charging status directly over Bluetooth (AACP) while the app is open.
- **AirPods Settings Toggles**:
  - Listening Mode (Off, Transparency, Adaptive Audio + strength slider, Noise Cancellation)
  - Off Listening Mode toggle
  - Press & Hold controls (Left / Right)
  - Call Controls
  - Personalized Volume, Conversation Awareness, and Custom EQ
  - Microphone Mode (Automatic / Always Left / Always Right)
  - Sleep Detection & Optimized Battery Charging
  - Hearing Protection (Workspace Use / PPE)
  - Manual Heart Rate Measurement (on supported AirPods; foreground-only, stops automatically on exit)
  - AirPods Accessibility settings (Press Speed, Press & Hold Duration, Noise Cancellation with One AirPod, Tone Volume, Volume Swipe Control & Speed)
  - Rename AirPods & Device Info / Firmware Version

## What Was Removed

- **No background services or notifications** — Zero `Service`s, zero `BroadcastReceiver`s in the manifest, zero Quick Settings tiles, zero home screen widgets, and zero persistent notifications. When you close the app, it closes completely and releases its Bluetooth L2CAP socket.
- **Zero network connections** — No `INTERNET` permission, no Play Billing / Play Review SDKs, no contact links, and no external URLs.
- **Rootless only** — Removed Xposed / LSPosed hooks, `fluoride_hooks`, the `privileged` module, and features that require VendorID spoofing (Hearing Aid, Transparency Customization, Loud Sound Reduction).
- **Minimal permissions** — Only requests `android.permission.BLUETOOTH_CONNECT`. Removed `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`, phone/call permissions, Health Connect permissions, and protected system permissions.
- **No BLE scanning or automatic connection** — Removed `BLEManager`, BLE settings, proximity auto-connect, and disconnect-when-not-wearing automation.
- **No overlays** — Removed Dynamic Island and Proximity Card overlays.
- **No head gestures, background heart rate tracking, or audio recording** — Removed head tracking/gestures, Health Connect / background heart rate logging & alerts, and AAC-ELD microphone recording.
- **Android 17+ only** — Targets `minSdk = 37` (`arm64-v8a` only) and removed pre-Android 17 device compatibility checks/bypass screens (`RootlessSupport`, `NotSupportedPage`), Linux, desktop extras, and non-Android CI workflows.

## Building

APKs are built automatically via GitHub Actions (`.github/workflows/ci-android.yml`) and published to [Releases](https://github.com/usyless/librepods/releases).

## License

GPL-3.0 — see [LICENSE](LICENSE).
