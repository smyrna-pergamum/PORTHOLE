use anyhow::Result;
use tracing::info;
use uuid::Uuid;

/// QR-code-based pairing flow.
/// 1. Desktop generates session token + public key → encodes as QR
/// 2. Android scans, performs ECDH key agreement
/// 3. TLS 1.3 session established with pinned certificates
pub struct PairingFlow {
    pub session_id: Uuid,
}

impl PairingFlow {
    pub fn new() -> Self {
        Self {
            session_id: Uuid::new_v4(),
        }
    }

    /// Generate QR payload for display on desktop UI.
    pub fn qr_payload(&self) -> String {
        format!("porthole://pair/{}", self.session_id)
    }

    pub async fn wait_for_android(&self) -> Result<()> {
        info!(
            "Waiting for Android to scan QR (session {})",
            self.session_id
        );
        // TODO: listen for incoming connection with matching session_id
        Ok(())
    }
}

impl Default for PairingFlow {
    fn default() -> Self {
        Self::new()
    }
}
