use agent_core::{Agent, Config};
use std::sync::OnceLock;
use tokio::sync::oneshot;

static AGENT_STOP: OnceLock<oneshot::Sender<()>> = OnceLock::new();

#[tauri::command]
fn get_version() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

/// Start the agent in a background task. Safe to call multiple times — only
/// the first call actually spawns; subsequent calls are ignored.
#[tauri::command]
async fn start_agent(config: Config) -> Result<(), String> {
    if AGENT_STOP.get().is_some() {
        return Ok(()); // already running
    }
    let (tx, rx) = oneshot::channel::<()>();
    let _ = AGENT_STOP.set(tx);

    tauri::async_runtime::spawn(async move {
        let agent = Agent::new(config);
        tokio::select! {
            res = agent.run() => {
                if let Err(e) = res { tracing::error!("Agent exited: {e}"); }
            }
            _ = rx => {
                tracing::info!("Agent stop signal received");
            }
        }
    });

    Ok(())
}

pub fn run() {
    tracing_subscriber::fmt()
        .with_env_filter(tracing_subscriber::EnvFilter::from_default_env())
        .init();

    tauri::Builder::default()
        .plugin(tauri_plugin_shell::init())
        .plugin(tauri_plugin_notification::init())
        .invoke_handler(tauri::generate_handler![get_version, start_agent])
        .run(tauri::generate_context!())
        .expect("PORTHOLE desktop agent failed to start");
}
