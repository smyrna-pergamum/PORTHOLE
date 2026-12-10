use anyhow::Result;
use crate::{Transport, TransportKind};

/// Bluetooth HID transport (Android 9+, BluetoothHidDevice API).
/// Only supports input events; display requires USB or Wi-Fi.
pub struct BluetoothTransport {
    connected: bool,
}

impl BluetoothTransport {
    pub fn new() -> Self {
        Self { connected: false }
    }
}

impl Default for BluetoothTransport {
    fn default() -> Self { Self::new() }
}

#[async_trait::async_trait]
impl Transport for BluetoothTransport {
    async fn connect(&mut self) -> Result<()> {
        // TODO: Windows Bluetooth stack integration
        self.connected = true;
        Ok(())
    }

    async fn disconnect(&mut self) -> Result<()> {
        self.connected = false;
        Ok(())
    }

    async fn send(&self, _data: &[u8]) -> Result<()> { Ok(()) }
    async fn recv(&self) -> Result<Vec<u8>> { Ok(vec![]) }

    fn kind(&self) -> TransportKind { TransportKind::Bluetooth }
    fn is_connected(&self) -> bool { self.connected }
}
