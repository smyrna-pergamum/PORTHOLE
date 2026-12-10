// Wi-Fi transport — mDNS service advertisement + QR pairing helpers.
// Service type: _porthole._tcp.local, port 7437.
// Android discovers the desktop agent via mDNS without manual IP entry.

use anyhow::Result;
use mdns_sd::{ServiceDaemon, ServiceInfo};
use tracing::{info, warn};

const SERVICE_TYPE: &str = "_porthole._tcp.local.";
const SERVICE_NAME: &str = "PORTHOLE-Agent";

pub struct MdnsHandle {
    daemon: Option<ServiceDaemon>,
    fullname: String,
}

impl MdnsHandle {
    /// A no-op handle used when mDNS fails to start (non-fatal).
    pub fn noop() -> Self {
        Self { daemon: None, fullname: String::new() }
    }
}

impl Drop for MdnsHandle {
    fn drop(&mut self) {
        if let Some(d) = &self.daemon {
            if !self.fullname.is_empty() {
                if let Err(e) = d.unregister(&self.fullname) {
                    warn!("mDNS unregister failed: {e}");
                }
                info!("mDNS: stopped advertising {}", self.fullname);
            }
        }
    }
}

/// Advertise the PORTHOLE agent over mDNS on the LAN.
/// Android clients scan for `_porthole._tcp.local` to discover the host/port.
pub fn advertise_mdns(port: u16) -> Result<MdnsHandle> {
    let daemon = ServiceDaemon::new()?;

    let hostname = hostname_or_fallback();
    let fullname = format!("{SERVICE_NAME}.{SERVICE_TYPE}");

    let service = ServiceInfo::new(
        SERVICE_TYPE,
        SERVICE_NAME,
        &format!("{hostname}.local."),
        "",   // IP resolved automatically
        port,
        None, // no extra TXT properties
    )?;

    daemon.register(service)?;
    info!("mDNS: advertising {fullname} on port {port}");

    Ok(MdnsHandle { daemon: Some(daemon), fullname })
}

/// Parse a QR-code payload `porthole://pair/{uuid}@{host}:{port}` → (host, port).
pub fn parse_pair_url(url: &str) -> Option<(String, u16)> {
    let rest = url.strip_prefix("porthole://pair/")?;
    let at = rest.rfind('@')?;
    let host_port = &rest[at + 1..];
    let colon = host_port.rfind(':')?;
    let host = host_port[..colon].to_string();
    let port: u16 = host_port[colon + 1..].parse().ok()?;
    Some((host, port))
}

fn hostname_or_fallback() -> String {
    hostname::get()
        .ok()
        .and_then(|h| h.into_string().ok())
        .unwrap_or_else(|| "porthole-agent".to_string())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn parse_pair() {
        let (h, p) = parse_pair_url("porthole://pair/abc123@192.168.1.5:7437").unwrap();
        assert_eq!(h, "192.168.1.5");
        assert_eq!(p, 7437);
    }
}
