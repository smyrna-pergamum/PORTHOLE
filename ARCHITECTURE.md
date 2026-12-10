# Architecture

## Overview

Android Desktop Companion is a mono-repo containing a Rust desktop agent, a Kotlin/Compose Android client, a React/TypeScript dashboard editor, and a C++20 Windows display driver.

## Module Map

```
android-desktop-companion/
├── apps/
│   ├── desktop/          # Tauri 2.x desktop app (Rust + React)
│   ├── android/          # Kotlin + Compose Android client
│   └── dashboard-editor/ # React/TS drag-and-drop dashboard builder
├── crates/
│   ├── agent-core        # Orchestration, plugin API, state machine
│   ├── protocol          # Protobuf v3 message definitions + codegen
│   ├── transport         # USB (ADB reverse), Wi-Fi (QUIC/TLS), Bluetooth HID
│   ├── security          # TLS 1.3, key pairs, pairing, secrets vault
│   ├── display           # GPU capture → H.264/H.265 encode → stream
│   ├── input             # Touchpad, multitouch, pen, keyboard synthesis
│   ├── monitoring        # CPU/GPU/RAM/disk/fan/network via sysinfo
│   ├── media             # GSMTC, CoreAudio, MPRIS adapters
│   ├── automation        # Webhook, MQTT, Home Assistant, rule engine
│   └── platform          # OS-specific adapters (Windows/Linux/macOS)
└── native/windows/       # C++20: IddCx virtual display driver, DXGI capture, MF encoder
```

## Architecture Decision Records

| ADR | Decision |
|-----|----------|
| ADR-001 | Rust core + Kotlin native Android + C++20 Windows graphics |
| ADR-002 | Display, Input, Dashboard operate independently; feature activation per capability |
| ADR-003 | Video and control traffic on separate channels; latency-sensitive transport for video |
| ADR-004 | Local-first by default; opt-in telemetry; minimal permissions |
| ADR-005 | Windows-first MVP; Linux/macOS extended display is separate R&D gate |

## Display Pipeline

```
Physical / Virtual Display
        │
        ▼
GPU Capture (DXGI/WGC on Windows)
        │
        ▼
Hardware Encode (MF/NVENC/AMF/QSV)
        │
        ▼
Encrypted Transport (QUIC + TLS 1.3)
        │
        ▼
Android Decode (MediaCodec)
        │
        ▼
SurfaceView Render
```

## Data Flow: Remote Input

```
Android touch / pen event
        │  (Protobuf, encrypted)
        ▼
transport::recv()
        │
        ▼
input::synthesize()  ──►  SendInput / uinput / Core Graphics
```

## Security Model

All sessions are mutually authenticated. The pairing flow:
1. Desktop shows QR code (session token + public key)
2. Android scans → derives shared secret (ECDH)
3. TLS 1.3 session established with pinned certificates
4. Capabilities negotiated; each function requires explicit grant
