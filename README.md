<p align="center">
  <img src="assets/banner.svg" alt="PORTHOLE — Android Desktop Companion" width="100%"/>
</p>

<p align="center">
  Turn your Android phone or tablet into a second screen, system monitor,<br/>
  touchpad, keyboard, and customizable control deck — open source, no cloud required.
</p>

[![CI Rust](https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-rust.yml/badge.svg)](https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-rust.yml)
[![CI Android](https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-android.yml/badge.svg)](https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-android.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-teal.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Windows%20%7C%20Linux%20%7C%20macOS-blue)](#platform-support)

---

## Features

| Mode | Description |
|------|-------------|
| **Display** | Extend / Mirror; USB or Wi-Fi; pen and multitouch; H.264 → H.265/AV1 |
| **System Health** | CPU, GPU, RAM, disk, temperature, fan, battery, network, processes |
| **Remote Input** | Touchpad, scroll, drag, keyboard, Bluetooth HID |
| **Control Deck** | Media, mic, shortcuts, macros, OBS, per-app audio, output switcher |
| **Developer** | AI coding sessions, GitHub CI status, token usage dashboard |
| **Automation** | Webhook, MQTT, Home Assistant, local rule engine |

**124+ widgets · 30+ templates · 15+ languages · No cloud · No account**

---

## Architecture

```
┌─────────────────────────────────────────────────────┐
│                Desktop Agent (Rust + Tauri)          │
│  ┌──────────┐  ┌──────────┐  ┌───────────────────┐  │
│  │ Display  │  │  Input   │  │  System Health    │  │
│  │ Engine   │  │ Handler  │  │  Monitor          │  │
│  └──────────┘  └──────────┘  └───────────────────┘  │
│  ┌──────────┐  ┌──────────┐  ┌───────────────────┐  │
│  │  Media   │  │Automation│  │  Dashboard API    │  │
│  │ Control  │  │  Engine  │  │  (WebSocket)      │  │
│  └──────────┘  └──────────┘  └───────────────────┘  │
│          Transport Layer  (USB / Wi-Fi / BT)         │
└─────────────────────────────────────────────────────┘
                    │  Encrypted (TLS 1.3)
┌─────────────────────────────────────────────────────┐
│            Android Client (Kotlin + Compose)         │
│  ┌──────────┐  ┌──────────┐  ┌───────────────────┐  │
│  │ Display  │  │  Input   │  │  Dashboard        │  │
│  │ Renderer │  │ Capture  │  │  Builder          │  │
│  │(SurfaceV)│  │          │  │  (drag & drop)    │  │
│  └──────────┘  └──────────┘  └───────────────────┘  │
└─────────────────────────────────────────────────────┘
```

## Connection Options

```
Android ──USB──────► Desktop Agent   (≤ 40 ms latency @ 1080p60)
Android ──Wi-Fi────► Desktop Agent   (≤ 70 ms, TLS 1.3, mDNS / QR pairing)
Android ──Bluetooth► Desktop Agent   (HID input only, Android 9+)
```

---

## Quick Start

### Requirements

| Tool | Version |
|------|---------|
| Rust | 1.85+ (Edition 2024) |
| Android Studio | Ladybug+ |
| JDK | 17 LTS |
| Node.js | 24 LTS |
| Tauri CLI | 2.x |

### Build & Run

```bash
# Install Tauri CLI
cargo install tauri-cli

# Android debug APK
cd apps/android
./gradlew assembleDebug

# Desktop agent (dev mode)
cd apps/desktop
npm install
cargo tauri dev

# Dashboard editor
cd apps/dashboard-editor
npm install
npm run dev
```

---

## Repository Layout

```
PORTHOLE/
├── apps/
│   ├── desktop/           # Tauri 2.x desktop agent (Rust + React/TS)
│   ├── android/           # Kotlin + Compose Android client (min API 23)
│   └── dashboard-editor/  # Drag-and-drop dashboard builder (React/TS)
├── crates/
│   ├── agent-core         # Orchestration, state machine, plugin API
│   ├── protocol           # Protobuf v3 message definitions
│   ├── transport          # USB (ADB reverse), Wi-Fi (QUIC/TLS), Bluetooth HID
│   ├── security           # TLS 1.3, pairing, OS secrets vault
│   ├── display            # GPU capture → H.264/H.265 encode → stream
│   ├── input              # Touchpad, multitouch, pen, keyboard synthesis
│   ├── monitoring         # CPU / GPU / RAM / disk / fan / network (sysinfo)
│   ├── media              # GSMTC, CoreAudio, MPRIS adapters
│   ├── automation         # Webhook, MQTT, Home Assistant, rule engine
│   └── platform           # OS adapters (Windows / Linux / macOS)
├── native/windows/        # C++20 — IddCx virtual display driver, DXGI capture
├── widgets/               # Widget JSON definitions
├── templates/             # Dashboard template JSON
├── locales/               # i18n (en, tr, de, …)
├── assets/icons/          # SVG icon set (teal / navy theme)
└── docs/adr/              # Architecture Decision Records
```

---

## Platform Support

| Feature | Windows | Linux | macOS |
|---------|---------|-------|-------|
| Extend Display | ✅ MVP | 🔬 R&D | 🔬 R&D |
| Mirror | ✅ MVP | 🔬 R&D | 🔬 R&D |
| Dashboard | ✅ | ✅ | ✅ |
| Remote Input | ✅ | ✅ | ✅ |
| Bluetooth HID | ✅ | ✅ | ✅ |
| Media Control | ✅ | ✅ | ✅ |

---

## Roadmap

| Version | Week | Milestone |
|---------|------|-----------|
| v0.1.0 PoC | 4 | Agent + Android skeleton, USB connection |
| v0.2.0 | 8 | USB/Wi-Fi pairing, CPU/RAM widgets |
| v0.3.0 Alpha | 14 | Windows Mirror + Extend, H.264 streaming |
| v0.4.0 | 18 | Touchpad, keyboard, Bluetooth HID, pen |
| v0.5.0 | 24 | Dashboard Builder, 30 widgets, Control Deck |
| v0.9.0 Beta | 30 | Security, performance, platform compatibility |
| **v1.0.0 Stable** | **32** | **Windows Display + multiplatform Dashboard** |
| v2.0 | Post | 124+ widgets, 30+ templates, AI, MQTT, Home Assistant |

---

## References

- [DisplayMaster](https://github.com/Tidesx3/DisplayMaster) — Windows virtual display driver (C++20 / WinUI)
- [PhoneBox](https://github.com/ersinkoc/phonebox) — .NET/Android control panel

---

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md). Branch strategy: `main`, `feature/*`, `fix/*`, `release/*`, `hotfix/*`. All PRs require CI + security scan. Driver and protocol changes are subject to additional review (see [CODEOWNERS](.github/CODEOWNERS)).

## License

[MIT](LICENSE) © 2026 Januam
