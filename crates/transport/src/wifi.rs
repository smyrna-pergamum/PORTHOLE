use anyhow::Result;
use tracing::info;
use crate::{Transport, TransportKind};

/// Wi-Fi transport via QUIC + TLS 1.3.
/// Discovery: mDNS or QR-code pairing.
pub struct WiFiTransport {
    host: String,
    port: u16,
    connected: bool,
}

impl WiFiTransport {
    pub fn new(host: impl Into<String>, port: u16) -> Self {
        Self { host: host.into(), port, connected: false }
    }
}

#[async_trait::async_trait]
impl Transport for WiFiTransport {
    async fn connect(&mut self) -> Result<()> {
        info!("Wi-Fi transport: connecting to {}:{}", self.host, self.port);
        // TODO: QUIC connection with rustls/quinn
        self.connected = true;
        Ok(())
    }

    async fn disconnect(&mut self) -> Result<()> {
        self.connected = false;
        Ok(())
    }

    async fn send(&self, _data: &[u8]) -> Result<()> {
        // TODO: write to QUIC stream
        Ok(())
    }

    async fn recv(&self) -> Result<Vec<u8>> {
        // TODO: read from QUIC stream
        Ok(vec![])
    }

    fn kind(&self) -> TransportKind { TransportKind::WiFi }
    fn is_connected(&self) -> bool { self.connected }
}
