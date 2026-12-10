// Wi-Fi transport helper.
// Advertises the agent over mDNS so the Android app can discover it without
// typing an IP. Service type: _porthole._tcp.local, port 7437.

use anyhow::Result;
use tracing::info;

/// Advertise the agent via mDNS on the LAN.
/// Returns a handle — drop it to stop advertising.
pub async fn advertise_mdns(port: u16) -> Result<MdnsHandle> {
    // mdns-sd crate is the cross-platform choice; wired here as a stub
    // until the dependency is added to transport/Cargo.toml.
    info!("mDNS: advertising _porthole._tcp.local on port {port}");
    // TODO: mdns_sd::ServiceDaemon::new() → register _porthole._tcp.local
    Ok(MdnsHandle { port })
}

pub struct MdnsHandle {
    pub port: u16,
}

impl Drop for MdnsHandle {
    fn drop(&mut self) {
        info!("mDNS: stopped advertising on port {}", self.port);
    }
}

/// Parse a QR-code payload `porthole://pair/{uuid}@{host}:{port}` into host + port.
pub fn parse_pair_url(url: &str) -> Option<(String, u16)> {
    let rest = url.strip_prefix("porthole://pair/")?;
    let at = rest.rfind('@')?;
    let host_port = &rest[at + 1..];
    let colon = host_port.rfind(':')?;
    let host = host_port[..colon].to_string();
    let port: u16 = host_port[colon + 1..].parse().ok()?;
    Some((host, port))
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
