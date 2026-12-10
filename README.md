# PORTHOLE

> Android telefon ve tabletleri ikinci ekran, sistem monitörü, touchpad, klavye ve kişiselleştirilebilir kontrol paneline dönüştüren açık kaynak platform.

[![CI Rust](https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-rust.yml/badge.svg)](https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-rust.yml)
[![CI Android](https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-android.yml/badge.svg)](https://github.com/smyrna-pergamum/PORTHOLE/actions/workflows/ci-android.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-teal.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Windows%20%7C%20Linux%20%7C%20macOS-blue)](#platform-support)

---

## Özellikler

| Mod | Açıklama |
|-----|----------|
| **Display** | Extend / Mirror; USB veya Wi-Fi; pen ve multitouch; H.264 → H.265/AV1 |
| **System Health** | CPU, GPU, RAM, disk, sıcaklık, fan, batarya, ağ, işlemler |
| **Remote Input** | Touchpad, scroll, drag, klavye, Bluetooth HID |
| **Control Deck** | Medya, ses/mikrofon, kısayollar, makrolar, OBS, uygulama bazlı ses |
| **Developer** | AI coding oturumları, GitHub CI durumu, kullanım bilgileri |
| **Automation** | Webhook, MQTT, Home Assistant, yerel kural motoru |

**124+ widget · 30+ şablon · 15+ dil · Bulut gerektirmez**

---

## Mimari

```
┌─────────────────────────────────────────────────────┐
│                   Desktop Agent (Rust + Tauri)       │
│  ┌──────────┐  ┌──────────┐  ┌───────────────────┐  │
│  │ Display  │  │  Input   │  │  System Health    │  │
│  │ Engine   │  │ Handler  │  │  Monitor          │  │
│  └──────────┘  └──────────┘  └───────────────────┘  │
│  ┌──────────┐  ┌──────────┐  ┌───────────────────┐  │
│  │  Media   │  │Automation│  │  Dashboard API    │  │
│  │ Control  │  │  Engine  │  │  (WebSocket)      │  │
│  └──────────┘  └──────────┘  └───────────────────┘  │
│              Transport Layer (USB / Wi-Fi / BT)      │
└─────────────────────────────────────────────────────┘
                           │  Encrypted (TLS 1.3)
┌─────────────────────────────────────────────────────┐
│              Android Client (Kotlin + Compose)       │
│  ┌──────────┐  ┌──────────┐  ┌───────────────────┐  │
│  │ Display  │  │ Input    │  │  Dashboard        │  │
│  │ Renderer │  │ Capture  │  │  Builder          │  │
│  │(SurfaceV)│  │          │  │  (drag & drop)    │  │
│  └──────────┘  └──────────┘  └───────────────────┘  │
└─────────────────────────────────────────────────────┘
```

## Bağlantı Seçenekleri

```
Android ──USB──────► Desktop Agent   (≤40ms latency @ 1080p60)
Android ──Wi-Fi────► Desktop Agent   (≤70ms, TLS 1.3, mDNS/QR pairing)
Android ──Bluetooth► Desktop Agent   (HID input only, Android 9+)
```

---

## Hızlı Başlangıç

### Gereksinimler

| Araç | Versiyon |
|------|---------|
| Rust | 1.85+ (Edition 2024) |
| Android Studio | Ladybug+ |
| JDK | 17 LTS |
| Node.js | 24 LTS |
| Tauri CLI | 2.x |

### Kurulum

```bash
# Rust araçları
cargo install tauri-cli

# Android bağımlılıkları
cd apps/android
./gradlew assembleDebug

# Desktop agent (geliştirme)
cd apps/desktop
npm install
cargo tauri dev

# Dashboard editor
cd apps/dashboard-editor
npm install
npm run dev
```

---

## Platform Desteği

| Özellik | Windows | Linux | macOS |
|---------|---------|-------|-------|
| Extend Display | ✅ MVP | 🔬 Ar-Ge | 🔬 Ar-Ge |
| Mirror | ✅ MVP | 🔬 Ar-Ge | 🔬 Ar-Ge |
| Dashboard | ✅ | ✅ | ✅ |
| Remote Input | ✅ | ✅ | ✅ |
| Bluetooth HID | ✅ | ✅ | ✅ |
| Media Control | ✅ | ✅ | ✅ |

---

## Referanslar

- [DisplayMaster](https://github.com/Tidesx3/DisplayMaster) — Windows sanal ekran, C++20/WinUI
- [PhoneBox](https://github.com/ersinkoc/phonebox) — .NET/Android kontrol paneli

---

## Yol Haritası

| Versiyon | Hafta | Öne Çıkan |
|----------|-------|-----------|
| v0.1.0 PoC | 4 | Agent + Android iskeleti |
| v0.2.0 | 8 | USB/Wi-Fi, CPU/RAM widget |
| v0.3.0 Alpha | 14 | Windows Mirror + Extend, H.264 |
| v0.4.0 | 18 | Touchpad, klavye, Bluetooth HID, pen |
| v0.5.0 | 24 | Dashboard Builder, 30 widget, Control Deck |
| v0.9.0 Beta | 30 | Güvenlik, performans, platform uyumu |
| **v1.0.0** | **32** | **Windows Display + multiplatform Dashboard** |
| v2.0 | Sonrası | 124+ widget, 30+ şablon, AI, MQTT |

---

## Katkıda Bulunma

[CONTRIBUTING.md](CONTRIBUTING.md) dosyasını okuyun. Branch stratejisi: `main`, `feature/*`, `fix/*`, `release/*`, `hotfix/*`. Tüm PR'lar CI + güvenlik taraması gerektirir.

## Lisans

[MIT](LICENSE) © 2026 Januam
