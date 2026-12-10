// USB transport helper.
// The WebSocket server itself is in agent-core (axum). This module handles
// ADB reverse-tunnel setup so Android can reach ws://127.0.0.1:7437/ws.

use anyhow::{Result, bail};
use tokio::process::Command;
use tracing::{info, warn};

/// Run `adb reverse tcp:{port} tcp:{port}` to establish the tunnel.
/// Requires ADB in PATH. Called once at agent startup when USB mode is active.
pub async fn setup_adb_reverse(port: u16) -> Result<()> {
    let rule = format!("tcp:{port}");
    let out = Command::new("adb")
        .args(["reverse", &rule, &rule])
        .output()
        .await;

    match out {
        Err(e) => {
            warn!("ADB not found or failed: {e}");
            bail!("ADB not available: {e}");
        }
        Ok(o) if !o.status.success() => {
            let stderr = String::from_utf8_lossy(&o.stderr);
            warn!("adb reverse failed: {stderr}");
            bail!("adb reverse: {stderr}");
        }
        Ok(_) => {
            info!("ADB reverse tunnel active on port {port}");
            Ok(())
        }
    }
}

/// Remove the ADB reverse rule on shutdown.
pub async fn teardown_adb_reverse(port: u16) {
    let rule = format!("tcp:{port}");
    let _ = Command::new("adb")
        .args(["reverse", "--remove", &rule])
        .output()
        .await;
}
