# Changelog

All notable changes to PORTHOLE will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.2.0] - 2026-12-11

### Added
- **Camera streaming**: Phone camera → PC as a live JPEG stream (~10 fps) via the existing
  transport; binary framing with prefix byte `0x02`
- **Microphone bridge**: Phone mic (PCM 16-bit 44100 Hz) streamed to PC (`0x04`); toggle
  on/off independently from the camera
- **Speaker bridge**: PC audio played back on phone (`0x03`); `SpeakerPlayer` with
  `AudioTrack` stream mode
- **Camera screen**: New CAMERA tab in bottom nav with start/stop and mic toggle
- Protocol events: `CameraStart/Stop`, `MicStart/Stop`, `SpeakerStart/Stop`
- `WsTransport.sendBinary(prefix, data)` for binary frame emission

### Fixed
- **Cursor flicker on PC** during Display stream: removed `CAPTUREBLT` from `BitBlt` call
  in `gdi.rs`; DWM was momentarily hiding the hardware cursor during capture

## [1.1.0] - 2026-12-10

### Changed
- PC app is now only the agent: QR code + connection status, Wi-Fi / USB / Bluetooth choice,
  hides to the system tray when minimised or closed; styled like the Android app
- Android Home holds the menus and general settings; pairing is done by scanning the PC's QR code
- Connections require the pairing token from the QR code (`401` otherwise)
- New animated app icon (brass porthole + radar sweep) for Android (adaptive, themed, animated
  splash on Android 12+) and Windows (installer, tray, window)

### Added
- Bluetooth transport: RFCOMM/SDP bridge on the PC, loopback bridge on Android
- Display: Win+P topology (PC only / duplicate / extend / second screen only) and live
  JPEG stream with touch control
- System Health: close a process from the phone (system processes are protected)
- Remote Input: Windows-style on-screen keyboard with sticky modifiers; middle click
- Control Deck: master volume and brightness sliders backed by the PC, mute toggle, lock
  (LockWorkStation), calculator toggle, Start menu, Alt+Tab, screenshot (Win+PrtScn)

- Several phones at once: per-device `adb reverse` for USB, the first phone to start Display
  owns the Win+P mode (others mirror it), device list shows each phone's link and role

### Removed
- Developer and Automation screens, GitHub CI widget, mDNS host picker

## [1.0.1] - 2026-12-10

### Fixed
- Android: app crashed on launch — Kotlin package did not match the manifest namespace
- Android: WebSocket reconnect never worked after the first disconnect; stale sockets could overwrite state
- Android: touchpad moved the cursor only a few pixels; deltas now arrive in desktop pixels
- Agent: scroll-down was ignored (negative wheel delta cast to `u32` saturated to 0)
- Agent: mDNS record carried no IP address, so discovered hosts were unreachable
- Agent: `start_agent` rejected the desktop UI's partial config, so the agent never started
- Desktop UI: snapshots were ignored (`type` vs `msg_type`) and the CSP blocked the agent WebSocket
- Build: vendored `protoc`, removed unused `rusqlite` (RUSTSEC-2026-0459), rustfmt/clippy clean
- CI: Linux WebKitGTK libraries, executable `gradlew`, audit `checks: write`, ESLint 9 config,
  removed the non-existent dashboard-editor job, release bundle paths, signed release APK

### Added
- Android UI redesign (navy / teal): connection bar, mode picker, Display, System Health,
  Remote Input, Control Deck, Developer & Automation, mDNS pairing dialog, `porthole://pair` deep link
- Live GitHub Actions status in the Developer screen
- Agent: `type_text` event and Ctrl+C / Ctrl+V / Alt+Tab / Win+D shortcuts
- `cargo run -p agent-core --example headless` to run the agent without the desktop UI

## [Unreleased]

### Added
- Initial project skeleton: Cargo workspace, Android module, dashboard editor
- Transport layer stubs: USB, Wi-Fi, Bluetooth HID
- Protocol definitions (Protobuf v3)
- Security layer: TLS 1.3, pairing flow stubs
- Display engine stubs (Windows: DXGI/WGC capture, H.264 encode)
- System Health monitoring crate (sysinfo-based)
- Remote Input handler stub (touchpad, keyboard, Bluetooth HID)
- Media & Control Deck stub
- Automation engine stub (Webhook, MQTT, Home Assistant)
- Dashboard Editor (React/TypeScript, Vite)
- Android Compose client skeleton
- Multi-language stubs: Turkish, English, German
- 6-mode icon set (SVG)
- GitHub Actions CI for Rust, Android, frontend
- Architecture Decision Records (ADR-001 through ADR-005)

[Unreleased]: https://github.com/smyrna-pergamum/android-desktop-companion/compare/HEAD
