//! Run the PORTHOLE agent without the desktop UI:
//! `cargo run -p agent-core --example headless`
use agent_core::{Agent, Config};

#[tokio::main]
async fn main() -> anyhow::Result<()> {
    tracing_subscriber::fmt()
        .with_env_filter(
            tracing_subscriber::EnvFilter::try_from_default_env().unwrap_or_else(|_| "info".into()),
        )
        .init();
    Agent::new(Config::default()).run().await
}
