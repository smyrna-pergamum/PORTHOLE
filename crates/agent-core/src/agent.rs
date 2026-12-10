use anyhow::Result;
use tracing::{info, warn};
use crate::config::Config;

pub struct Agent {
    config: Config,
}

impl Agent {
    pub fn new(config: Config) -> Self {
        Self { config }
    }

    pub async fn run(&self) -> Result<()> {
        info!("PORTHOLE agent starting (v{})", env!("CARGO_PKG_VERSION"));
        // TODO: initialize transport, spawn mode handlers
        Ok(())
    }

    pub async fn shutdown(&self) {
        warn!("Agent shutting down");
    }
}
