use agent_core::{Agent, Config};

#[tauri::command]
fn get_version() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

#[tauri::command]
async fn start_agent(config: Config) -> Result<(), String> {
    let agent = Agent::new(config);
    agent.run().await.map_err(|e| e.to_string())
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
