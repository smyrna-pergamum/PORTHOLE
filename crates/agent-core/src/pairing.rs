//! Pairing: a persistent secret token plus the `porthole://pair` link that
//! the desktop shows as a QR code and the phone scans.

use anyhow::{Context, Result, bail};
use serde::{Deserialize, Serialize};
use std::net::{Ipv4Addr, UdpSocket};
use std::path::PathBuf;
use std::process::Command;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum Transport {
    Wifi,
    Usb,
    Bluetooth,
}

impl Transport {
    pub fn as_str(self) -> &'static str {
        match self {
            Self::Wifi => "wifi",
            Self::Usb => "usb",
            Self::Bluetooth => "bluetooth",
        }
    }
}

fn data_dir() -> PathBuf {
    std::env::var_os("APPDATA")
        .or_else(|| std::env::var_os("XDG_CONFIG_HOME"))
        .map(PathBuf::from)
        .or_else(|| std::env::var_os("HOME").map(|h| PathBuf::from(h).join(".config")))
        .unwrap_or_else(std::env::temp_dir)
        .join("PORTHOLE")
}

fn new_token() -> String {
    uuid::Uuid::new_v4().simple().to_string()
}

/// Loads the pairing token, creating one on first run. Phones paired once
/// keep working across agent restarts until the token is reset.
pub fn load_or_create_token() -> String {
    let path = data_dir().join("pairing-token");
    if let Ok(t) = std::fs::read_to_string(&path) {
        let t = t.trim();
        if t.len() >= 16 && t.chars().all(|c| c.is_ascii_alphanumeric()) {
            return t.to_string();
        }
    }
    let token = new_token();
    if let Some(dir) = path.parent() {
        let _ = std::fs::create_dir_all(dir);
    }
    let _ = std::fs::write(&path, &token);
    token
}

/// Replaces the token; every paired phone has to scan the QR code again.
pub fn reset_token() -> String {
    let path = data_dir().join("pairing-token");
    let token = new_token();
    if let Some(dir) = path.parent() {
        let _ = std::fs::create_dir_all(dir);
    }
    let _ = std::fs::write(&path, &token);
    token
}

/// IPv4 address of the interface that holds the default route. A UDP
/// `connect` only selects a route; no packet is sent.
pub fn lan_ip() -> Option<Ipv4Addr> {
    let socket = UdpSocket::bind((Ipv4Addr::UNSPECIFIED, 0)).ok()?;
    socket.connect((Ipv4Addr::new(192, 0, 2, 1), 9)).ok()?;
    match socket.local_addr().ok()?.ip() {
        std::net::IpAddr::V4(ip) if !ip.is_loopback() && !ip.is_unspecified() => Some(ip),
        _ => None,
    }
}

pub fn host_name() -> String {
    std::env::var("COMPUTERNAME")
        .or_else(|_| std::env::var("HOSTNAME"))
        .unwrap_or_else(|_| "PC".into())
}

fn encode(value: &str) -> String {
    value
        .bytes()
        .map(|b| match b {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'.' | b'_' | b'~' => {
                (b as char).to_string()
            }
            _ => format!("%{b:02X}"),
        })
        .collect()
}

/// `porthole://pair?t=wifi&host=…&port=…&token=…&name=…`
pub fn pairing_url(transport: Transport, host: &str, port: u16, token: &str) -> String {
    format!(
        "porthole://pair?t={}&host={}&port={port}&token={}&name={}",
        transport.as_str(),
        encode(host),
        encode(token),
        encode(&host_name()),
    )
}

fn adb_path() -> PathBuf {
    let sdk = std::env::var_os("LOCALAPPDATA")
        .map(|d| PathBuf::from(d).join("Android/Sdk/platform-tools/adb.exe"));
    match sdk {
        Some(p) if p.exists() => p,
        _ => PathBuf::from("adb"),
    }
}

/// Forwards the phone's localhost:port to this PC over USB.
/// Returns the attached device serials.
pub fn adb_reverse(port: u16) -> Result<Vec<String>> {
    let adb = adb_path();
    let mut cmd = Command::new(&adb);
    hide_console(&mut cmd);
    let devices = cmd
        .arg("devices")
        .output()
        .context("adb bulunamadı — Android platform-tools kurulu olmalı")?;
    let serials: Vec<String> = String::from_utf8_lossy(&devices.stdout)
        .lines()
        .skip(1)
        .filter_map(|l| l.strip_suffix("\tdevice").map(str::to_string))
        .collect();
    if serials.is_empty() {
        bail!("USB ile bağlı telefon yok (USB hata ayıklama açık mı?)");
    }
    let mut cmd = Command::new(&adb);
    hide_console(&mut cmd);
    let out = cmd
        .args(["reverse", &format!("tcp:{port}"), &format!("tcp:{port}")])
        .output()?;
    if !out.status.success() {
        bail!(
            "adb reverse başarısız: {}",
            String::from_utf8_lossy(&out.stderr).trim()
        );
    }
    Ok(serials)
}

#[cfg(target_os = "windows")]
fn hide_console(cmd: &mut Command) {
    use std::os::windows::process::CommandExt;
    cmd.creation_flags(0x0800_0000); // CREATE_NO_WINDOW
}

#[cfg(not(target_os = "windows"))]
fn hide_console(_cmd: &mut Command) {}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn url_is_percent_encoded() {
        let url = pairing_url(Transport::Wifi, "192.168.1.5", 7437, "abc123");
        assert!(
            url.starts_with("porthole://pair?t=wifi&host=192.168.1.5&port=7437&token=abc123&name=")
        );
        assert_eq!(encode("a b&c"), "a%20b%26c");
    }

    #[test]
    fn tokens_are_random_hex() {
        let (a, b) = (new_token(), new_token());
        assert_ne!(a, b);
        assert_eq!(a.len(), 32);
    }
}
