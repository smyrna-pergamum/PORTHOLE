use anyhow::Result;
use tracing::info;
use crate::{Transport, TransportKind};

/// USB transport via ADB reverse tunnel.
/// Android side: `adb reverse tcp:7437 tcp:7437`
pub struct UsbTransport {
    port: u16,
    connected: bool,
}

impl UsbTransport {
    pub fn new(port: u16) -> Self {
        Self { port, connected: false }
    }
}

#[async_trait::async_trait]
impl Transport for UsbTransport {
    async fn connect(&mut self) -> Result<()> {
        info!("USB transport: connecting on port {}", self.port);
        // TODO: establish TCP connection over ADB reverse tunnel
        self.connected = true;
        Ok(())
    }

    async fn disconnect(&mut self) -> Result<()> {
        self.connected = false;
        Ok(())
    }

    async fn send(&self, _data: &[u8]) -> Result<()> {
        // TODO: write framed data to TCP stream
        Ok(())
    }

    async fn recv(&self) -> Result<Vec<u8>> {
        // TODO: read framed data from TCP stream
        Ok(vec![])
    }

    fn kind(&self) -> TransportKind { TransportKind::Usb }
    fn is_connected(&self) -> bool { self.connected }
}
