use monitoring::Snapshot;
use tokio::sync::broadcast;

pub struct AppState {
    pub snapshot_tx: broadcast::Sender<Snapshot>,
}

impl AppState {
    pub fn new() -> Self {
        let (tx, _) = broadcast::channel(32);
        Self { snapshot_tx: tx }
    }
}

impl Default for AppState {
    fn default() -> Self {
        Self::new()
    }
}
