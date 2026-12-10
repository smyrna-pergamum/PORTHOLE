<p align="center">
  <img src="assets/banner.svg" alt="PORTHOLE — Android Desktop Companion" width="100%"/>
</p>

<p align="center">
  Turn your Android phone or tablet into a second screen, system monitor,<br/>
  touchpad, keyboard, and customizable control deck.
</p>

<p align="center">
  <a href="https://github.com/smyrna-pergamum/PORTHOLE/releases/latest">
    <img src="https://img.shields.io/github/v/release/smyrna-pergamum/PORTHOLE?color=4fc3a1&label=Release" alt="Latest Release"/>
  </a>
  <a href="https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-rust.yml">
    <img src="https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-rust.yml/badge.svg" alt="CI Rust"/>
  </a>
  <a href="https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-android.yml">
    <img src="https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-android.yml/badge.svg" alt="CI Android"/>
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-teal.svg" alt="License: MIT"/>
  </a>
  <a href="#platform-support">
    <img src="https://img.shields.io/badge/platform-Windows%20%7C%20Linux%20%7C%20macOS-blue" alt="Platform"/>
  </a>
</p>

---

## Screenshots

<p align="center">
  <img src="assets/screenshots/home.svg" width="30%" alt="Home — Mode picker"/>
  &nbsp;&nbsp;
  <img src="assets/screenshots/system-health.svg" width="30%" alt="System Health"/>
  &nbsp;&nbsp;
  <img src="assets/screenshots/control-deck.svg" width="30%" alt="Control Deck"/>
</p>
<p align="center">
  <sub>Home &nbsp;·&nbsp; System Health &nbsp;·&nbsp; Control Deck</sub>
</p>

---

## Download

| Platform | File | Notes |
|----------|------|-------|
| Windows | `PORTHOLE_x64_en-US.msi` | MSI installer, recommended |
| Windows | `PORTHOLE_x64-setup.exe` | NSIS portable installer |
| Android | `app-release.apk` | Sideload (API 23+, Android 6+) |

**[→ Latest Release](https://github.com/smyrna-pergamum/PORTHOLE/releases/latest)**

**Android sideload:**
```bash
adb install app-release.apk
```

> **Note:** *Extend* and *Second screen only* need a second display on the PC — a monitor or a virtual display (IddCx) driver. Without one the agent warns and streams the main screen.

---

## Features

| Screen | What it does |
|--------|--------------|
| **Home** | Animated status, **QR pairing with the camera**, menus, settings (pointer speed, haptics, keep screen on, auto-reconnect, forget pairing) |
| **Display** | Win+P modes — *PC screen only · Duplicate · Extend · Second screen only* — with the chosen screen streamed live (JPEG) and touch-to-click, long-press right click, drag |
| **System Health** | CPU, RAM, disk, I/O, network, swap and top processes; **close (kill) a process** after confirmation |
| **Remote Input** | Touchpad with scroll strip and left / middle / right click, and a **Windows-style on-screen keyboard** (F-keys, sticky Shift/Ctrl/Alt/Win, Caps Lock, arrows, Home/End/PgUp/PgDn) plus a Unicode text sender |
| **Control Deck** | Play/Pause, Next, master volume, screen brightness, mute on/off, screenshot, lock PC, calculator open/close, Start menu, Alt+Tab, keyboard backlight* |

\* Windows has no vendor-neutral keyboard-backlight API; the phone explains this instead of failing silently.

## PC agent

The desktop app is only the **agent**: one window with the connection choice
(**Wi-Fi · USB · Bluetooth**), the pairing QR code and the connected phones.
Minimising or closing it hides it to the **system tray**; *Çıkış* in the tray menu quits.

```
Phone ── QR scan ──► porthole://pair?t=wifi|usb|bluetooth&host=…&port=7437&token=…
Phone ══ WebSocket ws://host:7437/ws?token=… ══► Agent  (JSON events + JPEG frames)
```

| Link | How it works |
|------|--------------|
| **Wi-Fi** | Phone and PC on the same network; the QR carries the PC's LAN IP |
| **USB** | The agent runs `adb reverse tcp:7437 tcp:7437`; needs USB debugging and Android platform-tools |
| **Bluetooth** | RFCOMM server with an SDP record on the PC; the phone bridges it to the same WebSocket. Pair the devices when Windows/Android asks. Slower, so Display streaming is best over Wi-Fi/USB |

Every connection needs the secret token from the QR code; *Eşleşmeyi sıfırla* issues a new one.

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

| Version | Milestone |
|---------|-----------|
| ✅ **v0.1.0** | Agent + Android skeleton, USB connection, CI/CD pipeline |
| ✅ **v0.2.0** | USB/Wi-Fi pairing, CPU/RAM widgets |
| ✅ **v0.3.0 Alpha** | Windows Mirror + Extend, H.264 streaming |
| ✅ **v0.4.0** | Touchpad, keyboard, Bluetooth HID, pen |
| ✅ **v0.5.0** | Dashboard Builder, 30 widgets, Control Deck |
| ✅ **v0.9.0 Beta** | Security, performance, platform compatibility |
| ✅ **v1.0.0 Stable** | Windows Display + multiplatform Dashboard |
| v2.0 | 124+ widgets, 30+ templates, AI, MQTT, Home Assistant |

---

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md). Branch strategy: `main`, `feature/*`, `fix/*`, `release/*`, `hotfix/*`. All PRs require CI + security scan. Driver and protocol changes are subject to additional review (see [CODEOWNERS](.github/CODEOWNERS)).

## License

[MIT](LICENSE) © 2026 davidsakbulut
