pub mod usb;
pub mod wifi;
pub mod bluetooth;

use anyhow::Result;

#[derive(Debug, Clone, PartialEq)]
pub enum TransportKind {
    Usb,
    WiFi,
    Bluetooth,
}

#[async_trait::async_trait]
pub trait Transport: Send + Sync {
    async fn connect(&mut self) -> Result<()>;
    async fn disconnect(&mut self) -> Result<()>;
    async fn send(&self, data: &[u8]) -> Result<()>;
    async fn recv(&self) -> Result<Vec<u8>>;
    fn kind(&self) -> TransportKind;
    fn is_connected(&self) -> bool;
}
