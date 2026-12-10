# Changelog

All notable changes to Android Desktop Companion will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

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
